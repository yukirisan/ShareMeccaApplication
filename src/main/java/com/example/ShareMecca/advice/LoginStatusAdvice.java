package com.example.ShareMecca.advice;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class LoginStatusAdvice {
  @ModelAttribute("isLoggedIn")
  public boolean loggedIn(HttpSession session) {
    return session.getAttribute("loginUserId") != null;
  }

  @ModelAttribute("loginUserName")
  public String userName(HttpSession session) {
    Object name = session.getAttribute("loginUserName");
    return name == null ? "" : name.toString();
  }

  @ModelAttribute("csrfToken")
  public String csrf(HttpSession session) {
    return com.example.ShareMecca.config.CsrfConfig.token(session);
  }
}
