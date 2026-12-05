package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class SettlementReportTest {

  @Test
  void print_MatchesOriginalFormat() {
    var output = new ByteArrayOutputStream();
    var sut = new SettlementReport(new PrintStream(output, true, StandardCharsets.UTF_8));

    sut.print(new Settlement(new TreeMap<>(Map.of("DRIVER_02", 200L, "DRIVER_01", 100L)), 50, 1));

    assertEquals(
        List.of(
            "Earnings per driver (pesewas):",
            "  DRIVER_01: 100",
            "  DRIVER_02: 200",
            "Pool fares collected: 50 (1 pool trips)",
            "Total paid to drivers: 300"),
        output.toString(StandardCharsets.UTF_8).lines().toList());
  }
}
