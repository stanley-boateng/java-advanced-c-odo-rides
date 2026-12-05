package com.amalitech.odorides.harness;

import com.amalitech.odorides.settlement.Settlement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SortedMap;

/**
 * The correct settlement of a data directory: the figures from EXPECTED.txt and every driver's
 * total from the independent {@link ReferenceTally}.
 */
record KnownAnswer(
    long grandTotal, long poolFares, int noteCount, SortedMap<String, Long> driverTotals) {

  static KnownAnswer load(Path dataDirectory) throws IOException {
    String[] figures = Files.readString(dataDirectory.resolve("EXPECTED.txt")).trim().split(",");
    return new KnownAnswer(
        Long.parseLong(figures[0]),
        Long.parseLong(figures[1]),
        Integer.parseInt(figures[2]),
        new ReferenceTally().driverTotals(dataDirectory));
  }

  boolean figuresMatch(Settlement settlement) {
    return settlement.grandTotal() == grandTotal
        && settlement.poolFares() == poolFares
        && settlement.noteCount() == noteCount;
  }

  // The grand total alone would pass a run that moved money from one driver to another.
  boolean driverTotalsMatch(Settlement settlement) {
    return settlement.driverTotals().equals(driverTotals);
  }
}
