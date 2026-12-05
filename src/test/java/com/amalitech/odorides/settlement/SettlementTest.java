package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class SettlementTest {

  @Test
  void from_SortsDriversByName() {
    var tally =
        new FileTally(Map.of("DRIVER_02", 200L, "DRIVER_01", 100L), 0, Set.of(), Map.of());

    Settlement result = Settlement.from(tally);

    assertEquals(List.of("DRIVER_01", "DRIVER_02"), List.copyOf(result.driverTotals().keySet()));
  }

  @Test
  void grandTotal_SumsDriverTotals() {
    var sut = new Settlement(new TreeMap<>(Map.of("DRIVER_01", 100L, "DRIVER_02", 200L)), 0, 0);

    long result = sut.grandTotal();

    assertEquals(300, result);
  }

  @Test
  void from_CountsDistinctNotes() {
    var tally = new FileTally(Map.of(), 0, Set.of("first note", "second note"), Map.of());

    Settlement result = Settlement.from(tally);

    assertEquals(2, result.noteCount());
  }
}
