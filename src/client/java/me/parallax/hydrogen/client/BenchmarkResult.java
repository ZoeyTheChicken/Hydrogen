package me.parallax.hydrogen.client;

/**
 * Stores all collected metrics from one benchmark phase (Hydrogen ON or Vanilla).
 */
public class BenchmarkResult {

    public final String label;

    // Timing
    public double avgTickTimeMs   = 0;
    public double minTickTimeMs   = Double.MAX_VALUE;
    public double maxTickTimeMs   = 0;
    public double p95TickTimeMs   = 0;  // 95th-percentile tick time
    public double p99TickTimeMs   = 0;  // 99th-percentile tick time

    // TPS (server-side)
    public double avgTps          = 0;
    public double minTps          = Double.MAX_VALUE;
    public double maxTps          = 0;

    // Frame time (client-side, collected via a mixin that hooks into GameRenderer)
    public double avgFrameTimeMs  = 0;
    public double minFrameTimeMs  = Double.MAX_VALUE;
    public double maxFrameTimeMs  = 0;
    public double p95FrameTimeMs  = 0;
    public double p99FrameTimeMs  = 0;
    public double avgFps          = 0;
    public double minFps          = Double.MAX_VALUE;
    public double maxFps          = 0;
    public long   frameDrops      = 0;  // frames that took > 33.3ms (< 30 FPS equivalent)

    // Memory
    public long   heapUsedMB      = 0;  // average used heap in MB
    public long   heapMaxMB       = 0;

    // GC
    public long   gcPauseMs       = 0;  // total GC pause accumulated during the run
    public long   gcCount         = 0;

    // Chunk loading
    public long   chunksLoaded    = 0;
    public double avgChunkLoadMs  = 0;

    // Entity / block-entity counts (snapshot at end of run)
    public int    entityCount     = 0;
    public int    blockEntityCount= 0;
    public int    particleCount   = 0;  // client-side

    // Duration
    public long   durationMs      = 0;
    public int    ticksSampled    = 0;
    public int    framesSampled   = 0;

    public BenchmarkResult(String label) {
        this.label = label;
    }
}