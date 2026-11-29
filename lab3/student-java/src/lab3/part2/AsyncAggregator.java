package lab3.part2;

import lab3.Aggregator;
import lab3.Answer;
import lab3.Kit;
import lab3.PriceCall;
import lab3.PriceKey;
import lab3.PriceResult;
import lab3.Search;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class AsyncAggregator implements Aggregator {
    private final Kit kit;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();

    private final Map<String, AsyncLimit> limits = new ConcurrentHashMap<>();

    public AsyncAggregator(Kit kit) {
        this.kit = kit;
    }

    @Override
    public CompletableFuture<Answer> search(Search s) {
        CompletableFuture<Answer> result = new CompletableFuture<>();
        Map<PriceKey, PriceResult> answers = new ConcurrentHashMap<>();
        Map<PriceKey, PriceCall> inFlight = new ConcurrentHashMap<>();

        Set<PriceKey> keys = Pricer.keys(s);
        AtomicInteger left = new AtomicInteger(keys.size());

        Runnable keyDone = () -> {
            if (left.decrementAndGet() == 0) {
                result.complete(Pricer.buildAnswer(s, answers));
            }
        };

        for (PriceKey key : keys) {
            AsyncLimit limit = limits.computeIfAbsent(key.airline(), a -> new AsyncLimit(kit.limit(a)));
            limit.acquire(() -> request(s, key, limit, answers, inFlight, result, keyDone));
        }

        long delay = Math.max(0, s.remainingNanos() - Pricer.SAFETY_NANOS);
        Future<?> deadline = timer.schedule(() -> {
            result.complete(Pricer.buildAnswer(s, answers));
            for (PriceCall c : inFlight.values()) {
                c.cancel();
            }
        }, delay, TimeUnit.NANOSECONDS);
        result.whenComplete((a, e) -> deadline.cancel(false));

        return result;
    }

    private void request(Search s, PriceKey key, AsyncLimit limit, Map<PriceKey, PriceResult> answers,
                         Map<PriceKey, PriceCall> inFlight, CompletableFuture<Answer> result, Runnable keyDone) {
        if (result.isDone() || s.remainingNanos() <= Pricer.SAFETY_NANOS) {
            limit.release();
            keyDone.run();
            return;
        }

        PriceCall call = kit.client().getAsync(key, s.id());
        inFlight.put(key, call);
        if (result.isDone()) {
            call.cancel();
        }

        call.future().whenComplete((r, e) -> {
            inFlight.remove(key, call);
            if (e == null && r.kind() == PriceResult.Kind.ERR) {
                request(s, key, limit, answers, inFlight, result, keyDone);
                return;
            }
            limit.release();
            if (e == null && r.ok()) {
                answers.put(key, r);
            }
            keyDone.run();
        });
    }

    @Override
    public void close() {
        timer.shutdownNow();
    }

    private static final class AsyncLimit {
        private final ArrayDeque<Runnable> waiting = new ArrayDeque<>();
        private int free;

        AsyncLimit(int limit) {
            free = limit;
        }

        void acquire(Runnable task) {
            synchronized (this) {
                if (free == 0) {
                    waiting.add(task);
                    return;
                }
                free--;
            }
            task.run();
        }

        void release() {
            Runnable next;
            synchronized (this) {
                next = waiting.poll();
                if (next == null) {
                    free++;
                    return;
                }
            }
            next.run();
        }
    }
}
