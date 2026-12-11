package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 検索機能を提供するコントローラー
 */
@Controller
public class SearchController {
  private final PortalService service;

  public SearchController(PortalService service) {
    this.service = service;
  }

  // 検索結果ページを表示するメソッド
  @GetMapping({"/search", "/sacred-places", "/sacredPlaceSearch"})
  public String search(@RequestParam(name = "q", defaultValue = "") String q, Model model) {
    model.addAttribute("q", q);
    model.addAttribute("places", service.search(q));
    return "place-search";
  }
}