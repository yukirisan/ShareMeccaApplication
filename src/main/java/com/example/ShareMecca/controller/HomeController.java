package com.example.ShareMecca.controller;

import com.example.ShareMecca.service.PortalService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {
  private final PortalService service;

  public HomeController(PortalService service) {
    this.service = service;
  }

  @GetMapping({"/", "/home"})
  public String home(Model model) {
    model.addAttribute("places", service.homePlaces());
    return "index";
  }
}
