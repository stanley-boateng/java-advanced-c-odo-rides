package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.trip.PoolTrip;
import com.amalitech.odorides.trip.StandardTrip;
import com.amalitech.odorides.trip.Trip;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FileTallyTest {

  private static final Path FIRST_LOG = Path.of("trips_001.log");
  private static final Path SECOND_LOG = Path.of("trips_002.log");

  @Test
  void of_SumsTruncatedEarningsPerTrip() {
    List<Trip> trips = List.of(
        new StandardTrip("DRIVER_01", "T1", 1001), new StandardTrip("DRIVER_01", "T2", 1001));

    FileTally result = FileTally.of(trips, FIRST_LOG);

    assertEquals(Map.of("DRIVER_01", 1600L), result.driverTotals());
  }

  @Test
  void of_CollectsPoolFaresAndNotes() {
    List<Trip> trips = List.of(
        new StandardTrip("DRIVER_01", "T1", 4000), new PoolTrip("DRIVER_02", "T2", 3000));

    FileTally result = FileTally.of(trips, FIRST_LOG);

    assertAll(
        () -> assertEquals(3000, result.poolFares()),
        () -> assertEquals(
            Set.of("Pool trip T2 for DRIVER_02: fare 3000, driver share 70%"), result.notes()));
  }

  @Test
  void of_FailsNamingBothLines_WhenTripIdRepeats() {
    List<Trip> trips = List.of(
        new StandardTrip("DRIVER_01", "T1", 1000),
        new StandardTrip("DRIVER_02", "T2", 1000),
        new PoolTrip("DRIVER_03", "T1", 2500));

    var result = assertThrows(SettlementException.class, () -> FileTally.of(trips, FIRST_LOG));

    assertEquals(
        "Trip T1 appears twice: line 1 of trips_001.log and line 3 of trips_001.log",
        result.getMessage());
  }

  @Test
  void mergeAll_AddsTotalsForSameDriver() {
    var first = new FileTally(Map.of("DRIVER_01", 100L), 0, Set.of(), Map.of());
    var second =
        new FileTally(Map.of("DRIVER_01", 50L, "DRIVER_02", 10L), 0, Set.of(), Map.of());
    var third = new FileTally(Map.of("DRIVER_02", 5L), 0, Set.of(), Map.of());

    FileTally result = FileTally.mergeAll(List.of(first, second, third));

    assertEquals(Map.of("DRIVER_01", 150L, "DRIVER_02", 15L), result.driverTotals());
  }

  @Test
  void mergeAll_KeepsPoolFaresAndNotesOfEveryTally() {
    var first = FileTally.of(List.of(new PoolTrip("DRIVER_02", "T2", 3000)), FIRST_LOG);
    var second = FileTally.of(List.of(new PoolTrip("DRIVER_03", "T3", 2000)), SECOND_LOG);

    FileTally result = FileTally.mergeAll(List.of(first, second));

    assertAll(
        () -> assertEquals(5000, result.poolFares()),
        () -> assertEquals(Set.of(
            "Pool trip T2 for DRIVER_02: fare 3000, driver share 70%",
            "Pool trip T3 for DRIVER_03: fare 2000, driver share 70%"), result.notes()));
  }

  @Test
  void mergeAll_FailsNamingBothLogs_WhenTripIdInTwoTallies() {
    var first = FileTally.of(List.of(
        new StandardTrip("DRIVER_01", "T1", 1000), new StandardTrip("DRIVER_01", "T2", 1000)),
        FIRST_LOG);
    var second = FileTally.of(List.of(new StandardTrip("DRIVER_05", "T2", 4000)), SECOND_LOG);
    List<FileTally> tallies = List.of(first, second);

    var result = assertThrows(SettlementException.class, () -> FileTally.mergeAll(tallies));

    assertEquals(
        "Trip T2 appears twice: line 2 of trips_001.log and line 1 of trips_002.log",
        result.getMessage());
  }

  @Test
  void mergeAll_OfOneTally_ReturnsEqualTally() {
    var only = FileTally.of(List.of(new PoolTrip("DRIVER_02", "T2", 3000)), FIRST_LOG);

    FileTally result = FileTally.mergeAll(List.of(only));

    assertEquals(only, result);
  }

  @Test
  void driverTotals_CannotBeModified() {
    var sut = FileTally.of(List.of(new StandardTrip("DRIVER_01", "T1", 1000)), FIRST_LOG);

    assertThrows(UnsupportedOperationException.class, () -> sut.driverTotals().put("X", 1L));
  }
}
