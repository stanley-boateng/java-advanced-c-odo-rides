package com.amalitech.odorides.trip;

import java.util.Optional;

/** A pool ride, where the fare is split between riders: the driver keeps 70% of the fare. */
public record PoolTrip(String driver, String tripId, long fare) implements Trip {

  private static final long DRIVER_SHARE_PERCENT = 70;

  @Override
  public long driverEarnings() {
    return fare * DRIVER_SHARE_PERCENT / 100;
  }

  @Override
  public long poolFare() {
    return fare;
  }

  @Override
  public Optional<String> settlementNote() {
    return Optional.of("Pool trip " + tripId + " for " + driver + ": fare " + fare
        + ", driver share " + DRIVER_SHARE_PERCENT + "%");
  }
}
