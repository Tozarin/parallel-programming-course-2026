package lab3.part1;

public final class SeqSolver implements Solver {
    @Override
    public Acc solve(Index idx, int from, int to, int day) {
        Acc acc = new Acc();
        enumerate(idx, from, to, idx.firstFlightsFrom(from, day), idx.firstFlightsEnd(from, day), acc);
        return acc;
    }

    static void enumerate(Index idx, int from, int to, int low, int high, Acc acc) {
        FlightTable flights = idx.byAirport;
        FlightTable segments = idx.bySegment;

        for (int first = low; first < high; first++) {
            int a = flights.to[first];
            int start = flights.dep[first];

            if (a == to) {
                acc.offer(flights.price[first], flights.arr[first] - start, flights.id[first], -1, -1);
                continue;
            }

            int secondEnd = Index.transferEnd(flights, a, flights.arr[first]);
            for (int second = Index.transferFrom(flights, a, flights.arr[first]); second < secondEnd; second++) {
                int b = flights.to[second];
                if (b == from) continue;

                int price12 = flights.price[first] + flights.price[second];
                if (b == to) {
                    acc.offer(price12, flights.arr[second] - start, flights.id[first], flights.id[second], -1);
                    continue;
                }

                int segment = idx.segment(b, to);
                int thirdEnd = Index.transferEnd(segments, segment, flights.arr[second]);
                for (int third = Index.transferFrom(segments, segment, flights.arr[second]); third < thirdEnd; third++) {
                    acc.offer(
                            price12 + segments.price[third],
                            segments.arr[third] - start,
                            flights.id[first],
                            flights.id[second],
                            segments.id[third]
                    );
                }
            }
        }
    }
}
