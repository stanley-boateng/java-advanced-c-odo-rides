package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class PoolTripTest {

  @Test
  void driverEarnings_TruncatesSeventyPercentShare() {
    var sut = new PoolTrip("DRIVER_09", "T001-02", 4263);

    long result = sut.driverEarnings();

    assertEquals(2984, result);
  }

  @Test
  void poolFare_IsFullFare() {
    var sut = new PoolTrip("DRIVER_09", "T001-02", 4263);

    long result = sut.poolFare();

    assertEquals(4263, result);
  }

  @Test
  void settlementNote_MatchesOriginalText() {
    var sut = new PoolTrip("DRIVER_09", "T001-02", 4263);

    Optional<String> result = sut.settlementNote();

    assertEquals(
        Optional.of("Pool trip T001-02 for DRIVER_09: fare 4263, driver share 70%"), result);
  }
}
