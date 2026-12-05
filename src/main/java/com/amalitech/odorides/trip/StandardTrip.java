package com.amalitech.odorides.trip;

import java.util.Optional;

/** A standard ride: the driver keeps 80% of the fare. */
public record StandardTrip(String driver, String tripId, long fare) implements Trip {

  private static final long DRIVER_SHARE_PERCENT = 80;

  @Override
  public long driverEarnings() {
    return fare * DRIVER_SHARE_PERCENT / 100;
  }

  @Override
  public long poolFare() {
    return 0;
  }

  @Override
  public Optional<String> settlementNote() {
    return Optional.empty();
  }
}
