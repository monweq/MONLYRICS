package dev.lyricsmod;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Downloads time-synced lyrics (LRC) from LRCLIB, a free open lyrics database. */
public final class LyricsStore {
    public record Line(double time, String text) { }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<String, List<Line>> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Pattern TS = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)]");

    /** Returns null while loading, an empty list if none were found. */
    public static List<Line> get(NowPlaying.Track t) {
        if (t == null) return null;
        String k = t.key();
        List<Line> c = CACHE.get(k);
        if (c != null) return c;
        if (LOADING.add(k)) {
            CompletableFuture.runAsync(() -> {
                try { CACHE.put(k, fetch(t)); }
                catch (Exception e) { CACHE.put(k, List.of()); }
                finally { LOADING.remove(k); }
            });
        }
        return null;
    }

    private static List<Line> fetch(NowPlaying.Track t) throws Exception {
        String artist = t.artist().split("[,;&]")[0].trim();
        String title = t.title().replaceAll("\\s*[(\\[].*?[)\\]]", "").replaceAll("\\s+-\\s+.*$", "").trim();
        String dur = t.duration() > 0 ? "&duration=" + Math.round(t.duration()) : "";

        String synced = null;
        String body = http("https://lrclib.net/api/get?artist_name=" + enc(artist) + "&track_name=" + enc(title) + dur);
        if (body != null) synced = syncedOf(JsonParser.parseString(body).getAsJsonObject());
        if (synced == null) {
            String s = http("https://lrclib.net/api/search?q=" + enc(artist + " " + title));
            if (s != null) {
                for (JsonElement e : JsonParser.parseString(s).getAsJsonArray()) {
                    synced = syncedOf(e.getAsJsonObject());
                    if (synced != null) break;
                }
            }
        }
        return synced == null ? List.of() : parse(synced);
    }

    private static String syncedOf(JsonObject o) {
        if (o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull()) {
            String s = o.get("syncedLyrics").getAsString();
            return s.isBlank() ? null : s;
        }
        return null;
    }

    private static List<Line> parse(String lrc) {
        List<Line> out = new ArrayList<>();
        for (String raw : lrc.split("\n")) {
            Matcher m = TS.matcher(raw);
            List<Double> times = new ArrayList<>();
            while (m.find()) times.add(Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2).replace(':', '.')));
            if (times.isEmpty()) continue;
            String text = TS.matcher(raw).replaceAll("").trim();
            if (text.isEmpty()) text = "\u266A";
            for (double time : times) out.add(new Line(time, text));
        }
        out.sort(Comparator.comparingDouble(Line::time));
        return out;
    }

    private static String http(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "SkyLyricsMod/1.0 (Minecraft Fabric mod)")
                .timeout(Duration.ofSeconds(10)).GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return res.statusCode() == 200 ? res.body() : null;
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
}
