package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MypageController {
  private final PortalService service;

  public MypageController(PortalService service) {
    this.service = service;
  }

  private Long user(HttpSession session) {
    return (Long) session.getAttribute("loginUserId");
  }

  @GetMapping("/mypage")
  public String mypage(HttpSession s, Model m) {
    if (user(s) == null) return "redirect:/login";
    m.addAttribute("myPlaces", service.ownPlaces(user(s)));
    m.addAttribute("myLists", service.ownLists(user(s)));
    return "mypage";
  }
}
