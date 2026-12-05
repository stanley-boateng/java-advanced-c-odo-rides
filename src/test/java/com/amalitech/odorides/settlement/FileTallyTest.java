package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amalitech.odorides.trip.PoolTrip;
import com.amalitech.odorides.trip.StandardTrip;
import com.amalitech.odorides.trip.Trip;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FileTallyTest {

  @Test
  void of_SumsTruncatedEarningsPerTrip() {
    List<Trip> trips = List.of(
        new StandardTrip("DRIVER_01", "T1", 1001), new StandardTrip("DRIVER_01", "T2", 1001));

    FileTally result = FileTally.of(trips);

    assertEquals(Map.of("DRIVER_01", 1600L), result.driverTotals());
  }

  @Test
  void of_CollectsPoolFaresAndNotes() {
    List<Trip> trips = List.of(
        new StandardTrip("DRIVER_01", "T1", 4000), new PoolTrip("DRIVER_02", "T2", 3000));

    FileTally result = FileTally.of(trips);

    assertAll(
        () -> assertEquals(3000, result.poolFares()),
        () -> assertEquals(
            Set.of("Pool trip T2 for DRIVER_02: fare 3000, driver share 70%"), result.notes()));
  }

  @Test
  void merge_AddsTotalsForSameDriver() {
    var sut = new FileTally(Map.of("DRIVER_01", 100L), 0, Set.of());
    var other = new FileTally(Map.of("DRIVER_01", 50L, "DRIVER_02", 10L), 0, Set.of());

    FileTally result = sut.merge(other);

    assertEquals(Map.of("DRIVER_01", 150L, "DRIVER_02", 10L), result.driverTotals());
  }

  @Test
  void merge_CountsDuplicateNoteOnce() {
    var sut = FileTally.of(List.of(new PoolTrip("DRIVER_02", "T2", 3000)));

    FileTally result = sut.merge(sut);

    assertAll(
        () -> assertEquals(1, result.notes().size()),
        () -> assertEquals(6000, result.poolFares()),
        () -> assertEquals(Map.of("DRIVER_02", 4200L), result.driverTotals()));
  }

  @Test
  void merge_WithEmpty_ReturnsEqualTally() {
    var sut = FileTally.of(List.of(new PoolTrip("DRIVER_02", "T2", 3000)));

    FileTally result = sut.merge(FileTally.EMPTY);

    assertEquals(sut, result);
  }

  @Test
  void driverTotals_CannotBeModified() {
    var sut = FileTally.of(List.of(new StandardTrip("DRIVER_01", "T1", 1000)));

    assertThrows(UnsupportedOperationException.class, () -> sut.driverTotals().put("X", 1L));
  }
}
