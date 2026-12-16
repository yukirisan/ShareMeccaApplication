package com.example.ShareMecca;

import static org.junit.jupiter.api.Assertions.*;

import com.example.ShareMecca.dto.*;
import com.example.ShareMecca.service.*;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.net.*;
import java.net.http.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

// 一時PostgreSQLとSpring Bootを起動し、サービスとHTTP画面の動作を検証する。
class PortalIntegrationTest {
  static EmbeddedPostgres pg;
  static ConfigurableApplicationContext context;
  static PortalService service;
  static JdbcTemplate jdbc;
  static String base;
  @TempDir static Path photoDirectory;
  @TempDir static Path legacyPhotoDirectory;

  // 全テストで使う一時DBとアプリを起動し、接続先とサービスを取得する。
  @BeforeAll
  static void start() throws Exception {
    pg =
        EmbeddedPostgres.builder()
            .setPort(0)
            .setServerConfig("unix_socket_directories", "")
            .start();
    context =
        SpringApplication.run(
            ShareMeccaApplication.class,
            "--server.port=0",
            "--spring.datasource.url=" + pg.getJdbcUrl("postgres", "postgres"),
            "--spring.datasource.username=postgres",
            "--spring.datasource.password=",
            "--sharemecca.photos.directory=" + photoDirectory,
            "--sharemecca.photos.legacy-directory=" + legacyPhotoDirectory);
    service = context.getBean(PortalService.class);
    jdbc = context.getBean(JdbcTemplate.class);
    base = "http://localhost:" + context.getEnvironment().getProperty("local.server.port");
  }

  // 全テストの終了後にアプリと一時DBを停止する。
  @AfterAll
  static void stop() throws Exception {
    if (context != null) context.close();
    if (pg != null) pg.close();
  }

  // 各テストの前にデータを消去し、採番を初期化する。
  @BeforeEach
  void clean() {
    jdbc.execute("TRUNCATE users, locations RESTART IDENTITY CASCADE");
  }

  // テスト用ユーザーをDBに直接登録し、IDを返す。
  Long user(String name) {
    return jdbc.queryForObject(
        "INSERT INTO users(name,password) VALUES (?,?) RETURNING id",
        Long.class,
        name,
        "test-hash");
  }

  // 指定したタイトルと共通の説明・座標で聖地フォームを作る。
  PlaceForm form(String title) {
    PlaceForm f = new PlaceForm();
    f.setTitle(title);
    f.setComment("東京タワーの説明");
    f.setLatitudes(List.of("35.658581"));
    f.setLongitudes(List.of("139.745433"));
    return f;
  }

  // 管理者設定の省略、初回登録、名前の重複、再設定時のパスワード保持を確認する。
  @Test
  void optionalAdminInitialization() {
    UserService users = context.getBean(UserService.class);
    users.initializeAdmin(null, null);
    assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));

    users.resister("regular", "Password123", "Password123");
    Long regular = users.authenticate("regular", "Password123").orElseThrow().getId();
    assertFalse(users.isAdmin(regular));
    assertThrows(
        IllegalStateException.class, () -> users.initializeAdmin("regular", "Password123"));
    assertFalse(users.isAdmin(regular));
    assertThrows(IllegalStateException.class, () -> users.initializeAdmin("operator", null));

    users.initializeAdmin("operator", "Password123");
    Long admin = users.authenticate("operator", "Password123").orElseThrow().getId();
    assertTrue(users.isAdmin(admin));

    users.initializeAdmin("operator", "Different123");
    assertTrue(users.authenticate("operator", "Password123").isPresent());
    assertTrue(users.authenticate("operator", "Different123").isEmpty());
  }

  // 想定したテーブルだけが作成され、スキーマSQLを再実行できることを確認する。
  @Test
  void suppliedSchemaTablesAndRepeatableSchema() {
    assertEquals(
        Set.of(
            "users",
            "locations",
            "sacred_places",
            "sacred_place_locations",
            "sacred_place_photos",
            "lists",
            "list_sacred_places",
            "homepage_featured_places",
            "admin_user_management"),
        new HashSet<>(
            jdbc.queryForList(
                """
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema='public' AND table_type='BASE TABLE'
                """,
                String.class)));
    var scripts = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator();
    scripts.setSeparator("@@");
    scripts.addScript(new org.springframework.core.io.ClassPathResource("sql/schema.sql"));
    scripts.execute(jdbc.getDataSource());
  }

  // 座標の共有、キーワード検索、投稿者だけが編集・削除できることを確認する。
  @Test
  void sharedCoordinatesAndOwnership() {
    Long a = user("alice"), b = user("bob");
    Long p = service.savePlace(null, a, form("作品A"), List.of()),
        q = service.savePlace(null, b, form("作品B"), List.of());
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM locations", Integer.class));
    assertEquals(service.locations(p).getFirst().id(), service.locations(q).getFirst().id());
    assertEquals(1, service.search("作品A").size());
    assertThrows(ResponseStatusException.class, () -> service.editPlace(p, b));
    assertThrows(
        ResponseStatusException.class, () -> service.savePlace(p, b, form("改ざん"), List.of()));
    assertThrows(ResponseStatusException.class, () -> service.deletePlace(p, b));
    PlaceForm edit = service.editPlace(p, a);
    edit.setTitle("変更後");
    service.savePlace(p, a, edit, List.of());
    assertEquals("変更後", service.place(p).title());
    edit.setLocationIds(List.of(service.locations(p).getFirst().id()));
    edit.setLatitudes(List.of(""));
    edit.setLongitudes(List.of(""));
    service.savePlace(p, a, edit, List.of());
  }

  // リストの重複登録防止と編集権限、削除時に関連データがどう扱われるかを確認する。
  @Test
  void listAssociationAndDeleteRules() {
    Long a = user("alice"), b = user("bob"), p = service.savePlace(null, a, form("聖地"), List.of());
    ListForm f = new ListForm();
    f.setTitle("コース");
    f.setComment("聖地を巡るコースです。");
    f.setSacredPlaceIds(List.of(p, p));
    Long l = service.saveList(null, b, f);
    assertEquals(1, service.members(l).size());
    assertThrows(ResponseStatusException.class, () -> service.editList(l, a));
    assertThrows(ResponseStatusException.class, () -> service.saveList(l, a, f));
    assertThrows(ResponseStatusException.class, () -> service.deleteList(l, a));
    f.setSacredPlaceIds(List.of());
    service.saveList(l, b, f);
    assertTrue(service.members(l).isEmpty());
    assertNotNull(service.place(p));
    f.setSacredPlaceIds(List.of(p));
    service.saveList(l, b, f);
    service.deleteList(l, b);
    assertNotNull(service.place(p));
    Long again = service.saveList(null, b, f);
    service.deletePlace(p, a);
    assertTrue(service.members(again).isEmpty());
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM locations", Integer.class));
  }

  // 不正な座標・URL・写真IDが拒否され、有効な写真IDで削除できることを確認する。
  @Test
  void validationAndPhotoScope() {
    Long a = user("alice");
    PlaceForm bad = form("不正");
    bad.setLatitudes(List.of("91"));
    assertThrows(IllegalArgumentException.class, () -> service.savePlace(null, a, bad, List.of()));
    assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM locations", Integer.class));
    assertThrows(IllegalArgumentException.class, () -> PortalService.url("javascript:alert(1)"));
    assertThrows(IllegalArgumentException.class, () -> PortalService.coordinate("NaN", 90));
    Long p =
        service.savePlace(
            null,
            a,
            form("写真"),
            List.of("/images/00000000-0000-0000-0000-000000000001.png"));
    Long photo = service.photos(p).getFirst().id();
    PlaceForm edit = service.editPlace(p, a);
    edit.setRemovePhotoIds(List.of(999L));
    assertThrows(IllegalArgumentException.class, () -> service.savePlace(p, a, edit, List.of()));
    assertEquals(1, service.photos(p).size());
    assertEquals(service.photos(p).getFirst().photoUrl(), service.place(p).photoUrl());
    edit.setRemovePhotoIds(List.of(photo));
    service.savePlace(p, a, edit, List.of());
    assertTrue(service.photos(p).isEmpty());
    assertNull(service.place(p).photoUrl());
  }

  // Cookieを保持し、リダイレクトを自動追跡しないテスト用HTTPクライアント。
  static class Browser {
    final HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    // 指定したパスにGETリクエストを送り、応答を返す。
    HttpResponse<String> get(String path) throws Exception {
      return client.send(
          HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
          HttpResponse.BodyHandlers.ofString());
    }

    // フォームHTMLの隠し項目からCSRFトークンを取り出す。
    String token(String html) {
      Matcher m = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
      assertTrue(m.find(), "CSRF field");
      return m.group(1);
    }

    // フォームデータをPOSTし、応答を返す。
    HttpResponse<String> post(String path, String body) throws Exception {
      return client.send(
          HttpRequest.newBuilder(URI.create(base + path))
              .header("Content-Type", "application/x-www-form-urlencoded")
              .POST(HttpRequest.BodyPublishers.ofString(body))
              .build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }

  // 管理画面への直接アクセスとメニュー表示が管理者権限に従うことを確認する。
  @Test
  void adminPageRequiresAdminRole() throws Exception {
    Browser guest = new Browser();
    assertEquals(404, guest.get("/admin").statusCode());
    assertEquals(404, guest.get("/admin/users").statusCode());
    assertEquals(404, guest.get("/admin/places").statusCode());
    assertFalse(guest.get("/").body().contains("href=\"/admin\""));
    assertTrue(guest.get("/").body().contains("class=\"header-action\" href=\"/login\""));
    assertFalse(guest.get("/").body().contains("href=\"/logout\""));

    UserService users = context.getBean(UserService.class);
    users.resister("regular", "Password123", "Password123");
    users.initializeAdmin("operator", "Password123");

    Browser regular = new Browser();
    String regularToken = regular.token(regular.get("/login").body());
    var regularLogin =
        regular.post("/login", "_csrf=" + regularToken + "&name=regular&password=Password123");
    assertEquals(302, regularLogin.statusCode());
    assertTrue(
        regular
            .get("/account")
            .body()
            .contains("href=\"/mypage\" class=\"account-cancel-button\""));
    assertFalse(regular.get("/account").body().contains("aria-label=\"管理者メニュー\""));
    assertEquals(
        "/", URI.create(regularLogin.headers().firstValue("Location").orElseThrow()).getPath());
    assertFalse(regular.get("/").body().contains("href=\"/admin\""));
    assertTrue(regular.get("/").body().contains("href=\"/logout\""));
    assertFalse(regular.get("/").body().contains("class=\"header-action\""));
    assertEquals(404, regular.get("/admin").statusCode());
    assertEquals(404, regular.get("/admin/users").statusCode());
    assertEquals(404, regular.get("/admin/places").statusCode());

    Browser admin = new Browser();
    String adminToken = admin.token(admin.get("/login").body());
    var adminLogin =
        admin.post("/login", "_csrf=" + adminToken + "&name=operator&password=Password123");
    assertEquals(302, adminLogin.statusCode());
    assertTrue(
        admin.get("/account").body().contains("href=\"/admin\" class=\"account-cancel-button\""));
    assertEquals(
        "/admin", URI.create(adminLogin.headers().firstValue("Location").orElseThrow()).getPath());
    assertFalse(admin.get("/").body().contains("href=\"/admin\""));
    var adminResponse = admin.get("/admin");
    assertEquals(200, adminResponse.statusCode());
    assertTrue(adminResponse.body().contains("<h1>管理画面</h1>"));
    for (String path : List.of("/admin", "/admin/users", "/admin/places", "/account")) {
      var menuPage = admin.get(path);
      assertEquals(200, menuPage.statusCode(), path);
      assertTrue(menuPage.body().contains("href=\"/admin\" class=\"site-logo\""), path);
      Matcher menu =
          Pattern.compile("<nav aria-label=\"管理者メニュー\">.*?</nav>", Pattern.DOTALL)
              .matcher(menuPage.body());
      assertTrue(menu.find(), path);
      var links = Pattern.compile("href=\"([^\"]+)\"").matcher(menu.group());
      assertEquals(
          List.of("/account", "/admin/places", "/admin/users", "/logout"),
          links.results().map(link -> link.group(1)).sorted().toList());
    }
    assertFalse(admin.get("/").body().contains("aria-label=\"管理者メニュー\""));
    assertTrue(adminResponse.body().contains("href=\"/admin/users\""));
    assertTrue(adminResponse.body().contains("href=\"/admin/places\""));
    Long regularId = users.authenticate("regular", "Password123").orElseThrow().getId();
    service.savePlace(null, regularId, form("ユーザー管理テストの聖地"), List.of());

    var list = admin.get("/admin/users");
    assertEquals(200, list.statusCode());
    assertTrue(list.body().contains("<h2>regular</h2>"));
    assertTrue(list.body().contains("<h2>operator</h2>"));
    assertTrue(list.body().contains("聖地の投稿数：0件"));

    var search = admin.get("/admin/users?q=GUL");
    assertEquals(200, search.statusCode());
    assertTrue(search.body().contains("<h2>regular</h2>"));
    assertTrue(search.body().contains("<p>一般ユーザー</p>"));
    assertTrue(search.body().contains("聖地の投稿数：1件"));
    assertFalse(search.body().contains("<h2>operator</h2>"));
    assertTrue(admin.get("/admin/users?q=missing").body().contains("該当するユーザーが見つかりません。"));

    Long otherId = user("other-author");
    PlaceForm seaside = form("Seaside Shrine");
    seaside.setComment("Ocean lookout");
    Long otherPlace = service.savePlace(null, otherId, seaside, List.of());

    var placeList = admin.get("/admin/places");
    assertEquals(200, placeList.statusCode());
    assertTrue(placeList.body().contains("ユーザー管理テストの聖地"));
    assertTrue(placeList.body().contains("Seaside Shrine"));
    String detailPath = "/sacred-places/" + otherPlace;
    assertTrue(placeList.body().contains("href=\"" + detailPath + "?adminQuery=\""));
    assertTrue(admin.get(detailPath + "?adminQuery=").body().contains("← 聖地管理へ戻る"));

    var placeTitleSearch = admin.get("/admin/places?q=SHRINE");
    assertEquals(200, placeTitleSearch.statusCode());
    assertTrue(placeTitleSearch.body().contains("Seaside Shrine"));
    assertFalse(placeTitleSearch.body().contains("ユーザー管理テストの聖地"));

    var descriptionSearch = admin.get("/admin/places?q=LOOKOUT");
    assertEquals(200, descriptionSearch.statusCode());
    assertTrue(descriptionSearch.body().contains("Seaside Shrine"));
    assertFalse(descriptionSearch.body().contains("ユーザー管理テストの聖地"));
    String filteredDetailPath = detailPath + "?adminQuery=LOOKOUT";
    assertTrue(descriptionSearch.body().contains("href=\"" + filteredDetailPath + "\""));
    var detail = admin.get(filteredDetailPath);
    assertTrue(detail.body().contains("aria-label=\"管理者メニュー\""));
    assertTrue(detail.body().contains("href=\"/admin\" class=\"site-logo\""));
    assertFalse(admin.get(detailPath).body().contains("aria-label=\"管理者メニュー\""));
    assertFalse(regular.get(filteredDetailPath).body().contains("aria-label=\"管理者メニュー\""));
    assertEquals(200, detail.statusCode());
    assertTrue(detail.body().contains("href=\"/admin/places?q=LOOKOUT\""));
    assertFalse(guest.get(filteredDetailPath).body().contains("← 聖地管理へ戻る"));
    assertFalse(regular.get(filteredDetailPath).body().contains("← 聖地管理へ戻る"));

    var authorSearch = admin.get("/admin/places?q=GUL");
    assertEquals(200, authorSearch.statusCode());
    assertTrue(authorSearch.body().contains("ユーザー管理テストの聖地"));
    assertFalse(authorSearch.body().contains("Seaside Shrine"));
    assertTrue(admin.get("/admin/places?q=missing").body().contains("該当する聖地が見つかりません。"));

    String deletePath = "/admin/places/" + otherPlace + "/delete";
    assertTrue(detail.body().contains("action=\"" + deletePath + "\""));
    var regularDetail = regular.get(filteredDetailPath);
    assertFalse(regularDetail.body().contains(deletePath));
    assertEquals(404, regular.post(deletePath, "_csrf=" + regularToken).statusCode());
    assertEquals(403, admin.post(deletePath, "q=LOOKOUT").statusCode());
    assertEquals(200, admin.get(detailPath).statusCode());

    var deleted = admin.post(deletePath, "_csrf=" + adminToken + "&q=LOOKOUT");
    assertEquals(302, deleted.statusCode());
    URI redirect = URI.create(deleted.headers().firstValue("Location").orElseThrow());
    assertEquals("/admin/places", redirect.getPath());
    assertEquals("q=LOOKOUT", redirect.getQuery());
    assertEquals(404, admin.get(detailPath).statusCode());
    assertEquals(404, admin.post(deletePath, "_csrf=" + adminToken).statusCode());

    jdbc.update("UPDATE users SET is_admin = FALSE WHERE name = ?", "operator");
    assertEquals(404, admin.get("/admin").statusCode());
    assertEquals(404, admin.get("/admin/users").statusCode());
    assertEquals(404, admin.get("/admin/places").statusCode());
    assertFalse(admin.get("/").body().contains("href=\"/admin\""));
  }

  // 複数県に地点を持つ聖地を、都道府県とキーワードで絞り込む。
  @Test
  void searchPlacesByPrefecture() throws Exception {
    Long author = user("prefecture-author");
    PlaceForm both = form("共通ロケ地");
    both.setLatitudes(List.of("35.6812", "34.9858"));
    both.setLongitudes(List.of("139.7671", "135.7588"));
    service.savePlace(null, author, both, List.of());

    PlaceForm kyoto = form("別のロケ地");
    kyoto.setLatitudes(List.of("35.0116"));
    kyoto.setLongitudes(List.of("135.7681"));
    service.savePlace(null, author, kyoto, List.of());

    Browser browser = new Browser();
    var tokyo = browser.get("/search?prefecture=%E6%9D%B1%E4%BA%AC%E9%83%BD");
    assertEquals(200, tokyo.statusCode());
    assertTrue(tokyo.body().contains("<h2 class=\"entry-title\">共通ロケ地</h2>"));
    assertFalse(tokyo.body().contains("<h2 class=\"entry-title\">別のロケ地</h2>"));
    String kyotoSearch = "/search?prefecture=%E4%BA%AC%E9%83%BD%E5%BA%9C";
    var kyotoResults = browser.get(kyotoSearch);
    assertEquals(200, kyotoResults.statusCode());
    assertTrue(kyotoResults.body().contains("<h2 class=\"entry-title\">共通ロケ地</h2>"));
    assertTrue(kyotoResults.body().contains("<h2 class=\"entry-title\">別のロケ地</h2>"));
    var combined = browser.get(kyotoSearch + "&q=%E5%85%B1%E9%80%9A");
    assertEquals(200, combined.statusCode());
    assertTrue(combined.body().contains("<h2 class=\"entry-title\">共通ロケ地</h2>"));
    assertFalse(combined.body().contains("<h2 class=\"entry-title\">別のロケ地</h2>"));
  }

  // パスワード変更後の通知と遷移先を、一般ユーザーと管理者で確認する。
  @Test
  void passwordChangeRedirectsByRole() throws Exception {
    UserService users = context.getBean(UserService.class);
    users.resister("regular", "Password123", "Password123");
    users.initializeAdmin("operator", "Password123");
    assertEquals(404, new Browser().get("/admin/account/complete").statusCode());

    for (String name : List.of("regular", "operator")) {
      Browser browser = new Browser();
      String token = browser.token(browser.get("/login").body());
      assertEquals(302, browser.post("/login",
          "_csrf=" + token + "&name=" + name + "&password=Password123").statusCode());
      String destination = name.equals("operator") ? "/admin/account/complete" : "/";
      String update = "_csrf=" + token + "&name=" + name
          + "&newPassword=Changed123&newPasswordConfirm=Changed123";
      var rejected = browser.post("/account/update", update + "&currentPassword=Wrong123");
      assertEquals(302, rejected.statusCode());
      assertEquals("/account", URI.create(rejected.headers().firstValue("Location").orElseThrow()).getPath());
      assertTrue(browser.get("/account").body().contains("現在のパスワードが正しくありません"));

      var saved = browser.post("/account/update", update + "&currentPassword=Password123");
      assertEquals(302, saved.statusCode());
      assertEquals(destination, URI.create(saved.headers().firstValue("Location").orElseThrow()).getPath());
      var result = browser.get(destination);
      assertEquals(200, result.statusCode());
      assertTrue(result.body().contains("アカウント情報を変更しました"));
      assertTrue(users.authenticate(name, "Changed123").isPresent());
      assertTrue(users.authenticate(name, "Password123").isEmpty());
      assertTrue(browser.get(destination).body().contains("アカウント情報を変更しました"));
      boolean admin = name.equals("operator");
      assertTrue(result.body().contains("data-account-notice=\"" + (admin ? "redirect" : "hide") + "\""));
      assertTrue(result.body().contains("src=\"/js/account-notice.js\""));
      assertFalse(result.body().contains(admin ? "管理画面へ戻る" : ">閉じる</button>"));
      assertEquals(200, browser.get("/js/account-notice.js").statusCode());
      if (!admin) {
        assertEquals(404, browser.get("/admin/account/complete").statusCode());
      }
      var dismissed = browser.post("/account/notice/dismiss", "_csrf=" + token);
      assertEquals(302, dismissed.statusCode());
      assertEquals(admin ? "/admin" : "/",
          URI.create(dismissed.headers().firstValue("Location").orElseThrow()).getPath());
      var afterDismiss = browser.get(destination);
      assertEquals(admin ? 302 : 200, afterDismiss.statusCode());
      assertFalse(afterDismiss.body().contains("アカウント情報を変更しました"));

      var renamed = browser.post("/account/update",
          "_csrf=" + token + "&name=" + name + "Renamed&currentPassword=Changed123");
      assertEquals(302, renamed.statusCode());
      assertEquals(destination,
          URI.create(renamed.headers().firstValue("Location").orElseThrow()).getPath());
      var renameResult = browser.get(destination);
      assertEquals(200, renameResult.statusCode());
      assertTrue(renameResult.body().contains("アカウント情報を変更しました"));
      assertTrue(users.authenticate(name + "Renamed", "Changed123").isPresent());
    }
  }

  // マイページは更新の新しい3件を表示し、専用の一覧は全件表示する。
  @Test
  void mypageShowsThreeMostRecentlyUpdatedItems() throws Exception {
    UserService users = context.getBean(UserService.class);
    users.resister("preview", "Password123", "Password123");
    Long owner = users.authenticate("preview", "Password123").orElseThrow().getId();
    Long firstPlace = null;
    Long firstList = null;
    for (int i = 1; i <= 4; i++) {
      Long place = service.savePlace(null, owner, form("投稿" + i), List.of());
      ListForm list = new ListForm();
      list.setTitle("巡礼コース" + i);
      list.setComment("コースの説明");
      Long listId = service.saveList(null, owner, list);
      if (i == 1) {
        firstPlace = place;
        firstList = listId;
      }
    }
    service.savePlace(firstPlace, owner, service.editPlace(firstPlace, owner), List.of());
    service.saveList(firstList, owner, service.editList(firstList, owner));

    Browser browser = new Browser();
    String token = browser.token(browser.get("/login").body());
    assertEquals(302, browser.post(
        "/login", "_csrf=" + token + "&name=preview&password=Password123").statusCode());

    var preview = browser.get("/mypage");
    assertEquals(200, preview.statusCode());
    for (String label : List.of("投稿", "巡礼コース")) {
      String html = preview.body();
      assertTrue(html.contains(label + "3"));
      assertTrue(html.indexOf(label + "1") >= 0);
      assertTrue(html.indexOf(label + "1") < html.indexOf(label + "4"));
      assertFalse(html.contains(label + "2"));
    }
    assertTrue(browser.get("/mypage/places").body().contains("投稿2"));
    assertTrue(browser.get("/lists").body().contains("巡礼コース2"));
  }

  // HTTP経由でユーザー登録、ログイン、主要画面、編集、CSRF制御を確認する。
  @Test
  void httpFormsAndTemplates() throws Exception {
    Browser b = new Browser();
    assertEquals(200, b.get("/").statusCode());
    assertEquals(302, b.get("/mypage").statusCode());
    assertEquals(302, b.get("/mypage/places").statusCode());
    String token = b.token(b.get("/register").body());
    String credentials = "name=alice&password=Password123&passwordConfirm=Password123";
    assertEquals(403, b.post("/register/complete", credentials).statusCode());
    var registration = b.post("/register/complete", "_csrf=" + token + "&" + credentials);
    assertEquals(200, registration.statusCode());
    assertTrue(registration.body().contains("登録が完了しました"));
    assertFalse(registration.body().contains("Password123"));
    assertFalse(registration.body().contains("type=\"password\""));
    assertEquals(
        302, b.post("/login", "_csrf=" + token + "&name=alice&password=Password123").statusCode());
    Long user = jdbc.queryForObject("SELECT id FROM users WHERE name='alice'", Long.class);
    Long p = service.savePlace(null, user, form("HTTP聖地"), List.of());
    ListForm f = new ListForm();
    f.setTitle("HTTPリスト");
    f.setComment("HTTPテストの概要です。");
    f.setSacredPlaceIds(List.of(p));
    Long l = service.saveList(null, user, f);
    for (String path :
        List.of(
            "/",
            "/mypage",
            "/search?q=HTTP",
            "/sacred-places/new",
            "/sacred-places/" + p,
            "/sacred-places/" + p + "/edit",
            "/lists",
            "/lists/new",
            "/lists/" + l,
            "/lists/" + l + "/edit",
            "/japanMap",
            "/account",
            "/logout")) {
      var r = b.get(path);
      assertEquals(200, r.statusCode(), path + " " + r.body());
    }
    assertTrue(b.get("/mypage").body().contains("HTTP聖地"));
    assertTrue(b.get("/mypage").body().contains("自分が登録した聖地をすべて見る"));
    assertTrue(b.get("/lists").body().contains("マイページに戻る"));
    for (String page : List.of("/lists", "/search?q=HTTP")) {
      String stylesheet = page.equals("/lists") ? "lists" : "search-page";
      String html = b.get(page).body();
      for (String name : List.of("index", stylesheet)) {
        Matcher css = Pattern.compile("href=\"(/css/" + name + "-[0-9a-f]{32}\\.css)\"")
            .matcher(html);
        assertTrue(css.find(), page + ": " + name);
        assertEquals(200, b.get(css.group(1)).statusCode(), css.group(1));
      }
    }
    service.savePlace(null, user("other"), form("他のユーザーの聖地"), List.of());
    var myPlaces = b.get("/mypage/places");
    assertEquals(200, myPlaces.statusCode());
    assertTrue(myPlaces.body().contains("HTTP聖地"));
    var newPlace = b.get("/sacred-places/new");
    assertEquals(200, newPlace.statusCode());
    assertTrue(newPlace.body().contains("href=\"/mypage/places\">← 自分が登録した聖地に戻る"));
    assertTrue(Pattern.compile("href=\"/mypage/places\">\\s*キャンセル")
        .matcher(newPlace.body()).find());
    assertFalse(myPlaces.body().contains("他のユーザーの聖地"));
    assertEquals(200, b.get("/api/sacred-places").statusCode());
    assertEquals(403, b.post("/sacred-places/" + p + "/delete", "").statusCode());
    assertEquals(
        302,
        b.post(
                "/sacred-places/" + p + "/edit",
                "_csrf="
                    + token
                    + "&title=Updated&comment=Body&locationIds="
                    + service.locations(p).getFirst().id())
            .statusCode());
    assertEquals("Updated", service.place(p).title());
    assertEquals(302, new Browser().get("/sacred-places/" + p + "/edit").statusCode());
  }

  // HTTP経由で写真の登録・表示・削除と、リストの作成・編集・削除を確認する。
  @Test
  void httpMultipartPhotosAndListSave() throws Exception {
    Browser b = new Browser();
    String token = b.token(b.get("/register").body());
    assertEquals(
        200,
        b.post(
                "/register/complete",
                "_csrf="
                    + token
                    + "&name=photoUser&password=Password123&passwordConfirm=Password123")
            .statusCode());
    assertEquals(
        302,
        b.post("/login", "_csrf=" + token + "&name=photoUser&password=Password123").statusCode());
    var buffer = new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(
        new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB),
        "png",
        buffer);
    String boundary = "portal-test-boundary";
    var bytes = new java.io.ByteArrayOutputStream();
    for (var field :
        Map.of(
                "_csrf",
                token,
                "title",
                "Photo place",
                "comment",
                "Photo comment",
                "latitudes",
                "35.1",
                "longitudes",
                "139.2")
            .entrySet())
      bytes.write(
          ("--"
                  + boundary
                  + "\r\nContent-Disposition: form-data; name=\""
                  + field.getKey()
                  + "\"\r\n\r\n"
                  + field.getValue()
                  + "\r\n")
              .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    bytes.write(
        ("--"
                + boundary
                + "\r\n"
                + "Content-Disposition: form-data; name=\"photos\"; filename=\"test.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n")
            .getBytes());
    bytes.write(buffer.toByteArray());
    bytes.write(("\r\n--" + boundary + "--\r\n").getBytes());
    var response =
        b.client.send(
            HttpRequest.newBuilder(URI.create(base + "/sacred-places"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray()))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertEquals(302, response.statusCode(), response.body());
    Long id =
        Long.valueOf(response.headers().firstValue("Location").orElseThrow().replaceAll(".*/", ""));
    assertEquals(1, service.photos(id).size());
    String photoUrl = service.photos(id).getFirst().photoUrl();
    String fileName = photoUrl.substring(photoUrl.lastIndexOf('/') + 1);
    Path storedPhoto = photoDirectory.resolve(fileName);
    assertTrue(Files.isRegularFile(storedPhoto));
    assertFalse(Files.exists(legacyPhotoDirectory.resolve(fileName)));
    assertEquals(200, b.get(photoUrl).statusCode());

    String legacyName = "00000000-0000-0000-0000-000000000098.png";
    Path legacyPhoto = legacyPhotoDirectory.resolve(legacyName);
    Files.copy(storedPhoto, legacyPhoto);
    assertEquals(200, b.get("/images/" + legacyName).statusCode());
    assertEquals(200, b.get("/uploads/" + legacyName).statusCode());
    context.getBean(PhotoStorageService.class).delete("/images/" + legacyName);
    assertFalse(Files.exists(legacyPhoto));
    assertEquals(
        302,
        b.post("/lists", "_csrf=" + token + "&title=MyList&comment=Overview&sacredPlaceIds=" + id)
            .statusCode());
    Long listId = jdbc.queryForObject("SELECT id FROM lists", Long.class);
    assertEquals(1, service.members(listId).size());
    assertEquals(
        302,
        b.post("/lists/" + listId + "/edit", "_csrf=" + token + "&title=MyList&comment=Empty")
            .statusCode());
    assertTrue(service.members(listId).isEmpty());
    assertEquals(302, b.post("/lists/" + listId + "/delete", "_csrf=" + token).statusCode());
    assertNotNull(service.place(id));
    assertEquals(302, b.post("/sacred-places/" + id + "/delete", "_csrf=" + token).statusCode());
    assertEquals(404, b.get(photoUrl).statusCode());
    assertFalse(Files.exists(storedPhoto));
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM locations", Integer.class));
  }

  // トップ掲載、管理対象ユーザーの登録、リスト概要の必須入力、使用中の座標の削除制限を確認する。
  @Test
  void suppliedSchemaFeaturesAndRequiredListComment() {
    Long user = user("feature-user");
    Long a = service.savePlace(null, user, form("通常聖地"), List.of());
    Long b = service.savePlace(null, user, form("トップ掲載"), List.of());
    jdbc.update(
        "INSERT INTO homepage_featured_places(sacred_place_id,display_order) VALUES (?,?)", b, 1);
    assertEquals(
        List.of(b),
        service.homePlaces().stream().map(place -> Objects.requireNonNull(place).id()).toList());
    jdbc.update("INSERT INTO admin_user_management(user_id,display_order) VALUES (?,?)", user, 1);
    ListForm empty = new ListForm();
    empty.setTitle("概要なし");
    assertThrows(IllegalArgumentException.class, () -> service.saveList(null, user, empty));
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            jdbc.update("DELETE FROM locations WHERE id=?", service.locations(a).getFirst().id()));
    service.deletePlace(b, user);
    assertEquals(
        0, jdbc.queryForObject("SELECT COUNT(*) FROM homepage_featured_places", Integer.class));
    assertEquals(
        List.of(a),
        service.homePlaces().stream().map(place -> Objects.requireNonNull(place).id()).toList());
  }

  // 写真の表示順と代表画像の切り替え、更新日時、初期データSQLの再実行を確認する。
  @Test
  void photoCoverComesFromOrderedPhotoRows() {
    Long owner = user("photos");
    Long id =
        service.savePlace(
            null,
            owner,
            form("複数写真"),
            List.of(
                "/images/00000000-0000-0000-0000-000000000011.png",
                "/images/00000000-0000-0000-0000-000000000012.png"));
    assertEquals(service.photos(id).getFirst().photoUrl(), service.place(id).photoUrl());
    Long first = service.photos(id).getFirst().id();
    PlaceForm edit = service.editPlace(id, owner);
    edit.setRemovePhotoIds(List.of(first));
    service.savePlace(id, owner, edit, List.of());
    assertEquals("/images/00000000-0000-0000-0000-000000000012.png", service.place(id).photoUrl());
    jdbc.update("UPDATE sacred_place_photos SET display_order=3 WHERE sacred_place_id=?", id);
    assertNotNull(
        jdbc.queryForObject(
            "SELECT updated_at FROM sacred_place_photos WHERE sacred_place_id=?",
            java.sql.Timestamp.class,
            id));
    var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator();
    script.setSeparator("@@");
    script.addScript(new org.springframework.core.io.ClassPathResource("sql/data.sql"));
    script.execute(jdbc.getDataSource());
    script.execute(jdbc.getDataSource());
    assertEquals(1, service.photos(id).size());
  }
}