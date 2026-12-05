package com.amalitech.odorides.trip;

import java.util.Optional;

/**
 * One trip from the day's logs. Every trip type answers every settlement question itself, with
 * no default answers, so a new type cannot compile until its rules are stated in full.
 */
public sealed interface Trip permits StandardTrip, PoolTrip {

  /** Returns the driver who made the trip. */
  String driver();

  /** Returns the trip's ID, which must appear only once in a day's logs. */
  String tripId();

  /** Returns the driver's share of the fare in pesewas, truncated for this trip alone. */
  long driverEarnings();

  /** Returns the fare that counts towards the pool fares report, in pesewas. */
  long poolFare();

  /** Returns the settlement note this trip adds to the report, if any. */
  Optional<String> settlementNote();
}
