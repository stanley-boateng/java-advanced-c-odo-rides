package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileLogOpenerTest {

  @TempDir
  Path tempDirectory;

  @Test
  void open_ReadsFileContents() throws IOException {
    Path logFile = Files.writeString(tempDirectory.resolve("trips.log"), "D1,T1,STANDARD,1000\n");
    var sut = new FileLogOpener();

    String result;
    try (BufferedReader reader = sut.open(logFile)) {
      result = reader.readLine();
    }

    assertEquals("D1,T1,STANDARD,1000", result);
  }
}
