# Odo Rides settlement: design decisions

The original job failed for three reasons (see `DIAGNOSIS.md`): worker threads shared mutable
state, failures and file handles were thrown away, and trip types were an open `if` chain. Each
decision below answers one of those, says what I chose it over, and why.

## 1. Workers share nothing

**Decision.** Each log file is settled on a worker into its own immutable `FileTally` (driver
totals, pool fares, the set of pool notes). The workers hand their tallies back through futures,
and only the coordinating thread merges them, after every worker has finished
(`SettlementJob`, `LogFileSettler`, `FileTally`).

**Alternatives considered.**

- *Keep the shared state but make it thread-safe:* `ConcurrentHashMap.merge` for driver totals,
  `LongAdder` for pool fares, a concurrent set for notes. This is correct, and it is the
  smallest change. I did not choose it because it defends the bug class rather than removing
  it: every one of the 150 files still writes into the same 12 driver keys, and the next person
  to add a field has to remember to pick a thread-safe type for it. It also does nothing for the
  hidden crashes, which need futures anyway.
- *`synchronized` around the updates:* correct, but it makes the workers take turns on the
  shared state, which is the "serialize everything so it barely runs" the brief warns against,
  and the coding standard forbids hand-written locking.

**Why this one.** The root cause was threads changing the same objects, so the fix is that no
object is ever changed by two threads. There is nothing to lock and nothing to get wrong later.
A side benefit is that settling one file is plain single-threaded code, which the unit tests
check directly without any threads.

**Kept exactly.** Driver earnings are still truncated per trip (`fare * 80 / 100`,
`fare * 70 / 100`) and then summed, so no figure moves by a pesewa. On the real data the
report is identical to the original's output at one thread. The one deliberate change, a
repeated trip ID, is section 6.

**Merging in one pass.** The coordinator merges all the tallies in one pass
(`FileTally.mergeAll`), not two at a time. Merging two at a time copies the growing
day-so-far on every file. Once each tally also carried its trip IDs (section 6), that made a
day's settlement about seven times slower, all of it on the single coordinating thread. The
one-pass merge removed that cost. Timed side by side, it is no slower than before the
duplicate check.

**Thread pool.** A fixed pool rather than virtual threads, because the thread count is exactly
what the stress harness varies to separate concurrency bugs from data bugs.

**Packages.**
- `trip` turns log lines into trips.
- `settlement` settles the day. Its internals (`FileTally`, `TripLocation`) are package-private,
  so nothing outside can depend on them.
- `harness` holds the stress tooling.
- `app` holds the entry point.

The entry point is not in `harness`, because `run` is what finance uses to pay drivers, not
test tooling. It is not in the root package either, because the harness already depends on
the root's `SettlementException`, and that would make a package cycle.

## 2. No failure is hidden

**Decisions.**

- Work is submitted with `invokeAll` instead of `execute()`. A worker that throws is recorded
  in its future instead of dying quietly, and the job reads every future. The first failed file
  becomes the error; any other failed files are attached to it, so none is lost.
- Any failure fails the whole day. That covers:
  - an unreadable file or a malformed line;
  - a blank driver or trip ID;
  - a negative fare, which would take money from the driver. A zero fare is allowed, since a
    waived fare pays nothing;
  - an unknown trip type;
  - a crashed worker or a missed deadline;
  - an empty or missing data folder.

  The message names the file, and the line where known, and no totals are printed. There is
  one exception type, `SettlementException`, always carrying what was being done and the
  original cause. Error messages leave out the driver ID.
- `invokeAll` is given the one-minute deadline. Work still running at the deadline is
  cancelled and the run fails, instead of the original's half-finished total being reported.
  Files that had already failed before the deadline are attached to the timeout error, because
  they still need fixing.
- The command line rejects an unknown command, and a run or thread count below 1. The
  original settled the day for any command it did not recognise, so a typo paid drivers.
- Every log reader is opened in try-with-resources, so it is closed whether the file settles or
  fails.
- `SettlementException` is unchecked. No caller can recover from a bad day's logs: the only
  right response is to stop and print the message, which an unchecked exception does on its
  own. A checked exception would force a `throws` clause through every layer for no gain.
- There is no logging framework, because the program must run with no runtime dependencies.
  The job reports through its output and its exit code, and a failure names the file and line.
  SLF4J would be the next step if the job ran unattended on a server.

**Alternative considered.** Skip a bad file or line, settle the rest, and print a warning. I
did not choose it because that is what the original did, and a warning in a log is exactly how
a week of wrong totals went unnoticed. A partial total looks like a real one.

**Trade-off accepted.** One bad line now holds up the whole day's payout until someone fixes
the data. For this business that is the right way round: a payout a few hours late is
recoverable, a driver silently underpaid is how drivers are lost.

## 3. Adding deliveries without silently missing anything

The founder's worry is a new trip type being half-added, as happened before. The structure
makes every place that needs a change a compile error until it is done.

- `Trip` is a sealed interface with one record per type (`StandardTrip`, `PoolTrip`). Each
  record answers every settlement question itself: driver earnings, pool fare, settlement
  note. None of these has a default, so a `DeliveryTrip` will not compile until all of them are
  answered on purpose.
- Log text becomes a trip in one place, `TripParser`, through an exhaustive `switch` on the
  `TripType` codes with no `default`.

Adding deliveries is therefore:

1. Add `DELIVERY` to `TripType`. The build fails immediately. I tried this; the compiler says:

   ```
   TripParser.java:25: error: the switch expression does not cover all possible input values
   ```

2. Write `DeliveryTrip`, add it to `Trip`'s `permits` list, and create it in that switch. The
   compiler requires all three trip methods.
3. Add its tests next to `StandardTripTest` and `PoolTripTest`.

Nothing else changes: the tally, the job and the report work on any `Trip`.

**What the compiler cannot catch, and what happens instead.** If delivery lines arrive in the
logs before the code supports them, the text `DELIVERY` is not a known code. The run stops and
names the line (`evidence/after/detection-delivery-line.txt`: line 61, `Unknown trip type:
DELIVERY`), rather than paying those trips at zero.

**Alternative considered.** An enum holding a percentage per type. I did not choose it because
deliveries are "settled with their own rules", which may not be a percentage, and an enum with
behaviour pushes those rules into one shared place.

## 4. How I proved it

- **Same measurements, before and after.** The provided harness still compares the grand
  total, pool fares and note count with `EXPECTED.txt` and counts readers opened and closed.
- **Closing the harness's own gaps.** It now also checks every driver's total against a
  reference computed by a plain loop that shares no code with the classes it checks (otherwise
  money moved between drivers would pass). It counts a run as correct only if it passed every
  check; the original counted a crashed run with matching figures as correct. A crash now
  always fails the run, so a crashed run is always counted wrong. Worker crashes are counted
  from the job's error, since crashes no longer reach an uncaught-exception handler.
- **Showing the measurements are not blind.** On a copy of the data with an unreadable log,
  every run counts as wrong, crashed and failed (`detection-unreadable-log.txt`).
- **Results.** Every configuration from the before evidence (1, 2, 8, 16 five times, 32
  threads) now shows 200 of 200 correct, with 30,000 readers opened and 30,000 closed. File
  handles during `stress 600 1` stay flat at about 320, against a peak of about 24,000 before.
  The `run` output is identical to the original's output at one thread, where it was correct.
- **Unit tests.** 64 tests, with 100% statement and branch coverage of everything except the
  stress harness, including the `run`, `stress` and `generate` entry point.
  One test can only pass if two files are being settled at the same moment; on one thread it
  fails. That is direct proof the fix did not serialize the work.
- **Testing the tests.** In a scratch copy I broke each central rule on purpose and ran the
  suite. The rules included:
  - truncating each share;
  - the duplicate check, closing readers and keeping every failure;
  - the deadline and running in parallel;
  - the input checks.

  Every break failed at least one test. The two shares use a fare of 1001, where truncating
  (800, 700) and rounding (801, 701) give different answers. The only break no test catches is
  `run` reading a folder other than the one it is given. That can't go wrong today, because
  the program always passes `data/`.

## 5. Trade-offs I accepted

- **One bad line stops the day** (see section 2), and so does one repeated trip ID
  (section 6).
- **It is slower per run than the original:** about 12% at 16 threads and about 23% on one
  thread (`evidence/after/timing.txt`), 2 to 6 milliseconds per day's settlement. It still gets
  faster with more threads. The original is not a fair baseline, since it skipped work when
  workers crashed and never closed a file; I have not measured how much of the difference
  each cause accounts for.
- **The harness has only light tests.** I kept it close to the provided tool.
  - `KnownAnswerTest` checks that the harness catches money moved between drivers, and wrong
    pool fares.
  - `ReferenceTallyTest` checks that a malformed line stops the reference with its file and
    line, instead of an index error.
  - `DataGeneratorTest` checks that the generator reproduces the shipped answer, even when run
    twice.
  - `BatchTallyTest` runs `generate` and `stress` end to end.

  How it counts runs is checked through its results, including the detection run.
- **Pool notes are built in full but only counted.** Each pool trip still produces its note
  text, but the report only prints how many there are ("(N pool trips)"). I kept it because it
  is how the original arrives at that figure. Now that a repeated trip stops the day, the
  count always equals the number of pool trips, so replacing the notes with a plain count would
  be a safe simplification later.

## 6. Improvement beyond the brief: a repeated trip stops the day

**Decision.** A trip ID that appears more than once in the day's logs fails the run with no
totals. That covers a repeat in one file or across two, and a repeat with different details.
The message names the trip and both places it was read, for example `Trip T001-05 appears
twice: line 5 of data\trips_001_h06.log and line 61 of data\trips_002_h07.log`.

**Why.** The original pays a repeated log line twice and reports the day as normal. Its
pool notes are de-duplicated by text, so the repeat does not even show up in the note count.
A log line delivered twice is a realistic failure of the system that writes the logs. A trip
ID reused with different details means that one of the two records is wrong, and the job
cannot tell which. Either way the day's logs cannot be trusted, which is the same standard
as an unreadable file (section 2).

**How.** Every `Trip` now gives its `tripId()`, and each file's tally records where each ID
was read (`TripLocation`: file and line). Building a file's tally catches a repeat within
the file. The one-pass merge on the coordinator catches a repeat across files. The workers
still share nothing. Each file's IDs travel inside its own immutable tally, exactly like its
totals.

**Alternatives considered.**

- *Skip the second copy and pay once:* that guesses which record is right. For an exact copy
  the guess is safe, but for the same ID with different details it is not, and a silent
  correction hides a fault in the system that writes the logs.
- *Warn and pay as before:* the original already "worked" this way, and a warning is how
  wrong totals went unnoticed for a week.

**Evidence.** The real day has 9,000 trips and 9,000 distinct IDs, so the report is
unchanged. On a copy with one line repeated in another file, the fixed job exits with
code 1 and the message above. The original pays DRIVER_01 3,033 pesewas too much and exits
normally (`evidence/after/detection-duplicate-trip.txt`). Unit tests cover a repeat within a
file, a repeat across tallies, the real line numbers through `LogFileSettler`, and a repeat
across two files through the whole job.
