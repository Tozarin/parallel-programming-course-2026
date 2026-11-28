package lab3.part1;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class ThreadsSolver implements Solver {
    private final int threads;
    private final int chunk;

    public ThreadsSolver(int threads, int chunk) {
        this.threads = threads;
        this.chunk = chunk;
    }

    @Override
    public Acc solve(Index idx, int from, int to, int day) throws InterruptedException {
        int start = idx.firstFlightsFrom(from, day);
        int end = idx.firstFlightsEnd(from, day);

        AtomicInteger next = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(1);

        Thread[] ths = new Thread[threads];
        Acc[] result = new Acc[threads];

        for (int i = 0; i < threads; i++) {
            int k = i;
            ths[i] = new Thread(() -> {
                Acc acc = new Acc();

                try {
                    latch.await();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }

                int low;
                while ((low = start + next.getAndIncrement() * chunk) < end) {
                    int high = Math.min(end, low + chunk);
                    SeqSolver.enumerate(idx, from, to, low, high, acc);
                }

                result[k] = acc;
            });
            ths[i].start();
        }

        latch.countDown();
        for (Thread th : ths) {
            th.join();
        }

        return Arrays.stream(result).reduce(Acc::merge).get();
    }
}
