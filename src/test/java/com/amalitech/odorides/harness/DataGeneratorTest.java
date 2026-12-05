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

  private static final Path SHIPPED_DATA = Path.of("data");

  @TempDir
  Path dataDirectory;

  @Test
  void generate_WritesShippedAnswer_WhenCalledTwice() throws IOException {
    var sut = new DataGenerator(dataDirectory, new PrintStream(OutputStream.nullOutputStream()));
    sut.generate();

    sut.generate();

    assertEquals(
        Files.readString(SHIPPED_DATA.resolve("EXPECTED.txt")),
        Files.readString(dataDirectory.resolve("EXPECTED.txt")));
  }
}
