package com.example.ShareMecca.controller;

import com.example.ShareMecca.model.User;
import com.example.ShareMecca.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * ユーザーの登録、ログイン、ログアウト、およびアカウント管理に関連する
 * リクエストを処理するコントローラー
 */
@Controller
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  // 新規登録画面
  @GetMapping("/register")
  public String registerPage() {
    return "register";
  }

  // 入力内容を登録して、完了画面を表示する
  @PostMapping("/register/complete")
  public String completeRegister(
      @RequestParam String name,
      @RequestParam String password,
      @RequestParam String passwordConfirm,
      Model model,
      HttpServletResponse response) {
    // キャッシュを無効化
    response.setHeader("Cache-Control", "no-store");
    // 入力内容を検証して、登録処理を行う
    try {
      // データベースに登録する
      userService.resister(name, password, passwordConfirm);

      model.addAttribute("registrationSuccess", true);
      model.addAttribute("registerName", name.trim());
      model.addAttribute("message", "ユーザー登録に成功しました！");
      
    } catch (IllegalArgumentException e) {
      model.addAttribute("errorMessage", e.getMessage());
      model.addAttribute("name", name);
      return "register";
    }

    return "registerResult";
  }

  // ログイン画面
  @GetMapping("/login")
  public String loginPage(
      @RequestParam(required = false) String error,
      Model model,
      HttpSession session) {
    // すでにログインしている場合はトップページにリダイレクト
    if (session.getAttribute("loginUserId") != null) { return "redirect:/"; }

    if (error != null) {
      model.addAttribute("errorMessage", "ユーザー名またはパスワードが正しくありません。");
    }

    return "login";
  }

  // ログイン処理
  @PostMapping("/login")
  public String login(
      @RequestParam String name,
      @RequestParam String password,
      HttpServletRequest request,
      HttpSession session) {
    // ユーザー認証
    Optional<User> authenticatedUser = userService.authenticate(name, password);
    if (authenticatedUser.isEmpty()) { return "redirect:/login?error"; }
    User user = authenticatedUser.get();

    // セッションIDを変更してセッション固定攻撃を防ぐ
    request.changeSessionId();
    session.setAttribute("loginUserId", user.getId());
    session.setAttribute("loginUserName", user.getName());

    return userService.isAdmin(user.getId()) ? "redirect:/admin" : "redirect:/";
  }

  // ログアウト画面
  @GetMapping("/logout")
  public String logout(HttpSession session, Model model) {
    return "logout";
  }

  // ログアウト処理
  @PostMapping("/logout")
  public String logout(HttpSession session) {
    session.invalidate();
    return "logoutResult";
  }

  // アカウント情報ページ
  @GetMapping("/account")
  public String accountPage(HttpSession session, Model model) {
    Long userId = (Long) session.getAttribute("loginUserId");
    if (userId == null) { return "redirect:/login"; }

    // ユーザー情報を取得
    Optional<User> user = userService.findById(userId);
    if (user.isEmpty()) {
      session.invalidate();
      return "redirect:/login";
    }

    model.addAttribute("loginUserName", user.get().getName());
    model.addAttribute("accountName", user.get().getName());
    model.addAttribute("isAdmin", userService.isAdmin(userId));
    return "account";
  }

  // アカウント情報更新処理
  @PostMapping("/account/update")
  public String updateAccount(
      @RequestParam String name,
      @RequestParam String currentPassword,
      @RequestParam(required = false, defaultValue = "") String newPassword,
      @RequestParam(required = false, defaultValue = "") String newPasswordConfirm,
      HttpSession session,
      RedirectAttributes redirectAttributes) {

    // ユーザーIDをセッションから取得
    Long userId = (Long) session.getAttribute("loginUserId");
    if (userId == null) { return "redirect:/login"; }

    // アカウント情報を更新
    try {
      userService.updateAccount(
          userId, name, currentPassword, newPassword, newPasswordConfirm);
      session.setAttribute("loginUserName", name.trim());
      boolean admin = userService.isAdmin(userId);
      session.setAttribute(
          admin ? "accountSuccessForAdmin" : "accountSuccessOnHome",
          "アカウント情報を変更しました");
      return admin ? "redirect:/admin/account/complete" : "redirect:/";
    } catch (IllegalArgumentException e) {
      redirectAttributes.addFlashAttribute("accountError", e.getMessage());
    }

    return "redirect:/account";
  }

  // ユーザーが変更完了の通知を確認したら、セッションから取り除く。
  @PostMapping("/account/notice/dismiss")
  public String dismissAccountNotice(HttpSession session) {
    session.removeAttribute("accountSuccessOnHome");
    session.removeAttribute("accountSuccessForAdmin");
    Long userId = (Long) session.getAttribute("loginUserId");
    return userService.isAdmin(userId) ? "redirect:/admin" : "redirect:/";
  }

  // ログアウト確認画面
  @GetMapping("/logout/confirm")
  public String logoutConfirm() {
    return "logout";
  }
}