package com.climasim.narration;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sound.sampled.Clip;

public class CoquiTTSNarrator {

    private AtomicBoolean isPlaying = new AtomicBoolean(false);
    private final String narrationBaseDir;
    private Clip currentClip = null;

    public CoquiTTSNarrator() {
        // Use relative path — works regardless of machine
        this.narrationBaseDir = "src/main/resources/narration";
        checkNarrationFiles();
    }

    // ── File lookup ───────────────────────────────────────────────────────────

    /** Get decade filename for a year */
    public String getDecadeFile(int year) {
        if (year == 1979)              return "1979.wav";
        if (year <= 1989)              return "1980-1989.wav";
        if (year <= 1999)              return "1990-1999.wav";
        if (year <= 2009)              return "2000-2009.wav";
        if (year <= 2019)              return "2010-2019.wav";
        if (year <= 2025)              return "2020-2025.wav";
        return null; // No pre-recorded for future years
    }

    /** Try to play a pre-recorded WAV. Returns true if played, false if not found */
    public boolean tryPlayPrerecorded(String subDir, String filename) {
        if (filename == null) return false;
        String path = narrationBaseDir + "/" + subDir + "/" + filename;
        File f = new File(path);
        if (!f.exists()) return false;
        playAudio(path);
        return true;
    }

    /** Narrate polar ice — pre-recorded only */
    public void narrate(boolean isNorth, int year) {
        String subDir   = isNorth ? "north" : "south";
        String filename = getDecadeFile(year);
        if (!tryPlayPrerecorded(subDir, filename)) {
            System.err.println("❌ No narration file for " + subDir + "/" + year);
        }
    }

    /** Narrate climate timeline — pre-recorded first, TTS fallback */
    public void narrateTimeline(int year, String fallbackText) {
        // 1. Try dedicated timeline folder first
        String filename = getDecadeFile(year);
        if (tryPlayPrerecorded("timeline", filename)) return;

        // 2. No timeline WAVs yet — go straight to TTS with the real text
        
        narrateViaTTS(fallbackText);
    }

    /** Narrate a specific location — pre-recorded first, TTS fallback */
    public void narrateLocation(String dataType, String locationName,
                                int year, String fallbackText) {
        String subDir = getSubDirForDataType(dataType);

        // 1. Try exact location file
        String safe = locationName.replaceAll("[^a-zA-Z0-9]", "_").toLowerCase();
        if (tryPlayPrerecorded(subDir, safe + ".wav")) return;

        // 2. Try decade file for this specific data type
        String decadeFile = getDecadeFile(year);
        if (decadeFile != null && tryPlayPrerecorded(subDir, decadeFile)) return;

        // 3. TTS fallback with real description text
        // ✅ NEVER use north/south/polar as fallback — completely wrong content
        narrateViaTTS(fallbackText);
    }

    private String getSubDirForDataType(String dataType) {
        if (dataType == null) return "timeline";
        switch (dataType.toLowerCase()
                .replace(" ", "_")
                .replace("anomaly", "")
                .trim()) {
            case "temperature":
            case "temperature_":         return "temperature";
            case "deforestation":        return "forest";
            case "sea_level_rise":
            case "sea_level":            return "sealevel";
            case "extreme_weather":
            case "extreme_weather_zone": return "weather";
            case "co2_level":
            case "co_level":
            case "co2":                  return "co2";
            case "kessler":
            case "satellites":           return "satellites";
            default:                     return "timeline";
        }
    }

    /** Dynamic TTS via Python server (fallback when no WAV exists) */
    public void narrateViaTTS(String text) {
        if (text == null || text.isEmpty()) return;
        if (isPlaying.get()) return; // Don't interrupt playing audio

        System.out.println("🎙️ TTS fallback: " + text.substring(0, Math.min(60, text.length())) + "...");

        // Run TTS in background thread so it doesn't block
        new Thread(() -> {
            try {
                String scriptPath = NarrationConfig.TTS_SCRIPT_PATH;
                File script = new File(scriptPath);
                if (!script.exists()) {
                    System.out.println("📝 [No TTS script] Would say: " + text);
                    return;
                }

                // Call Python TTS script
                ProcessBuilder pb = new ProcessBuilder(
                    NarrationConfig.PYTHON_COMMAND,
                    scriptPath,
                    "--text", text,
                    "--voice", NarrationConfig.VOICE_SAMPLE_PATH
                );
                pb.redirectErrorStream(true);
                Process proc = pb.start();

                // Wait max 30 seconds
                boolean finished = proc.waitFor(30, java.util.concurrent.TimeUnit.SECONDS);
                if (!finished) proc.destroyForcibly();

            } catch (Exception e) {
                System.err.println("⚠️ TTS error: " + e.getMessage());
            }
        }, "TTS-Thread").start();
    }

    /** Legacy method — keep for compatibility */
    public void narrateText(String text) {
        narrateViaTTS(text);
    }

    // ── Audio playback ────────────────────────────────────────────────────────

    private void playAudio(String path) {
        if (isPlaying.get()) stop();
        isPlaying.set(true);
        try {
            File file = new File(path);
            javax.sound.sampled.AudioInputStream audioStream =
                javax.sound.sampled.AudioSystem.getAudioInputStream(file);
            currentClip = javax.sound.sampled.AudioSystem.getClip();
            currentClip.addLineListener(event -> {
                if (event.getType() == javax.sound.sampled.LineEvent.Type.STOP) {
                    isPlaying.set(false);
                    if (currentClip != null) { currentClip.close(); currentClip = null; }
                }
            });
            currentClip.open(audioStream);
            currentClip.start();
            System.out.println("🔊 Playing: " + path);
        } catch (Exception e) {
            System.err.println("❌ Playback error: " + e.getMessage());
            isPlaying.set(false);
            currentClip = null;
        }
    }

    public void stop() {
        isPlaying.set(false);
        if (currentClip != null && currentClip.isRunning()) {
            currentClip.stop();
            currentClip.flush();
        }
    }

    public boolean isPlaying() { return isPlaying.get(); }
    public boolean isSpeaking() { return isPlaying(); }

    public void shutdown() {
        stop();
        if (currentClip != null && currentClip.isOpen()) currentClip.close();
        currentClip = null;
        isPlaying.set(false);
        System.out.println("✅ CoquiTTS narrator shutdown complete");
    }

    private void checkNarrationFiles() {
        File base = new File(narrationBaseDir);
        if (!base.exists()) {
            System.err.println("⚠️ Narration directory not found: " + narrationBaseDir);
            return;
        }
        System.out.println("✅ Narration system ready");
    }
}