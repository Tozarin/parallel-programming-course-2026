package lab3.part1;

import lab3.Schedule;

public final class Index {
    static final int MIN_TRANSFER = 60;
    static final int MAX_TRANSFER = 360;

    private final int airportCount;

    final FlightTable byAirport;
    final FlightTable bySegment;

    public Index(Schedule schedule) {
        airportCount = schedule.nAirports;
        byAirport = FlightTable.build(schedule, airportCount, schedule::from);
        bySegment = FlightTable.build(schedule, airportCount * airportCount,
                flight -> segment(schedule.from(flight), schedule.to(flight)));
    }

    int segment(int from, int to) {
        return from * airportCount + to;
    }

    int firstFlightsFrom(int airport, int day) {
        return byAirport.firstDepartureAtOrAfter(airport, day * Solver.DAY);
    }

    int firstFlightsEnd(int airport, int day) {
        return byAirport.firstDepartureAtOrAfter(airport, (day + 1) * Solver.DAY);
    }

    static int transferFrom(FlightTable table, int group, int arrival) {
        return table.firstDepartureAtOrAfter(group, arrival + MIN_TRANSFER);
    }

    static int transferEnd(FlightTable table, int group, int arrival) {
        return table.firstDepartureAtOrAfter(group, arrival + MAX_TRANSFER + 1);
    }
}
