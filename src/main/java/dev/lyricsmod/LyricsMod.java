package dev.lyricsmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;

public class LyricsMod implements ClientModInitializer {
    public static final LyricsConfig CFG = new LyricsConfig();

    @Override
    public void onInitializeClient() {
        CFG.load();
        NowPlaying.start();
        LyricsCommand.register();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(LyricsRenderer::render);
    }
}
