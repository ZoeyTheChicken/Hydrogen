package me.parallax.hydrogen.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class BenchmarkReporter {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void writeToFile(BenchmarkResult hydrogen,
                                   BenchmarkResult vanilla,
                                   List<BenchmarkRunner.ScenarioResult> hydroScenarios,
                                   List<BenchmarkRunner.ScenarioResult> vanillaScenarios) {
        Path outputPath = FabricLoader.getInstance().getGameDir().resolve("bench.txt");

        try (BufferedWriter w = Files.newBufferedWriter(outputPath)) {

            String timestamp = LocalDateTime.now().format(DATE_FMT);

            line(w, "═══════════════════════════════════════════════════════════════");
            line(w, "  HYDROMARK REPORT (" + BenchmarkRunner.VERSION + ")");
            line(w, "  Generated:        " + timestamp);
            line(w, "  Hydrogen Version: " + getHydrogenVersion());
            line(w, "═══════════════════════════════════════════════════════════════");
            blank(w);

            // ── Overview ────────────────────────────────────────────────────
            section(w, "BENCHMARK OVERVIEW");
            row(w, "Phase 1 (Hydrogen)", "Optimizations ENABLED");
            row(w, "Phase 2 (Vanilla)",  "Optimizations DISABLED");
            row(w, "Baseline window",    BenchmarkRunner.SAMPLE_SECONDS_PUBLIC + "s per phase");
            row(w, "Cooldown",           BenchmarkRunner.COOLDOWN_SECONDS_PUBLIC + "s between phases");
            row(w, "Scenarios",          String.valueOf(hydroScenarios.size()));
            blank(w);

            // ── Scenario results ─────────────────────────────────────────────
            section(w, "SCENARIO RESULTS");
            for (int i = 0; i < hydroScenarios.size() && i < vanillaScenarios.size(); i++) {
                BenchmarkRunner.ScenarioResult hs = hydroScenarios.get(i);
                BenchmarkRunner.ScenarioResult vs = vanillaScenarios.get(i);

                line(w, "  ► " + hs.name());
                line(w, "  " + "─".repeat(60));
                header(w, "Metric", "Hydrogen", "Vanilla", "Delta");
                dRow(w, "TPS",       hs.avgTps(),     vs.avgTps(),     "tps", true);
                dRow(w, "Tick Time", hs.avgTickMs(),  vs.avgTickMs(),  "ms",  false);
                dRow(w, "FPS",       hs.avgFps(),     vs.avgFps(),     "fps", true);
                dRow(w, "Frame",     hs.avgFrameMs(), vs.avgFrameMs(), "ms",  false);
                w.write(String.format("  %-22s  H: %-10s  V: %s%n",
                        "Heap", hs.heapMB() + " MB", vs.heapMB() + " MB"));
                blank(w);
            }

            // ── Baseline TPS / Tick ──────────────────────────────────────────
            section(w, "BASELINE — SERVER PERFORMANCE (TPS & TICK TIME, " + BenchmarkRunner.SAMPLE_SECONDS_PUBLIC + "s)");
            header(w, "Metric", "Hydrogen", "Vanilla", "Delta");
            dRow(w, "Avg TPS",   hydrogen.avgTps,        vanilla.avgTps,        "tps", true);
            dRow(w, "Min TPS",   hydrogen.minTps,        vanilla.minTps,        "tps", true);
            dRow(w, "Max TPS",   hydrogen.maxTps,        vanilla.maxTps,        "tps", true);
            dRow(w, "Avg Tick",  hydrogen.avgTickTimeMs, vanilla.avgTickTimeMs, "ms",  false);
            dRow(w, "Min Tick",  hydrogen.minTickTimeMs, vanilla.minTickTimeMs, "ms",  false);
            dRow(w, "Max Tick",  hydrogen.maxTickTimeMs, vanilla.maxTickTimeMs, "ms",  false);
            dRow(w, "p95 Tick",  hydrogen.p95TickTimeMs, vanilla.p95TickTimeMs, "ms",  false);
            dRow(w, "p99 Tick",  hydrogen.p99TickTimeMs, vanilla.p99TickTimeMs, "ms",  false);
            blank(w);

            // ── Baseline FPS / Frame ─────────────────────────────────────────
            section(w, "BASELINE — CLIENT PERFORMANCE (FPS & FRAME TIME, " + BenchmarkRunner.SAMPLE_SECONDS_PUBLIC + "s)");
            header(w, "Metric", "Hydrogen", "Vanilla", "Delta");
            dRow(w, "Avg FPS",    hydrogen.avgFps,        vanilla.avgFps,        "fps", true);
            dRow(w, "Min FPS",    hydrogen.minFps,        vanilla.minFps,        "fps", true);
            dRow(w, "Max FPS",    hydrogen.maxFps,        vanilla.maxFps,        "fps", true);
            dRow(w, "Avg Frame",  hydrogen.avgFrameTimeMs, vanilla.avgFrameTimeMs, "ms", false);
            dRow(w, "Min Frame",  hydrogen.minFrameTimeMs, vanilla.minFrameTimeMs, "ms", false);
            dRow(w, "Max Frame",  hydrogen.maxFrameTimeMs, vanilla.maxFrameTimeMs, "ms", false);
            dRow(w, "p95 Frame",  hydrogen.p95FrameTimeMs, vanilla.p95FrameTimeMs, "ms", false);
            dRow(w, "p99 Frame",  hydrogen.p99FrameTimeMs, vanilla.p99FrameTimeMs, "ms", false);
            w.write(String.format("  %-22s  H: %-10s  V: %-10s  Δ: %s%n",
                    "Frame Drops (>33ms)",
                    hydrogen.frameDrops + " fr",
                    vanilla.frameDrops + " fr",
                    deltaStr(hydrogen.frameDrops, vanilla.frameDrops, false)));
            blank(w);

            // ── Memory & GC ──────────────────────────────────────────────────
            section(w, "MEMORY & GARBAGE COLLECTION");
            header(w, "Metric", "Hydrogen", "Vanilla", "Delta");
            w.write(String.format("  %-22s  H: %-10s  V: %-10s  Δ: %s%n",
                    "Avg Heap Used",
                    hydrogen.heapUsedMB + " MB",
                    vanilla.heapUsedMB + " MB",
                    deltaStr(hydrogen.heapUsedMB, vanilla.heapUsedMB, false)));
            w.write(String.format("  %-22s  H: %-10s  V: %s%n",
                    "Heap Max",
                    hydrogen.heapMaxMB + " MB",
                    vanilla.heapMaxMB + " MB"));
            w.write(String.format("  %-22s  H: %-10s  V: %-10s  Δ: %s%n",
                    "GC Pause Total",
                    hydrogen.gcPauseMs + " ms",
                    vanilla.gcPauseMs + " ms",
                    deltaStr(hydrogen.gcPauseMs, vanilla.gcPauseMs, false)));
            w.write(String.format("  %-22s  H: %-10s  V: %-10s  Δ: %s%n",
                    "GC Collections",
                    String.valueOf(hydrogen.gcCount),
                    String.valueOf(vanilla.gcCount),
                    deltaStr(hydrogen.gcCount, vanilla.gcCount, false)));
            blank(w);

            // ── World stats ──────────────────────────────────────────────────
            section(w, "WORLD STATS (end of baseline phase)");
            w.write(String.format("  %-22s  H: %-10s  V: %s%n",
                    "Entity Count",
                    String.valueOf(hydrogen.entityCount),
                    String.valueOf(vanilla.entityCount)));
            blank(w);

            // ── Sample counts ────────────────────────────────────────────────
            section(w, "SAMPLE COUNTS");
            w.write(String.format("  %-22s  H: %-10s  V: %s%n",
                    "Ticks Sampled",
                    String.valueOf(hydrogen.ticksSampled),
                    String.valueOf(vanilla.ticksSampled)));
            w.write(String.format("  %-22s  H: %-10s  V: %s%n",
                    "Frames Sampled",
                    String.valueOf(hydrogen.framesSampled),
                    String.valueOf(vanilla.framesSampled)));
            blank(w);

            // ── Summary ──────────────────────────────────────────────────────
            section(w, "SUMMARY");
            w.write(String.format("  TPS improvement:            %+.1f%%%n",
                    pctDelta(hydrogen.avgTps, vanilla.avgTps)));
            w.write(String.format("  Tick time reduction:        %+.1f%%%n",
                    pctDelta(vanilla.avgTickTimeMs, hydrogen.avgTickTimeMs)));
            w.write(String.format("  FPS improvement:            %+.1f%%%n",
                    pctDelta(hydrogen.avgFps, vanilla.avgFps)));
            w.write(String.format("  Frame time reduction:       %+.1f%%%n",
                    pctDelta(vanilla.avgFrameTimeMs, hydrogen.avgFrameTimeMs)));
            w.write(String.format("  GC pause reduction:         %s%n",
                    vanilla.gcPauseMs > 0
                            ? String.format("%+.1f%%", pctDelta(vanilla.gcPauseMs, hydrogen.gcPauseMs))
                            : "N/A"));

            // Best and worst scenarios for Hydrogen
            hydroScenarios.stream()
                    .max(java.util.Comparator.comparingDouble(s ->
                            pctDelta(s.avgFps(), vanillaScenarios.stream()
                                    .filter(v -> v.name().equals(s.name()))
                                    .mapToDouble(BenchmarkRunner.ScenarioResult::avgFps)
                                    .findFirst().orElse(1))))
                    .ifPresent(best -> {
                        try { w.write(String.format("  Best scenario (FPS):        %s%n", best.name())); }
                        catch (IOException ignored) {}
                    });
            hydroScenarios.stream()
                    .min(java.util.Comparator.comparingDouble(s ->
                            pctDelta(s.avgFps(), vanillaScenarios.stream()
                                    .filter(v -> v.name().equals(s.name()))
                                    .mapToDouble(BenchmarkRunner.ScenarioResult::avgFps)
                                    .findFirst().orElse(1))))
                    .ifPresent(worst -> {
                        try { w.write(String.format("  Worst scenario (FPS):       %s%n", worst.name())); }
                        catch (IOException ignored) {}
                    });

            blank(w);
            line(w, "═══════════════════════════════════════════════════════════════");
            line(w, "  End of Report — Hydromark " + BenchmarkRunner.VERSION);
            line(w, "═══════════════════════════════════════════════════════════════");

            HydrogenClient.LOGGER.info("[Hydromark] Report written to {}", outputPath);

        } catch (IOException e) {
            HydrogenClient.LOGGER.error("[Hydromark] Failed to write bench.txt", e);
        }
    }

    // ── Formatting helpers ─────────────────────────────────────────────────────
    private static void line(BufferedWriter w, String s) throws IOException {
        w.write(s); w.newLine();
    }

    private static void blank(BufferedWriter w) throws IOException { w.newLine(); }

    private static void section(BufferedWriter w, String title) throws IOException {
        line(w, "───────────────────────────────────────────────────────────────");
        line(w, "  " + title);
        line(w, "───────────────────────────────────────────────────────────────");
    }

    private static void header(BufferedWriter w, String m, String h, String v, String d)
            throws IOException {
        w.write(String.format("  %-22s  %-12s  %-12s  %s%n", m, h, v, d));
        line(w, "  " + "─".repeat(60));
    }

    private static void row(BufferedWriter w, String key, String val) throws IOException {
        w.write(String.format("  %-22s  %s%n", key, val));
    }

    private static void dRow(BufferedWriter w, String metric,
                             double h, double v, String unit,
                             boolean higherIsBetter) throws IOException {
        w.write(String.format("  %-22s  H: %-10s  V: %-10s  Δ: %s%n",
                metric,
                String.format("%.2f %s", h, unit),
                String.format("%.2f %s", v, unit),
                deltaStr(h, v, higherIsBetter)));
    }

    private static String deltaStr(double h, double v, boolean higherIsBetter) {
        if (v == 0) return "N/A";
        double pct = ((h - v) / v) * 100.0;
        String sign = pct >= 0 ? "+" : "";
        String label = String.format("%s%.1f%%", sign, pct);
        boolean improved = higherIsBetter ? pct > 0 : pct < 0;
        return improved ? label + " [IMPROVEMENT]"
                : (Math.abs(pct) < 1.0 ? label + " [SIMILAR]" : label + " [REGRESSION]");
    }

    private static String deltaStr(long h, long v, boolean higherIsBetter) {
        return deltaStr((double) h, (double) v, higherIsBetter);
    }

    private static double pctDelta(double improved, double baseline) {
        if (baseline == 0) return 0;
        return ((improved - baseline) / baseline) * 100.0;
    }

    private static double pctDelta(long improved, long baseline) {
        return pctDelta((double) improved, (double) baseline);
    }

    private static String getHydrogenVersion() {
        return FabricLoader.getInstance()
                .getModContainer("hydrogen")
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }
}