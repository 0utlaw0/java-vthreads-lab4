package ua.kpi.comsys.vthreads;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

public class PerformanceBenchmarkMain {

    private static final int WARMUP_COUNT = 1_000;
    private static final int REQUEST_COUNT = 10_000;
    private static final int POOL_SIZE = 10;

    private record Stats(
            String label,
            long totalMs,
            double rps,
            double p50,
            double p95,
            double p99,
            int peakThreads,
            long heapMb
    ) {}

    public static void main(String[] args) throws Exception {
        System.out.println("Бенчмарк агрегатора авіа та готелів (варіант 0)");
        System.out.printf("Прогрів: %d запитів, основний тест: %d запитів%n%n", WARMUP_COUNT, REQUEST_COUNT);

        List<Stats> allStats = new ArrayList<>();

        allStats.add(measure(
                "ThreadPoolExecutor (10 потоків)",
                () -> new ThreadPoolFlightHotelAggregator(POOL_SIZE)
        ));

        allStats.add(measure(
                "CompletableFuture (пул на 10 потоків)",
                () -> new CompletableFutureFlightHotelAggregator(POOL_SIZE)
        ));

        allStats.add(measure(
                "Virtual Threads",
                VirtualThreadsFlightHotelAggregator::new
        ));

        System.out.println("\nРезультати тестування:");
        for (Stats s : allStats) {
            System.out.printf("%n[%s]%n", s.label());
            System.out.printf("  Загальний час:   %d мс (%.1f req/s)%n", s.totalMs(), s.rps());
            System.out.printf("  Latency (ms):    p50 = %.1f | p95 = %.1f | p99 = %.1f%n", s.p50(), s.p95(), s.p99());
            System.out.printf("  Пік потоків ОС:  %d%n", s.peakThreads());
            System.out.printf("  Пам'ять Heap:    %d МБ%n", s.heapMb());
        }
    }

    private static Stats measure(String label, Supplier<AbstractFlightHotelAggregator> factory) throws Exception {
        System.out.println("Тестую: " + label + " ...");

        // прогрів JIT
        try (var warmup = factory.get()) {
            sendBatch(warmup, WARMUP_COUNT);
        }

        System.gc();
        Thread.sleep(150);

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        threadBean.resetPeakThreadCount();

        long[] times;
        long start = System.nanoTime();
        try (var service = factory.get()) {
            times = sendBatch(service, REQUEST_COUNT);
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        int peakThreads = threadBean.getPeakThreadCount();
        Runtime rt = Runtime.getRuntime();
        long usedHeapMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);

        Arrays.sort(times);
        double p50 = getPercentile(times, 0.50) / 1_000_000.0;
        double p95 = getPercentile(times, 0.95) / 1_000_000.0;
        double p99 = getPercentile(times, 0.99) / 1_000_000.0;
        double rps = (REQUEST_COUNT * 1000.0) / Math.max(1, elapsedMs);

        return new Stats(label, elapsedMs, rps, p50, p95, p99, peakThreads, usedHeapMb);
    }

    private static long[] sendBatch(FlightHotelAggregator aggregator, int count) throws Exception {
        SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(30));
        long[] latencies = new long[count];

        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Callable<Void>> tasks = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                final int idx = i;
                tasks.add(() -> {
                    long t0 = System.nanoTime();
                    AggregatedResult res = aggregator.aggregateOffers(query);
                    latencies[idx] = System.nanoTime() - t0;
                    if (res.traceId() == null) {
                        throw new IllegalStateException("Порожній traceId");
                    }
                    return null;
                });
            }
            for (Future<Void> f : clients.invokeAll(tasks)) {
                f.get();
            }
        }
        return latencies;
    }

    private static long getPercentile(long[] sorted, double p) {
        int idx = (int) Math.ceil(p * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(idx, sorted.length - 1))];
    }
}