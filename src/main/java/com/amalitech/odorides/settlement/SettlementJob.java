package com.amalitech.odorides.settlement;

import com.amalitech.odorides.SettlementException;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Settles the day's logs in parallel. Each file is settled into its own immutable
 * {@link FileTally} and the tallies are merged only after every worker has finished, so no
 * mutable state is shared between threads. Any failed file, or a missed deadline, fails the
 * whole run: no totals are produced from a partial day.
 */
public class SettlementJob {

  private static final String LOG_FILE_PATTERN = "*.log";

  private final LogFileSettler settler;
  private final Path dataDirectory;
  private final Duration timeout;

  public SettlementJob(LogFileSettler settler, Path dataDirectory, Duration timeout) {
    this.settler = settler;
    this.dataDirectory = dataDirectory;
    this.timeout = timeout;
  }

  /** Settles every log in the data directory using a pool of {@code threads} workers. */
  public Settlement run(int threads) {
    if (threads < 1) {
      throw new IllegalArgumentException("Thread count must be at least 1, was " + threads);
    }
    List<Path> logFiles = listLogFiles();
    List<Future<FileTally>> results = settleInParallel(logFiles, threads);
    return Settlement.from(mergeResults(logFiles, results));
  }

  private List<Path> listLogFiles() {
    List<Path> logFiles = new ArrayList<>();
    try (DirectoryStream<Path> entries =
        Files.newDirectoryStream(dataDirectory, LOG_FILE_PATTERN)) {
      entries.forEach(logFiles::add);
    } catch (IOException e) {
      throw new SettlementException("Could not list trip logs in " + dataDirectory, e);
    }
    if (logFiles.isEmpty()) {
      throw new SettlementException("No trip logs found in " + dataDirectory);
    }
    logFiles.sort(Comparator.naturalOrder());
    return logFiles;
  }

  // A fixed pool rather than virtual threads: the thread count is what the stress harness varies.
  private List<Future<FileTally>> settleInParallel(List<Path> logFiles, int threads) {
    List<Callable<FileTally>> tasks = logFiles.stream()
        .<Callable<FileTally>>map(logFile -> () -> settler.settle(logFile))
        .toList();
    try (ExecutorService workers = Executors.newFixedThreadPool(threads)) {
      return workers.invokeAll(tasks, timeout.toNanos(), TimeUnit.NANOSECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new SettlementException("Settlement interrupted", e);
    }
  }

  private FileTally mergeResults(List<Path> logFiles, List<Future<FileTally>> results) {
    List<FileTally> tallies = new ArrayList<>();
    SettlementException failure = null;
    boolean timedOut = false;
    for (int i = 0; i < results.size(); i++) {
      Future<FileTally> result = results.get(i);
      switch (result.state()) {
        case SUCCESS -> tallies.add(result.resultNow());
        case FAILED -> failure = recordFailure(failure, logFiles.get(i), result.exceptionNow());
        // invokeAll cancels every task still running at the deadline, so neither success nor
        // failure means the run timed out.
        default -> timedOut = true;
      }
    }
    if (timedOut) {
      throw timeoutWithEarlierFailures(failure);
    }
    if (failure != null) {
      throw failure;
    }
    return FileTally.mergeAll(tallies);
  }

  // Files that failed before the deadline still need fixing, so their failures travel with it.
  private SettlementException timeoutWithEarlierFailures(SettlementException failure) {
    var timeoutFailure = new SettlementException("Settlement timed out after " + timeout);
    if (failure != null) {
      timeoutFailure.addSuppressed(failure.getCause());
      Arrays.stream(failure.getSuppressed()).forEach(timeoutFailure::addSuppressed);
    }
    return timeoutFailure;
  }

  // Worker failures are wrapped as ExecutionException, the type Future.get() reports them as,
  // so callers can tell a crashed worker from a timeout or an unreadable directory.
  private SettlementException recordFailure(
      SettlementException failure, Path logFile, Throwable workerFailure) {
    var executionFailure = new ExecutionException(
        "Worker failed while settling " + logFile, workerFailure);
    if (failure == null) {
      return new SettlementException("Could not settle " + logFile, executionFailure);
    }
    failure.addSuppressed(executionFailure);
    return failure;
  }
}
