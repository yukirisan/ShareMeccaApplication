package com.example.ShareMecca;

import com.example.ShareMecca.service.UserService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * ShareMeccaアプリケーションのエントリーポイントクラス
 */
@SpringBootApplication
public class ShareMeccaApplication {

  // 管理者アカウントを追加
  // 起動時に管理者用の環境変数を読み取り、初期管理者の作成処理を呼び出す。
  @Bean
  ApplicationRunner initializeAdmin(UserService users, Environment environment) {
    return args -> users.initializeAdmin(
        environment.getProperty("SHAREMECCA_ADMIN_NAME"),
        environment.getProperty("SHAREMECCA_ADMIN_PASSWORD"));
  }

  // アプリケーションのエントリーポイント
  public static void main(String[] args) {
    // Spring Bootアプリケーションを起動
    SpringApplication.run(ShareMeccaApplication.class, args);
  }
}