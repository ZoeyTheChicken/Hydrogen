package me.parallax.hydrogen.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public class HydrogenDebugHud implements ClientModInitializer {

    private static final String LINE    = "Hydrogen Engine v0.3.0";

    /** §b bright aqua as a raw ARGB int — same color the § code produces. */
    private static final int    COLOR   = 0xFF55FFFF;

    /** Left-column X offset matches vanilla F3 text (2px from edge). */
    private static final int    MARGIN  = 2;

    @Override
    public void onInitializeClient() {
        HudRenderCallback.EVENT.register((DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) -> {
            final MinecraftClient mc = MinecraftClient.getInstance();

            // Only draw when the debug HUD is actually open.
            if (!mc.getDebugHud().shouldShowDebugHud()) return;

            final TextRenderer font  = mc.textRenderer;
            final int          scale = mc.getWindow().getScaleFactor() > 0 ? 1 : 1; // always 1; kept for clarity

            // Measure all the left-column lines so we can sit below them.
            // The vanilla left column starts at y=2 and each line is
            // (font.fontHeight + 1) = 10px tall. We don't know the exact
            // line count without calling getLeftText(), so we draw at the
            // bottom of the screen with a fixed bottom margin instead.
            // This is simpler, always correct, and version-proof.
            final int screenHeight = context.getScaledWindowHeight();
            final int lineHeight   = font.fontHeight + 1; // 9 + 1 = 10px
            final int y            = screenHeight - lineHeight - MARGIN;

            // Dark background pill behind our text, matching vanilla F3 style.
            // Vanilla uses fillGradient; we use a simple fill for one line.
            final int textWidth = font.getWidth(LINE);
            context.fill(
                    MARGIN - 1,
                    y - 1,
                    MARGIN + textWidth + 1,
                    y + font.fontHeight + 1,
                    0x90000000  // semi-transparent black, same as vanilla F3 bg
            );

            // Draw the text with shadow, bright aqua.
            context.drawTextWithShadow(font, LINE, MARGIN, y, COLOR);
        });
    }
}