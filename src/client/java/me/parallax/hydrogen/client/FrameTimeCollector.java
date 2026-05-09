package me.parallax.hydrogen.client;

import java.util.ArrayList;
import java.util.List;

public class FrameTimeCollector {

    private static final FrameTimeCollector INSTANCE = new FrameTimeCollector();
    private static final int MAX_FRAMES = 4096;

    private final long[] frameTimesMicros = new long[MAX_FRAMES];
    private int writeIndex = 0;
    private int frameCount = 0;
    private boolean collecting = false;
    private long frameDropThresholdMs = 33; // < 30 FPS

    private FrameTimeCollector() {}

    public static FrameTimeCollector getInstance() {
        return INSTANCE;
    }

    public synchronized void start() {
        writeIndex = 0;
        frameCount = 0;
        collecting = true;
    }

    public synchronized void stop() {
        collecting = false;
    }

    public synchronized void record(double frameTimeMs) {
        if (collecting && frameCount < MAX_FRAMES) {
            frameTimesMicros[writeIndex] = (long)(frameTimeMs * 1000.0);
            writeIndex++;
            frameCount++;
        }
    }

    public synchronized List<Double> drainAndStop() {
        collecting = false;
        List<Double> copy = new ArrayList<>(frameCount);
        for (int i = 0; i < frameCount; i++) {
            copy.add(frameTimesMicros[i] / 1000.0);
        }
        writeIndex = 0;
        frameCount = 0;
        return copy;
    }

    public long getFrameDropThresholdMs() { return frameDropThresholdMs; }
}