package com.amalitech.odorides.trip;

import com.amalitech.odorides.SettlementException;

/**
 * The trip type codes that may appear in a log. Adding a code here fails compilation until
 * {@link TripParser} creates a trip for it.
 */
public enum TripType {
  STANDARD,
  POOL;

  /** Returns the type for a log code, or fails if the code is not a known trip type. */
  public static TripType fromCode(String code) {
    try {
      return valueOf(code);
    } catch (IllegalArgumentException e) {
      throw new SettlementException("Unknown trip type: " + code, e);
    }
  }
}
