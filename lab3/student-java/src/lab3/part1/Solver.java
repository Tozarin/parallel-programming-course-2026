package lab3.part1;

public interface Solver extends AutoCloseable {
    int DAY = 1440;

    Acc solve(Index idx, int from, int to, int day) throws InterruptedException;

    @Override
    default void close() {
    }

    static Solver create(Config cfg) {
        return switch (cfg.mode()) {
            case "seq" -> new SeqSolver();
            case "threads" -> new ThreadsSolver(cfg.threads(), cfg.threshold());
            case "fj" -> new ForkJoinSolver(cfg.threads(), cfg.threshold());
            default -> throw new IllegalArgumentException("unknown mode: " + cfg.mode());
        };
    }
}
