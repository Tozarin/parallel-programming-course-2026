package lab3.part1;

import java.nio.file.Path;

public record Config(
        String mode,
        int threads,
        int threshold,
        int repeat,
        int warmup,
        Path schedule,
        Path queries
) {
    public static Config parse(String[] args) {
        String mode = "seq";
        int threads = Runtime.getRuntime().availableProcessors();
        int threshold = 16;
        int repeat = 1;
        int warmup = 3;
        Path schedule = Path.of("../data/schedule.bin");
        Path queries = Path.of("../data/queries.txt");

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--mode" -> mode = args[++i];
                case "--threads" -> threads = Integer.parseInt(args[++i]);
                case "--threshold" -> threshold = Integer.parseInt(args[++i]);
                case "--repeat" -> repeat = Integer.parseInt(args[++i]);
                case "--warmup" -> warmup = Integer.parseInt(args[++i]);
                case "--schedule" -> schedule = Path.of(args[++i]);
                case "--queries" -> queries = Path.of(args[++i]);
                default -> throw new IllegalArgumentException("unknown arg: " + args[i]);
            }
        }

        return new Config(mode, threads, threshold, repeat, warmup, schedule, queries);
    }
}
