package com.amalitech.odorides.harness;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Writes the sample trip logs and the expected answer. The random seed and the order of draws are
 * unchanged from the original job, so it regenerates exactly the data in {@code data/}.
 */
public class DataGenerator {

  private static final int FILES = 150;
  private static final int RECORDS_PER_FILE = 60;
  private static final long SEED = 42;
  private static final int DRIVERS = 12;
  private static final int MIN_FARE = 1500;
  private static final int FARE_RANGE = 6000;
  private static final int POOL_ONE_IN = 14;
  private static final int FIRST_HOUR = 6;
  private static final int HOURS = 15;
  private static final long STANDARD_DRIVER_SHARE_PERCENT = 80;
  private static final long POOL_DRIVER_SHARE_PERCENT = 70;

  private final Path dataDirectory;
  private final PrintStream out;
  private final Random random = new Random(SEED);
  private final Set<String> expectedNotes = new HashSet<>();
  private long expectedGrandTotal;
  private long expectedPoolFares;

  public DataGenerator(Path dataDirectory, PrintStream out) {
    this.dataDirectory = dataDirectory;
    this.out = out;
  }

  /** Replaces every log in the data directory and rewrites EXPECTED.txt. */
  public void generate() throws IOException {
    Files.createDirectories(dataDirectory);
    deleteExistingLogs();
    for (int file = 0; file < FILES; file++) {
      int hour = file % HOURS + FIRST_HOUR;
      String fileName = String.format("trips_%03d_h%02d.log", file + 1, hour);
      Files.writeString(dataDirectory.resolve(fileName), generateLog(file));
    }
    Files.writeString(dataDirectory.resolve("EXPECTED.txt"),
        expectedGrandTotal + "," + expectedPoolFares + "," + expectedNotes.size() + "\n");
    out.println("Generated " + FILES + " files. Expected: grand total " + expectedGrandTotal
        + ", pool fares " + expectedPoolFares + ", " + expectedNotes.size()
        + " pool settlement notes.");
  }

  private void deleteExistingLogs() throws IOException {
    try (DirectoryStream<Path> logs = Files.newDirectoryStream(dataDirectory, "*.log")) {
      for (Path log : logs) {
        Files.delete(log);
      }
    }
  }

  private String generateLog(int file) {
    StringBuilder log = new StringBuilder();
    for (int record = 0; record < RECORDS_PER_FILE; record++) {
      String driver = String.format("DRIVER_%02d", random.nextInt(DRIVERS) + 1);
      String trip = String.format("T%03d-%02d", file + 1, record + 1);
      long fare = MIN_FARE + random.nextInt(FARE_RANGE);
      log.append(generateRecord(driver, trip, fare));
    }
    return log.toString();
  }

  private String generateRecord(String driver, String trip, long fare) {
    if (random.nextInt(POOL_ONE_IN) == 0) {
      expectedGrandTotal += fare * POOL_DRIVER_SHARE_PERCENT / 100;
      expectedPoolFares += fare;
      expectedNotes.add(
          "Pool trip " + trip + " for " + driver + ": fare " + fare + ", driver share 70%");
      return driver + "," + trip + ",POOL," + fare + "\n";
    }
    expectedGrandTotal += fare * STANDARD_DRIVER_SHARE_PERCENT / 100;
    return driver + "," + trip + ",STANDARD," + fare + "\n";
  }
}
