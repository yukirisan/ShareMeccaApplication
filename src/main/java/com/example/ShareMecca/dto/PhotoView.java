package com.example.ShareMecca.dto;

/**
 * 写真の情報を表すDTO（Data Transfer Object）
 */
public record PhotoView(
    Long id,
    String photoUrl) {}