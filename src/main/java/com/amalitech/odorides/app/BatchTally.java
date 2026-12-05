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
      case "generate" -> new DataGenerator(dataDirectory, out).generate();
      case "stress" -> new StressHarness(dataDirectory, out).run(
          intArgument(args, 1, DEFAULT_STRESS_RUNS), intArgument(args, 2, DEFAULT_STRESS_THREADS));
      default -> settleDay();
    }
  }

  private void settleDay() {
    var job = new SettlementJob(
        new LogFileSettler(new FileLogOpener(), new TripParser()), dataDirectory, RUN_TIMEOUT);
    new SettlementReport(out).print(job.run(RUN_THREADS));
  }

  private static int intArgument(String[] args, int index, int defaultValue) {
    return args.length > index ? Integer.parseInt(args[index]) : defaultValue;
  }
}
