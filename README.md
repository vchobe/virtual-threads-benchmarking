# Thread Profiler - Platform vs Virtual Threads Benchmark

A comprehensive Java 21 project to benchmark and compare **Virtual Threads** vs **Platform Threads** with detailed profiling of CPU utilization, thread states, lock contention, and periodic thread dumps.

---

## 🚀 Quick Start

### Build
```bash
cd /Users/chobev/Technical/CascadeProjects/windsurf-project
mvn -q -DskipTests package
```

### Run (15-minute benchmark with thread dumps)
```bash
java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar
```

### Run Options

| Command | Description |
|---------|-------------|
| `java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar` | Run both (comparison mode) |
| `java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar --platform` | Platform threads only |
| `java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar --virtual` | Virtual threads only |
| `java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar -d 5` | Run for 5 minutes |
| `java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar --help` | Show all options |

### Command Line Options

```
Options:
  --platform, -p     Run only with PLATFORM threads
  --virtual, -v      Run only with VIRTUAL threads
  --both, -b         Run both and compare (default)
  --duration, -d N   Set run duration to N minutes (default: 15)
  --help, -h         Show help message

Examples:
  java -Xmx4g -jar thread-benchmark.jar --platform
  java -Xmx4g -jar thread-benchmark.jar --virtual -d 5
  java -Xmx4g -jar thread-benchmark.jar --both --duration 30
```

**First run**: Generates ~2GB of test data files (takes a few minutes).

---

## 📊 What Does the Profiler Measure?

| Metric | Description |
|--------|-------------|
| **Wall Time** | Total elapsed time from start to finish |
| **CPU Time** | Actual CPU cycles consumed by the process |
| **CPU Utilization** | `(CPU Time / Wall Time) × 100%` — higher means more CPU-bound |
| **Blocked Time** | Time threads spent waiting to acquire locks |
| **Waited Time** | Time threads spent in `wait()`, `park()`, or `sleep()` |
| **Lock Wait Time** | Time spent waiting for `ReentrantLock` acquisitions |
| **Contention Events** | Number of times threads competed for the same lock |
| **Thread State Distribution** | % of time threads spent in RUNNABLE, WAITING, BLOCKED, etc. |

---

## 📋 Output Sections Explained

### 1. **Iteration Header**
```
╔══════════════════════════════════════════════════════════════════════╗
║  ITERATION 1 | Elapsed: 0 min | Remaining: 15 min                   ║
╚══════════════════════════════════════════════════════════════════════╝
```
Shows current iteration number and time remaining in the 15-minute run.

---

### 2. **Thread Dump** (every 60 seconds)
```
╔══════════════════════════════════════════════════════════════════════╗
║  THREAD DUMP #3 @ 11:45:23
╠══════════════════════════════════════════════════════════════════════╣
║  Total JVM Threads: 45 | Worker Threads: 20
╠══════════════════════════════════════════════════════════════════════╣
║  STATE DISTRIBUTION:
║    RUNNABLE       :    5 threads ( 25.0%)
║    WAITING        :   12 threads ( 60.0%)
║    TIMED_WAITING  :    3 threads ( 15.0%)
╠══════════════════════════════════════════════════════════════════════╣
║  BLOCKED THREADS (waiting for locks):
║    • pool-1-thread-5
║      waiting for: java.util.concurrent.locks.ReentrantLock@1a2b3c
║      held by: pool-1-thread-2
╠══════════════════════════════════════════════════════════════════════╣
║  WAITING THREADS (top 5 with stack traces):
║  [1] pool-1-thread-3 (WAITING)
║      at jdk.internal.misc.Unsafe.park(Native Method)
║      at java.util.concurrent.locks.LockSupport.park(LockSupport.java:211)
║      ... 8 more frames
╠══════════════════════════════════════════════════════════════════════╣
║  RUNNABLE THREADS (actively executing):
║  [1] pool-1-thread-1
║      at com.threadbenchmark.workload.ComplexCalculation.matrixMultiply
╠══════════════════════════════════════════════════════════════════════╣
║  MEMORY: 512 MB used / 4096 MB max (12.5%)
╚══════════════════════════════════════════════════════════════════════╝
```

#### How to Read Thread Dumps:

| Section | What to Look For |
|---------|------------------|
| **STATE DISTRIBUTION** | High RUNNABLE % = CPU-bound; High WAITING % = I/O-bound or lock contention |
| **BLOCKED THREADS** | Threads waiting for locks — indicates contention bottlenecks |
| **WAITING THREADS** | Stack traces show WHERE threads are waiting (locks, I/O, sleep) |
| **RUNNABLE THREADS** | Stack traces show WHAT threads are actively computing |
| **MEMORY** | Monitor for memory pressure or leaks |

---

### 3. **Detailed Metrics per Thread Type**
```
┌───────────────────────────────────────────────────────────────────┐
│ PLATFORM THREADS - DETAILED METRICS                               │
├───────────────────────────────────────────────────────────────────┤
│ Total Wall Time:           10234 ms                               │
│ Process CPU Time:          38456 ms                               │
│ CPU Utilization:           375.8 %                                │
│ Data Processed:            2048.0 MB                              │
│ I/O Throughput:            200.1 MB/s                             │
├───────────────────────────────────────────────────────────────────┤
│ THREAD TIME BREAKDOWN                                             │
├───────────────────────────────────────────────────────────────────┤
│ Avg CPU Time/Thread:       125.45 ms                              │
│ Avg Blocked Time:            5.23 ms                              │
│ Avg Waited Time:           890.12 ms                              │
│ Avg Active Time:          1200.00 ms                              │
├───────────────────────────────────────────────────────────────────┤
│ SYNCHRONIZATION METRICS                                           │
├───────────────────────────────────────────────────────────────────┤
│ Total Lock Wait Time:        456 ms                               │
│ Total Blocked Count:          23                                  │
│ Total Waited Count:         1234                                  │
│ Contention Events:           567                                  │
├───────────────────────────────────────────────────────────────────┤
│ THREAD STATE DISTRIBUTION (sampled 200 times)                     │
├───────────────────────────────────────────────────────────────────┤
│   RUNNABLE    :     800 samples ( 40.0%)                          │
│   WAITING     :     600 samples ( 30.0%)                          │
│   TIMED_WAITING:    600 samples ( 30.0%)                          │
└───────────────────────────────────────────────────────────────────┘
```

#### Key Metrics Interpretation:

| Metric | Good Value | Bad Sign |
|--------|------------|----------|
| **CPU Utilization > 100%** | Normal on multi-core (e.g., 400% = 4 cores fully used) | Very low % means threads are mostly waiting |
| **Avg Blocked Time** | Near 0 ms | High values indicate lock contention |
| **Avg Waited Time** | Depends on workload | Very high = threads spending too much time idle |
| **RUNNABLE %** | 30-60% for mixed workloads | <10% means threads are starved; >90% means no I/O |
| **Contention Events** | Lower is better | High count = too many threads fighting for locks |

---

### 4. **Comparison Table**
```
╔══════════════════════════════════════════════════════════════════════╗
║  COMPLEX CALCULATION + I/O - COMPARISON
╠══════════════════════════════════════════════════════════════════════╣
║ Metric                    │   Platform   │    Virtual   │   Winner   ║
╠═══════════════════════════╪══════════════╪══════════════╪════════════╣
║ Wall Time (ms)            │     10234.0  │      9876.0  │ Virtual    ║
║ CPU Time (ms)             │     38456.0  │     39012.0  │ Platform   ║
║ CPU Utilization (%)       │       375.8  │       395.1  │ Virtual    ║
║ Throughput (MB/s)         │       200.1  │       207.3  │ Virtual    ║
║ Avg Blocked Time (ms)     │         5.2  │         0.0  │ Virtual    ║
║ Total Lock Wait (ms)      │       456.0  │       123.0  │ Virtual    ║
╚══════════════════════════════════════════════════════════════════════╝
```

#### Winner Column Logic:
- **Wall Time, Blocked Time, Lock Wait**: Lower is better → winner has lower value
- **CPU Utilization, Throughput**: Higher is better → winner has higher value

---

### 5. **Final Summary**
```
╔══════════════════════════════════════════════════════════════════════╗
║                         FINAL SUMMARY                                ║
╚══════════════════════════════════════════════════════════════════════╝

📊 COMPLEX CALCULATION + I/O:
   • Virtual threads: 1.09x FASTER ✓
   • CPU utilization: Platform 375.8% vs Virtual 395.1%
   • Lock wait time: Platform 456 ms vs Virtual 123 ms

🔒 LOCK CONTENTION:
   • Virtual threads: 1.13x FASTER ✓
   • Blocked time: Platform 5.2 ms vs Virtual 0.0 ms
   • Contention events: Platform 2747 vs Virtual 2927

═══════════════════════════════════════════════════════════════════════
  OVERALL WINNER: VIRTUAL THREADS
═══════════════════════════════════════════════════════════════════════
```

---

## 🔍 How to Analyze Results

### Step 1: Check Thread State Distribution

| If You See | It Means | Action |
|------------|----------|--------|
| High RUNNABLE % (>70%) | CPU-bound workload | Platform threads may perform equally well |
| High WAITING % (>50%) | I/O-bound or lock contention | Virtual threads should excel |
| High BLOCKED % (>10%) | Lock contention bottleneck | Review synchronization code |
| High TIMED_WAITING % | Threads in `sleep()` or timed waits | Check if sleeps are necessary |

### Step 2: Compare Wall Time

```
Speedup = Platform Wall Time / Virtual Wall Time
```
- **> 1.0**: Virtual threads are faster
- **< 1.0**: Platform threads are faster
- **≈ 1.0**: No significant difference (likely CPU-bound)

### Step 3: Analyze Lock Contention

| Metric | Virtual Threads Advantage |
|--------|---------------------------|
| **Blocked Time = 0** | Virtual threads don't block carrier threads on locks |
| **Lower Lock Wait** | Better lock scheduling with virtual threads |
| **Lower Contention Events** | Fewer threads competing simultaneously |

### Step 4: Check CPU Utilization

```
CPU Utilization = (Process CPU Time / Wall Time) × 100%
```

| Value | Interpretation |
|-------|----------------|
| **< 100%** | Single-threaded or I/O-bound |
| **100-400%** | Good multi-core utilization (on 4-core machine) |
| **> 400%** | Excellent parallelism (on 4+ core machine) |

---

## ⚙️ Configuration

### Runtime Options (Command Line)

```bash
# Run for 5 minutes with virtual threads only
java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar --virtual -d 5

# Run for 30 minutes with platform threads only
java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar --platform -d 30
```

### Compile-time Options (Edit `ThreadProfiler.java`)

```java
private static final int DATA_SIZE_GB = 2;              // Test data size
private static final int FILE_COUNT = 8;                // Number of data files
private static final int CONTENTION_ITERATIONS = 5000;  // Lock contention cycles
private static final int THREAD_COUNT = Runtime.getRuntime().availableProcessors() * 2;
private static final int THREAD_DUMP_INTERVAL_SECONDS = 60;  // Dump frequency
```

---

## 📁 Project Structure

```
src/main/java/com/threadbenchmark/
├── ThreadProfiler.java              # Main profiler with thread dumps
├── workload/
│   ├── DataGenerator.java           # Generates large binary test files
│   ├── ComplexCalculation.java      # CPU + I/O + lock workload
│   └── ContentionSimulator.java     # Pure lock contention scenarios
├── config/
│   └── DatabaseConfig.java          # HikariCP connection pool
└── service/
    └── PostgreSQLQueryService.java  # Database query execution
```

---

## 🧪 Benchmarks Included

### Benchmark 1: Complex Calculation + Large File I/O
- Reads large binary files (256MB each)
- Performs matrix multiplication (O(n³))
- Statistical analysis with locks
- Tests: CPU computation + disk I/O + synchronization

### Benchmark 2: Lock Contention & Thread Synchronization
- `ReentrantLock` exclusive access
- `ReentrantReadWriteLock` mixed read/write
- `Semaphore` resource pool simulation
- `Condition` variable wait/signal patterns

---

## 📈 Expected Results

| Scenario | Expected Winner | Why |
|----------|-----------------|-----|
| **I/O-heavy workload** | Virtual Threads | Don't block carrier threads during I/O |
| **Lock contention** | Virtual Threads | Better scheduling, no OS thread blocking |
| **Pure CPU computation** | Tie or Platform | Both use same underlying CPU |
| **Mixed workload** | Virtual Threads | Better resource utilization |

---

## 🛠️ Requirements

- **Java 21+** (required for virtual threads)
- **Maven 3.6+**
- **4GB+ RAM** (for 2GB test data)
- **~3GB disk space** (for generated test files)

---

## 📝 Tips

1. **First run is slow**: Data generation takes time (~2GB of test files)
2. **Watch memory**: Use `-Xmx4g` or higher
3. **Thread dumps are verbose**: Redirect to file if needed:
   ```bash
   java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar > output.log 2>&1
   ```
4. **Shorter runs**: Use `-d` flag instead of editing code:
   ```bash
   java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar -d 5  # 5 minutes
   ```
5. **Single thread type**: Use `--platform` or `--virtual` to test one type only:
   ```bash
   java -Xmx4g -jar target/thread-benchmark-1.0-SNAPSHOT.jar --virtual -d 5
   ```
