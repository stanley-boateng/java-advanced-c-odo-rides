package com.amalitech.odorides.settlement;

import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The settled day: what every driver is paid and the pool report figures.
 *
 * @param driverTotals pesewas earned per driver, ordered by driver name
 * @param poolFares full pool fares collected, in pesewas
 * @param noteCount number of distinct pool settlement notes. Each pool trip has its own note
 *     and a repeated trip stops the day, so this is also the number of pool trips.
 */
public record Settlement(SortedMap<String, Long> driverTotals, long poolFares, int noteCount) {

  public Settlement {
    driverTotals = Collections.unmodifiableSortedMap(new TreeMap<>(driverTotals));
  }

  /** Returns the settlement for a fully merged tally of the day's logs. */
  static Settlement from(FileTally tally) {
    return new Settlement(
        new TreeMap<>(tally.driverTotals()), tally.poolFares(), tally.notes().size());
  }

  /** Returns the total paid to all drivers, in pesewas. */
  public long grandTotal() {
    return driverTotals.values().stream().mapToLong(Long::longValue).sum();
  }
}
