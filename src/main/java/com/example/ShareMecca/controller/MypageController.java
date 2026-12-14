package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * マイページに関連するリクエストを処理するコントローラー
 */
@Controller
public class MypageController {
  private final PortalService service;

  public MypageController(PortalService service) {
    this.service = service;
  }

  // ユーザーIDをセッションから取得するヘルパーメソッド
  private Long user(HttpSession session) {
    return (Long) session.getAttribute("loginUserId");
  }

  // マイページの表示を処理するメソッド
  @GetMapping("/mypage")
  public String mypage(HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("myPlaces", service.ownPlaces(user(s)));
    m.addAttribute("myLists", service.ownLists(user(s)));
    return "mypage";
  }
}