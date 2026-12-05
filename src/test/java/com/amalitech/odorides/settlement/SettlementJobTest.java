package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.trip.Trip;
import com.amalitech.odorides.trip.TripParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SettlementJobTest {

  private static final Duration GENEROUS_TIMEOUT = Duration.ofSeconds(30);
  private static final String VALID_LINE = "D1,T1,STANDARD,1000\n";
  // Long enough for a slow CI machine; a passing run stops waiting as soon as both have started.
  private static final Duration PARTNER_WAIT = Duration.ofSeconds(10);
  private static final int GENERATED_FILES = 40;
  private static final long SEED = 7;
  private static final int TRIPS_PER_FILE = 60;
  private static final int POOL_ONE_IN = 14;
  private static final int DRIVERS = 12;
  private static final int MIN_FARE = 1500;
  private static final int FARE_RANGE = 6000;

  @TempDir
  Path dataDirectory;

  @ParameterizedTest
  @ValueSource(ints = {1, 4, 16})
  void run_MatchesSequentialTotals_AtAnyThreadCount(int threads) throws IOException {
    List<String> lines = writeGeneratedLogs(GENERATED_FILES);
    Settlement expected = settleSequentially(lines);
    var sut = new SettlementJob(realSettler(), dataDirectory, GENEROUS_TIMEOUT);

    Settlement result = sut.run(threads);

    assertEquals(expected, result);
  }

  @Test
  void run_SettlesFilesConcurrently() throws IOException {
    writeLog("trips_001.log", VALID_LINE);
    writeLog("trips_002.log", VALID_LINE);
    var bothStarted = new CountDownLatch(2);
    var sut = new SettlementJob(
        settlerWith(new WaitForEachOtherOpener(bothStarted)), dataDirectory, GENEROUS_TIMEOUT);

    Settlement result = sut.run(2);

    assertEquals(Map.of("D1", 1600L), result.driverTotals());
  }

  @Test
  void run_FailsNamingFile_WhenWorkerFails() throws IOException {
    writeLog("trips_001.log", VALID_LINE);
    writeLog("trips_002.log", "D1,T2,DELIVERY,1000\n");
    var sut = new SettlementJob(realSettler(), dataDirectory, GENEROUS_TIMEOUT);

    var result = assertThrows(SettlementException.class, () -> sut.run(2));

    assertAll(
        () -> assertTrue(result.getMessage().contains("trips_002.log")),
        () -> assertInstanceOf(ExecutionException.class, result.getCause()));
  }

  @Test
  void run_KeepsEveryWorkerFailure() throws IOException {
    writeLog("trips_001.log", "D1,T1,DELIVERY,1000\n");
    writeLog("trips_002.log", "D1,T2,DELIVERY,1000\n");
    var sut = new SettlementJob(realSettler(), dataDirectory, GENEROUS_TIMEOUT);

    var result = assertThrows(SettlementException.class, () -> sut.run(2));

    assertAll(
        () -> assertEquals(1, result.getSuppressed().length),
        () -> assertInstanceOf(ExecutionException.class, result.getSuppressed()[0]));
  }

  @Test
  void run_FailsNamingBothLogs_WhenTripIdInTwoLogs() throws IOException {
    writeLog("trips_001.log", VALID_LINE);
    writeLog("trips_002.log", "D2,T5,STANDARD,2000\nD3,T1,POOL,3000\n");
    var sut = new SettlementJob(realSettler(), dataDirectory, GENEROUS_TIMEOUT);

    var result = assertThrows(SettlementException.class, () -> sut.run(2));

    assertEquals(
        "Trip T1 appears twice: line 1 of " + dataDirectory.resolve("trips_001.log")
            + " and line 2 of " + dataDirectory.resolve("trips_002.log"),
        result.getMessage());
  }

  @Test
  void run_FailsAfterTimeout() throws IOException {
    writeLog("trips_001.log", VALID_LINE);
    var sut = new SettlementJob(
        settlerWith(new SlowOpener(Duration.ofSeconds(2))), dataDirectory, Duration.ofMillis(200));

    var result = assertThrows(SettlementException.class, () -> sut.run(1));

    assertTrue(result.getMessage().contains("timed out"));
  }

  @Test
  void run_KeepsEarlierWorkerFailure_WhenLaterFileTimesOut() throws IOException {
    writeLog("trips_001.log", VALID_LINE);
    writeLog("trips_002.log", VALID_LINE);
    var opener = new BadThenSlowOpener("trips_002.log", Duration.ofSeconds(2));
    var sut = new SettlementJob(settlerWith(opener), dataDirectory, Duration.ofMillis(200));

    var result = assertThrows(SettlementException.class, () -> sut.run(2));

    assertAll(
        () -> assertTrue(result.getMessage().contains("timed out")),
        () -> assertEquals(1, result.getSuppressed().length),
        () -> assertInstanceOf(ExecutionException.class, result.getSuppressed()[0]));
  }

  @Test
  void run_Fails_WhenNoLogFiles() {
    var sut = new SettlementJob(realSettler(), dataDirectory, GENEROUS_TIMEOUT);

    var result = assertThrows(SettlementException.class, () -> sut.run(2));

    assertTrue(result.getMessage().contains("No trip logs found"));
  }

  @Test
  void run_Fails_WhenDirectoryMissing() {
    var sut = new SettlementJob(
        realSettler(), dataDirectory.resolve("missing"), GENEROUS_TIMEOUT);

    var result = assertThrows(SettlementException.class, () -> sut.run(2));

    assertInstanceOf(IOException.class, result.getCause());
  }

  @Test
  void run_RejectsThreadCountBelowOne() {
    var sut = new SettlementJob(realSettler(), dataDirectory, GENEROUS_TIMEOUT);

    var result = assertThrows(IllegalArgumentException.class, () -> sut.run(0));

    assertTrue(result.getMessage().contains("at least 1"));
  }

  @Test
  void run_FailsAndKeepsInterruptFlag_WhenInterrupted() throws IOException {
    writeLog("trips_001.log", VALID_LINE);
    var sut = new SettlementJob(
        settlerWith(new SlowOpener(Duration.ofSeconds(1))), dataDirectory, GENEROUS_TIMEOUT);
    Thread.currentThread().interrupt();

    assertThrows(SettlementException.class, () -> sut.run(1));

    assertTrue(Thread.interrupted());
  }

  private LogFileSettler realSettler() {
    return settlerWith(new FileLogOpener());
  }

  private LogFileSettler settlerWith(LogOpener opener) {
    return new LogFileSettler(opener, new TripParser());
  }

  private void writeLog(String fileName, String contents) throws IOException {
    Files.writeString(dataDirectory.resolve(fileName), contents);
  }

  private List<String> writeGeneratedLogs(int fileCount) throws IOException {
    var random = new Random(SEED);
    List<String> allLines = new ArrayList<>();
    for (int file = 1; file <= fileCount; file++) {
      StringBuilder contents = new StringBuilder();
      for (int trip = 1; trip <= TRIPS_PER_FILE; trip++) {
        String type = random.nextInt(POOL_ONE_IN) == 0 ? "POOL" : "STANDARD";
        String line = String.format("DRIVER_%02d,T%03d-%02d,%s,%d",
            random.nextInt(DRIVERS) + 1, file, trip, type, MIN_FARE + random.nextInt(FARE_RANGE));
        allLines.add(line);
        contents.append(line).append('\n');
      }
      writeLog(String.format("trips_%03d.log", file), contents.toString());
    }
    return allLines;
  }

  private Settlement settleSequentially(List<String> lines) {
    var parser = new TripParser();
    List<Trip> trips = lines.stream().map(parser::parse).toList();
    return Settlement.from(FileTally.of(trips, Path.of("all_trips.log")));
  }

  private static BufferedReader logWithOneTripNamedAfter(Path logFile) {
    String line = "D1," + logFile.getFileName() + ",STANDARD,1000\n";
    return new BufferedReader(new StringReader(line));
  }

  private record WaitForEachOtherOpener(CountDownLatch bothStarted) implements LogOpener {

    @Override
    public BufferedReader open(Path logFile) throws IOException {
      bothStarted.countDown();
      try {
        if (!bothStarted.await(PARTNER_WAIT.toMillis(), TimeUnit.MILLISECONDS)) {
          throw new IOException("The other file was not being settled at the same time");
        }
      } catch (InterruptedException e) {
        throw new InterruptedIOException("Interrupted while waiting for the other file");
      }
      return logWithOneTripNamedAfter(logFile);
    }
  }

  private record SlowOpener(Duration delay) implements LogOpener {

    @Override
    public BufferedReader open(Path logFile) throws IOException {
      try {
        Thread.sleep(delay);
      } catch (InterruptedException e) {
        throw new InterruptedIOException("Interrupted while opening " + logFile);
      }
      return logWithOneTripNamedAfter(logFile);
    }
  }

  private record BadThenSlowOpener(String slowFileName, Duration delay) implements LogOpener {

    @Override
    public BufferedReader open(Path logFile) throws IOException {
      if (!logFile.getFileName().toString().equals(slowFileName)) {
        return new BufferedReader(new StringReader("D1,T9,DELIVERY,1000\n"));
      }
      return new SlowOpener(delay).open(logFile);
    }
  }
}
