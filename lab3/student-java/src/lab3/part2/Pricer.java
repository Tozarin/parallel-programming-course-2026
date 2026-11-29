package lab3.part2;

import lab3.Answer;
import lab3.Answer.RouteResult;
import lab3.Flight;
import lab3.PriceKey;
import lab3.PriceResult;
import lab3.Search;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Pricer {
    static final long SAFETY_NANOS = 15_000_000;

    private Pricer() {}

    static Set<PriceKey> keys(Search s) {
        Set<PriceKey> keys = new HashSet<>();
        for (Search.Route r : s.routes()) {
            for (Flight f : r.flights()) {
                keys.add(f.priceKey());
            }
        }
        return keys;
    }

    static Answer buildAnswer(Search s, Map<PriceKey, PriceResult> answers) {
        List<RouteResult> results = new ArrayList<>(s.routes().size());
        for (Search.Route r : s.routes()) {
            int sum = 0;
            RouteResult res = null;
            for (Flight f : r.flights()) {
                PriceResult answ = answers.get(f.priceKey());
                if (answ != null && answ.ok()) {
                    int price = answ.priceOf(f.id());
                    if (price == -1) {
                        res = RouteResult.NO_SEATS;
                        break;
                    }

                    sum += price;
                } else {
                    res = RouteResult.UNPRICED;
                }
            }

            res = res == null ? RouteResult.priced(sum) : res;

            results.add(res);
        }
        return Answer.of(s, results);
    }
}
