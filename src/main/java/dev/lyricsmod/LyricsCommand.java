package dev.lyricsmod;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

public final class LyricsCommand {
    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            LyricsConfig c = LyricsMod.CFG;
            dispatcher.register(ClientCommandManager.literal("lyrics")
                .then(ClientCommandManager.literal("toggle").executes(ctx -> {
                    c.enabled = !c.enabled; c.save();
                    ctx.getSource().sendFeedback(Text.literal("Lyrics " + (c.enabled ? "on" : "off")));
                    return 1;
                }))
                .then(ClientCommandManager.literal("scale").then(ClientCommandManager.argument("v", FloatArgumentType.floatArg(0.2f, 10f)).executes(ctx -> {
                    c.scale = FloatArgumentType.getFloat(ctx, "v"); c.save();
                    ctx.getSource().sendFeedback(Text.literal("Scale " + c.scale)); return 1;
                })))
                .then(ClientCommandManager.literal("height").then(ClientCommandManager.argument("v", DoubleArgumentType.doubleArg(-50, 300)).executes(ctx -> {
                    c.height = DoubleArgumentType.getDouble(ctx, "v"); c.save();
                    ctx.getSource().sendFeedback(Text.literal("Height " + c.height)); return 1;
                })))
                .then(ClientCommandManager.literal("distance").then(ClientCommandManager.argument("v", DoubleArgumentType.doubleArg(5, 300)).executes(ctx -> {
                    c.distance = DoubleArgumentType.getDouble(ctx, "v"); c.save();
                    ctx.getSource().sendFeedback(Text.literal("Distance " + c.distance)); return 1;
                })))
                .then(ClientCommandManager.literal("offset").then(ClientCommandManager.argument("seconds", DoubleArgumentType.doubleArg(-10, 10)).executes(ctx -> {
                    c.offset = DoubleArgumentType.getDouble(ctx, "seconds"); c.save();
                    ctx.getSource().sendFeedback(Text.literal("Sync offset " + c.offset + "s (positive = lyrics appear earlier)")); return 1;
                })))
                .then(ClientCommandManager.literal("place").executes(ctx -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.player == null) return 0;
                    Vec3d p = mc.player.getEyePos().add(mc.player.getRotationVec(1f).multiply(c.distance));
                    c.fx = p.x; c.fy = p.y; c.fz = p.z; c.fixed = true; c.save();
                    ctx.getSource().sendFeedback(Text.literal("Lyrics pinned there. Use /lyrics follow to unpin.")); return 1;
                }))
                .then(ClientCommandManager.literal("follow").executes(ctx -> {
                    c.fixed = false; c.save();
                    ctx.getSource().sendFeedback(Text.literal("Lyrics follow your view again.")); return 1;
                }))
                .then(ClientCommandManager.literal("status").executes(ctx -> {
                    NowPlaying.Track t = NowPlaying.current;
                    var l = LyricsStore.get(t);
                    ctx.getSource().sendFeedback(Text.literal(t == null ? "Nothing playing detected."
                        : t.artist() + " - " + t.title() + " | lyrics: " + (l == null ? "loading" : l.isEmpty() ? "not found" : l.size() + " lines")));
                    return 1;
                })));
        });
    }
}
