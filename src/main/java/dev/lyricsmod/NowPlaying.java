package dev.lyricsmod;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/** Reads what's playing from the OS (works for Spotify and Apple Music, no logins needed). */
public final class NowPlaying {
    public record Track(String title, String artist, double duration, double position, boolean playing, long sampledAt) {
        public double now() { return playing ? position + (System.currentTimeMillis() - sampledAt) / 1000.0 : position; }
        public String key() { return artist + "|" + title; }
    }

    public static volatile Track current;

    public static void start() {
        Thread t = new Thread(NowPlaying::loop, "skylyrics-nowplaying");
        t.setDaemon(true);
        t.start();
    }

    private static void loop() {
        String os = System.getProperty("os.name", "").toLowerCase();
        while (true) {
            try {
                if (os.contains("win")) runWindows();
                else if (os.contains("mac")) runPolling(new String[]{"osascript", "-e", MAC_SCRIPT});
                else runPolling(new String[]{"playerctl", "metadata", "--format",
                        "{{title}}\t{{artist}}\t{{mpris:length}}\t{{position}}\t{{status}}"});
            } catch (Exception ignored) { }
            current = null;
            try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
        }
    }

    // ---------- Windows: one long-running PowerShell reading the media session ----------
    private static void runWindows() throws Exception {
        String enc = Base64.getEncoder().encodeToString(WIN_SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        Process p = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-EncodedCommand", enc)
                .redirectErrorStream(false).start();
        p.getErrorStream().transferTo(java.io.OutputStream.nullOutputStream());
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) current = parse(line, 1.0);
        } finally { p.destroy(); }
    }

    // ---------- macOS / Linux: poll a command once a second ----------
    private static void runPolling(String[] cmd) throws Exception {
        boolean linux = cmd[0].equals("playerctl");
        while (true) {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(false).start();
            p.getErrorStream().transferTo(java.io.OutputStream.nullOutputStream());
            String out;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                out = r.readLine();
            }
            p.waitFor(5, TimeUnit.SECONDS);
            current = parse(out, linux ? 1_000_000.0 : 1.0);
            Thread.sleep(1000);
        }
    }

    private static Track parse(String line, double unitDiv) {
        if (line == null || line.isBlank()) return null;
        String[] f = line.split("\t", -1);
        if (f.length < 5) return null;
        try {
            String title = f[0].trim();
            String artist = f[1].trim();
            int dash = artist.indexOf(" \u2014 "); // Apple Music on Windows gives "Artist — Album"
            if (dash > 0) artist = artist.substring(0, dash);
            double dur = Double.parseDouble(f[2].trim().replace(',', '.')) / unitDiv;
            double pos = Double.parseDouble(f[3].trim().replace(',', '.')) / unitDiv;
            boolean playing = f[4].trim().equalsIgnoreCase("playing");
            if (title.isEmpty()) return null;
            return new Track(title, artist, dur, pos, playing, System.currentTimeMillis());
        } catch (Exception e) { return null; }
    }

    private static final String MAC_SCRIPT = """
            if application "Music" is running then
              tell application "Music"
                if player state is playing then return (name of current track) & tab & (artist of current track) & tab & (duration of current track) & tab & player position & tab & "playing"
              end tell
            end if
            if application "Spotify" is running then
              tell application "Spotify"
                if player state is playing then return (name of current track) & tab & (artist of current track) & tab & ((duration of current track) / 1000) & tab & player position & tab & "playing"
              end tell
            end if
            return ""
            """;

    private static final String WIN_SCRIPT = """
            [Console]::OutputEncoding=[Text.Encoding]::UTF8
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $null=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
            $null=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]
            $m=([System.WindowsRuntimeSystemExtensions].GetMethods()|?{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'})[0]
            function Aw($o,$t){$k=$m.MakeGenericMethod($t).Invoke($null,@($o));$null=$k.Wait(-1);$k.Result}
            $mgr=Aw ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
            $ic=[Globalization.CultureInfo]::InvariantCulture
            while($true){
              try{
                $s=$mgr.GetCurrentSession()
                if($s){
                  $p=Aw ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                  $tl=$s.GetTimelineProperties()
                  $st="$($s.GetPlaybackInfo().PlaybackStatus)".ToLower()
                  $pos=$tl.Position.TotalSeconds
                  if($st -eq 'playing'){$pos+=([DateTimeOffset]::UtcNow-$tl.LastUpdatedTime).TotalSeconds}
                  $end=$tl.EndTime.TotalSeconds-$tl.StartTime.TotalSeconds
                  [Console]::Out.WriteLine(($p.Title+"`t"+$p.Artist+"`t"+$end.ToString($ic)+"`t"+$pos.ToString($ic)+"`t"+$st))
                } else { [Console]::Out.WriteLine("") }
              }catch{ [Console]::Out.WriteLine("") }
              [Console]::Out.Flush()
              Start-Sleep -Milliseconds 800
            }
            """;
}
