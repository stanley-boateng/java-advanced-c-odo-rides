package com.amalitech.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.SettlementException;
import com.amalitech.odorides.trip.TripParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LogFileSettlerTest {

  private static final Path LOG_FILE = Path.of("trips_001.log");

  @Test
  void settle_TotalsEveryLine() {
    var sut = new LogFileSettler(
        new FakeLogOpener("D1,T1,STANDARD,1000\nD2,T2,STANDARD,2000\nD1,T3,POOL,3000\n"),
        new TripParser());

    FileTally result = sut.settle(LOG_FILE);

    assertEquals(
        new FileTally(Map.of("D1", 2900L, "D2", 1600L), 3000,
            Set.of("Pool trip T3 for D1: fare 3000, driver share 70%"),
            Map.of("T1", new TripLocation(LOG_FILE, 1), "T2", new TripLocation(LOG_FILE, 2),
                "T3", new TripLocation(LOG_FILE, 3))),
        result);
  }

  @Test
  void settle_NamesBothLines_WhenTripIdRepeats() {
    var sut = new LogFileSettler(
        new FakeLogOpener("D1,T1,STANDARD,1000\nD2,T2,STANDARD,2000\nD3,T1,POOL,3000\n"),
        new TripParser());

    var result = assertThrows(SettlementException.class, () -> sut.settle(LOG_FILE));

    assertEquals(
        "Trip T1 appears twice: line 1 of trips_001.log and line 3 of trips_001.log",
        result.getMessage());
  }

  @Test
  void settle_ClosesReader_WhenFileSettles() {
    var opener = new FakeLogOpener("D1,T1,STANDARD,1000\n");
    var sut = new LogFileSettler(opener, new TripParser());

    sut.settle(LOG_FILE);

    assertTrue(opener.closed);
  }

  @Test
  void settle_ClosesReader_WhenLineMalformed() {
    var opener = new FakeLogOpener("D1,T1,DELIVERY,1000\n");
    var sut = new LogFileSettler(opener, new TripParser());

    assertThrows(SettlementException.class, () -> sut.settle(LOG_FILE));

    assertTrue(opener.closed);
  }

  @Test
  void settle_NamesFileAndLine_WhenLineMalformed() {
    var sut = new LogFileSettler(
        new FakeLogOpener("D1,T1,STANDARD,1000\nD1,T2,DELIVERY,100\nD1,T3,STANDARD,1000\n"),
        new TripParser());

    var result = assertThrows(SettlementException.class, () -> sut.settle(LOG_FILE));

    assertAll(
        () -> assertTrue(result.getMessage().contains("line 2")),
        () -> assertTrue(result.getMessage().contains("trips_001.log")),
        () -> assertInstanceOf(SettlementException.class, result.getCause()));
  }

  @Test
  void settle_NamesFileAndLine_WhenLineBlank() {
    var sut = new LogFileSettler(
        new FakeLogOpener("D1,T1,STANDARD,1000\n\nD1,T3,STANDARD,1000\n"), new TripParser());

    var result = assertThrows(SettlementException.class, () -> sut.settle(LOG_FILE));

    assertAll(
        () -> assertTrue(result.getMessage().contains("line 2")),
        () -> assertTrue(result.getMessage().contains("trips_001.log")));
  }

  @Test
  void settle_SettlesSame_WhenLinesEndWithCrLf() {
    var unixSettler = new LogFileSettler(
        new FakeLogOpener("D1,T1,STANDARD,1000\nD1,T2,POOL,3000\n"), new TripParser());
    var sut = new LogFileSettler(
        new FakeLogOpener("D1,T1,STANDARD,1000\r\nD1,T2,POOL,3000\r\n"), new TripParser());

    FileTally result = sut.settle(LOG_FILE);

    assertEquals(unixSettler.settle(LOG_FILE), result);
  }

  @Test
  void settle_WrapsIOException_WhenFileUnreadable() {
    var failure = new IOException("disk gone");
    var sut = new LogFileSettler(new FailingLogOpener(failure), new TripParser());

    var result = assertThrows(SettlementException.class, () -> sut.settle(LOG_FILE));

    assertAll(
        () -> assertTrue(result.getMessage().contains("trips_001.log")),
        () -> assertSame(failure, result.getCause()));
  }

  private static final class FakeLogOpener implements LogOpener {

    private final String contents;
    private boolean closed;

    FakeLogOpener(String contents) {
      this.contents = contents;
    }

    @Override
    public BufferedReader open(Path logFile) {
      return new BufferedReader(new StringReader(contents)) {
        @Override
        public void close() throws IOException {
          closed = true;
          super.close();
        }
      };
    }
  }

  private record FailingLogOpener(IOException failure) implements LogOpener {

    @Override
    public BufferedReader open(Path logFile) throws IOException {
      throw failure;
    }
  }
}
