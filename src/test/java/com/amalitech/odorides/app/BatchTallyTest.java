package com.amalitech.odorides.app;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.harness.DataGenerator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BatchTallyTest {

  private static final Path SHIPPED_DATA = Path.of("data");
  // Grand total, pool fares and note count of the shipped day, as in data/EXPECTED.txt.
  private static final String SHIPPED_ANSWER = "31961066,2916834,662\n";

  private final PrintStream originalOut = System.out;

  @TempDir
  Path dataDirectory;

  @AfterEach
  void restoreStandardOut() {
    System.setOut(originalOut);
  }

  @Test
  void main_SettlesShippedDay_WhenNoCommandGiven() throws IOException {
    String[] expected = Files.readString(SHIPPED_DATA.resolve("EXPECTED.txt")).trim().split(",");
    var output = new ByteArrayOutputStream();
    System.setOut(new PrintStream(output, true, UTF_8));

    BatchTally.main(new String[0]);

    String result = output.toString(UTF_8);
    assertAll(
        () -> assertTrue(result.startsWith("Earnings per driver (pesewas):")),
        () -> assertTrue(result.contains(
            "Pool fares collected: " + expected[1] + " (" + expected[2] + " pool trips)")),
        () -> assertTrue(result.contains("Total paid to drivers: " + expected[0])));
  }

  @Test
  void execute_WritesShippedSampleData_OnGenerate() throws IOException {
    var sut = new BatchTally(dataDirectory, new PrintStream(OutputStream.nullOutputStream()));

    sut.execute(new String[] {"generate"});

    assertEquals(SHIPPED_ANSWER, Files.readString(dataDirectory.resolve("EXPECTED.txt")));
  }

  @Test
  void execute_ReportsEveryRunCorrect_OnStressWithRunCountOnly() throws IOException {
    var discard = new PrintStream(OutputStream.nullOutputStream());
    new DataGenerator(dataDirectory, discard).generate();
    var output = new ByteArrayOutputStream();
    var sut = new BatchTally(dataDirectory, new PrintStream(output, true, UTF_8));

    sut.execute(new String[] {"stress", "2"});

    assertTrue(output.toString(UTF_8).contains("--- 2 runs on 16 threads: 0 wrong, "
        + "0 with a crashed worker, 0 failed with an exception, 2 correct"));
  }

  @Test
  void execute_RejectsUnknownCommand() {
    var sut = new BatchTally(dataDirectory, new PrintStream(OutputStream.nullOutputStream()));

    var result = assertThrows(
        IllegalArgumentException.class, () -> sut.execute(new String[] {"bogus"}));

    assertEquals(
        "Unknown command bogus; use run, stress [runs] [threads] or generate",
        result.getMessage());
  }

  @Test
  void execute_RejectsRunCount_WhenNotANumber() {
    var sut = new BatchTally(dataDirectory, new PrintStream(OutputStream.nullOutputStream()));

    var result = assertThrows(
        IllegalArgumentException.class, () -> sut.execute(new String[] {"stress", "x"}));

    assertAll(
        () -> assertEquals("Expected a whole number of at least 1, was x", result.getMessage()),
        () -> assertInstanceOf(NumberFormatException.class, result.getCause()));
  }

  @Test
  void execute_RejectsThreadCount_WhenBelowOne() {
    var sut = new BatchTally(dataDirectory, new PrintStream(OutputStream.nullOutputStream()));

    var result = assertThrows(
        IllegalArgumentException.class, () -> sut.execute(new String[] {"stress", "5", "0"}));

    assertEquals("Expected a whole number of at least 1, was 0", result.getMessage());
  }
}
