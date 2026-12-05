package com.amalitech.odorides.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReferenceTallyTest {

  @TempDir
  Path dataDirectory;

  @Test
  void driverTotals_Throws_WhenLineHasMissingField() throws IOException {
    Path logFile = dataDirectory.resolve("trips_001_h06.log");
    Files.writeString(logFile, "DRIVER_01,T1,STANDARD,100\nDRIVER_01,T2,STANDARD\n");
    var sut = new ReferenceTally();

    var result = assertThrows(
        IllegalArgumentException.class, () -> sut.driverTotals(dataDirectory));

    assertEquals("Expected 4 fields at line 2 of " + logFile, result.getMessage());
  }
}
