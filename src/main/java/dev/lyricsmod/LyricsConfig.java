package dev.lyricsmod;

import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class LyricsConfig {
    public boolean enabled = true;
    public float scale = 1.0f;
    public double height = 14;     // blocks above eye level
    public double distance = 40;   // blocks in front of you
    public double offset = 0;      // seconds, + shows lyrics earlier
    public boolean fixed = false;  // false = follows where you look
    public double fx, fy, fz;

    private Path file() { return FabricLoader.getInstance().getConfigDir().resolve("skylyrics.properties"); }

    public void load() {
        try (Reader r = Files.newBufferedReader(file())) {
            Properties p = new Properties();
            p.load(r);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            scale = Float.parseFloat(p.getProperty("scale", "1.0"));
            height = Double.parseDouble(p.getProperty("height", "14"));
            distance = Double.parseDouble(p.getProperty("distance", "40"));
            offset = Double.parseDouble(p.getProperty("offset", "0"));
            fixed = Boolean.parseBoolean(p.getProperty("fixed", "false"));
            fx = Double.parseDouble(p.getProperty("fx", "0"));
            fy = Double.parseDouble(p.getProperty("fy", "0"));
            fz = Double.parseDouble(p.getProperty("fz", "0"));
        } catch (Exception ignored) { }
    }

    public void save() {
        try (Writer w = Files.newBufferedWriter(file())) {
            Properties p = new Properties();
            p.setProperty("enabled", String.valueOf(enabled));
            p.setProperty("scale", String.valueOf(scale));
            p.setProperty("height", String.valueOf(height));
            p.setProperty("distance", String.valueOf(distance));
            p.setProperty("offset", String.valueOf(offset));
            p.setProperty("fixed", String.valueOf(fixed));
            p.setProperty("fx", String.valueOf(fx));
            p.setProperty("fy", String.valueOf(fy));
            p.setProperty("fz", String.valueOf(fz));
            p.store(w, "Sky Lyrics");
        } catch (Exception ignored) { }
    }
}
