package com.amalitech.odorides.trip;

import com.amalitech.odorides.SettlementException;

/** Turns one log line, {@code DRIVER,TRIP_ID,TYPE,FARE}, into a {@link Trip}. */
public class TripParser {

  private static final int FIELD_COUNT = 4;
  // A negative limit keeps trailing empty fields, so a line with an extra comma is counted as
  // having an extra field instead of being accepted.
  private static final int KEEP_TRAILING_EMPTY_FIELDS = -1;

  /**
   * Parses a log line, failing on a malformed line, a blank driver or trip ID, an unknown trip
   * type, or a negative fare.
   */
  public Trip parse(String line) {
    String[] fields = line.split(",", KEEP_TRAILING_EMPTY_FIELDS);
    // The line holds the driver ID, so the message leaves it out. The caller adds file and line.
    if (fields.length != FIELD_COUNT) {
      throw new SettlementException(
          "Expected " + FIELD_COUNT + " fields but found " + fields.length);
    }
    String driver = requireId(fields[0], "Driver ID");
    String tripId = requireId(fields[1], "Trip ID");
    TripType type = TripType.fromCode(fields[2]);
    long fare = parseFare(fields[3]);
    return switch (type) {
      case STANDARD -> new StandardTrip(driver, tripId, fare);
      case POOL -> new PoolTrip(driver, tripId, fare);
    };
  }

  private String requireId(String id, String name) {
    if (id.isBlank()) {
      throw new SettlementException(name + " is blank");
    }
    return id;
  }

  // A negative fare would take money from the driver. Zero is allowed: a waived fare pays nothing.
  private long parseFare(String text) {
    long fare;
    try {
      fare = Long.parseLong(text);
    } catch (NumberFormatException e) {
      throw new SettlementException("Fare is not a whole number of pesewas: " + text, e);
    }
    if (fare < 0) {
      throw new SettlementException("Fare must not be negative: " + text);
    }
    return fare;
  }
}
