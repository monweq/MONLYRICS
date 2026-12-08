# Sky Lyrics (Fabric, Minecraft 1.21.11)

Floating, colourful, bold lyrics in the sky that follow your Spotify / Apple Music playback.
The current line brightens as it's reached, with a karaoke-style wipe across the letters.

## Build with GitHub
1. Create a new empty repo on GitHub.
2. Upload every file in this folder (keep the folder structure, including `.github/workflows/build.yml`).
3. Open the **Actions** tab -> **build** -> wait for the green tick.
4. Scroll to **Artifacts** and download `skylyrics-jar`. Drop the `.jar` (not `-sources`) in `.minecraft/mods` with Fabric API.
5. If the build goes red, open the failed step, copy the error, and send it to Claude.

## Commands
/lyrics toggle | scale <n> | height <n> | distance <n> | offset <seconds> | place | follow | status

## Notes
- Windows: reads the Windows media session (works with Spotify and the Apple Music app).
- macOS: reads Music.app or Spotify via AppleScript (allow the automation permission prompt).
- Linux: needs `playerctl`.
- Lyrics come from lrclib.net. If a song has no synced lyrics there, nothing shows.
- Use /lyrics offset if the lyrics feel early or late.
