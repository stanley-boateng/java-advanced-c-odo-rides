package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class StandardTripTest {

  @Test
  void driverEarnings_TruncatesEightyPercentShare() {
    var sut = new StandardTrip("DRIVER_03", "T001-01", 4263);

    long result = sut.driverEarnings();

    assertEquals(3410, result);
  }

  @Test
  void poolFareAndNote_AreEmpty() {
    var sut = new StandardTrip("DRIVER_03", "T001-01", 4263);

    assertAll(
        () -> assertEquals(0, sut.poolFare()),
        () -> assertEquals(Optional.empty(), sut.settlementNote()));
  }
}
