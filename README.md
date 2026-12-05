# Odo Rides: Daily Driver Settlement

The settlement job reads the day's trip logs and totals what each driver earned, at
different shares for standard and pool rides. The original job was unreliable under load:
totals came out wrong, worker threads crashed without anyone being told, and log files
were never closed. This repository diagnoses those failures, fixes them without changing
what the job reports, and proves the fix with the stress harness.

## Where to look

- [DIAGNOSIS.md](DIAGNOSIS.md): what was broken, why the failures were intermittent and only
  appeared under load, and the risks ranked by harm to the business. It was committed before
  the first code change.
- [DESIGN.md](DESIGN.md): the key design decisions, how a new trip type such as deliveries
  can be added without anything being silently missed, and the improvement beyond the brief
  (a trip ID that appears twice stops the day's settlement).
- [evidence/before](evidence/before): the original code under the stress harness, plain
  `run` outputs, and file-handle samples.
- [evidence/after](evidence/after): the same measurements on the fixed code, plus:
  - proof that the output matches the original's correct single-thread output
    (`equivalence.txt`);
  - timing against the original (`timing.txt`);
  - checks that the harness still catches failures (`detection-*.txt`).

## Running it

You need JDK 21 or later and Maven. The program has no runtime dependencies; JUnit 5 and
JaCoCo are used only for tests and the coverage report. Sample data is already in `data/`.

```bash
mvn -q package

# run the job once and print the driver earnings
java -cp target/classes com.amalitech.odorides.app.BatchTally run

# check the job many times: compares each run with the known correct answer and every
# driver's total with an independent reference (default 200 runs on 16 threads)
java -cp target/classes com.amalitech.odorides.app.BatchTally stress
java -cp target/classes com.amalitech.odorides.app.BatchTally stress 500 8     # runs, then threads

# regenerate the sample data (optional; rewrites data/ and the expected answer)
java -cp target/classes com.amalitech.odorides.app.BatchTally generate

# run the unit tests and write the coverage report to target/site/jacoco/index.html
mvn verify
```

`stress` prints how many runs came out wrong, how many had a worker thread crash, how many
failed with an error, and how many log readers were opened and closed.
