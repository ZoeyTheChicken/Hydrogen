package me.parallax.hydrogen.client;

import java.util.ArrayList;
import java.util.List;

public class TickTimeCollector {

    private static final TickTimeCollector INSTANCE = new TickTimeCollector();
    private static final int MAX_TICKS = 2048;

    private final long[] tickTimesNanos = new long[MAX_TICKS];
    private int writeIndex = 0;
    private int tickCount = 0;
    private boolean collecting = false;

    private TickTimeCollector() {}

    public static TickTimeCollector getInstance() { return INSTANCE; }

    public synchronized void start() {
        writeIndex = 0;
        tickCount = 0;
        collecting = true;
    }

    public synchronized void stop() {
        collecting = false;
    }

    public synchronized void record(long nanos) {
        if (collecting && tickCount < MAX_TICKS) {
            tickTimesNanos[writeIndex] = nanos;
            writeIndex++;
            tickCount++;
        }
    }

    public synchronized List<Double> drainAndStop() {
        collecting = false;
        List<Double> copy = new ArrayList<>(tickCount);
        for (int i = 0; i < tickCount; i++) {
            copy.add(tickTimesNanos[i] / 1_000_000.0);
        }
        writeIndex = 0;
        tickCount = 0;
        return copy;
    }
}