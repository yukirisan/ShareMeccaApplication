package com.example.ShareMecca.dto;

import java.math.BigDecimal;

/**
 * 位置情報を表すためのDTO（Data Transfer Object）
 */
public record LocationView(
    Long id,
    BigDecimal latitude,
    BigDecimal longitude) {}