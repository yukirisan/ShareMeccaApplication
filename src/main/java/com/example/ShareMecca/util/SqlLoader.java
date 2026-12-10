package com.example.ShareMecca.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;

public final class SqlLoader {

  private SqlLoader() {}

  public static String loadSql(String path) throws IOException {
    ClassPathResource resource = new ClassPathResource(path);

    try (InputStream input = resource.getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8).strip();
    }
  }
}
