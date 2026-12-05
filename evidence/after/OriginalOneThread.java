import java.util.TreeMap;

// Prints what the original job reports when it runs on one thread, where it is correct,
// using the exact print statements of the original runOnce().
public class OriginalOneThread {
  public static void main(String[] args) throws Exception {
    BatchTally job = new BatchTally();
    long grand = job.tally(1);
    System.out.println("Earnings per driver (pesewas):");
    new TreeMap<>(job.totals).forEach((k, v) -> System.out.println("  " + k + ": " + v));
    System.out.println("Pool fares collected: " + job.poolFares + " (" + job.warnings.size() + " pool trips)");
    System.out.println("Total paid to drivers: " + grand);
  }
}
