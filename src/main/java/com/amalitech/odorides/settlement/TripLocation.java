package com.amalitech.odorides.settlement;

import java.nio.file.Path;

/**
 * Where a trip was read from, so a problem with the trip can be traced to its line.
 *
 * @param logFile the trip log
 * @param line the line number in {@code logFile}, counted from 1
 */
public record TripLocation(Path logFile, int line) {

  @Override
  public String toString() {
    return "line " + line + " of " + logFile;
  }
}
