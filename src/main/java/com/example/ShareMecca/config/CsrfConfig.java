package com.example.ShareMecca.config;

import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

/**
 * CSRF（Cross-Site Request Forgery）対策のための設定を行うクラス
 */
@Configuration
public class CsrfConfig implements WebMvcConfigurer {
  // CSRFトークンを生成し、セッションに保存するメソッド
  public static String token(HttpSession session) {
    synchronized (session) {
      String token = (String) session.getAttribute("csrfToken");
      if (token == null) {
        token = UUID.randomUUID().toString();
        session.setAttribute("csrfToken", token);
      }
      return token;
    }
  }

  // リクエストの前処理を行うインターセプターを追加するメソッド
  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(
        new HandlerInterceptor() {
          // リクエストの前処理を行うメソッド
          @Override
          public boolean preHandle(
              HttpServletRequest request,
              HttpServletResponse response,
              Object handler) {
            // GET、HEAD、OPTIONSメソッド以外のリクエストに対してCSRFトークンの検証を行う
            if (!java.util.Set.of("GET", "HEAD", "OPTIONS").contains(request.getMethod())) {
              HttpSession session = request.getSession(false);

              String expected = session == null ? null : (String) session.getAttribute("csrfToken");
              String actual = request.getParameter("_csrf");

              // CSRFトークンが一致しない場合は403 Forbiddenエラーを返す
              if (expected == null
                  || actual == null
                  || !MessageDigest.isEqual(
                      expected.getBytes(StandardCharsets.UTF_8),
                      actual.getBytes(StandardCharsets.UTF_8))){
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "画面を再読み込みしてから操作してください。");
              }
            }
            return true;
          }
        });
  }
}