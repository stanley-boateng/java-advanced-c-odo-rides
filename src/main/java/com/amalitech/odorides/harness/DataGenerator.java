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

  public DataGenerator(Path dataDirectory, PrintStream out) {
    this.dataDirectory = dataDirectory;
    this.out = out;
  }

  /** Replaces every log in the data directory and rewrites EXPECTED.txt. Safe to call again. */
  public void generate() throws IOException {
    Files.createDirectories(dataDirectory);
    deleteExistingLogs();
    var day = new GeneratedDay();
    for (int file = 0; file < FILES; file++) {
      int hour = file % HOURS + FIRST_HOUR;
      String fileName = String.format("trips_%03d_h%02d.log", file + 1, hour);
      Files.writeString(dataDirectory.resolve(fileName), day.logContents(file));
    }
    Files.writeString(dataDirectory.resolve("EXPECTED.txt"),
        day.grandTotal + "," + day.poolFares + "," + day.notes.size() + "\n");
    out.println("Generated " + FILES + " files. Expected: grand total " + day.grandTotal
        + ", pool fares " + day.poolFares + ", " + day.notes.size()
        + " pool settlement notes.");
  }

  private void deleteExistingLogs() throws IOException {
    try (DirectoryStream<Path> logs = Files.newDirectoryStream(dataDirectory, "*.log")) {
      for (Path log : logs) {
        Files.delete(log);
      }
    }
  }

  /** One generated day: the seeded draws and the expected answer they add up to. */
  private static final class GeneratedDay {

    private final Random random = new Random(SEED);
    private final Set<String> notes = new HashSet<>();
    private long grandTotal;
    private long poolFares;

    String logContents(int file) {
      StringBuilder contents = new StringBuilder();
      for (int record = 0; record < RECORDS_PER_FILE; record++) {
        String driver = String.format("DRIVER_%02d", random.nextInt(DRIVERS) + 1);
        String trip = String.format("T%03d-%02d", file + 1, record + 1);
        long fare = MIN_FARE + random.nextInt(FARE_RANGE);
        contents.append(record(driver, trip, fare));
      }
      return contents.toString();
    }

    private String record(String driver, String trip, long fare) {
      if (random.nextInt(POOL_ONE_IN) == 0) {
        grandTotal += fare * POOL_DRIVER_SHARE_PERCENT / 100;
        poolFares += fare;
        notes.add("Pool trip " + trip + " for " + driver + ": fare " + fare
            + ", driver share " + POOL_DRIVER_SHARE_PERCENT + "%");
        return driver + "," + trip + ",POOL," + fare + "\n";
      }
      grandTotal += fare * STANDARD_DRIVER_SHARE_PERCENT / 100;
      return driver + "," + trip + ",STANDARD," + fare + "\n";
    }
  }
}
