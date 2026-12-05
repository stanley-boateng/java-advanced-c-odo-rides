package com.amalitech.odorides.settlement;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Opens trip logs from the file system. */
public final class FileLogOpener implements LogOpener {

  @Override
  public BufferedReader open(Path logFile) throws IOException {
    return Files.newBufferedReader(logFile, StandardCharsets.UTF_8);
  }
}
