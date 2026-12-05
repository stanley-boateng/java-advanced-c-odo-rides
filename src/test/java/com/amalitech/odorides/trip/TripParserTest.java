package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.SettlementException;
import org.junit.jupiter.api.Test;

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
  void parse_Throws_WhenFieldMissing() {
    var sut = new TripParser();

    var result = assertThrows(
        SettlementException.class, () -> sut.parse("DRIVER_01,T1,STANDARD"));

    assertTrue(result.getMessage().contains("4 fields"));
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
}
