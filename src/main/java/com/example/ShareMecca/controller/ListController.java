package com.example.ShareMecca.controller;

import com.example.ShareMecca.dto.ListForm;
import com.example.ShareMecca.dto.ListView;
import com.example.ShareMecca.service.PortalService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;


/**
 * リストの作成、編集、表示、削除を担当するコントローラー
 */
@Controller
@RequestMapping("/lists")
public class ListController {
  private final PortalService service;

  public ListController(PortalService service) {
    this.service = service;
  }

  // ログインユーザーIDをセッションから取得するヘルパーメソッド
  private Long user(HttpSession session) {
    return (Long) session.getAttribute("loginUserId");
  }

  // リスト一覧ページを表示するメソッド
  @GetMapping
  public String lists(HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("lists", service.ownLists(user(s)));
    return "lists";
  }

  // 新しいリスト作成ページを表示するメソッド
  @GetMapping("/new")
  public String newList(HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("form", new ListForm());
    prepareList(null, m);
    return "list-form";
  }

  // リスト詳細ページを表示するメソッド
  @GetMapping("/{id}")
  public String listDetail(@PathVariable("id") Long id, HttpSession s, Model m) {
    ListView l = service.list(id);
    m.addAttribute("list", l);
    m.addAttribute("places", service.members(id));
    m.addAttribute("canEdit", l.userId().equals(user(s)));
    return "list-detail";
  }

  // リスト編集ページを表示するメソッド
  @GetMapping("/{id}/edit")
  public String editList(@PathVariable("id") Long id, HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("form", service.editList(id, user(s)));
    prepareList(id, m);
    return "list-form";
  }

  // リスト作成・更新処理を行うメソッド
  @PostMapping
  public String createList(
      @ModelAttribute("form") ListForm f, BindingResult e, HttpSession s, Model m) {
    return saveList(null, f, e, s, m);
  }

  // リスト更新処理を行うメソッド
  @PostMapping("/{id}/edit")
  public String updateList(
      @PathVariable("id") Long id,
      @ModelAttribute("form") ListForm f,
      BindingResult e,
      HttpSession s,
      Model m) {
    return saveList(id, f, e, s, m);
  }

  // リスト作成・更新処理の共通ロジックをまとめたメソッド
  private String saveList(Long id, ListForm f, BindingResult errors, HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    if (id != null) service.requireListOwner(id, user(s));
    try {
      if (errors.hasErrors()) throw new IllegalArgumentException("入力内容を確認してください。");
      Long saved = service.saveList(id, user(s), f);
      return "redirect:/lists/" + saved;
    } catch (IllegalArgumentException e) {
      m.addAttribute("errorMessage", e.getMessage());
      prepareList(id, m);
      return "list-form";
    }
  }

  // リスト作成・編集ページで使用する共通のモデル属性を準備するメソッド
  private void prepareList(Long id, Model m) {
    m.addAttribute("listId", id);
    m.addAttribute("places", service.search(""));
  }

  // リスト削除処理を行うメソッド
  @PostMapping("/{id}/delete")
  public String deleteList(@PathVariable("id") Long id, HttpSession s) {
    if (user(s) == null) return "redirect:/login";
    service.deleteList(id, user(s));
    return "redirect:/lists";
  }
}