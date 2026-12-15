package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * マイページに関連するリクエストを処理するコントローラー
 */
@Controller
@RequestMapping("/mypage")
public class MypageController {
  private static final int PREVIEW_LIMIT = 3;

  private final PortalService service;

  public MypageController(PortalService service) {
    this.service = service;
  }

  // ユーザーIDをセッションから取得するヘルパーメソッド
  private Long user(HttpSession session) {
    return (Long) session.getAttribute("loginUserId");
  }

  // マイページの表示を処理するメソッド
  @GetMapping
  public String mypage(HttpSession s, Model m) {
    Long userId = user(s);
    if (userId == null) return "redirect:/login";
    m.addAttribute("myPlaces", service.recentOwnPlaces(userId, PREVIEW_LIMIT));
    m.addAttribute("myLists", service.recentOwnLists(userId, PREVIEW_LIMIT));
    return "mypage";
  }

  // ログイン中のユーザーが登録した聖地を一覧表示する。
  @GetMapping("/places")
  public String myPlaces(HttpSession session, Model model) {
    Long userId = user(session);
    if (userId == null) return "redirect:/login";
    model.addAttribute("myPlaces", service.ownPlaces(userId));
    return "my-places";
  }
}