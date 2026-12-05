package com.amalitech.odorides;

/**
 * Settlement could not produce a trustworthy result. The message says what was being done and
 * names the file, and the line where known. No totals may be reported after this is thrown.
 */
public class SettlementException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public SettlementException(String message) {
    super(message);
  }

  public SettlementException(String message, Throwable cause) {
    super(message, cause);
  }
}
