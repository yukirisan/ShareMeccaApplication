package com.example.ShareMecca.controller;

import com.example.ShareMecca.dto.PlaceForm;
import com.example.ShareMecca.dto.PlaceView;
import com.example.ShareMecca.service.PhotoStorageService;
import com.example.ShareMecca.service.PortalService;
import com.example.ShareMecca.service.UserService;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

/**
 * 神聖な場所の作成、編集、表示、削除を管理するコントローラー
 */
@Controller
@RequestMapping("/sacred-places")
public class SacredPlaceController {
  private final PortalService service;
  private final PhotoStorageService storage;
  private final UserService users;
  private static final Logger LOG = LoggerFactory.getLogger(SacredPlaceController.class);

  public SacredPlaceController(
      PortalService service,
      PhotoStorageService storage,
      UserService users) {
    this.service = service;
    this.storage = storage;
    this.users = users;
  }

  // ユーザーIDをセッションから取得するヘルパーメソッド
  private Long user(HttpSession session) {
    return (Long) session.getAttribute("loginUserId");
  }

  // 新しい神聖な場所の作成フォームを表示
  @GetMapping("/new")
  public String newPlace(HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("form", new PlaceForm());
    preparePlace(null, m);
    return "place-form";
  }

  // 神聖な場所の詳細を表示
  @GetMapping("/{id}")
  public String detail(
      @PathVariable("id") Long id,
      @RequestParam(name = "adminQuery", required = false) String adminQuery,
      HttpSession s, Model m) {
    if (adminQuery != null && users.isAdmin(user(s))) {
      m.addAttribute("adminQuery", adminQuery);
    }

    PlaceView p = service.place(id);
    m.addAttribute("place", p);
    m.addAttribute("locations", service.locations(id));
    m.addAttribute("photos", service.photos(id));
    m.addAttribute("canEdit", p.userId().equals(user(s)));
    return "place-detail";
  }

  // 神聖な場所の編集フォームを表示
  @GetMapping("/{id}/edit")
  public String editPlace(
      @PathVariable("id") Long id,
      HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("form", service.editPlace(id, user(s)));
    preparePlace(id, m);
    return "place-form";
  }

  // 新しい神聖な場所を作成
  @PostMapping
  public String createPlace(
      @ModelAttribute("form") PlaceForm f,
      BindingResult errors,
      @RequestParam(name = "photos", required = false) List<MultipartFile> photos,
      HttpSession s,
      Model m) {
    return savePlace(null, f, errors, photos, s, m);
  }

  // 既存の神聖な場所を更新
  @PostMapping("/{id}/edit")
  public String updatePlace(
      @PathVariable("id") Long id,
      @ModelAttribute("form") PlaceForm f,
      BindingResult errors,
      @RequestParam(name = "photos", required = false) List<MultipartFile> photos,
      HttpSession s,
      Model m) {
    return savePlace(id, f, errors, photos, s, m);
  }

  // 神聖な場所の作成または更新を処理する共通メソッド
  private String savePlace(
      Long id,
      PlaceForm f,
      BindingResult errors,
      List<MultipartFile> photos,
      HttpSession s,
      Model m) {
    if (user(s) == null) return "redirect:/login";
    if (id != null) service.requirePlaceOwner(id, user(s));
    List<String> uploaded = new ArrayList<>();

    try {
      if (errors.hasErrors()) {
        throw new IllegalArgumentException("入力内容を確認してください。");
      }
      List<MultipartFile> actual =
          photos == null ? List.of() : photos.stream().filter(p -> !p.isEmpty()).toList();
      // 写真の枚数が5枚を超える場合は例外をスロー
      if (actual.size() > 5) {
        throw new IllegalArgumentException("写真は5枚以内で選んでください。");
      }
      // アップロードされた写真を保存し、保存されたURLをリストに追加
      for (MultipartFile photo : actual) {
        uploaded.add(storage.save(photo));
      }
      Long saved = service.savePlace(id, user(s), f, uploaded);
      return "redirect:/sacred-places/" + saved;
    } catch (IllegalArgumentException | IOException e) {
      cleanup(uploaded);
      m.addAttribute("errorMessage",
          e instanceof IOException ? "写真を保存できませんでした。" : e.getMessage());
      preparePlace(id, m);
      return "place-form";
    } catch (RuntimeException e) {
      cleanup(uploaded);
      throw e;
    }
  }

  // アップロードされた写真のクリーンアップを行うメソッド
  private void cleanup(List<String> urls) {
    for (String url : urls)
      try {
        storage.delete(url);
      } catch (IOException | RuntimeException e) {
        LOG.warn("未登録写真の削除に失敗しました", e);
      }
  }

  // 神聖な場所の作成または編集フォームに必要なデータを準備するメソッド
  private void preparePlace(Long id, Model m) {
    m.addAttribute("postId", id);
    m.addAttribute("locations", service.allLocations());
    m.addAttribute("photos", id == null ? List.of() : service.photos(id));
  }

  // 神聖な場所を削除する
  @PostMapping("/{id}/delete")
  public String deletePlace(@PathVariable("id") Long id, HttpSession s) {
    if (user(s) == null) return "redirect:/login";
    service.deletePlace(id, user(s));
    return "redirect:/mypage";
  }
}