package me.parallax.hydrogen.client;

import me.parallax.hydrogen.Hydrogen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class BenchmarkRunner {

    public static final String VERSION              = "v0.2.1";
    public static final int   SERVER_WARMUP_SEC    = 35;
    private static final int   SCENARIO_WARMUP_SEC  = 20;
    private static final int   SCENARIO_RUNS        = 4;
    private static final int   SAMPLE_SECONDS       = 15;
    private static final int   PHASE_COOLDOWN_SEC   = 40;
    private static final int   BASELINE_SECONDS     = 30;
    private static final long  TARGET_TPS           = 20;

    public static final int SAMPLE_SECONDS_PUBLIC   = SAMPLE_SECONDS;
    public static final int COOLDOWN_SECONDS_PUBLIC = PHASE_COOLDOWN_SEC;

    private static final AtomicBoolean running = new AtomicBoolean(false);
    public static boolean isRunning() { return running.get(); }

    public record ScenarioResult(
            String name,
            double avgTps,    double minTps,    double maxTps,
            double avgTickMs, double minTickMs, double maxTickMs,
            double avgFps,    double minFps,    double maxFps,
            double avgFrameMs,
            double p95FrameMs, double p99FrameMs,
            long   heapMB,
            long   gcPauseMs,
            int    runs
    ) {}

    private record RunSample(
            double avgTps, double minTps, double maxTps,
            double avgTickMs, double minTickMs, double maxTickMs,
            double avgFps, double minFps, double maxFps,
            double avgFrameMs, double p95FrameMs, double p99FrameMs,
            long heapMB, long gcPauseMs
    ) {}

    public static void run(ServerCommandSource source) {
        if (!running.compareAndSet(false, true)) return;

        MinecraftServer server = source.getServer();

        try {
            sendSection(source, "⏳ Server Warmup (" + SERVER_WARMUP_SEC + "s)", Formatting.GRAY);
            sendInfo(source, "Allowing server to fully stabilise before testing...", Formatting.GRAY);
            countdown(source, SERVER_WARMUP_SEC);

            sendSection(source, "▶ Phase 1 — Hydrogen ENABLED", Formatting.GREEN);
            List<ScenarioResult> hydroScenarios = runAllScenarios(server, source);
            BenchmarkResult hydrogenResult = runBaselineSample(server, source, "Hydrogen");

            sendSection(source, "⏸ Phase Transition Cooldown (" + PHASE_COOLDOWN_SEC + "s)", Formatting.YELLOW);
            sendInfo(source, "Disabling Hydrogen optimizations...", Formatting.YELLOW);
            OptimizationManager.setEnabled(false);
            sendInfo(source, "Waiting for server to fully stabilise in Vanilla mode...", Formatting.GRAY);
            countdown(source, PHASE_COOLDOWN_SEC);

            sendSection(source, "▶ Phase 2 — Vanilla (Hydrogen DISABLED)", Formatting.AQUA);
            List<ScenarioResult> vanillaScenarios = runAllScenarios(server, source);
            BenchmarkResult vanillaResult = runBaselineSample(server, source, "Vanilla");

            OptimizationManager.setEnabled(true);
            sendInfo(source, "✔ Hydrogen re-enabled.", Formatting.GREEN);

            reportResults(source, hydrogenResult, vanillaResult, hydroScenarios, vanillaScenarios);
            BenchmarkReporter.writeToFile(hydrogenResult, vanillaResult, hydroScenarios, vanillaScenarios);

        } catch (Exception e) {
            source.sendFeedback(() -> Text.literal("[Hydromark] Benchmark error: " + e.getMessage())
                    .formatted(Formatting.RED), false);
            HydrogenClient.LOGGER.error("Hydromark benchmark failed", e);
            OptimizationManager.setEnabled(true);
        } finally {
            running.set(false);
        }
    }

    private static List<ScenarioResult> runAllScenarios(MinecraftServer server,
                                                        ServerCommandSource source)
            throws InterruptedException {
        List<ScenarioResult> results = new ArrayList<>();
        ServerWorld world = server.getOverworld();
        ServerWorld nether = server.getWorld(net.minecraft.world.World.NETHER);

        record Scenario(String name, ScenarioSetup setup, ServerWorld targetWorld) {}
        List<Scenario> scenarios = List.of(
                new Scenario("TNT Explosion (25 blocks)",          BenchmarkRunner::scenarioTnt,           world),
                new Scenario("Chicken Mob Swarm (400 entities)",   BenchmarkRunner::scenarioChickenSwarm,  world),
                new Scenario("Ambient Village (35 entities)",      BenchmarkRunner::scenarioVillage,        world),
                new Scenario("Nether Environment",                  BenchmarkRunner::scenarioNether,         nether != null ? nether : world),
                new Scenario("Chunk Loading Stress (9x9)",         BenchmarkRunner::scenarioChunkLoad,      world),
                new Scenario("Item Entity Flood (200 items)",      BenchmarkRunner::scenarioItemFlood,      world),
                new Scenario("Redstone Clock Stress",              BenchmarkRunner::scenarioRedstone,       world),
                new Scenario("Falling Sand Storm (150 blocks)",    BenchmarkRunner::scenarioFallingSand,    world),
                new Scenario("Mixed Entity Chaos (300 entities)",  BenchmarkRunner::scenarioMixedChaos,    world),
                new Scenario("Wither Boss Spawn",                  BenchmarkRunner::scenarioWitherBoss,    world),
                new Scenario("Lightning Storm (50 strikes)",       BenchmarkRunner::scenarioLightning,     world),
                new Scenario("Piston Array (100 pistons)",         BenchmarkRunner::scenarioPistonArray,   world)
        );

        for (Scenario scenario : scenarios) {
            results.add(runScenarioMultiple(server, source, scenario.targetWorld(),
                    scenario.name(), scenario.setup()));
        }

        return results;
    }

    private static ScenarioResult runScenarioMultiple(MinecraftServer server,
                                                      ServerCommandSource source,
                                                      ServerWorld world,
                                                      String name,
                                                      ScenarioSetup setup)
            throws InterruptedException {
        sendHeader(source, "Scenario: " + name + " (" + SCENARIO_RUNS + " runs)");

        List<RunSample> samples = new ArrayList<>();

        for (int run = 1; run <= SCENARIO_RUNS; run++) {
            final int runNum = run;
            sendInfo(source, "  Run " + run + "/" + SCENARIO_RUNS + " — warming up (" + SCENARIO_WARMUP_SEC + "s)...", Formatting.GRAY);

            setup.run(world);

            countdown(source, SCENARIO_WARMUP_SEC);

            sendInfo(source, "  Run " + runNum + "/" + SCENARIO_RUNS + " — sampling (" + SAMPLE_SECONDS + "s)...", Formatting.YELLOW);
            RunSample sample = sampleRun(source, server, world);
            samples.add(sample);

            sendInfo(source, "  Run " + runNum + "/" + SCENARIO_RUNS + " complete — "
                    + fmt1(sample.avgTps()) + " TPS, "
                    + fmt1(sample.avgFps()) + " FPS, "
                    + fmt2(sample.avgTickMs()) + "ms tick", Formatting.GREEN);

            cleanup(world);

            if (run < SCENARIO_RUNS) {
                sendInfo(source, "  Cooldown before next run...", Formatting.GRAY);
                sleep(5000);
            }
        }

        cleanup(world);

        return averageSamples(name, samples);
    }

    private static RunSample sampleRun(ServerCommandSource source,
                                       MinecraftServer server,
                                       ServerWorld world) throws InterruptedException {
        TickTimeCollector tickCol   = TickTimeCollector.getInstance();
        FrameTimeCollector frameCol = FrameTimeCollector.getInstance();
        tickCol.start();
        frameCol.start();

        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        long gcTimeBefore = getTotalGcTime();
        long heapTotal = 0;

        for (int i = 0; i < SAMPLE_SECONDS; i++) {
            sleep(1000);
            heapTotal += mem.getHeapMemoryUsage().getUsed() / (1024 * 1024);
        }

        List<Double> ticks  = tickCol.drainAndStop();
        List<Double> frames = frameCol.drainAndStop();
        long gcPauseMs = getTotalGcTime() - gcTimeBefore;
        long heapMB    = heapTotal / SAMPLE_SECONDS;

        double avgTps = 0, minTps = 0, maxTps = 0;
        double avgTickMs = 0, minTickMs = 0, maxTickMs = 0;
        if (!ticks.isEmpty()) {
            Collections.sort(ticks);
            avgTickMs = mean(ticks);
            minTickMs = ticks.get(0);
            maxTickMs = ticks.get(ticks.size() - 1);
            avgTps = Math.min(TARGET_TPS, 1000.0 / avgTickMs);
            minTps = Math.min(TARGET_TPS, 1000.0 / maxTickMs);
            maxTps = Math.min(TARGET_TPS, 1000.0 / minTickMs);
        }

        double avgFps = 0, minFps = 0, maxFps = 0;
        double avgFrameMs = 0, p95FrameMs = 0, p99FrameMs = 0;
        if (!frames.isEmpty()) {
            List<Double> sf = new ArrayList<>(frames);
            Collections.sort(sf);
            avgFrameMs  = mean(frames);
            p95FrameMs  = percentile(sf, 95);
            p99FrameMs  = percentile(sf, 99);
            avgFps      = frames.stream().mapToDouble(t -> 1000.0 / t).average().orElse(0);
            minFps      = 1000.0 / sf.get(sf.size() - 1);
            maxFps      = 1000.0 / sf.get(0);
        }

        return new RunSample(avgTps, minTps, maxTps,
                avgTickMs, minTickMs, maxTickMs,
                avgFps, minFps, maxFps,
                avgFrameMs, p95FrameMs, p99FrameMs,
                heapMB, gcPauseMs);
    }

    private static ScenarioResult averageSamples(String name, List<RunSample> samples) {
        int n = samples.size();
        return new ScenarioResult(
                name,
                samples.stream().mapToDouble(RunSample::avgTps).average().orElse(0),
                samples.stream().mapToDouble(RunSample::minTps).average().orElse(0),
                samples.stream().mapToDouble(RunSample::maxTps).average().orElse(0),
                samples.stream().mapToDouble(RunSample::avgTickMs).average().orElse(0),
                samples.stream().mapToDouble(RunSample::minTickMs).average().orElse(0),
                samples.stream().mapToDouble(RunSample::maxTickMs).average().orElse(0),
                samples.stream().mapToDouble(RunSample::avgFps).average().orElse(0),
                samples.stream().mapToDouble(RunSample::minFps).average().orElse(0),
                samples.stream().mapToDouble(RunSample::maxFps).average().orElse(0),
                samples.stream().mapToDouble(RunSample::avgFrameMs).average().orElse(0),
                samples.stream().mapToDouble(RunSample::p95FrameMs).average().orElse(0),
                samples.stream().mapToDouble(RunSample::p99FrameMs).average().orElse(0),
                (long) samples.stream().mapToLong(RunSample::heapMB).average().orElse(0),
                samples.stream().mapToLong(RunSample::gcPauseMs).sum(),
                n
        );
    }

    @FunctionalInterface
    interface ScenarioSetup { void run(ServerWorld world); }

    private static void scenarioTnt(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill -12 79 -12 12 79 12 minecraft:air");
        exec(world, "fill -12 78 -12 12 78 12 minecraft:stone");
        for (int i = 0; i < 25; i++) {
            int x = (i % 5) * 4 - 8;
            int z = (i / 5) * 4 - 8;
            exec(world, "setblock " + x + " 79 " + z + " minecraft:tnt");
        }
        exec(world, "summon minecraft:tnt 0 79 0 {Tags:[\"hm_bench\"],Fuse:10}");
    }

    private static void scenarioChickenSwarm(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill -20 79 -20 20 79 20 minecraft:stone");
        for (int i = 0; i < 400; i++) {
            int x = (i % 20) * 2 - 20;
            int z = (i / 20) * 2 - 20;
            exec(world, "summon minecraft:chicken " + x + " 80 " + z + " {Tags:[\"hm_bench\"]}");
        }
    }

    private static void scenarioVillage(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill -30 79 -30 30 79 30 minecraft:grass_block");
        for (int i = 0; i < 20; i++) {
            exec(world, "summon minecraft:villager " + (i * 3 - 30) + " 80 0 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 5; i++) {
            exec(world, "summon minecraft:cat " + (i * 6 - 15) + " 80 5 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 5; i++) {
            exec(world, "summon minecraft:iron_golem " + (i * 10 - 20) + " 80 -10 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 15; i++) {
            exec(world, "summon minecraft:sheep " + (i * 4 - 30) + " 80 15 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 10; i++) {
            exec(world, "summon minecraft:cow " + (i * 5 - 25) + " 80 -20 {Tags:[\"hm_bench\"]}");
        }
    }

    private static void scenarioNether(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        for (int i = 0; i < 30; i++) {
            exec(world, "summon minecraft:piglin " + (i * 2 - 30) + " 80 0 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 10; i++) {
            exec(world, "summon minecraft:ghast 0 100 " + (i * 8 - 40) + " {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 20; i++) {
            exec(world, "summon minecraft:zombified_piglin " + (i * 3 - 30) + " 80 10 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 10; i++) {
            exec(world, "summon minecraft:blaze 0 90 " + (i * 5 - 25) + " {Tags:[\"hm_bench\"]}");
        }
    }

    private static void scenarioChunkLoad(ServerWorld world) {
        BlockPos spawn = world.getServer().getOverworld().getLevelProperties().getSpawnPoint().getPos();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                world.getChunk(spawn.getX() / 16 + dx, spawn.getZ() / 16 + dz);
            }
        }
    }

    private static void scenarioItemFlood(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        for (int i = 0; i < 200; i++) {
            int x = (i % 20) - 10;
            int z = (i / 20) - 5;
            exec(world, "summon minecraft:item " + x + " 81 " + z
                    + " {Tags:[\"hm_bench\"],Item:{id:\"minecraft:diamond\",count:1}}");
        }
    }

    private static void scenarioRedstone(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill 0 77 0 40 77 0 minecraft:stone");
        for (int i = 0; i < 40; i++) {
            exec(world, "setblock " + i + " 78 0 minecraft:redstone_wire");
        }
        exec(world, "setblock 0  78 0 minecraft:repeater[delay=1,facing=east]");
        exec(world, "setblock 39 78 0 minecraft:repeater[delay=1,facing=west]");
        for (int i = 0; i < 40; i++) {
            exec(world, "setblock " + i + " 77 1 minecraft:piston[facing=up]");
            exec(world, "setblock " + i + " 79 1 minecraft:redstone_wire");
        }
        exec(world, "setblock 0 79 0 minecraft:redstone_block");
    }

    private static void scenarioFallingSand(ServerWorld world) {
        exec(world, "tp @s 0 130 0");
        exec(world, "fill -10 129 -10 10 129 10 minecraft:stone");
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                exec(world, "setblock " + x + " 130 " + z + " minecraft:sand");
                exec(world, "setblock " + x + " 128 " + z + " minecraft:air");
            }
        }
    }

    private static void scenarioMixedChaos(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill -25 79 -25 25 79 25 minecraft:stone");
        for (int i = 0; i < 60; i++) {
            exec(world, "summon minecraft:zombie " + (i % 10 * 5 - 25) + " 80 " + (i / 10 * 5 - 15) + " {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 60; i++) {
            exec(world, "summon minecraft:skeleton " + (i % 10 * 5 - 25) + " 80 " + (i / 10 * 5 - 15) + " {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 60; i++) {
            exec(world, "summon minecraft:pig " + (i % 10 * 5 - 25) + " 80 " + (i / 10 * 5) + " {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 60; i++) {
            exec(world, "summon minecraft:cow " + (i % 10 * 5 - 25) + " 80 " + (i / 10 * 5 + 15) + " {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 60; i++) {
            exec(world, "summon minecraft:item " + (i % 10 * 5 - 25) + " 82 " + (i / 10 * 5 - 25)
                    + " {Tags:[\"hm_bench\"],Item:{id:\"minecraft:gold_ingot\",count:1}}");
        }
    }

    private static void scenarioWitherBoss(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill -5 79 -5 5 84 5 minecraft:air");
        exec(world, "setblock 0 80 0 minecraft:soul_sand");
        exec(world, "setblock -1 80 0 minecraft:soul_sand");
        exec(world, "setblock 1 80 0 minecraft:soul_sand");
        exec(world, "setblock -1 81 0 minecraft:wither_skeleton_skull{Tags:[\"hm_bench\"]}");
        exec(world, "setblock 0 81 0 minecraft:wither_skeleton_skull{Tags:[\"hm_bench\"]}");
        exec(world, "setblock 1 81 0 minecraft:wither_skeleton_skull{Tags:[\"hm_bench\"]}");
        exec(world, "setblock 0 80 0 minecraft:soul_sand");
        exec(world, "summon minecraft:wither 0 85 0 {Tags:[\"hm_bench\"],Invul:20}");
        for (int i = 0; i < 15; i++) {
            exec(world, "summon minecraft:wither_skeleton " + (i * 3 - 20) + " 80 5 {Tags:[\"hm_bench\"]}");
        }
    }

    private static void scenarioLightning(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill -30 79 -30 30 79 30 minecraft:grass_block");
        for (int i = 0; i < 20; i++) {
            exec(world, "summon minecraft:pig " + (i * 3 - 30) + " 80 0 {Tags:[\"hm_bench\"]}");
        }
        for (int i = 0; i < 50; i++) {
            int x = (i % 10) * 6 - 30;
            int z = (i / 10) * 6 - 15;
            exec(world, "summon minecraft:lightning_bolt " + x + " 80 " + z + " {Tags:[\"hm_bench\"]}");
        }
    }

    private static void scenarioPistonArray(ServerWorld world) {
        exec(world, "tp @s 0 80 0");
        exec(world, "fill 0 75 0 50 85 10 minecraft:air");
        exec(world, "fill 0 75 0 50 75 10 minecraft:stone");
        for (int i = 0; i < 100; i++) {
            int x = (i % 10) * 5;
            int z = (i / 10);
            exec(world, "setblock " + x + " 76 " + z + " minecraft:piston[facing=up]");
            exec(world, "setblock " + x + " 77 " + z + " minecraft:stone");
            exec(world, "setblock " + x + " 75 " + z + " minecraft:redstone_wire");
        }
        exec(world, "setblock 0 75 -1 minecraft:redstone_block");
        exec(world, "fill 0 75 -1 50 75 -1 minecraft:redstone_block");
    }

    private static BenchmarkResult runBaselineSample(MinecraftServer server,
                                                     ServerCommandSource source,
                                                     String label)
            throws InterruptedException {
        BenchmarkResult result = new BenchmarkResult(label);
        ServerWorld world = server.getOverworld();

        sendInfo(source, "Running " + BASELINE_SECONDS + "s baseline sample (" + label + ")...", Formatting.GRAY);
        sleep(3000);

        TickTimeCollector tickCol   = TickTimeCollector.getInstance();
        FrameTimeCollector frameCol = FrameTimeCollector.getInstance();
        tickCol.start();
        frameCol.start();

        long gcCountBefore = getTotalGcCount();
        long gcTimeBefore  = getTotalGcTime();
        MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
        long heapMax = memBean.getHeapMemoryUsage().getMax() / (1024 * 1024);
        long[] heapSamples = new long[BASELINE_SECONDS];

        for (int sec = 0; sec < BASELINE_SECONDS; sec++) {
            sleep(1000);
            heapSamples[sec] = memBean.getHeapMemoryUsage().getUsed() / (1024 * 1024);
            sendInfo(source, "  Baseline... " + (sec + 1) + "/" + BASELINE_SECONDS + "s", Formatting.GRAY);
        }

        result.durationMs = BASELINE_SECONDS * 1000L;
        List<Double> tickTimes  = tickCol.drainAndStop();
        List<Double> frameTimes = frameCol.drainAndStop();

        result.gcCount   = getTotalGcCount() - gcCountBefore;
        result.gcPauseMs = getTotalGcTime()  - gcTimeBefore;

        if (!tickTimes.isEmpty()) {
            result.ticksSampled  = tickTimes.size();
            Collections.sort(tickTimes);
            result.avgTickTimeMs = mean(tickTimes);
            result.minTickTimeMs = tickTimes.get(0);
            result.maxTickTimeMs = tickTimes.get(tickTimes.size() - 1);
            result.p95TickTimeMs = percentile(tickTimes, 95);
            result.p99TickTimeMs = percentile(tickTimes, 99);
            result.avgTps = Math.min(TARGET_TPS, 1000.0 / result.avgTickTimeMs);
            result.minTps = Math.min(TARGET_TPS, 1000.0 / result.maxTickTimeMs);
            result.maxTps = Math.min(TARGET_TPS, 1000.0 / result.minTickTimeMs);
        }

        if (!frameTimes.isEmpty()) {
            result.framesSampled  = frameTimes.size();
            List<Double> sf = new ArrayList<>(frameTimes);
            Collections.sort(sf);
            result.avgFrameTimeMs = mean(frameTimes);
            result.minFrameTimeMs = sf.get(0);
            result.maxFrameTimeMs = sf.get(sf.size() - 1);
            result.p95FrameTimeMs = percentile(sf, 95);
            result.p99FrameTimeMs = percentile(sf, 99);
            result.avgFps         = frameTimes.stream().mapToDouble(t -> 1000.0 / t).average().orElse(0);
            result.minFps         = 1000.0 / result.maxFrameTimeMs;
            result.maxFps         = 1000.0 / result.minFrameTimeMs;
            result.frameDrops     = frameTimes.stream()
                    .filter(t -> t > frameCol.getFrameDropThresholdMs()).count();
        }

        result.heapMaxMB  = heapMax;
        result.heapUsedMB = Arrays.stream(heapSamples).sum() / heapSamples.length;

        try {
            result.entityCount = (int) world.iterateEntities().spliterator().estimateSize();
        } catch (Exception ignored) { result.entityCount = -1; }

        return result;
    }

    private static void countdown(ServerCommandSource source, int seconds)
            throws InterruptedException {
        for (int i = seconds; i > 0; i--) {
            final int remaining = i;
            if (remaining <= 5 || remaining % 10 == 0) {
                source.sendFeedback(() -> Text.literal("[Hydromark] ⏳ " + remaining + "s remaining...")
                        .formatted(Formatting.GRAY), false);
            }
            sleep(1000);
        }
    }

    private static void exec(ServerWorld world, String cmd) {
        world.getServer().execute(() -> {
            try {
                world.getServer().getCommandManager().getDispatcher()
                        .execute(cmd, world.getServer().getCommandSource());
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                HydrogenClient.LOGGER.warn("[Hydromark] Command failed: {}", cmd);
            }
        });
    }

    private static void cleanup(ServerWorld world) {
        exec(world, "kill @e[tag=hm_bench]");
        exec(world, "fill -30 75 -30 60 135 30 minecraft:air");
    }

    private static void reportResults(ServerCommandSource source,
                                      BenchmarkResult h, BenchmarkResult v,
                                      List<ScenarioResult> hs,
                                      List<ScenarioResult> vs) {
        nl(source);
        sendSection(source, "  📊 HYDROMARK RESULTS " + VERSION, Formatting.GOLD);
        nl(source);

        sendHeader(source, "SCENARIO RESULTS (averaged over " + SCENARIO_RUNS + " runs each)");
        for (int i = 0; i < hs.size() && i < vs.size(); i++) {
            ScenarioResult hsr = hs.get(i);
            ScenarioResult vsr = vs.get(i);
            source.sendFeedback(() -> Text.literal("  ▸ " + hsr.name())
                    .formatted(Formatting.YELLOW), false);
            sendRow(source, "TPS",        fmt1(hsr.avgTps()) + " tps",    fmt1(vsr.avgTps()) + " tps",    delta(hsr.avgTps(),     vsr.avgTps(),     true));
            sendRow(source, "Tick",       fmt2(hsr.avgTickMs()) + " ms",  fmt2(vsr.avgTickMs()) + " ms",  delta(hsr.avgTickMs(),  vsr.avgTickMs(),  false));
            sendRow(source, "Max Tick",   fmt2(hsr.maxTickMs()) + " ms",  fmt2(vsr.maxTickMs()) + " ms",  delta(hsr.maxTickMs(),  vsr.maxTickMs(),  false));
            sendRow(source, "FPS",        fmt1(hsr.avgFps()) + " fps",    fmt1(vsr.avgFps()) + " fps",    delta(hsr.avgFps(),     vsr.avgFps(),     true));
            sendRow(source, "Frame",      fmt2(hsr.avgFrameMs()) + " ms", fmt2(vsr.avgFrameMs()) + " ms", delta(hsr.avgFrameMs(), vsr.avgFrameMs(), false));
            sendRow(source, "p99 Frame",  fmt2(hsr.p99FrameMs()) + " ms", fmt2(vsr.p99FrameMs()) + " ms", delta(hsr.p99FrameMs(), vsr.p99FrameMs(), false));
            sendRow(source, "Heap",       hsr.heapMB() + " MB",           vsr.heapMB() + " MB",           deltaLong(hsr.heapMB(), vsr.heapMB(),     false));
            sendRow(source, "GC Pause",   hsr.gcPauseMs() + " ms",        vsr.gcPauseMs() + " ms",        deltaLong(hsr.gcPauseMs(), vsr.gcPauseMs(), false));
            nl(source);
        }

        sendHeader(source, "BASELINE — TPS & TICK TIME (" + BASELINE_SECONDS + "s)");
        sendRow(source, "Avg TPS",    fmt1(h.avgTps) + " TPS",       fmt1(v.avgTps) + " TPS",       delta(h.avgTps,        v.avgTps,        true));
        sendRow(source, "Avg Tick",   fmt2(h.avgTickTimeMs) + " ms", fmt2(v.avgTickTimeMs) + " ms", delta(h.avgTickTimeMs, v.avgTickTimeMs, false));
        sendRow(source, "Max Tick",   fmt2(h.maxTickTimeMs) + " ms", fmt2(v.maxTickTimeMs) + " ms", delta(h.maxTickTimeMs, v.maxTickTimeMs, false));
        sendRow(source, "p95 Tick",   fmt2(h.p95TickTimeMs) + " ms", fmt2(v.p95TickTimeMs) + " ms", delta(h.p95TickTimeMs, v.p95TickTimeMs, false));
        sendRow(source, "p99 Tick",   fmt2(h.p99TickTimeMs) + " ms", fmt2(v.p99TickTimeMs) + " ms", delta(h.p99TickTimeMs, v.p99TickTimeMs, false));
        nl(source);

        sendHeader(source, "BASELINE — FPS & FRAME TIME (" + BASELINE_SECONDS + "s)");
        sendRow(source, "Avg FPS",    fmt1(h.avgFps) + " fps",        fmt1(v.avgFps) + " fps",        delta(h.avgFps,        v.avgFps,        true));
        sendRow(source, "Min FPS",    fmt1(h.minFps) + " fps",        fmt1(v.minFps) + " fps",        delta(h.minFps,        v.minFps,        true));
        sendRow(source, "Avg Frame",  fmt2(h.avgFrameTimeMs) + " ms", fmt2(v.avgFrameTimeMs) + " ms", delta(h.avgFrameTimeMs, v.avgFrameTimeMs, false));
        sendRow(source, "p95 Frame",  fmt2(h.p95FrameTimeMs) + " ms", fmt2(v.p95FrameTimeMs) + " ms", delta(h.p95FrameTimeMs, v.p95FrameTimeMs, false));
        sendRow(source, "p99 Frame",  fmt2(h.p99FrameTimeMs) + " ms", fmt2(v.p99FrameTimeMs) + " ms", delta(h.p99FrameTimeMs, v.p99FrameTimeMs, false));
        sendRow(source, "Max Frame",  fmt2(h.maxFrameTimeMs) + " ms", fmt2(v.maxFrameTimeMs) + " ms", delta(h.maxFrameTimeMs, v.maxFrameTimeMs, false));
        sendRow(source, "Frame Drops", h.frameDrops + " fr",           v.frameDrops + " fr",           deltaLong(h.frameDrops, v.frameDrops,     false));
        nl(source);

        sendHeader(source, "MEMORY & GC");
        sendRow(source, "Avg Heap",   h.heapUsedMB + " MB", v.heapUsedMB + " MB", deltaLong(h.heapUsedMB, v.heapUsedMB, false));
        sendRow(source, "GC Pauses",  h.gcPauseMs + " ms",  v.gcPauseMs + " ms",  deltaLong(h.gcPauseMs,  v.gcPauseMs,  false));
        sendRow(source, "GC Count",   h.gcCount + " runs",  v.gcCount + " runs",  deltaLong(h.gcCount,    v.gcCount,    false));
        nl(source);

        source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                .formatted(Formatting.GOLD), false);
        source.sendFeedback(() -> Text.literal("  Full results saved to bench.txt")
                .formatted(Formatting.GRAY), false);
        source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                .formatted(Formatting.GOLD), false);
    }

    private static void sendSection(ServerCommandSource s, String msg, Formatting color) {
        s.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━").formatted(Formatting.GOLD), false);
        s.sendFeedback(() -> Text.literal(msg).formatted(color), false);
        s.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━").formatted(Formatting.GOLD), false);
    }

    private static void sendHeader(ServerCommandSource s, String h) {
        s.sendFeedback(() -> Text.literal("  ▸ " + h).formatted(Formatting.YELLOW), false);
    }

    private static void sendRow(ServerCommandSource s, String metric,
                                String hydrogen, String vanilla, String diff) {
        String line = String.format("    %-18s  H: %-12s  V: %-12s  Δ: %s", metric, hydrogen, vanilla, diff);
        s.sendFeedback(() -> Text.literal(line).formatted(Formatting.WHITE), false);
    }

    private static void sendInfo(ServerCommandSource s, String msg, Formatting color) {
        s.sendFeedback(() -> Text.literal("[Hydromark] " + msg).formatted(color), false);
    }

    private static void nl(ServerCommandSource s) {
        s.sendFeedback(() -> Text.literal(" "), false);
    }

    private static String delta(double h, double v, boolean higherIsBetter) {
        if (v == 0) return "N/A";
        double pct = ((h - v) / v) * 100.0;
        String sign = pct >= 0 ? "+" : "";
        String label = String.format("%s%.1f%%", sign, pct);
        boolean improved = higherIsBetter ? pct > 0 : pct < 0;
        return improved ? "§a" + label + " ✔§r"
                : (Math.abs(pct) < 1.0 ? "§7" + label + " ≈§r" : "§c" + label + " ✘§r");
    }

    private static String deltaLong(long h, long v, boolean higherIsBetter) {
        return delta((double) h, (double) v, higherIsBetter);
    }

    private static double mean(List<Double> vals) {
        return vals.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    private static double percentile(List<Double> sorted, int pct) {
        if (sorted.isEmpty()) return 0;
        int index = (int) Math.ceil(pct / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.min(index, sorted.size() - 1));
    }

    private static long getTotalGcCount() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(GarbageCollectorMXBean::getCollectionCount)
                .filter(c -> c >= 0).sum();
    }

    private static long getTotalGcTime() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(GarbageCollectorMXBean::getCollectionTime)
                .filter(t -> t >= 0).sum();
    }

    private static String fmt1(double v) { return String.format("%.1f", v); }
    private static String fmt2(double v) { return String.format("%.2f", v); }
    private static void sleep(long ms) throws InterruptedException { Thread.sleep(ms); }
}