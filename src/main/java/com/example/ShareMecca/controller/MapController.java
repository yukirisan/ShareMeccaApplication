package com.example.ShareMecca.controller;

import com.example.ShareMecca.dto.LocationView;
import com.example.ShareMecca.dto.PlaceView;
import com.example.ShareMecca.service.PortalService;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 地図関連のリクエストを処理するコントローラークラス
 */
@Controller
public class MapController {
  private static final Logger LOG = LoggerFactory.getLogger(MapController.class);
  private final PortalService service;
  private final ObjectMapper mapper;
  private final HttpClient httpClient;

  public MapController(PortalService service, ObjectMapper mapper) {
    this.service = service;
    this.mapper = mapper;
    this.httpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
  }

  // 地図ページを表示するためのメソッド
  @GetMapping("/japanMap")
  public String japanMap() {
    return "japanMap";
  }

  // Sacred Placesの位置情報を取得するためのメソッド
  @GetMapping("/api/sacred-places")
  @ResponseBody
  public List<Map<String, Object>> mapPoints() {
    List<Map<String, Object>> result = new ArrayList<>();
    for (PlaceView p : service.search(""))
      for (LocationView l : service.locations(p.id()))
        result.add(
            Map.of(
                "id", p.id(),
                "title", p.title(),
                "latitude", l.latitude(),
                "longitude", l.longitude()));
    return result;
  }

  @GetMapping("/api/geocode")
  @ResponseBody
  public Map<String, Object> geocode(@RequestParam("q") String query) {
    String q = query == null ? "" : query.trim();
    if (q.isEmpty()) {
      return Map.of("found", false, "message", "住所または施設名を入力してください");
    }

    boolean providerFailed = false;
    for (String searchQuery : List.of(q, q + " 日本", q + " Japan")) {
      try {
        JsonNode result = search(searchQuery);
        if (result != null && !result.isEmpty()) {
          return Map.of(
              "found", true,
              "latitude", Double.parseDouble(result.get("lat").asString()),
              "longitude", Double.parseDouble(result.get("lon").asString()),
              "displayName", result.path("display_name").asString(q));
        }
      } catch (IOException e) {
        LOG.warn("Nominatim検索に失敗しました", e);
        providerFailed = true;
        break;
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return Map.of("found", false, "message", "住所・施設名の検索が中断されました");
      }
    }

    try {
      Map<String, Object> gsi = searchGsi(q);
      if (!gsi.isEmpty()) {
        return Map.of(
            "found", true,
            "latitude", gsi.get("latitude"),
            "longitude", gsi.get("longitude"),
            "displayName", gsi.get("displayName"));
      }
    } catch (IOException e) {
      LOG.warn("国土地理院住所検索に失敗しました", e);
      providerFailed = true;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return Map.of("found", false, "message", "住所・施設名の検索が中断されました");
    }

    return providerFailed
        ? Map.of("found", false, "message", "住所・施設名を検索できませんでした。時間をおいて再試行してください")
        : Map.of("found", false, "message", "場所が見つかりませんでした");
  }

  private JsonNode search(String query) throws IOException, InterruptedException {
    String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
    URI uri = URI.create(
        "https://nominatim.openstreetmap.org/search"
            + "?format=jsonv2&limit=5&countrycodes=jp&accept-language=ja&dedupe=1&q="
            + encoded);
    HttpRequest request = HttpRequest.newBuilder(uri)
        .header("Accept", "application/json")
        .header("User-Agent", "ShareMecca/1.0")
        .timeout(java.time.Duration.ofSeconds(10))
        .GET()
        .build();
    HttpResponse<String> response = httpClient.send(
        request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    if (response.statusCode() != 200) {
      throw new IOException("Nominatim returned " + response.statusCode());
    }
    JsonNode results = mapper.readTree(response.body());
    if (!results.isArray() || results.isEmpty()) {
      return null;
    }
    return results.get(0);
  }

  private Map<String, Object> searchGsi(String query) throws IOException, InterruptedException {
    String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
    URI uri = URI.create(
        "https://msearch.gsi.go.jp/address-search/AddressSearch?q=" + encoded);
    HttpRequest request = HttpRequest.newBuilder(uri)
        .header("Accept", "application/json")
        .header("User-Agent", "ShareMecca/1.0")
        .timeout(java.time.Duration.ofSeconds(10))
        .GET()
        .build();
    HttpResponse<String> response = httpClient.send(
        request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    if (response.statusCode() != 200) {
      return Map.of();
    }
    JsonNode results = mapper.readTree(response.body());
    if (!results.isArray()) {
      return Map.of();
    }
    for (JsonNode feature : results) {
      JsonNode properties = feature.path("properties");
      String title = properties.path("title").asString("");
      if (title.isEmpty()) {
        continue;
      }
      JsonNode coordinates = feature.path("geometry").path("coordinates");
      if (!coordinates.isArray() || coordinates.size() < 2) {
        continue;
      }
      if (matchesQuery(query, title)) {
        return Map.of(
            "latitude", coordinates.get(1).doubleValue(),
            "longitude", coordinates.get(0).doubleValue(),
            "displayName", title);
      }
    }
    return Map.of();
  }

  static boolean matchesQuery(String query, String title) {
    String normalizedQuery = normalizeAddress(query);
    String normalizedTitle = normalizeAddress(title);
    return normalizedTitle.contains(normalizedQuery)
        || normalizedQuery.contains(normalizedTitle);
  }

  private static String normalizeAddress(String value) {
    return Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replaceAll("(丁目|番地|番|号)", "")
        .replaceAll("[\\p{P}\\p{Z}\\s]", "")
        .toLowerCase(java.util.Locale.ROOT);
  }
}