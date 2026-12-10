package com.example.ShareMecca.dto;

import java.time.LocalDateTime;

public record PlaceView(
    Long id,
    Long userId,
    String userName,
    String title,
    String comment,
    String externalUrl,
    LocalDateTime createdAt,
    String photoUrl) {}
