package com.example.ShareMecca.config;

import com.example.ShareMecca.service.PhotoStorageService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVCの設定を行うためのクラス
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
  private final PhotoStorageService photos;

  public WebConfig(PhotoStorageService photos) {
    this.photos = photos;
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/images/**", "/uploads/**")
        .addResourceLocations(photos.resourceLocations());
  }
}
