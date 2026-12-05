package com.amalitech.odorides.harness;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.settlement.FileLogOpener;
import com.amalitech.odorides.settlement.LogFileSettler;
import com.amalitech.odorides.settlement.Settlement;
import com.amalitech.odorides.settlement.SettlementJob;
import com.amalitech.odorides.trip.TripParser;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.SortedMap;
import java.util.concurrent.ExecutionException;

/**
 * Runs the settlement job many times and checks every result against the known correct answer:
 * the grand total, pool fares and note count from EXPECTED.txt, and every driver's total from an
 * independent reference. Repetition turns an occasional failure into a measurable rate.
 */
public class StressHarness {

  private static final Duration TIMEOUT = Duration.ofMinutes(1);
  private static final int DETAILED_RUNS = 10;

  private final Path dataDirectory;
  private final PrintStream out;

  public StressHarness(Path dataDirectory, PrintStream out) {
    this.dataDirectory = dataDirectory;
    this.out = out;
  }

  /** Settles the data directory {@code runs} times on {@code threads} workers and reports. */
  public void run(int runs, int threads) throws IOException {
    if (threads < 1) {
      throw new IllegalArgumentException("Thread count must be at least 1, was " + threads);
    }
    KnownAnswer answer = KnownAnswer.load(dataDirectory);
    var opener = new CountingLogOpener(new FileLogOpener());
    var job = new SettlementJob(
        new LogFileSettler(opener, new TripParser()), dataDirectory, TIMEOUT);
    var tally = new StressTally();
    for (int run = 0; run < runs; run++) {
      RunResult result = settleOnce(job, threads);
      tally.record(result, answer);
      if (!result.correct(answer) && tally.takeDetailedReport()) {
        out.println("run " + run + ": " + result.describe(answer));
      }
    }
    out.println(tally.summary(runs, threads));
    out.println("--- log readers opened: " + opener.opened() + ", closed: " + opener.closed());
  }

  private static RunResult settleOnce(SettlementJob job, int threads) {
    try {
      return new RunResult(job.run(threads), null);
    } catch (SettlementException e) {
      return new RunResult(null, e);
    }
  }

  private record KnownAnswer(
      long grandTotal, long poolFares, int noteCount, SortedMap<String, Long> driverTotals) {

    static KnownAnswer load(Path dataDirectory) throws IOException {
      String[] figures =
          Files.readString(dataDirectory.resolve("EXPECTED.txt")).trim().split(",");
      return new KnownAnswer(
          Long.parseLong(figures[0]),
          Long.parseLong(figures[1]),
          Integer.parseInt(figures[2]),
          new ReferenceTally().driverTotals(dataDirectory));
    }

    boolean figuresMatch(Settlement settlement) {
      return settlement.grandTotal() == grandTotal
          && settlement.poolFares() == poolFares
          && settlement.noteCount() == noteCount;
    }

    boolean driverTotalsMatch(Settlement settlement) {
      return settlement.driverTotals().equals(driverTotals);
    }
  }

  /** One run's outcome: a settlement, or the failure that stopped it. */
  private record RunResult(Settlement settlement, SettlementException failure) {

    boolean failed() {
      return failure != null;
    }

    boolean crashed() {
      return failed() && workerCrashes(failure) > 0;
    }

    boolean wrong(KnownAnswer answer) {
      return failed() || !answer.figuresMatch(settlement) || !answer.driverTotalsMatch(settlement);
    }

    boolean correct(KnownAnswer answer) {
      return !wrong(answer) && !crashed();
    }

    String describe(KnownAnswer answer) {
      String crashNote = crashed() ? ", a worker thread crashed" : "";
      if (failed()) {
        return "failed with an exception: " + failure.getMessage() + crashNote;
      }
      String driverNote = answer.driverTotalsMatch(settlement) ? "" : ", driver totals differ";
      return "grand " + settlement.grandTotal() + " (expected " + answer.grandTotal()
          + "), pool fares " + settlement.poolFares() + " (expected " + answer.poolFares()
          + "), pool settlement notes " + settlement.noteCount() + " (expected "
          + answer.noteCount() + ")" + driverNote + crashNote;
    }

    // Workers run as futures, so a crash reaches the job, never an uncaught-exception handler.
    // The job reports each worker that threw as an ExecutionException: the first as the cause,
    // any others as suppressed. An unreadable directory carries neither; a timeout carries
    // only the failures of workers that threw before the deadline, as suppressed.
    private static int workerCrashes(SettlementException failure) {
      int firstWorker = failure.getCause() instanceof ExecutionException ? 1 : 0;
      long otherWorkers = Arrays.stream(failure.getSuppressed())
          .filter(ExecutionException.class::isInstance)
          .count();
      return firstWorker + (int) otherWorkers;
    }
  }

  private static final class StressTally {

    private int wrong;
    private int crashed;
    private int failed;
    private int correct;
    private int detailedReports;

    void record(RunResult result, KnownAnswer answer) {
      wrong += result.wrong(answer) ? 1 : 0;
      crashed += result.crashed() ? 1 : 0;
      failed += result.failed() ? 1 : 0;
      correct += result.correct(answer) ? 1 : 0;
    }

    /** Returns whether another failed run may be printed in detail, and counts it if so. */
    boolean takeDetailedReport() {
      if (detailedReports == DETAILED_RUNS) {
        return false;
      }
      detailedReports++;
      return true;
    }

    String summary(int runs, int threads) {
      return "--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, " + crashed
          + " with a crashed worker, " + failed + " failed with an exception, " + correct
          + " correct";
    }
  }
}
