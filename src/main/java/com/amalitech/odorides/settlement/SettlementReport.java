package com.amalitech.odorides.settlement;

import java.io.PrintStream;

/** Prints a settlement in the format finance already reads, unchanged from the original job. */
public class SettlementReport {

  private final PrintStream out;

  public SettlementReport(PrintStream out) {
    this.out = out;
  }

  public void print(Settlement settlement) {
    out.println("Earnings per driver (pesewas):");
    settlement.driverTotals().forEach((driver, total) -> out.println("  " + driver + ": " + total));
    out.println("Pool fares collected: " + settlement.poolFares()
        + " (" + settlement.noteCount() + " pool trips)");
    out.println("Total paid to drivers: " + settlement.grandTotal());
  }
}
