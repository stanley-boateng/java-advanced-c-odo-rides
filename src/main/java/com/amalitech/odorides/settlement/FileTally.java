package com.amalitech.odorides.settlement;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;
import static java.util.stream.Collectors.toSet;

import com.amalitech.odorides.trip.Trip;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What one log file, or several merged, contributes to settlement. Immutable, so a tally can be
 * handed from a worker thread to the coordinator without any shared mutable state.
 *
 * @param driverTotals pesewas earned per driver
 * @param poolFares full pool fares collected, in pesewas
 * @param notes distinct pool settlement notes
 */
public record FileTally(Map<String, Long> driverTotals, long poolFares, Set<String> notes) {

  public static final FileTally EMPTY = new FileTally(Map.of(), 0, Set.of());

  public FileTally {
    driverTotals = Map.copyOf(driverTotals);
    notes = Set.copyOf(notes);
  }

  /** Tallies trips, summing each trip's already truncated driver earnings. */
  public static FileTally of(List<Trip> trips) {
    Map<String, Long> driverTotals =
        trips.stream().collect(groupingBy(Trip::driver, summingLong(Trip::driverEarnings)));
    long poolFares = trips.stream().mapToLong(Trip::poolFare).sum();
    Set<String> notes =
        trips.stream().flatMap(trip -> trip.settlementNote().stream()).collect(toSet());
    return new FileTally(driverTotals, poolFares, notes);
  }

  /** Returns a new tally combining this one and {@code other}; notes are de-duplicated. */
  public FileTally merge(FileTally other) {
    Map<String, Long> mergedTotals = new HashMap<>(driverTotals);
    other.driverTotals.forEach((driver, total) -> mergedTotals.merge(driver, total, Long::sum));
    Set<String> mergedNotes = new HashSet<>(notes);
    mergedNotes.addAll(other.notes);
    return new FileTally(mergedTotals, poolFares + other.poolFares, mergedNotes);
  }
}
