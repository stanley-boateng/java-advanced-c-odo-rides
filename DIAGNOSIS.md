# Odo Rides settlement: Diagnosis

## Risks to the business, highest first

Every failure ends the same way: **the job prints a confident total that is too low.** No observed failure ever overpaid a driver, and most leave no trace.

| # | Business risk | How likely | Cause |
|---|---|---|---|
| 1 | Drivers underpaid on busy days, sometimes left out of the payout | Every busy run | Lost updates in driver totals |
| 2 | Whole log files (about 60 trips each) unpaid after the job has run a while | Grows with uptime and volume | Leaked file handles + swallowed read errors |
| 3 | Every delivery paid at 0 from launch day | Certain once deliveries launch | Unknown trip types ignored |
| 4 | A crashed run looks finished and gets paid out | 4% to 30% of busy runs | Worker crashes not reported |
| 5 | Finance reconciles against a wrong pool fare total | 40% to 85% of busy runs | Lost updates in pool fares |
| 6 | Pool trip audit trail incomplete; pool trip count wrong | Every busy run | Lost settlement notes |
| 7 | Half-finished total reported as final on very slow days | Rare today, rising with volume | Timeout ignored |
| 8 | The job is hard to change safely | Every change | One class, hard-coded rates, unstated rounding |

## The most dangerous: #1, drivers underpaid on busy days

It hits the busiest days hardest, it is completely silent, and it always pays drivers less than they earned: on average 5,500 to 40,000 cedis short across the day depending on load, up to 80% short in the worst runs, and sometimes a driver missing entirely. The first person to notice is the driver, and paying drivers wrong is the fastest way to lose them.

## What the stress harness shows

### How the harness works

`java BatchTally stress [runs] [threads]` (default 200 runs on 16 threads) runs the settlement
job over and over and checks every result against the known correct answer.

- **The correct answer** is in `data/EXPECTED.txt`: grand total, pool fares and number of pool
  settlement notes. The data generator wrote it alongside the logs, using the same pay rules,
  with no threads involved.
- **Each run** creates a fresh job, runs it on the given number of threads, and marks the run
  **wrong** if any of the three figures differs from the expected one.
- **Crashed workers** are counted by a catch-all handler for exceptions nobody else catches. A
  run counts as crashed if any worker thread died during it.
- **Readers opened and closed** are counted by a wrapper around every log reader, across all runs.
- **Output:** details of the first 10 bad runs, then a summary of wrong, crashed and correct runs,
  and readers opened against closed.

Repeating the job hundreds of times turns a failure that only happens sometimes into a rate that
can be measured. Changing the thread count separates concurrency bugs from data or arithmetic
bugs: if one thread is always right and two are not, the threads are the cause.

What it does **not** check is each driver's total. A bug that moved money from one driver to
another would pass.

### Results

Original code, unmodified. Windows 11, 8 logical cores, OpenJDK 25.0.5.
Raw output for every figure below, including the IntelliJ run, is in [evidence/before](evidence/before).

| Command | Wrong | Crashed worker | Readers opened / closed |
|---|---|---|---|
| `stress 200 1` | 0 / 200 | 0 | 30000 / 0 |
| `stress 200 2` | 200 / 200 | 8 | 30000 / 0 |
| `stress 200 8` | 200 / 200 | 52 | 30000 / 0 |
| `stress` (200 × 16), five times | 200 / 200 each | 53, 57, 40, 49, 60 | 30000 / 0 each |
| `stress 200 32` | 200 / 200 | 50 | 30000 / 0 |

### Deterministic: every run, at any thread count

- **No log reader is ever closed.** 30,000 opened, 0 closed, even with one thread.
- **Open file handles pile up.** In `stress 600 1` the process held up to about 24,000 handles,
  falling only when the garbage collector ran.
- **Unknown trip types and unreadable files are skipped silently.** Not triggered by the sample
  data, which only has STANDARD and POOL and reads cleanly, but certain to happen whenever the
  input contains them.

### Only under load: correct with 1 thread, wrong with 2 or more

- **The grand total is wrong in every multi-threaded run, always low.** 0 of 200 wrong with one
  thread; 200 of 200 with 2, 8, 16 or 32. 75% to 94% of those wrong runs had no crash at all.
- **The driver map gets corrupted.** After a run it should hold 12 drivers. Across 600
  multi-threaded runs it held anywhere from 10 to 35 entries in about 1 run in 10.
- **Settlement notes are short in every multi-threaded run** (never over 662).

### Intermittent: some runs only, and only under load

- **A worker thread crashes** with `ConcurrentModificationException` in `addWarning`: 8 of 200
  runs at 2 threads, 40 to 60 of 200 at 8 to 32 threads, a different count every time.
- **Pool fares are wrong in some runs but not others:** 81 of 200 at 2 threads, 163 to 168 at 8
  and 16.
- **How far short the total is varies from run to run:** the three `run` outputs printed
  21,384,733, 20,452,896 and 22,596,606 against the correct 31,961,066.
- **The crashes are hidden:** `run` printed 52 to 69 stack traces, then a complete-looking
  report and exit code 0.
- **Failing to open new files** depends on the garbage collector not freeing handles before the
  OS limit is hit. It did not occur on Windows, where the limit is very high. On Linux, where
  1,024 per process is a common default, it would.

## One ordinary run, in detail

A single `run` (8 threads) of the original code, from IntelliJ. "Correct" is recomputed straight
from `data/` with the same rounding rule.

| | Correct | Reported | Short by |
|---|---|---|---|
| Total paid to drivers | 31,961,066 | 30,964,261 | 996,805 pesewas (GHS 9,968.05) |
| Pool fares collected | 2,916,834 | 2,853,894 | 62,940 (GHS 629.40) |
| Pool trips (notes) | 662 | 626 | 36 |

| Driver | Short (GHS) | | Driver | Short (GHS) |
|---|---|---|---|---|
| DRIVER_01 | 423.76 | | DRIVER_07 | 736.67 |
| DRIVER_02 | 1,049.56 | | DRIVER_08 | 648.95 |
| DRIVER_03 | 693.59 | | DRIVER_09 | 765.77 |
| DRIVER_04 | 637.63 | | DRIVER_10 | 1,476.95 (6% of their day) |
| DRIVER_05 | 723.49 | | DRIVER_11 | 888.56 |
| DRIVER_06 | 944.81 | | DRIVER_12 | 978.31 |

- **All 12 drivers were underpaid.**
- **9 worker threads crashed** with `ConcurrentModificationException` in `addWarning`. The pool
  quietly replaced them: the log shows `pool-1-thread-9` and `pool-1-thread-11` in an 8-thread
  pool.
- **It still reported success.** A complete-looking report, then `exit code 0`. Anyone paying
  out from this output pays every driver short.

## Why the failures are intermittent

The input never changes; **thread scheduling and garbage collection timing** do. Risks 1, 4, 5
and 6 need two threads to touch the same data at the same instant, which happens more with more
files and threads (and there are only 12 drivers to collide on). Risk 2's leak happens every
run, but only fails if the OS file limit is hit before the garbage collector frees the files.
Risk 3 is certain but dormant. With one thread every run is correct, so the cause is
concurrency, not the data.

## Root causes

1. **Workers share mutable state** (risks 1, 4, 5, 6). All threads write to one `HashMap`
   (`totals`), one `long` (`poolFares`) and one `ArrayList` (`warnings`). Read-then-write
   updates lose additions, the `HashMap` gets corrupted, and looping over the list while
   another thread adds throws `ConcurrentModificationException`.
2. **Failures and resources are thrown away** (risks 2, 4, 7). Readers are never closed, the
   `IOException` is printed and ignored, `execute()` hides worker crashes from `tally()`, and the
   `awaitTermination` timeout result is ignored.
3. **Trip types are an open `if` chain** (risk 3). `if STANDARD … else if POOL …` with no `else`
   skips anything else, and nothing tells a developer every place a new type must be handled.
