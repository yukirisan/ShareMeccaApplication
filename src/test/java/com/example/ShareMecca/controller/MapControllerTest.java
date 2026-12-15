package com.example.ShareMecca.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MapControllerTest {
  @Test
  void matchesJapaneseAddressWithDifferentNumberNotation() {
    assertTrue(MapController.matchesQuery("東京都千代田区千代田1-1", "東京都千代田区千代田１番"));
  }

  @Test
  void doesNotMatchDifferentAddress() {
    assertFalse(MapController.matchesQuery("東京都千代田区千代田1-1", "大阪府大阪市北区梅田1番"));
  }
}
