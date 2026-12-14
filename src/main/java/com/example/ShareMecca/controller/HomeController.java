package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * ホームページの表示を担当するコントローラー
 */
@Controller
public class HomeController {
  private final PortalService service;

  public HomeController(PortalService service) {
    this.service = service;
  }

  // ホームページのルートURLにアクセスした際に呼び出されるメソッド
  @GetMapping({"/", "/home"})
  public String home(Model model) {
    model.addAttribute("places", service.homePlaces());
    return "index";
  }
}