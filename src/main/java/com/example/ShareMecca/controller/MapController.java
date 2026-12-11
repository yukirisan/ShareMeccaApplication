package com.example.ShareMecca.controller;

import com.example.ShareMecca.dto.LocationView;
import com.example.ShareMecca.dto.PlaceView;
import com.example.ShareMecca.service.PortalService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * 地図関連のリクエストを処理するコントローラークラス
 */
@Controller
public class MapController {
  private final PortalService service;

  public MapController(PortalService service) {
    this.service = service;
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
}