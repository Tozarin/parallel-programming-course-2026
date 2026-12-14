import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;

import static java.nio.charset.StandardCharsets.UTF_8;

final class StudentWorker {
    static int partition(String category, int partitions) {
        return Math.floorMod(category.hashCode(), partitions);
    }

    static void map(Broker.Chunk chunk, int partitions, int level, Broker broker) throws Exception {
        switch (level) {
            case 1 -> StudentWorkerLevel1.map(chunk, partitions, broker);
            case 2 -> StudentWorkerLevel2.map(chunk, partitions, broker);
            case 3 -> StudentWorkerLevel3.map(chunk, partitions, broker);
            case 4 -> StudentWorkerLevel4.map(chunk, partitions, broker);
            default -> throw new UnsupportedOperationException("TODO: map for level " + level);
        }
    }

    static void reduce(int partition, int level, Broker broker) throws Exception {
        switch (level) {
            case 1, 2, 3 -> StudentWorkerLevel1.reduce(partition, broker);
            case 4 -> StudentWorkerLevel4.reduce(partition, broker);
            default -> throw new UnsupportedOperationException("TODO: reduce for level " + level);
        }
    }
}

final class StudentWorkerLevel1 {
    static void map(Broker.Chunk chunk, int partitions, Broker broker) throws Exception {
        for (String row : chunk.rows()) {
            String[] fields = row.split(",", -1);
            if (!fields[3].equals("PAID")) continue;
            String category = fields[1];
            broker.append(StudentWorker.partition(category, partitions), fields[0], category,
                    Long.parseLong(fields[2]));
        }

        broker.ack(chunk.tag());
    }

    static void reduce(int partition, Broker broker) throws Exception {

        var totals = new HashMap<String, Long>();
        int offset = broker.offset(partition);

        while (true) {
            Broker.Batch batch = broker.read(partition, offset, 64);
            if (batch.state() == Broker.State.EOF) break;

            if (batch.state() == Broker.State.WAIT) {
                Thread.sleep(5);
                continue;
            }

            for (Broker.Record record : batch.records()) {
                totals.merge(record.category(), record.value(), Long::sum);
                offset = record.offset() + 1;
            }

            broker.commit(partition, offset);
        }

        for (var entry : totals.entrySet()) {
            if (entry.getValue() != 0L) {
                broker.result(partition, entry.getKey(), entry.getValue());
            }
        }
    }
}

final class StudentWorkerLevel2 {
    static void map(Broker.Chunk chunk, int partitions, Broker broker) throws Exception {
        var totals = new HashMap<String, Long>();

        for (String row : chunk.rows()) {
            String[] fields = row.split(",", -1);
            if (!fields[3].equals("PAID")) continue;
            totals.merge(fields[1], Long.parseLong(fields[2]), Long::sum);
        }

        publish(chunk, partitions, broker, totals);
    }

    static void publish(
            Broker.Chunk chunk, int partitions,
            Broker broker,
            HashMap<String, Long> totals
    ) throws Exception {

        int contribution = 0;
        for (var entry : totals.entrySet()) {
            String category = entry.getKey();
            String key = chunk.id() + ":" + contribution++;
            broker.append(StudentWorker.partition(category, partitions), key, category, entry.getValue());
        }

        broker.ack(chunk.tag());
    }
}

final class StudentWorkerLevel3 {
    static void map(Broker.Chunk chunk, int partitions, Broker broker) throws Exception {
        StudentWorkerLevel2.publish(chunk, partitions, broker, collectTotals(chunk, broker));
    }

    static HashMap<String, Long> collectTotals(Broker.Chunk chunk, Broker broker) throws Exception {
        var totals = new HashMap<String, Long>();
        for (String row : chunk.rows()) {
            String[] fields = row.split(",", -1);
            long amount = validatedAmount(fields);
            if (amount < 0) {
                broker.dlq(row);
                continue;
            }

            if (fields[3].equals("PAID")) {
                totals.merge(fields[1], amount, Long::sum);
            }
        }

        return totals;
    }

    private static long validatedAmount(String[] fields) {
        if (fields.length != 4 || fields[0].isBlank() || fields[1].isBlank()) return -1;
        if (!fields[3].equals("PAID") && !fields[3].equals("PENDING")
                && !fields[3].equals("CANCELLED")) return -1;

        String amount = fields[2];
        if (amount.isEmpty()) return -1;

        for (int i = 0; i < amount.length(); i++) {
            char digit = amount.charAt(i);
            if (digit < '0' || digit > '9') return -1;
        }

        try {
            return Long.parseLong(amount);
        } catch (NumberFormatException overflow) {
            return -1;
        }
    }
}

final class StudentWorkerLevel4 {
    static void map(Broker.Chunk chunk, int partitions, Broker broker) throws Exception {
        var totals = StudentWorkerLevel3.collectTotals(chunk, broker);
        var encoder = Base64.getUrlEncoder().withoutPadding();

        for (var entry : totals.entrySet()) {
            String category = entry.getKey();
            String key = chunk.id() + ":" + encoder.encodeToString(category.getBytes(UTF_8));
            broker.append(StudentWorker.partition(category, partitions), key, category, entry.getValue());
        }

        broker.ack(chunk.tag());
    }

    static void reduce(int partition, Broker broker) throws Exception {
        var seenKeys = new HashSet<String>();
        var totals = new HashMap<String, Long>();
        int offset = broker.offset(partition);

        while (true) {
            Broker.Batch batch = broker.read(partition, offset, 64);
            if (batch.state() == Broker.State.EOF) break;

            if (batch.state() == Broker.State.WAIT) {
                Thread.sleep(5);
                continue;
            }

            for (Broker.Record record : batch.records()) {
                if (seenKeys.add(record.key())) {
                    totals.merge(record.category(), record.value(), Long::sum);
                }
                offset = record.offset() + 1;
            }

            broker.commit(partition, offset);
        }

        for (var entry : totals.entrySet()) {
            if (entry.getValue() != 0L) {
                broker.result(partition, entry.getKey(), entry.getValue());
            }
        }
    }
}
