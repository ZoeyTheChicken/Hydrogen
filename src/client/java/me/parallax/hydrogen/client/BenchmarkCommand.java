package me.parallax.hydrogen.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class BenchmarkCommand {

    private static final Set<String> pendingConfirm =
            Collections.newSetFromMap(new ConcurrentHashMap<>());

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommand(dispatcher));
    }

    private static void registerCommand(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("benchmark")
                        .requires(source -> source.getServer() != null && source.getServer().isSingleplayer())
                        .executes(BenchmarkCommand::runBenchmark)
        );
    }

    private static int runBenchmark(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String playerName = source.getName();

        if (BenchmarkRunner.isRunning()) {
            source.sendFeedback(() -> Text.literal("[Hydromark] A benchmark is already running!")
                    .formatted(Formatting.RED), false);
            return 0;
        }

        if (!pendingConfirm.contains(playerName)) {
            pendingConfirm.add(playerName);
            source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    .formatted(Formatting.YELLOW), false);
            source.sendFeedback(() -> Text.literal("  ⚠  HYDROMARK WARNING")
                    .formatted(Formatting.GOLD), false);
            source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    .formatted(Formatting.YELLOW), false);
            source.sendFeedback(() -> Text.literal(" "), false);
            source.sendFeedback(() -> Text.literal("  We recommend creating a new superflat or normal world")
                    .formatted(Formatting.WHITE), false);
            source.sendFeedback(() -> Text.literal("  to test on, as this benchmark runs stress tests that")
                    .formatted(Formatting.WHITE), false);
            source.sendFeedback(() -> Text.literal("  may significantly affect your world (TNT explosions,")
                    .formatted(Formatting.WHITE), false);
            source.sendFeedback(() -> Text.literal("  mass entity spawning, chunk loading, and more).")
                    .formatted(Formatting.WHITE), false);
            source.sendFeedback(() -> Text.literal(" "), false);
            source.sendFeedback(() -> Text.literal("  If you care about this world, please make a new one")
                    .formatted(Formatting.WHITE), false);
            source.sendFeedback(() -> Text.literal("  just for benchmarking.")
                    .formatted(Formatting.WHITE), false);
            source.sendFeedback(() -> Text.literal(" "), false);
            source.sendFeedback(() -> Text.literal("  ⏱  ESTIMATED DURATION: 55-65 MINUTES")
                    .formatted(Formatting.RED), false);
            source.sendFeedback(() -> Text.literal("  Do not close the game or change worlds during this time.")
                    .formatted(Formatting.RED), false);
            source.sendFeedback(() -> Text.literal("  The benchmark runs 12 scenarios × 4 runs each,")
                    .formatted(Formatting.GRAY), false);
            source.sendFeedback(() -> Text.literal("  with 20s warmup between every run and a 40s cooldown")
                    .formatted(Formatting.GRAY), false);
            source.sendFeedback(() -> Text.literal("  between phases, plus a 35s initial server warmup.")
                    .formatted(Formatting.GRAY), false);
            source.sendFeedback(() -> Text.literal(" "), false);
            source.sendFeedback(() -> Text.literal("  To confirm and start, run /benchmark again.")
                    .formatted(Formatting.AQUA), false);
            source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    .formatted(Formatting.YELLOW), false);
            return 1;
        }

        pendingConfirm.remove(playerName);

        source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                .formatted(Formatting.GOLD), false);
        source.sendFeedback(() -> Text.literal("  Hydromark Benchmark is starting...")
                .formatted(Formatting.YELLOW), false);
        source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                .formatted(Formatting.GOLD), false);
        source.sendFeedback(() -> Text.literal("  Phase 1: Hydrogen optimizations ENABLED")
                .formatted(Formatting.GREEN), false);
        source.sendFeedback(() -> Text.literal("  Phase 2: Hydrogen optimizations DISABLED (Vanilla)")
                .formatted(Formatting.AQUA), false);
        source.sendFeedback(() -> Text.literal("  Starting with a " + BenchmarkRunner.SERVER_WARMUP_SEC + "s server warmup...")
                .formatted(Formatting.GRAY), false);
        source.sendFeedback(() -> Text.literal("  Estimated completion time: ~60 minutes from now.")
                .formatted(Formatting.GRAY), false);
        source.sendFeedback(() -> Text.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                .formatted(Formatting.GOLD), false);

        Thread benchThread = new Thread(() ->
                BenchmarkRunner.run(source), "Hydromark-Benchmark");
        benchThread.setDaemon(true);
        benchThread.start();

        return 1;
    }
}