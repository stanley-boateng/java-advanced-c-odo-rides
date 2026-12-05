package com.amalitech.odorides.app;

import com.amalitech.odorides.harness.DataGenerator;
import com.amalitech.odorides.harness.StressHarness;
import com.amalitech.odorides.settlement.FileLogOpener;
import com.amalitech.odorides.settlement.LogFileSettler;
import com.amalitech.odorides.settlement.SettlementJob;
import com.amalitech.odorides.settlement.SettlementReport;
import com.amalitech.odorides.trip.TripParser;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Odo Rides daily driver settlement. {@code run} settles the day's logs in {@code data/} and
 * prints what each driver earned; {@code stress [runs] [threads]} checks the job many times
 * against the known answer; {@code generate} rewrites the sample data.
 */
public final class BatchTally {

  private static final Path DATA_DIRECTORY = Path.of("data");
  private static final int RUN_THREADS = 8;
  private static final Duration RUN_TIMEOUT = Duration.ofMinutes(1);
  private static final int DEFAULT_STRESS_RUNS = 200;
  private static final int DEFAULT_STRESS_THREADS = 16;

  private final Path dataDirectory;
  private final PrintStream out;

  BatchTally(Path dataDirectory, PrintStream out) {
    this.dataDirectory = dataDirectory;
    this.out = out;
  }

  public static void main(String[] args) throws IOException {
    new BatchTally(DATA_DIRECTORY, System.out).execute(args);
  }

  void execute(String[] args) throws IOException {
    String command = args.length > 0 ? args[0] : "run";
    switch (command) {
      case "run" -> settleDay();
      case "generate" -> new DataGenerator(dataDirectory, out).generate();
      case "stress" -> new StressHarness(dataDirectory, out).run(
          countArgument(args, 1, DEFAULT_STRESS_RUNS),
          countArgument(args, 2, DEFAULT_STRESS_THREADS));
      default -> throw new IllegalArgumentException(
          "Unknown command " + command + "; use run, stress [runs] [threads] or generate");
    }
  }

  private void settleDay() {
    var job = new SettlementJob(
        new LogFileSettler(new FileLogOpener(), new TripParser()), dataDirectory, RUN_TIMEOUT);
    new SettlementReport(out).print(job.run(RUN_THREADS));
  }

  private static int countArgument(String[] args, int index, int defaultValue) {
    if (args.length <= index) {
      return defaultValue;
    }
    int count = parseCount(args[index]);
    if (count < 1) {
      throw new IllegalArgumentException(invalidCountMessage(args[index]));
    }
    return count;
  }

  private static int parseCount(String text) {
    try {
      return Integer.parseInt(text);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(invalidCountMessage(text), e);
    }
  }

  private static String invalidCountMessage(String text) {
    return "Expected a whole number of at least 1, was " + text;
  }
}
