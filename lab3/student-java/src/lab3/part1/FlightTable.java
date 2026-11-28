package lab3.part1;

import lab3.Schedule;

import java.util.Arrays;
import java.util.function.IntUnaryOperator;

public final class FlightTable {
    private final int[] offsets;

    public final int[] dep;
    public final int[] arr;
    public final int[] to;
    public final int[] price;
    public final int[] id;

    private FlightTable(int[] offsets, int[] dep, int[] arr, int[] to, int[] price, int[] id) {
        this.offsets = offsets;
        this.dep = dep;
        this.arr = arr;
        this.to = to;
        this.price = price;
        this.id = id;
    }

    public int start(int group) {
        return offsets[group];
    }

    public int end(int group) {
        return offsets[group + 1];
    }

    public int firstDepartureAtOrAfter(int group, int time) {
        int lo = start(group);
        int hi = end(group);
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (dep[mid] < time) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    public static FlightTable build(Schedule schedule, int groupCount, IntUnaryOperator groupOf) {
        int n = schedule.nFlights;

        int[] groups = new int[n];
        int[] departures = new int[n];
        for (int flight = 0; flight < n; flight++) {
            groups[flight] = groupOf.applyAsInt(flight);
            departures[flight] = schedule.dep(flight);
        }

        int[] offsets = groupOffsets(groups, groupCount);
        int[] order = groupedFlightIds(groups, offsets);
        for (int g = 0; g < groupCount; g++) {
            sortByDeparture(order, offsets[g], offsets[g + 1], departures);
        }

        int[] dep = new int[n];
        int[] arr = new int[n];
        int[] to = new int[n];
        int[] price = new int[n];
        for (int pos = 0; pos < n; pos++) {
            int flight = order[pos];
            dep[pos] = departures[flight];
            arr[pos] = schedule.arr(flight);
            to[pos] = schedule.to(flight);
            price[pos] = schedule.price(flight);
        }
        return new FlightTable(offsets, dep, arr, to, price, order);
    }

    private static int[] groupOffsets(int[] groups, int groupCount) {
        int[] offsets = new int[groupCount + 1];
        for (int g : groups) {
            offsets[g + 1]++;
        }
        for (int g = 0; g < groupCount; g++) {
            offsets[g + 1] += offsets[g];
        }
        return offsets;
    }

    private static int[] groupedFlightIds(int[] groups, int[] offsets) {
        int[] next = Arrays.copyOf(offsets, offsets.length - 1);
        int[] order = new int[groups.length];
        for (int flight = 0; flight < groups.length; flight++) {
            order[next[groups[flight]]++] = flight;
        }
        return order;
    }

    private static void sortByDeparture(int[] order, int from, int to, int[] departures) {
        if (to - from < 2) {
            return;
        }
        long[] keys = new long[to - from];
        for (int i = from; i < to; i++) {
            keys[i - from] = ((long) departures[order[i]] << 32) | order[i];
        }
        Arrays.sort(keys);
        for (int i = from; i < to; i++) {
            order[i] = (int) keys[i - from];
        }
    }
}
