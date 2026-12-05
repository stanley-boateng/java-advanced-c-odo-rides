package com.amalitech.odorides.settlement;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;
import static java.util.stream.Collectors.toSet;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.trip.Trip;
import java.nio.file.Path;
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
 * @param tripLocations where each trip ID was read
 */
public record FileTally(
    Map<String, Long> driverTotals,
    long poolFares,
    Set<String> notes,
    Map<String, TripLocation> tripLocations) {

  public FileTally {
    driverTotals = Map.copyOf(driverTotals);
    notes = Set.copyOf(notes);
    tripLocations = Map.copyOf(tripLocations);
  }

  /**
   * Tallies the trips read from {@code logFile}, summing each trip's already truncated driver
   * earnings.
   *
   * @param trips the file's trips in line order, one per line
   * @throws SettlementException if a trip ID appears more than once
   */
  public static FileTally of(List<Trip> trips, Path logFile) {
    Map<String, Long> driverTotals =
        trips.stream().collect(groupingBy(Trip::driver, summingLong(Trip::driverEarnings)));
    long poolFares = trips.stream().mapToLong(Trip::poolFare).sum();
    Set<String> notes =
        trips.stream().flatMap(trip -> trip.settlementNote().stream()).collect(toSet());
    return new FileTally(driverTotals, poolFares, notes, locate(trips, logFile));
  }

  /**
   * Combines the tallies in one pass, so the cost grows with the number of trips rather than
   * with the number of files times the number of trips. Notes are de-duplicated.
   *
   * @param tallies the tallies in log file order, so a repeated trip ID is reported at its
   *     earlier location first
   * @throws SettlementException if a trip ID appears in more than one tally
   */
  public static FileTally mergeAll(List<FileTally> tallies) {
    Map<String, Long> driverTotals = new HashMap<>();
    long poolFares = 0;
    Set<String> notes = new HashSet<>();
    Map<String, TripLocation> tripLocations = new HashMap<>();
    for (FileTally tally : tallies) {
      tally.driverTotals.forEach((driver, total) -> driverTotals.merge(driver, total, Long::sum));
      poolFares += tally.poolFares;
      notes.addAll(tally.notes);
      tally.tripLocations.forEach(
          (tripId, location) -> addLocation(tripLocations, tripId, location));
    }
    return new FileTally(driverTotals, poolFares, notes, tripLocations);
  }

  private static Map<String, TripLocation> locate(List<Trip> trips, Path logFile) {
    Map<String, TripLocation> locations = new HashMap<>();
    for (int index = 0; index < trips.size(); index++) {
      addLocation(locations, trips.get(index).tripId(), new TripLocation(logFile, index + 1));
    }
    return locations;
  }

  // A repeated trip ID means the day's logs cannot be trusted, whether the repeat is an exact
  // copy (paid twice) or a different trip under the same ID, so settlement stops.
  private static void addLocation(
      Map<String, TripLocation> locations, String tripId, TripLocation location) {
    TripLocation earlier = locations.putIfAbsent(tripId, location);
    if (earlier != null) {
      throw new SettlementException(
          "Trip " + tripId + " appears twice: " + earlier + " and " + location);
    }
  }
}
