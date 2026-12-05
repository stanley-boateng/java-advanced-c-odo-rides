package com.amalitech.odorides.harness;

import com.amalitech.odorides.settlement.LogOpener;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

/** Counts every log reader opened and closed, so the stress harness can report leaks. */
public class CountingLogOpener implements LogOpener {

  private final LogOpener delegate;
  private final AtomicInteger opened = new AtomicInteger();
  private final AtomicInteger closed = new AtomicInteger();

  public CountingLogOpener(LogOpener delegate) {
    this.delegate = delegate;
  }

  @Override
  public BufferedReader open(Path logFile) throws IOException {
    BufferedReader reader = delegate.open(logFile);
    opened.incrementAndGet();
    return new BufferedReader(reader) {
      @Override
      public void close() throws IOException {
        closed.incrementAndGet();
        super.close();
      }
    };
  }

  public int opened() {
    return opened.get();
  }

  public int closed() {
    return closed.get();
  }
}
