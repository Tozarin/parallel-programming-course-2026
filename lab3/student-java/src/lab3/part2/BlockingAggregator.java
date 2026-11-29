package lab3.part2;

import lab3.Aggregator;
import lab3.Answer;
import lab3.Kit;
import lab3.PriceKey;
import lab3.PriceResult;
import lab3.Search;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class BlockingAggregator implements Aggregator {
    private final Kit kit;
    private final ExecutorService pool;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();

    private final Map<String, Semaphore> limits = new ConcurrentHashMap<>();

    public BlockingAggregator(Kit kit) {
        this.kit = kit;
        this.pool = Executors.newFixedThreadPool(kit.intOption("pool", 200));
    }

    @Override
    public CompletableFuture<Answer> search(Search s) {
        CompletableFuture<Answer> result = new CompletableFuture<>();
        Map<PriceKey, PriceResult> answers = new ConcurrentHashMap<>();
        Set<PriceKey> keys = Pricer.keys(s);

        AtomicInteger left = new AtomicInteger(keys.size());
        List<Future<?>> tasks = new ArrayList<>(keys.size());

        for (PriceKey k : keys) {
            tasks.add(pool.submit(() -> {
                try {
                    fetch(s, k, answers);
                } catch (InterruptedException e) {
                } finally {
                    if (left.decrementAndGet() == 0) {
                        result.complete(Pricer.buildAnswer(s, answers));
                    }
                }
            }));
        }

        long delay = Math.max(0, s.remainingNanos() - Pricer.SAFETY_NANOS);
        Future<?> deadline = timer.schedule(() -> {
            for (Future<?> t : tasks) {
                t.cancel(true);
            }
            result.complete(Pricer.buildAnswer(s, answers));
        }, delay, TimeUnit.NANOSECONDS);
        result.whenComplete((a, e) -> deadline.cancel(false));

        return result;
    }

    private void fetch(Search s, PriceKey key, Map<PriceKey, PriceResult> answers) throws InterruptedException {
        Semaphore limit = limits.computeIfAbsent(key.airline(), a -> new Semaphore(kit.limit(a)));
        long wait = s.remainingNanos() - Pricer.SAFETY_NANOS;
        if (wait <= 0 || !limit.tryAcquire(wait, TimeUnit.NANOSECONDS)) {
            return;
        }

        try {
            while (true) {
                long timeLeft = s.remainingNanos() - Pricer.SAFETY_NANOS;
                if (timeLeft <= 0) {
                    return;
                }
                PriceResult r = kit.client().get(key, s.id(), Duration.ofNanos(timeLeft));
                if (r.ok()) {
                    answers.put(key, r);
                    return;
                }
                if (r.kind() != PriceResult.Kind.ERR) {
                    return;
                }
            }
        } finally {
            limit.release();
        }
    }

    @Override
    public void close() {
        timer.shutdownNow();
        pool.shutdownNow();
    }
}
