package com.example.ShareMecca.config;

import java.nio.file.Path;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVCの設定を行うためのクラス
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

  // 静的リソースのハンドリングをカスタマイズするメソッド
  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    String imageLocation =
        Path.of("src", "main", "resources", "static", "images")
            .toAbsolutePath()
            .normalize()
            .toUri()
            .toString();

    // 画像の保存場所のパスを取得し、末尾にスラッシュがない場合は追加
    if (!imageLocation.endsWith("/")) {
      imageLocation += "/";
    }

    // 指定した画像の保存場所をリソースロケーションとして追加
    registry.addResourceHandler("/images/**", "/uploads/**")
        .addResourceLocations(imageLocation);
  }
}