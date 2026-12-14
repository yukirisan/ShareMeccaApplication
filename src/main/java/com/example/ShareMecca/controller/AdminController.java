package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import com.example.ShareMecca.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/admin")
public class AdminController {
  private final UserService users;
  private final PortalService portal;

  public AdminController(UserService users, PortalService portal) {
    this.users = users;
    this.portal = portal;
  }

  // 管理者権限を確認して管理画面を表示する。
  @GetMapping
  public String adminPage(HttpSession session) {
    requireAdmin(session);
    return "admin";
  }

  // ユーザー名で絞り込んだユーザー一覧を表示する。
  @GetMapping("/users")
  public String userList(
      @RequestParam(name = "q", defaultValue = "") String query, HttpSession session, Model model) {
    requireAdmin(session);
    String keyword = query.strip();
    model.addAttribute("q", keyword);
    model.addAttribute("users", users.searchAdminUsers(keyword));
    return "admin-users";
  }

  // 聖地名・投稿者名・説明で絞り込んだ聖地一覧を表示する。
  @GetMapping("/places")
  public String placeList(
      @RequestParam(name = "q", defaultValue = "") String query, HttpSession session, Model model) {
    requireAdmin(session);
    String keyword = query.strip();
    model.addAttribute("q", keyword);
    model.addAttribute("places", portal.searchAdminPlaces(keyword));
    return "admin-places";
  }

  private void requireAdmin(HttpSession session) {
    Long userId = (Long) session.getAttribute("loginUserId");
    if (!users.isAdmin(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
  }
}
