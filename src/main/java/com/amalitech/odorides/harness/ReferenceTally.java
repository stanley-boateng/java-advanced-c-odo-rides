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

  /** Returns pesewas earned per driver across every log file in {@code dataDirectory}. */
  public SortedMap<String, Long> driverTotals(Path dataDirectory) throws IOException {
    SortedMap<String, Long> totals = new TreeMap<>();
    for (Path logFile : logFiles(dataDirectory)) {
      for (String line : Files.readAllLines(logFile)) {
        String[] fields = line.split(",");
        totals.merge(fields[0], driverShare(fields[2], Long.parseLong(fields[3])), Long::sum);
      }
    }
    return totals;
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
