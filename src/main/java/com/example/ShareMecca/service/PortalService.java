package com.example.ShareMecca.service;

import com.example.ShareMecca.dto.*;
import com.example.ShareMecca.repository.PortalRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.util.*;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

/**
 * 聖地やリストの操作を提供するサービスクラス
 */
@Service
public class PortalService {
  private final PortalRepository repo;
  private final PhotoStorageService storage;
  private static final Logger LOG = LoggerFactory.getLogger(PortalService.class);

  public PortalService(
      PortalRepository repo,
      PhotoStorageService storage) {
    this.repo = repo;
    this.storage = storage;
  }

  // 指定した地域に登録地点がある聖地だけを検索結果に残す。
  @Transactional(readOnly = true)
  public List<PlaceView> search(String q, Predicate<LocationView> containsLocation) {
    Set<Long> matchingIds = repo.placeIdsAt(containsLocation);
    return search(q).stream().filter(place -> matchingIds.contains(place.id())).toList();
  }

  // キーワードで聖地を検索するメソッド
  public List<PlaceView> search(String q) {
    return repo.search(q == null ? "" : q.strip());
  }

  // 管理画面の検索語で聖地一覧を取得する。
  public List<PlaceView> searchAdminPlaces(String keyword) {
    return repo.searchAdminPlaces(keyword);
  }

  // ホーム画面に表示する聖地を取得するメソッド
  public List<PlaceView> homePlaces() {
    return repo.homePlaces();
  }

  // 指定されたユーザーが所有する聖地を取得するメソッド
  public List<PlaceView> ownPlaces(Long user) {
    return repo.ownPlaces(user);
  }

  // 指定されたユーザーが所有するリストを取得するメソッド
  public List<ListView> ownLists(Long user) {
    return repo.ownLists(user);
  }

  // マイページ向けに更新が新しい聖地を取得する。
  public List<PlaceView> recentOwnPlaces(Long userId, int limit) {
    return repo.recentOwnPlaces(userId, limit);
  }

  // マイページ向けに更新が新しいリストを取得する。
  public List<ListView> recentOwnLists(Long userId, int limit) {
    return repo.recentOwnLists(userId, limit);
  }

  // 全ての位置情報を取得するメソッド
  public List<LocationView> allLocations() {
    return repo.allLocations();
  }

  // 指定された聖地に関連する位置情報を取得するメソッド
  public List<LocationView> locations(Long place) {
    return repo.locations(place);
  }

  // 指定された聖地に関連する写真を取得するメソッド
  public List<PhotoView> photos(Long place) {
    return repo.photos(place);
  }

  // 指定されたリストに関連する聖地を取得するメソッド
  public List<PlaceView> members(Long list) {
    return repo.listPlaces(list);
  }

  // 指定されたIDの聖地情報を取得するメソッド
  public PlaceView place(Long id) {
    try {
      return repo.place(id);
    } catch (EmptyResultDataAccessException e) {
      throw missing();
    }
  }

  // 指定されたIDのリスト情報を取得するメソッド
  public ListView list(Long id) {
    try {
      return repo.list(id);
    } catch (EmptyResultDataAccessException e) {
      throw missing();
    }
  }

  // 聖地の所有者であることを確認するメソッド
  public void requirePlaceOwner(Long id, Long user) {
    checkOwner(id, user, false, false);
  }

  // リストの所有者であることを確認するメソッド
  public void requireListOwner(Long id, Long user) {
    checkOwner(id, user, true, false);
  }

  // 所有者を確認するメソッド
  private void checkOwner(Long id, Long user, boolean isList, boolean lock) {
    if (user == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ログインしてください。");
    }
    Long owner;
    try {
      owner = isList ? repo.listOwner(id, lock) : repo.placeOwner(id, lock);
    } catch (EmptyResultDataAccessException e) {
      throw missing();
    }
    if (!user.equals(owner)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "本人のみ操作できます。");
    }
  }

  // 対象が見つからない場合の例外を生成するメソッド
  private ResponseStatusException missing() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "対象が見つかりません。");
  }

  // 聖地を編集するためのフォームを取得するメソッド
  @Transactional(readOnly = true)
  public PlaceForm editPlace(Long id, Long user) {
    requirePlaceOwner(id, user);
    PlaceView p = place(id);
    PlaceForm f = new PlaceForm();
    f.setTitle(p.title());
    f.setComment(p.comment());
    f.setExternalUrl(p.externalUrl());
    f.setLocationIds(
        repo.locations(id).stream().map(value ->
            Objects.requireNonNull(value).id()).toList());
    return f;
  }

  // リストを編集するためのフォームを取得するメソッド
  @Transactional(readOnly = true)
  public ListForm editList(Long id, Long user) {
    requireListOwner(id, user);
    ListView l = list(id);
    ListForm f = new ListForm();
    f.setTitle(l.title());
    f.setComment(l.comment());
    f.setSacredPlaceIds(
        repo.listPlaces(id).stream().map(value -> Objects.requireNonNull(value).id()).toList());
    return f;
  }

  // テキストのバリデーションを行うメソッド
  public static String text(
      String value,
      int max,
      String label,
      boolean required) {

    String result = value == null ? "" : value.strip();
    if ((required && result.isEmpty())
        || result.codePointCount(0, result.length()) > max)
      throw new IllegalArgumentException(
          label + "は" + (required ? "1" : "0") + "〜" + max + "文字で入力してください。");
    return result;
  }

  // URLのバリデーションを行うメソッド
  public static String url(String value) {
    if (value == null || value.isBlank()) return null;
    try {
      URI u = new URI(value.strip());
      if (u.getHost() == null
          || !("http".equalsIgnoreCase(u.getScheme())
          || "https".equalsIgnoreCase(u.getScheme()))) {
        throw new IllegalArgumentException();
      }
      return u.toString();
    } catch (Exception e) {
      throw new IllegalArgumentException(
          "関連URLにはHTTPまたはHTTPSのURLを入力してください。");
    }
  }

  // 緯度・経度のバリデーションを行うメソッド
  public static BigDecimal coordinate(String value, int max) {
    try {
      BigDecimal v = new BigDecimal(value);
      if (v.abs().compareTo(BigDecimal.valueOf(max)) > 0) {
        throw new NumberFormatException();
      }
      return v.setScale(7, RoundingMode.HALF_UP);
    } catch (Exception e) {
      throw new IllegalArgumentException(
          "地図の緯度・経度を正しく指定してください。");
    }
  }

  // IDリストのバリデーションを行うメソッド
  private List<Long> ids(List<Long> values) {
    if (values == null) return List.of();
    if (values.stream().anyMatch(Objects::isNull))
      throw new IllegalArgumentException("選択内容が正しくありません。");
    return values.stream().distinct().toList();
  }

  // 聖地を保存するメソッド
  @Transactional
  public Long savePlace(
      Long id,
      Long user,
      PlaceForm form,
      List<String> newPhotos) {
    if (id == null) {
      if (user == null) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
      }
    } else {
      checkOwner(id, user, false, true);
    }

    // 入力データのバリデーション
    String title = text(form.getTitle(), 100, "名前", true),
        comment = text(form.getComment(), 5000, "説明", true),
        external = url(form.getExternalUrl());
    List<Long> selected = ids(form.getLocationIds());
    Set<Long> known =
        new HashSet<>(
            repo.allLocations().stream().map(value ->
                Objects.requireNonNull(value).id()).toList());
    if (!known.containsAll(selected)) {
      throw new IllegalArgumentException("登録済みの場所を選択してください。");
    }

    // 緯度・経度のバリデーション
    List<String> lats = form.getLatitudes() == null ? List.of() : form.getLatitudes();
    List<String> lngs = form.getLongitudes() == null ? List.of() : form.getLongitudes();
    if (lats.size() != lngs.size() || lats.size() + selected.size() > 50)
      throw new IllegalArgumentException("場所は50か所以内で指定してください。");
    if (lats.isEmpty() && selected.isEmpty())
      throw new IllegalArgumentException("場所を1か所以上選択してください。");

    // 緯度・経度をBigDecimal形式に変換
    List<BigDecimal[]> coordinates = new ArrayList<>();
    for (int i = 0; i < lats.size(); i++) {
      if ((lats.get(i) == null || lats.get(i).isBlank())
          && (lngs.get(i) == null || lngs.get(i).isBlank())) {
        continue;
      }
      coordinates.add(
          new BigDecimal[] {
              coordinate(lats.get(i), 90),
              coordinate(lngs.get(i), 180)});
    }
    if (coordinates.isEmpty() && selected.isEmpty()) {
      throw new IllegalArgumentException("場所を1か所以上選択してください。");
    }

    // 写真のバリデーション
    List<PhotoView> old = id == null ? List.of() : repo.photos(id);
    List<Long> remove = ids(form.getRemovePhotoIds());
    if (!old.stream().map(value ->
        Objects.requireNonNull(value).id()).toList().containsAll(remove)) {
      throw new IllegalArgumentException("削除する写真の指定が正しくありません。");
    }
    if (old.size() - remove.size() + newPhotos.size() > 5) {
      throw new IllegalArgumentException("写真は合計5枚まで登録できます。");
    }
    for (String photo : newPhotos) {
      if (photo == null
          || !photo.matches("/images/[0-9a-f-]{36}\\.(png|jpg)")) {
        throw new IllegalArgumentException("写真の保存先が正しくありません。");
      }
    }

    // 聖地の保存処理
    LinkedHashSet<Long> all = new LinkedHashSet<>(selected);
    for (BigDecimal[] c : coordinates) {
      all.add(repo.upsertLocation(c[0], c[1]));
    }
    Long placeId = id;
    if (placeId == null) {
      placeId = repo.insertPlace(user, title, comment, external);
    } else {
      repo.updatePlace(id, user, title, comment, external);
    }
    repo.replaceLocations(placeId, new ArrayList<>(all));

    // 写真の削除と追加
    List<String> removed = new ArrayList<>();
    for (PhotoView p : old) {
      if (remove.contains(p.id())) {
        repo.removePhoto(placeId, p.id());
        removed.add(p.photoUrl());
      }
    }
    repo.addPhotos(placeId, newPhotos);
    deleteFilesAfterCommit(removed);

    return placeId;
  }

  // 聖地を削除するメソッド
  @Transactional
  public void deletePlace(Long id, Long user) {
    checkOwner(id, user, false, true);
    deleteLockedPlace(id, user);
  }

  // 管理者による削除では、聖地をロックしてから投稿者のIDを取得する。
  @Transactional
  public void deletePlaceAsAdmin(Long id) {
    Long owner;
    try {
      owner = repo.placeOwner(id, true);
    } catch (EmptyResultDataAccessException e) {
      throw missing();
    }
    deleteLockedPlace(id, owner);
  }

  private void deleteLockedPlace(Long id, Long owner) {
    List<String> urls =
        repo.photos(id).stream().map(value ->
            Objects.requireNonNull(value).photoUrl()).toList();
    repo.deletePlace(id, owner);
    deleteFilesAfterCommit(urls);
  }

  // トランザクション完了後にファイルを削除するメソッド
  private void deleteFilesAfterCommit(List<String> urls) {
    if (urls.isEmpty()) return;
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          // トランザクションが正常にコミットされた後に実行される処理
          @Override
          public void afterCommit() {
            for (String url : urls)
              try {
                storage.delete(url);
              } catch (IOException | RuntimeException e) {
                LOG.warn("写真ファイルの削除に失敗しました: {}", url, e);
              }
          }
        });
  }

  // リストを保存するメソッド
  @Transactional
  public Long saveList(Long id, Long user, ListForm form) {
    if (id == null) {
      if (user == null) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
      }
    } else {
      checkOwner(id, user, true, true);
    }

    // 入力データのバリデーション
    String title = text(form.getTitle(), 100, "タイトル", true),
        comment = text(form.getComment(), 5000, "概要", true);
    List<Long> selected = ids(form.getSacredPlaceIds());
    if (selected.size() > 500) {
      throw new IllegalArgumentException("聖地は500件以内で選択してください。");
    }
    Set<Long> known =
        new HashSet<>(
            repo.search("").stream().map(value ->
                Objects.requireNonNull(value).id()).toList());
    if (!known.containsAll(selected)) {
      throw new IllegalArgumentException("存在しない聖地が含まれています。");
    }

    // リストの保存処理
    Long listId = id;
    if (listId == null) {
      listId = repo.insertList(user, title, comment);
    } else {
      repo.updateList(id, user, title, comment);
    }
    repo.replaceMembers(listId, selected);

    return listId;
  }

  // リストを削除するメソッド
  @Transactional
  public void deleteList(Long id, Long user) {
    checkOwner(id, user, true, true);
    repo.deleteList(id, user);
  }
}