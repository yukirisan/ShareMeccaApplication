package com.example.ShareMecca.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;

/**
 * SQLファイルを読み込むためのユーティリティクラス
 */
public final class SqlLoader {

  private SqlLoader() {}

  // 指定されたパスのSQLファイルを読み込むメソッド
  public static String loadSql(String path) throws IOException {
    ClassPathResource resource = new ClassPathResource(path);

    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8).strip();
    }
  }
}