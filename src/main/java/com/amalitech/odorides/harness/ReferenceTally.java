package com.amalitech.odorides.harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * The correct earnings per driver, worked out with a plain single-threaded loop. It deliberately
 * shares no code with the settlement classes it checks, so a bug there cannot hide here too.
 */
public class ReferenceTally {

  private static final long STANDARD_DRIVER_SHARE_PERCENT = 80;
  private static final long POOL_DRIVER_SHARE_PERCENT = 70;
  private static final int FIELD_COUNT = 4;
  private static final int KEEP_TRAILING_EMPTY_FIELDS = -1;

  /**
   * Returns pesewas earned per driver across every log file in {@code dataDirectory}.
   *
   * @throws IllegalArgumentException if a line does not have exactly four fields
   */
  public SortedMap<String, Long> driverTotals(Path dataDirectory) throws IOException {
    SortedMap<String, Long> totals = new TreeMap<>();
    for (Path logFile : logFiles(dataDirectory)) {
      addFile(totals, logFile);
    }
    return totals;
  }

  private void addFile(SortedMap<String, Long> totals, Path logFile) throws IOException {
    List<String> lines = Files.readAllLines(logFile);
    for (int index = 0; index < lines.size(); index++) {
      String[] fields = lines.get(index).split(",", KEEP_TRAILING_EMPTY_FIELDS);
      if (fields.length != FIELD_COUNT) {
        throw new IllegalArgumentException(
            "Expected " + FIELD_COUNT + " fields at line " + (index + 1) + " of " + logFile);
      }
      totals.merge(fields[0], driverShare(fields[2], Long.parseLong(fields[3])), Long::sum);
    }
  }

  // Only regular files hold trips; anything else matching *.log has nothing to add here.
  private List<Path> logFiles(Path dataDirectory) throws IOException {
    try (Stream<Path> entries = Files.list(dataDirectory)) {
      return entries
          .filter(path -> path.getFileName().toString().endsWith(".log"))
          .filter(Files::isRegularFile)
          .sorted()
          .toList();
    }
  }

  private long driverShare(String tripType, long fare) {
    return switch (tripType) {
      case "STANDARD" -> fare * STANDARD_DRIVER_SHARE_PERCENT / 100;
      case "POOL" -> fare * POOL_DRIVER_SHARE_PERCENT / 100;
      default -> throw new IllegalArgumentException(
          "Reference tally has no rule for trip type " + tripType);
    };
  }
}
