package com.example.ShareMecca.dto;

import java.time.LocalDateTime;

/**
 * リストビューのデータを表すDTO（Data Transfer Object）
 */
public record ListView(
    Long id,
    Long userId,
    String userName,
    String title,
    String comment,
    LocalDateTime updatedAt,
    int placeCount) {}