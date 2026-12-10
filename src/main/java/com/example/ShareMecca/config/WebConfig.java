package com.example.ShareMecca.config;

import java.nio.file.Path;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    String imageLocation =
        Path.of("src", "main", "resources", "static", "images")
            .toAbsolutePath()
            .normalize()
            .toUri()
            .toString();

    if (!imageLocation.endsWith("/")) {
      imageLocation += "/";
    }

    registry.addResourceHandler("/images/**", "/uploads/**").addResourceLocations(imageLocation);
  }
}
