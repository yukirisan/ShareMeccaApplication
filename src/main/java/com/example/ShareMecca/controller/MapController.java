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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
  private static final Pattern POSTAL_CODE =
      Pattern.compile("(?<!\\d)(?:〒\\s*)?(\\d{3})[-\\s]?(\\d{4})(?!\\d)");
  private static final Pattern JAPANESE_NUMERAL =
      Pattern.compile("[〇零一二三四五六七八九十百千]+");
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
  public Map<String, Object> geocode(
      @RequestParam("q") String query,
      @RequestParam(name = "postalCode", required = false) String enteredPostalCode) {
    GeocodeInput input = parseGeocodeInput(query, enteredPostalCode);
    if (input.address().isEmpty() && input.invalidPostalCode()) {
      return Map.of("found", false, "message", "郵便番号は7桁で入力してください");
    }
    if (input.address().isEmpty() && input.postalCode().isEmpty()) {
      return Map.of("found", false, "message", "住所または郵便番号を入力してください");
    }

    boolean providerFailed = false;
    try {
      if (input.address().isEmpty()) {
        JsonNode result = searchPostalCode(input.postalCode());
        if (result != null && !result.isEmpty()) {
          return nominatimResult(result, input.postalCode());
        }
      } else {
        JsonNode result = search(input.address());
        if (result != null && !result.isEmpty()) {
          return nominatimResult(result, input.address());
        }
      }
    } catch (IOException e) {
      LOG.warn("Nominatim検索に失敗しました", e);
      providerFailed = true;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return Map.of("found", false, "message", "住所・施設名の検索が中断されました");
    }

    if (!input.address().isEmpty()) {
      try {
        Map<String, Object> gsi = searchGsi(input.address());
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
    }

    return providerFailed
        ? Map.of("found", false, "message", "住所・施設名を検索できませんでした。時間をおいて再試行してください")
        : Map.of("found", false, "message", "場所が見つかりませんでした");
  }

  private Map<String, Object> nominatimResult(JsonNode result, String fallbackName) {
    return Map.of(
        "found", true,
        "latitude", Double.parseDouble(result.get("lat").asString()),
        "longitude", Double.parseDouble(result.get("lon").asString()),
        "displayName", result.path("display_name").asString(fallbackName));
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

  private JsonNode searchPostalCode(String postalCode) throws IOException, InterruptedException {
    String encoded = URLEncoder.encode(postalCode, StandardCharsets.UTF_8);
    URI uri = URI.create(
        "https://nominatim.openstreetmap.org/search"
            + "?format=jsonv2&limit=5&country=Japan&postalcode=" + encoded
            + "&accept-language=ja&dedupe=1");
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

  static GeocodeInput parseGeocodeInput(String query, String enteredPostalCode) {
    String normalizedQuery =
        Normalizer.normalize(query == null ? "" : query, Normalizer.Form.NFKC);
    Matcher matcher = POSTAL_CODE.matcher(normalizedQuery);
    String inlinePostalCode = null;
    if (matcher.find()) {
      inlinePostalCode = normalizePostalCode(matcher.group(1) + matcher.group(2));
      normalizedQuery = matcher.replaceAll(" ").trim();
    }

    String address = normalizedQuery.replaceAll("\\s+", " ").trim();
    String entered = enteredPostalCode == null ? "" : enteredPostalCode.trim();
    String postalCode = entered.isEmpty() ? inlinePostalCode : normalizePostalCode(entered);
    return new GeocodeInput(address, postalCode == null ? "" : postalCode,
        !entered.isEmpty() && postalCode == null);
  }

  private static String normalizePostalCode(String value) {
    String digits = Normalizer.normalize(value, Normalizer.Form.NFKC).replaceAll("\\D", "");
    return digits.length() == 7 ? digits.substring(0, 3) + "-" + digits.substring(3) : null;
  }

  private static String normalizeAddress(String value) {
    String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC);
    Matcher numerals = JAPANESE_NUMERAL.matcher(normalized);
    StringBuffer converted = new StringBuffer();
    while (numerals.find()) {
      numerals.appendReplacement(
          converted, Integer.toString(parseJapaneseNumber(numerals.group())));
    }
    numerals.appendTail(converted);
    return converted.toString()
        .replaceAll("(丁目|番地|番|号)", "")
        .replaceAll("[\\p{P}\\p{Z}\\s]", "")
        .toLowerCase(java.util.Locale.ROOT);
  }

  private static int parseJapaneseNumber(String value) {
    if (!value.matches(".*[十百千].*")) {
      StringBuilder digits = new StringBuilder();
      for (char numeral : value.toCharArray()) {
        digits.append(switch (numeral) {
          case '〇', '零' -> '0';
          case '一' -> '1';
          case '二' -> '2';
          case '三' -> '3';
          case '四' -> '4';
          case '五' -> '5';
          case '六' -> '6';
          case '七' -> '7';
          case '八' -> '8';
          case '九' -> '9';
          default -> throw new IllegalArgumentException("Invalid Japanese numeral");
        });
      }
      return Integer.parseInt(digits.toString());
    }

    int total = 0;
    int current = 0;
    for (char numeral : value.toCharArray()) {
      int digit = switch (numeral) {
        case '〇', '零' -> 0;
        case '一' -> 1;
        case '二' -> 2;
        case '三' -> 3;
        case '四' -> 4;
        case '五' -> 5;
        case '六' -> 6;
        case '七' -> 7;
        case '八' -> 8;
        case '九' -> 9;
        default -> -1;
      };
      if (digit >= 0) {
        current = digit;
      } else {
        int unit = switch (numeral) {
          case '十' -> 10;
          case '百' -> 100;
          case '千' -> 1000;
          default -> throw new IllegalArgumentException("Invalid Japanese numeral");
        };
        total += (current == 0 ? 1 : current) * unit;
        current = 0;
      }
    }
    return total + current;
  }

  record GeocodeInput(String address, String postalCode, boolean invalidPostalCode) {}
}