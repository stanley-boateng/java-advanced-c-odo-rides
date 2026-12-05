package com.amalitech.odorides.settlement;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.trip.Trip;
import com.amalitech.odorides.trip.TripParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Settles one trip log on the calling thread. The reader is always closed, and any failure stops
 * settlement of the file with a message naming it, so a file is never partly or silently skipped.
 */
public class LogFileSettler {

  private final LogOpener opener;
  private final TripParser parser;

  public LogFileSettler(LogOpener opener, TripParser parser) {
    this.opener = opener;
    this.parser = parser;
  }

  /** Returns the tally of every trip in {@code logFile}. */
  public FileTally settle(Path logFile) {
    try (BufferedReader reader = opener.open(logFile)) {
      return FileTally.of(readTrips(reader, logFile), logFile);
    } catch (IOException e) {
      throw new SettlementException("Could not read trip log " + logFile, e);
    }
  }

  private List<Trip> readTrips(BufferedReader reader, Path logFile) throws IOException {
    List<Trip> trips = new ArrayList<>();
    int lineNumber = 0;
    String line;
    while ((line = reader.readLine()) != null) {
      lineNumber++;
      trips.add(parseLine(line, lineNumber, logFile));
    }
    return trips;
  }

  private Trip parseLine(String line, int lineNumber, Path logFile) {
    try {
      return parser.parse(line);
    } catch (SettlementException e) {
      throw new SettlementException(
          "Could not settle line " + lineNumber + " of " + logFile, e);
    }
  }
}
