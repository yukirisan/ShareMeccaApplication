package com.example.ShareMecca.service;

import com.example.ShareMecca.dto.LocationView;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** 同梱された都道府県境界と登録地点を照合する。 */
@Component
public class PrefectureBoundaries {
  private final Map<String, List<Path2D.Double>> polygons = new LinkedHashMap<>();

  public PrefectureBoundaries(ObjectMapper mapper) throws IOException {
    try (var stream = new ClassPathResource("prefecture-boundaries.json").getInputStream()) {
      for (JsonNode entry : mapper.readTree(stream)) {
        JsonNode geometry = entry.required("geometry");
        JsonNode coordinates = geometry.required("coordinates");
        List<Path2D.Double> shapes = new ArrayList<>();
        switch (geometry.required("type").asString()) {
          case "Polygon" -> shapes.add(polygon(coordinates));
          case "MultiPolygon" -> coordinates.forEach(rings -> shapes.add(polygon(rings)));
          default -> throw new IllegalStateException("都道府県の境界形式が不正です。");
        }
        polygons.put(entry.required("name").asString(), List.copyOf(shapes));
      }
    }
    if (polygons.size() != 47) {
      throw new IllegalStateException("47都道府県の境界が必要です。");
    }
  }

  public List<String> names() {
    return List.copyOf(polygons.keySet());
  }

  public boolean contains(String prefecture, LocationView location) {
    double longitude = location.longitude().doubleValue();
    double latitude = location.latitude().doubleValue();
    return polygons.get(prefecture).stream().anyMatch(shape -> shape.contains(longitude, latitude));
  }

  // 外周と穴を同じパスに追加し、偶奇規則で穴を除外する。
  private static Path2D.Double polygon(JsonNode rings) {
    Path2D.Double path = new Path2D.Double(Path2D.WIND_EVEN_ODD);
    for (JsonNode ring : rings) {
      JsonNode first = ring.get(0);
      path.moveTo(first.get(0).asDouble(), first.get(1).asDouble());
      for (int i = 1; i < ring.size(); i++) {
        JsonNode point = ring.get(i);
        path.lineTo(point.get(0).asDouble(), point.get(1).asDouble());
      }
      path.closePath();
    }
    return path;
  }
}