package com.amalitech.odorides.trip;

import com.amalitech.odorides.SettlementException;

/** Turns one log line, {@code DRIVER,TRIP_ID,TYPE,FARE}, into a {@link Trip}. */
public class TripParser {

  private static final int FIELD_COUNT = 4;

  /** Parses a log line, failing on a malformed line or an unknown trip type. */
  public Trip parse(String line) {
    String[] fields = line.split(",");
    if (fields.length != FIELD_COUNT) {
      throw new SettlementException(
          "Expected " + FIELD_COUNT + " fields but found " + fields.length + ": " + line);
    }
    String driver = fields[0];
    String tripId = fields[1];
    TripType type = TripType.fromCode(fields[2]);
    long fare = parseFare(fields[3]);
    return switch (type) {
      case STANDARD -> new StandardTrip(driver, tripId, fare);
      case POOL -> new PoolTrip(driver, tripId, fare);
    };
  }

  private long parseFare(String fare) {
    try {
      return Long.parseLong(fare);
    } catch (NumberFormatException e) {
      throw new SettlementException("Fare is not a whole number of pesewas: " + fare, e);
    }
  }
}
