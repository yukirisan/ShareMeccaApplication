package com.example.ShareMecca;

import static org.junit.jupiter.api.Assertions.*;

import com.example.ShareMecca.dto.*;
import com.example.ShareMecca.service.*;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class PortalIntegrationTest {
  static EmbeddedPostgres pg;
  static ConfigurableApplicationContext context;
  static PortalService service;
  static JdbcTemplate jdbc;
  static String base;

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
            "--spring.datasource.password=");
    service = context.getBean(PortalService.class);
    jdbc = context.getBean(JdbcTemplate.class);
    base = "http://localhost:" + context.getEnvironment().getProperty("local.server.port");
  }

  @AfterAll
  static void stop() throws Exception {
    if (context != null) context.close();
    if (pg != null) pg.close();
  }

  @BeforeEach
  void clean() {
    jdbc.execute("TRUNCATE users, locations RESTART IDENTITY CASCADE");
  }

  Long user(String name) {
    return jdbc.queryForObject(
        "INSERT INTO users(name,password) VALUES (?,?) RETURNING id",
        Long.class,
        name,
        "test-hash");
  }

  PlaceForm form(String title) {
    PlaceForm f = new PlaceForm();
    f.setTitle(title);
    f.setComment("東京タワーの説明");
    f.setLatitudes(List.of("35.658581"));
    f.setLongitudes(List.of("139.745433"));
    return f;
  }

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
                "SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND"
                    + " table_type='BASE TABLE'",
                String.class)));
    var scripts = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator();
    scripts.setSeparator("@@");
    scripts.addScript(new org.springframework.core.io.ClassPathResource("sql/schema.sql"));
    scripts.execute(jdbc.getDataSource());
  }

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
            null, a, form("写真"), List.of("/images/00000000-0000-0000-0000-000000000001.png"));
    Long photo = service.photos(p).getFirst().id();
    PlaceForm edit = service.editPlace(p, a);
    edit.setRemovePhotoIds(List.of(999L));
    assertThrows(IllegalArgumentException.class, () -> service.savePlace(p, a, edit, List.of()));
    assertEquals(1, service.photos(p).size());
    assertEquals(service.photos(p).getFirst().photoUrl(),service.place(p).photoUrl());
    edit.setRemovePhotoIds(List.of(photo));
    service.savePlace(p, a, edit, List.of());
    assertTrue(service.photos(p).isEmpty());
    assertNull(service.place(p).photoUrl());
  }

  static class Browser {
    final HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    HttpResponse<String> get(String path) throws Exception {
      return client.send(
          HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
          HttpResponse.BodyHandlers.ofString());
    }

    String token(String html) {
      Matcher m = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
      assertTrue(m.find(), "CSRF field");
      return m.group(1);
    }

    HttpResponse<String> post(String path, String body) throws Exception {
      return client.send(
          HttpRequest.newBuilder(URI.create(base + path))
              .header("Content-Type", "application/x-www-form-urlencoded")
              .POST(HttpRequest.BodyPublishers.ofString(body))
              .build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }

  @Test
  void httpFormsAndTemplates() throws Exception {
    Browser b = new Browser();
    assertEquals(200, b.get("/").statusCode());
    assertEquals(302, b.get("/mypage").statusCode());
    String token = b.token(b.get("/register").body());
    String credentials = "name=alice&password=Password123&passwordConfirm=Password123";
    assertEquals(403, b.post("/register/complete", credentials).statusCode());
    assertEquals(
        200, b.post("/register/complete", "_csrf=" + token + "&" + credentials).statusCode());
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
    assertEquals(200, b.get(photoUrl).statusCode());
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
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM locations", Integer.class));
  }

  @Test
  void suppliedSchemaFeaturesAndRequiredListComment() {
    Long user = user("feature-user");
    Long a = service.savePlace(null, user, form("通常聖地"), List.of());
    Long b = service.savePlace(null, user, form("トップ掲載"), List.of());
    jdbc.update(
        "INSERT INTO homepage_featured_places(sacred_place_id,display_order) VALUES (?,?)", b, 1);
    assertEquals(List.of(b), service.homePlaces().stream().map(place -> Objects.requireNonNull(place).id()).toList());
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
    assertEquals(List.of(a), service.homePlaces().stream().map(place -> Objects.requireNonNull(place).id()).toList());
  }

  @Test
  void photoCoverComesFromOrderedPhotoRows() {
    Long owner=user("photos");
    Long id=service.savePlace(null,owner,form("複数写真"),List.of(
        "/images/00000000-0000-0000-0000-000000000011.png",
        "/images/00000000-0000-0000-0000-000000000012.png"));
    assertEquals(service.photos(id).getFirst().photoUrl(),service.place(id).photoUrl());
    Long first=service.photos(id).getFirst().id();
    PlaceForm edit=service.editPlace(id,owner);edit.setRemovePhotoIds(List.of(first));
    service.savePlace(id,owner,edit,List.of());
    assertEquals("/images/00000000-0000-0000-0000-000000000012.png",service.place(id).photoUrl());
    jdbc.update("UPDATE sacred_place_photos SET display_order=3 WHERE sacred_place_id=?",id);
    assertNotNull(jdbc.queryForObject("SELECT updated_at FROM sacred_place_photos WHERE sacred_place_id=?",java.sql.Timestamp.class,id));
    var script=new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator();script.setSeparator("@@");
    script.addScript(new org.springframework.core.io.ClassPathResource("sql/data.sql"));
    script.execute(jdbc.getDataSource());script.execute(jdbc.getDataSource());
    assertEquals(1,service.photos(id).size());
  }
}