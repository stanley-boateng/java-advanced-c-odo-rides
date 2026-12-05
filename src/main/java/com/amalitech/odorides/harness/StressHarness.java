package com.amalitech.odorides.harness;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.settlement.FileLogOpener;
import com.amalitech.odorides.settlement.LogFileSettler;
import com.amalitech.odorides.settlement.Settlement;
import com.amalitech.odorides.settlement.SettlementJob;
import com.amalitech.odorides.trip.TripParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.SortedMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs the settlement job many times and checks every result against the known correct answer:
 * the grand total, pool fares and note count from EXPECTED.txt, and every driver's total from an
 * independent reference. Repetition turns an occasional failure into a measurable rate.
 */
public class StressHarness {

  private static final Duration TIMEOUT = Duration.ofMinutes(1);
  private static final int DETAILED_RUNS = 10;

  private final Path dataDirectory;
  private final AtomicInteger crashedWorkers = new AtomicInteger();
  private final CountingLogOpener opener = new CountingLogOpener(new FileLogOpener());
  private final StressTally tally = new StressTally();
  private Expected expected;
  private SortedMap<String, Long> expectedDriverTotals;

  public StressHarness(Path dataDirectory) {
    this.dataDirectory = dataDirectory;
  }

  public void run(int runs, int threads) throws IOException {
    expected = Expected.read(dataDirectory.resolve("EXPECTED.txt"));
    expectedDriverTotals = new ReferenceTally().driverTotals(dataDirectory);
    Thread.setDefaultUncaughtExceptionHandler((thread, e) -> crashedWorkers.incrementAndGet());
    for (int run = 0; run < runs; run++) {
      RunResult result = settleOnce(threads);
      tally.record(result);
      if (!result.correct() && tally.shown++ < DETAILED_RUNS) {
        System.out.println("run " + run + ": " + result.describe());
      }
    }
    System.out.println("--- " + runs + " runs on " + threads + " threads: " + tally.wrong
        + " wrong, " + tally.crashed + " with a crashed worker, " + tally.failed
        + " failed with an exception, " + tally.correct + " correct");
    System.out.println(
        "--- log readers opened: " + opener.opened() + ", closed: " + opener.closed());
  }

  private RunResult settleOnce(int threads) {
    int crashedBefore = crashedWorkers.get();
    var job = new SettlementJob(
        new LogFileSettler(opener, new TripParser()), dataDirectory, TIMEOUT);
    try {
      Settlement settlement = job.run(threads);
      return new RunResult(settlement, null, crashedWorkers.get() > crashedBefore);
    } catch (SettlementException e) {
      crashedWorkers.addAndGet(workerCrashes(e));
      return new RunResult(null, e, crashedWorkers.get() > crashedBefore);
    }
  }

  // The job reports each worker that threw as an ExecutionException: the first as the cause,
  // any others as suppressed. A timeout or an unreadable directory carries neither.
  private static int workerCrashes(SettlementException failure) {
    int firstWorker = failure.getCause() instanceof ExecutionException ? 1 : 0;
    long otherWorkers = Arrays.stream(failure.getSuppressed())
        .filter(ExecutionException.class::isInstance)
        .count();
    return firstWorker + (int) otherWorkers;
  }

  private record Expected(long grandTotal, long poolFares, int noteCount) {

    static Expected read(Path expectedFile) throws IOException {
      String[] figures = Files.readString(expectedFile).trim().split(",");
      return new Expected(
          Long.parseLong(figures[0]), Long.parseLong(figures[1]), Integer.parseInt(figures[2]));
    }
  }

  private final class RunResult {

    private final Settlement settlement;
    private final SettlementException failure;
    private final boolean crashed;

    RunResult(Settlement settlement, SettlementException failure, boolean crashed) {
      this.settlement = settlement;
      this.failure = failure;
      this.crashed = crashed;
    }

    boolean failed() {
      return failure != null;
    }

    boolean wrong() {
      return failed() || !figuresMatch() || !driverTotalsMatch();
    }

    boolean correct() {
      return !wrong() && !crashed;
    }

    private boolean figuresMatch() {
      return settlement.grandTotal() == expected.grandTotal()
          && settlement.poolFares() == expected.poolFares()
          && settlement.noteCount() == expected.noteCount();
    }

    private boolean driverTotalsMatch() {
      return settlement.driverTotals().equals(expectedDriverTotals);
    }

    String describe() {
      String crashNote = crashed ? ", a worker thread crashed" : "";
      if (failed()) {
        return "failed with an exception: " + failure.getMessage() + crashNote;
      }
      String driverNote = driverTotalsMatch() ? "" : ", driver totals differ";
      return "grand " + settlement.grandTotal() + " (expected " + expected.grandTotal()
          + "), pool fares " + settlement.poolFares() + " (expected " + expected.poolFares()
          + "), pool settlement notes " + settlement.noteCount() + " (expected "
          + expected.noteCount() + ")" + driverNote + crashNote;
    }
  }

  private static final class StressTally {

    private int wrong;
    private int crashed;
    private int failed;
    private int correct;
    private int shown;

    void record(RunResult result) {
      wrong += result.wrong() ? 1 : 0;
      crashed += result.crashed ? 1 : 0;
      failed += result.failed() ? 1 : 0;
      correct += result.correct() ? 1 : 0;
    }
  }
}
