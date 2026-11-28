package lab3.part1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.atomic.AtomicLong;

public final class ForkJoinSolver implements Solver {
    private final int threads;
    private final int threshold;

    private final ForkJoinPool pool;

    private Map<Thread, AtomicLong> workByThread;

    public ForkJoinSolver(int threads, int threshold) {
        this.threads = threads;
        this.threshold = Math.max(1, threshold);
        this.pool = new ForkJoinPool(threads);
    }

    @Override
    public Acc solve(Index idx, int from, int to, int day) {
        workByThread = new ConcurrentHashMap<>();

        int low = idx.firstFlightsFrom(from, day);
        int high = idx.firstFlightsEnd(from, day);
        Acc acc = pool.invoke(new Task(idx, from, to, low, high));

        acc.thWorks = new ArrayList<>(threads);
        workByThread.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Thread::getName)))
                .forEach(e -> acc.thWorks.add(e.getValue().get()));
        return acc;
    }

    @Override
    public void close() {
        pool.close();
    }

    private final class Task extends RecursiveTask<Acc> {
        private final Index idx;
        private final int from;
        private final int to;
        private final int low;
        private final int high;

        Task(Index idx, int from, int to, int low, int high) {
            this.idx = idx;
            this.from = from;
            this.to = to;
            this.low = low;
            this.high = high;
        }

        @Override
        protected Acc compute() {
            if (high - low <= threshold) {
                Acc acc = new Acc();
                SeqSolver.enumerate(idx, from, to, low, high, acc);
                workByThread.computeIfAbsent(Thread.currentThread(), t -> new AtomicLong())
                        .addAndGet(acc.thWork);
                return acc;
            }

            int mid = (low + high) >>> 1;
            Task left = new Task(idx, from, to, low, mid);
            Task right = new Task(idx, from, to, mid, high);
            left.fork();
            Acc rightAcc = right.compute();
            return left.join().sumMerge(rightAcc);
        }
    }
}
