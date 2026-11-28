package lab3.part1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Queue;

public final class Acc {
    static final int TOP = 10;

    public long count;
    public long thWork;

    public List<Long> thWorks = null;

    static final Comparator<int[]> CMP = new Cmp();

    private static class Cmp implements Comparator<int[]> {
        @Override
        public int compare(int[] left, int[] right) {
            return left[0] > right[0] ? -1
                    : left[0] < right[0] ? 1
                      : left[1] > right[1] ? -1
                        : left[1] < right[1] ? 1
                          : left[2] > right[2] ? -1
                            : left[2] < right[2] ? 1
                              : left[3] > right[3] ? -1
                                : left[3] < right[3] ? 1
                                  : Integer.compare(right[4], left[4]);

        }
    }

    // price, duration, id1, id2, id3
    Queue<int[]> top10 = new PriorityQueue<>(CMP);

    void offer(int price, int duration, int f1, int f2, int f3) {
        count++;
        thWork++;

        if (top10.size() < TOP) {
            top10.add(new int[]{price, duration, f1, f2, f3});
            return;
        }

        int[] worst = top10.peek();
        if (price > worst[0]) {
            return;
        }

        int[] pretender = new int[]{price, duration, f1, f2, f3};
        if (price == worst[0] && CMP.compare(pretender, worst) <= 0) {
            return;
        }

        top10.poll();
        top10.add(pretender);
    }

    Acc merge(Acc other) {
        count += other.count;
        top10.addAll(other.top10);
        while (top10.size() > TOP) {
            top10.remove();
        }

        if (thWorks == null) {
            thWorks = new ArrayList<>();
            thWorks.add(thWork);
        }

        thWorks.add(other.thWork);
        return this;
    }

    Acc sumMerge(Acc other) {
        count += other.count;
        thWork += other.thWork;
        top10.addAll(other.top10);
        while (top10.size() > TOP) {
            top10.remove();
        }

        return this;
    }

    public List<String> topLines() {
        return top10.stream().sorted(CMP.reversed()).map((int[] f) -> {
            StringBuilder sb = new StringBuilder();
            sb.append("  ");
            sb.append(f[0]);
            sb.append(" ");
            sb.append(f[1]);
            sb.append(" ");
            sb.append(f[2]);
            if (f[3] != -1) {
                sb.append("-");
                sb.append(f[3]);

                if (f[4] != -1) {
                    sb.append("-");
                    sb.append(f[4]);
                }
            }
            return sb.toString();
        }).toList();
    }
}
