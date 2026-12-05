package com.amalitech.odorides.harness;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.settlement.Settlement;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class KnownAnswerTest {

  @Test
  void driverTotalsMatch_IsFalse_WhenMoneyMovedBetweenDrivers() {
    var sut = new KnownAnswer(300, 0, 0, new TreeMap<>(Map.of("D1", 100L, "D2", 200L)));
    var settlement = new Settlement(new TreeMap<>(Map.of("D1", 200L, "D2", 100L)), 0, 0);

    assertAll(
        () -> assertTrue(sut.figuresMatch(settlement)),
        () -> assertFalse(sut.driverTotalsMatch(settlement)));
  }

  @Test
  void figuresMatch_IsFalse_WhenPoolFaresDiffer() {
    var sut = new KnownAnswer(100, 3000, 1, new TreeMap<>(Map.of("D1", 100L)));
    var settlement = new Settlement(new TreeMap<>(Map.of("D1", 100L)), 2999, 1);

    assertFalse(sut.figuresMatch(settlement));
  }
}
