package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.SettlementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TripParserTest {

  @Test
  void parse_CreatesStandardTrip() {
    var sut = new TripParser();

    Trip result = sut.parse("DRIVER_03,T001-01,STANDARD,4263");

    assertEquals(new StandardTrip("DRIVER_03", "T001-01", 4263), result);
  }

  @Test
  void parse_CreatesPoolTrip() {
    var sut = new TripParser();

    Trip result = sut.parse("DRIVER_09,T001-02,POOL,7470");

    assertEquals(new PoolTrip("DRIVER_09", "T001-02", 7470), result);
  }

  @Test
  void parse_Throws_WhenTypeUnknown() {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01,T1,DELIVERY,100"));

    assertTrue(result.getMessage().contains("DELIVERY"));
  }

  @Test
  void parse_LeavesDriverOutOfMessage_WhenFieldMissing() {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01,T1,STANDARD"));

    assertEquals("Expected 4 fields but found 3", result.getMessage());
  }

  @Test
  void parse_Throws_WhenLineHasTrailingEmptyField() {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01,T1,STANDARD,100,"));

    assertEquals("Expected 4 fields but found 5", result.getMessage());
  }

  @Test
  void parse_Throws_WhenFareNotNumeric() {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01,T1,STANDARD,abc"));

    assertAll(
        () -> assertTrue(result.getMessage().contains("abc")),
        () -> assertInstanceOf(NumberFormatException.class, result.getCause()));
  }

  @Test
  void parse_Throws_WhenLineBlank() {
    var sut = new TripParser();

    var result = assertThrows(SettlementException.class, () -> sut.parse(""));

    assertTrue(result.getMessage().contains("4 fields"));
  }

  @Test
  void parse_Throws_WhenFareNegative() {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01,T1,STANDARD,-1"));

    assertEquals("Fare must not be negative: -1", result.getMessage());
  }

  @Test
  void parse_AcceptsZeroFare() {
    var sut = new TripParser();

    Trip result = sut.parse("DRIVER_01,T1,STANDARD,0");

    assertEquals(new StandardTrip("DRIVER_01", "T1", 0), result);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "  "})
  void parse_Throws_WhenDriverBlank(String driver) {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse(driver + ",T1,STANDARD,100"));

    assertEquals("Driver ID is blank", result.getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "  "})
  void parse_Throws_WhenTripIdBlank(String tripId) {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01," + tripId + ",STANDARD,100"));

    assertEquals("Trip ID is blank", result.getMessage());
  }
}
