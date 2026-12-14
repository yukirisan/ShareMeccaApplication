package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import com.example.ShareMecca.service.PrefectureBoundaries;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * 検索機能を提供するコントローラー
 */
@Controller
public class SearchController {
  private final PortalService service;

  private final PrefectureBoundaries boundaries;

  public SearchController(PortalService service, PrefectureBoundaries boundaries) {
    this.service = service;
    this.boundaries = boundaries;
  }

  // 検索結果ページを表示するメソッド
  @GetMapping({"/search", "/sacred-places", "/sacredPlaceSearch"})
  public String search(
      @RequestParam(name = "q", defaultValue = "") String q,
      @RequestParam(name = "prefecture", defaultValue = "") String prefecture,
      Model model) {
    if (!prefecture.isEmpty() && !boundaries.names().contains(prefecture)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "都道府県を選択してください。");
    }
    model.addAttribute("q", q);
    model.addAttribute("prefecture", prefecture);
    model.addAttribute("prefectures", boundaries.names());
    model.addAttribute("places", prefecture.isEmpty()
        ? service.search(q)
        : service.search(q, location -> boundaries.contains(prefecture, location)));
    return "place-search";
  }
}