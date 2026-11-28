package lab3;

import lab3.part1.Acc;
import lab3.part1.Config;
import lab3.part1.Index;
import lab3.part1.Query;
import lab3.part1.Solver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class Scheduler {

    record SolveAnswer(long ms, Acc acc) implements Comparable<SolveAnswer> {
        @Override
        public int compareTo(SolveAnswer other) {
            return (int) (ms - other.ms);
        }
    }

    static List<Query> readQueries(Path file) throws IOException {
        List<Query> res = new ArrayList<>();

        int i = 1;
        for (String line : Files.readAllLines(file)) {
            line = line.strip();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\s+");
            res.add(new Query(i++, p[0], p[1], Integer.parseInt(p[2])));
        }

        return res;
    }

    static SolveAnswer solveQuery(Schedule schedule, Index idx, Solver solver, Query q) throws InterruptedException {
        int from = schedule.airportId(q.from());
        int to = schedule.airportId(q.to());

        long t = System.nanoTime();
        Acc acc = solver.solve(idx, from, to, q.day());
        long ms = (System.nanoTime() - t) / 1_000_000;

        return new SolveAnswer(ms, acc);
    }

    static long warmup(Schedule schedule, Index idx, Solver solver, List<Query> queries, int n) {
        return queries.stream()
                .limit(n)
                .mapToLong(q -> {
                    try {
                        return solveQuery(schedule, idx, solver, q).ms();
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                })
                .sum();
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Config cfg = Config.parse(args);
        Schedule schedule = Schedule.open(cfg.schedule());
        Index idx = new Index(schedule);
        List<Query> queries = readQueries(cfg.queries());
        try (Solver solver = Solver.create(cfg)) {
            run(schedule, idx, solver, queries, cfg);
        }
    }

    private static void run(Schedule schedule, Index idx, Solver solver, List<Query> queries, Config cfg)
            throws InterruptedException {
        long warmupTime = warmup(schedule, idx, solver, queries, cfg.warmup());
        System.err.printf("warmup ms=%d%n", warmupTime);

        for (Query q : queries) {

            SolveAnswer[] answs = new SolveAnswer[cfg.repeat()];

            for (int i = 0; i < cfg.repeat(); i++) {
                answs[i] = solveQuery(schedule, idx, solver, q);
            }

            SolveAnswer answ = Arrays.stream(answs).sorted(SolveAnswer::compareTo).toList().get(cfg.repeat() / 2);

            System.out.printf(
                    "Q%d %s %s %d count=%d ms=%d%n",
                    q.index(),
                    q.from(),
                    q.to(),
                    q.day(),
                    answ.acc().count,
                    answ.ms()
            );

            for (String line : answ.acc().topLines()) {
                System.out.println(line);
            }

            List<Long> works = answ.acc().thWorks;
            if (works != null) {
                System.err.printf("Q%d thread works%n", q.index());
                for (int i = 0; i < works.size(); i++) {
                    System.err.printf("  Th%d %d%n", i, works.get(i));
                }
            }
        }
    }
}
