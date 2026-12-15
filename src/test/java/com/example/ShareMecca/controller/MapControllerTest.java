package com.example.ShareMecca.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MapControllerTest {
  @Test
  void matchesJapaneseAddressWithDifferentNumberNotation() {
    assertTrue(MapController.matchesQuery("東京都千代田区千代田1-1", "東京都千代田区千代田１番"));
  }

  @Test
  void matchesAddressWithKanjiAndArabicNumerals() {
    assertTrue(MapController.matchesQuery(
        "埼玉県入間市豊岡1-15-14", "埼玉県入間市豊岡一丁目１５番１４号"));
  }

  @Test
  void doesNotMatchDifferentAddress() {
    assertFalse(MapController.matchesQuery("東京都千代田区千代田1-1", "大阪府大阪市北区梅田1番"));
  }

  @Test
  void parsesPostalCodeIncludedInAddress() {
    MapController.GeocodeInput input =
        MapController.parseGeocodeInput("〒100-0001 東京都千代田区千代田1-1", "");

    assertTrue(input.address().contains("東京都千代田区千代田1-1"));
    assertEquals("100-0001", input.postalCode());
    assertFalse(input.invalidPostalCode());
  }

  @Test
  void acceptsPostalCodeSeparateFromAddress() {
    MapController.GeocodeInput input =
        MapController.parseGeocodeInput("東京都千代田区千代田1-1", "〒１００－０００１");

    assertTrue(input.address().contains("東京都千代田区千代田1-1"));
    assertEquals("100-0001", input.postalCode());
    assertFalse(input.invalidPostalCode());
  }

  @Test
  void keepsAddressWhenSeparatePostalCodeIsInvalid() {
    MapController.GeocodeInput input =
        MapController.parseGeocodeInput("東京都千代田区千代田1-1", "1234");

    assertFalse(input.address().isEmpty());
    assertTrue(input.invalidPostalCode());
  }

  @Test
  void acceptsPostalCodeWithoutAddress() {
    MapController.GeocodeInput input = MapController.parseGeocodeInput("1000001", "");

    assertTrue(input.address().isEmpty());
    assertEquals("100-0001", input.postalCode());
    assertFalse(input.invalidPostalCode());
  }
}
