package com.amalitech.odorides.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataGeneratorTest {

  // Grand total, pool fares and note count of the shipped day, as in data/EXPECTED.txt.
  private static final String SHIPPED_ANSWER = "31961066,2916834,662\n";

  @TempDir
  Path dataDirectory;

  @Test
  void generate_WritesShippedAnswer_WhenCalledTwice() throws IOException {
    var sut = new DataGenerator(dataDirectory, new PrintStream(OutputStream.nullOutputStream()));
    sut.generate();

    sut.generate();

    assertEquals(SHIPPED_ANSWER, Files.readString(dataDirectory.resolve("EXPECTED.txt")));
  }
}
