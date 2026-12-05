package com.amalitech.odorides.settlement;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;

/** Opens a trip log for reading. The caller closes the reader. */
public interface LogOpener {

  BufferedReader open(Path logFile) throws IOException;
}
