package dev.lyricsmod;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.List;

public final class LyricsRenderer {
    private static final int FULLBRIGHT = 0xF000F0;

    public static void render(WorldRenderContext ctx) {
        LyricsConfig cfg = LyricsMod.CFG;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!cfg.enabled || mc.player == null) return;

        NowPlaying.Track track = NowPlaying.current;
        List<LyricsStore.Line> lines = LyricsStore.get(track);
        if (track == null || lines == null || lines.isEmpty()) return;

        double pos = track.now() + cfg.offset;
        int idx = -1;
        for (int i = 0; i < lines.size(); i++) { if (lines.get(i).time() <= pos) idx = i; else break; }
        if (idx < 0) idx = -1; // before first line: show upcoming ones dimly

        Camera cam = mc.gameRenderer.getCamera();
        Vec3d camPos = cam.getCameraPos();
        Vec3d anchor;
        if (cfg.fixed) {
            anchor = new Vec3d(cfg.fx, cfg.fy, cfg.fz);
        } else {
            Vec3d fwd = Vec3d.fromPolar(0, mc.player.getYaw());
            anchor = mc.player.getEyePos().add(fwd.multiply(cfg.distance)).add(0, cfg.height, 0);
        }

        MatrixStack matrices = ctx.matrices();
        VertexConsumerProvider consumers = ctx.consumers();
        TextRenderer tr = mc.textRenderer;
        double time = System.currentTimeMillis() / 1000.0;

        for (int r = -1; r <= 4; r++) {
            int i = idx + r;
            if (i < 0 || i >= lines.size()) continue;
            LyricsStore.Line line = lines.get(i);
            double next = i + 1 < lines.size() ? lines.get(i + 1).time() : line.time() + 5;
            double d = pos - line.time();

            // brightness: lines ramp up as they approach, flare when they hit, then fade
            float k;
            if (i < idx) k = 0.25f;
            else if (i == idx) k = 0.6f + 0.4f * (float) MathHelper.clamp(d / 0.35, 0, 1);
            else {
                k = 0.35f - 0.05f * (i - idx - 1);
                if (i == idx + 1) k += 0.25f * (float) MathHelper.clamp(1 - (line.time() - pos) / 1.0, 0, 1);
            }
            boolean current = i == idx;
            float hue = (float) ((i * 0.13 + time * 0.04) % 1.0);

            Text text;
            int color;
            if (current) {
                double progress = MathHelper.clamp(d / Math.max(0.5, next - line.time()), 0, 1);
                text = karaoke(line.text(), hue, (float) progress);
                color = 0xFFFFFFFF;
            } else {
                int rgb = Color.HSBtoRGB(hue, 0.35f, MathHelper.clamp(k, 0f, 1f)) & 0xFFFFFF;
                int alpha = (int) (255 * Math.min(1f, 0.35f + k));
                text = Text.literal(line.text()).setStyle(Style.EMPTY.withBold(true));
                color = (alpha << 24) | rgb;
            }

            float s = 0.1f * cfg.scale * (current ? 1.25f : 0.85f);
            float lineHeight = 1.7f * cfg.scale; // blocks between lines

            matrices.push();
            matrices.translate(anchor.x - camPos.x, anchor.y - camPos.y, anchor.z - camPos.z);
            matrices.multiply(cam.getRotation());           // always face the camera
            matrices.translate(0, -r * lineHeight, 0);
            matrices.scale(s, -s, s);
            float w = tr.getWidth(text);
            tr.draw(text, -w / 2f, 0f, color, true, matrices.peek().getPositionMatrix(), consumers,
                    TextRenderer.TextLayerType.SEE_THROUGH, 0, FULLBRIGHT);
            matrices.pop();
        }
        if (consumers instanceof VertexConsumerProvider.Immediate imm) imm.draw();
    }

    /** Bold text with a rainbow gradient; the part already sung is bright white-ish, the rest is coloured. */
    private static MutableText karaoke(String s, float hue, float progress) {
        MutableText out = Text.empty();
        int[] cps = s.codePoints().toArray();
        for (int c = 0; c < cps.length; c++) {
            boolean sung = (float) c / cps.length <= progress;
            float h = (hue + c * 0.025f) % 1f;
            int rgb = sung ? Color.HSBtoRGB(h, 0.18f, 1.0f) : Color.HSBtoRGB(h, 0.85f, 0.80f);
            out.append(Text.literal(new String(Character.toChars(cps[c])))
                    .setStyle(Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(rgb & 0xFFFFFF))));
        }
        return out;
    }
}
