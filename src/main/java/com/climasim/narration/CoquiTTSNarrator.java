package com.climasim.narration;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sound.sampled.Clip;

public class CoquiTTSNarrator {

    private final AtomicBoolean isPlaying    = new AtomicBoolean(false);
    private final String        narrationBaseDir;
    private final String        dynamicCacheDir;
    private Clip                currentClip  = null;

    public CoquiTTSNarrator() {
        this.narrationBaseDir = "src/main/resources/narration";
        this.dynamicCacheDir  = NarrationConfig.OUTPUT_DIR;
        new File(dynamicCacheDir).mkdirs();
        checkNarrationFiles();
    }

    // =========================================================================
    // PUBLIC API
    // =========================================================================

    /** Narrate polar ice — pre-recorded WAV only */
    public void narrate(boolean isNorth, int year) {
        String subDir   = isNorth ? "north" : "south";
        String filename = getDecadeFile(year);
        if (!tryPlayPrerecorded(subDir, filename)) {
            System.err.println("No narration file for " + subDir + "/" + year);
        }
    }

    /**
     * Narrate a climate issue for a specific year.
     * Strategy:
     *   1. Pre-recorded WAV for this data type + decade  (instant)
     *   2. Cached dynamic WAV if generated before        (instant)
     *   3. TTS generation via Python script              (slow, background)
     */
    public void narrateClimateIssue(String dataType, int year, String text) {
        if (dataType.equals("blackhole") || dataType.equals("black_hole")) {
            if (tryPlayPrerecorded("blackhole", "journey.wav")) return;
            narrateViaTTS(text, dynamicCacheDir + "/blackhole_journey.wav");
            return;
        }
        String[] planetNames = {"sun","moon","mercury","venus","mars","jupiter","saturn"};
        for (String p : planetNames) {
            if (dataType.equalsIgnoreCase(p)) {
                if (tryPlayPrerecorded("planets", p + ".wav")) return;
                narrateViaTTS(text, dynamicCacheDir + "/planet_" + p + ".wav");
                return;
            }
        }
        // FIX: actually play the pre-recorded file
        String subDir   = getSubDirForDataType(dataType);
        String filename = getDecadeFile(year);
        System.out.println("Narrating issue: " + subDir + "/" + filename);
        if (filename != null && tryPlayPrerecorded(subDir, filename)) return;
        // Fallback to TTS if no pre-recorded file
        if (text != null && !text.isEmpty()) {
            String cacheKey  = sanitize(dataType + "_" + year);
            String cachePath = dynamicCacheDir + "/" + cacheKey + ".wav";
            narrateViaTTS(text, cachePath);
        }
    }

        /**
     * Narrate a specific particle location when user clicks it.
     * Pre-recorded → cached → TTS fallback.
     */
    public void narrateLocation(String dataType, String locationName,
                                int year, String fallbackText) {
        if (isPlaying.get()) return;

        String subDir = getSubDirForDataType(dataType);
        String safe   = sanitize(locationName);

        // 1. Exact location pre-recorded file
        if (tryPlayPrerecorded(subDir, safe + ".wav")) return;

        // 2. Decade file for this data type
        String decade = getDecadeFile(year);
        if (decade != null && tryPlayPrerecorded(subDir, decade)) return;

        // 3. Cached dynamic file
        String cacheKey  = sanitize(dataType + "_" + locationName + "_" + year);
        String cachePath = dynamicCacheDir + "/" + cacheKey + ".wav";
        if (tryPlayFile(cachePath)) return;

        // 4. TTS fallback
        narrateViaTTS(fallbackText, cachePath);
    }

    /** Called from NarrationController for timeline year narration */
    public void narrateTimeline(int year, String fallbackText) {
        String filename = getDecadeFile(year);
        // 1. Try dedicated timeline folder
        if (tryPlayPrerecorded("timeline", filename)) return;
        // 2. Use weather narration as general climate fallback — real content exists
        if (filename != null && tryPlayPrerecorded("weather", filename)) {
            System.out.println("Using weather narration as timeline fallback");
            return;
        }
        // 3. TTS with correct Python path
        narrateViaTTS(fallbackText);
    }

    /** Legacy compatibility */
    public void narrateText(String text) {
        if (isPlaying.get()) return;
        String cacheKey  = sanitize(text.substring(0, Math.min(40, text.length())));
        String cachePath = dynamicCacheDir + "/text_" + cacheKey + ".wav";
        narrateViaTTS(text, cachePath);
    }
    /**
     * Convenience method - narrate text with auto-generated cache path
     */
    public void narrateViaTTS(String text) {
        if (text == null || text.isEmpty()) return;
        String cacheKey = sanitize(text.substring(0, Math.min(40, text.length())));
        String cachePath = dynamicCacheDir + "/text_" + cacheKey + ".wav";
        narrateViaTTS(text, cachePath);
    }
    // =========================================================================
    // TTS GENERATION — ✅ FIXED argument format to match tts_narrator.py
    // =========================================================================

    /**
     * Generate audio via Python TTS script.
     * tts_narrator.py signature: <text> <speaker_wav> <output_wav>  (positional)
     */
    public void narrateViaTTS(String text, String outputPath) {
        if (text == null || text.isEmpty()) return;
        if (isPlaying.get()) return;

        System.out.println("TTS generating: "
            + text.substring(0, Math.min(60, text.length())) + "...");

        new Thread(() -> {
            try {
                String scriptPath = NarrationConfig.TTS_SCRIPT_PATH;
                File   script     = new File(scriptPath);

                if (!script.exists()) {
                    System.out.println("[No TTS script at " + scriptPath + "] Would say: " + text);
                    return;
                }

                File voiceFile = new File(NarrationConfig.VOICE_SAMPLE_PATH);
                if (!voiceFile.exists()) {
                    System.err.println("Voice sample not found: "
                        + NarrationConfig.VOICE_SAMPLE_PATH);
                    return;
                }

                // Ensure output directory exists
                new File(outputPath).getParentFile().mkdirs();

                //  FIXED: positional args — text, speaker_wav, output_wav
                ProcessBuilder pb = new ProcessBuilder(
                    NarrationConfig.PYTHON_COMMAND,
                    scriptPath,
                    text,
                    NarrationConfig.VOICE_SAMPLE_PATH,
                    outputPath
                );
                pb.redirectErrorStream(true);

                // Log TTS output for debugging
                pb.redirectOutput(new File("narration_cache/tts_log.txt"));

                Process proc = pb.start();
                boolean finished = proc.waitFor(60, java.util.concurrent.TimeUnit.SECONDS);

                if (!finished) {
                    proc.destroyForcibly();
                    System.err.println("TTS timed out after 60s");
                    return;
                }

                // Play the generated file if successful
                if (new File(outputPath).exists()
                        && new File(outputPath).length() > 1000) {
                    System.out.println("TTS generated, playing: " + outputPath);
                    playAudio(outputPath);
                } else {
                    System.err.println("TTS output missing or empty — check narration_cache/tts_log.txt");
                }

            } catch (Exception e) {
                System.err.println("TTS error: " + e.getMessage());
            }
        }, "TTS-Thread").start();
    }

    // =========================================================================
    // FILE LOOKUP HELPERS
    // =========================================================================

    public String getDecadeFile(int year) {
        if (year == 1979)  return "1979.wav";
        if (year <= 1989)  return "1980-1989.wav";
        if (year <= 1999)  return "1990-1999.wav";
        if (year <= 2009)  return "2000-2009.wav";
        if (year <= 2019)  return "2010-2019.wav";
        if (year <= 2025)  return "2020-2025.wav";
        return null; // No pre-recorded for future years
    }

    public boolean tryPlayPrerecorded(String subDir, String filename) {
        if (filename == null) return false;
        String path = narrationBaseDir + "/" + subDir + "/" + filename;
        return tryPlayFile(path);
    }

    private boolean tryPlayFile(String path) {
        File f = new File(path);
        if (!f.exists() || f.length() < 1000) return false;
        playAudio(path);
        return true;
    }

    private String getSubDirForDataType(String dataType) {
        if (dataType == null) return "timeline";
        String key = dataType.toLowerCase()
            .replace(" ", "_")
            .replace("anomaly", "")
            .trim();
        switch (key) {
            case "temperature":
            case "temperature_":          return "temperature";
            case "deforestation":
            case "forest":                return "forest";
            case "sea_level_rise":
            case "sea_level":             return "sea_level";
            case "extreme_weather":
            case "extreme_weather_zone":
            case "disasters":             return "weather";
            case "co2_emissions":
            case "co2_level":
            case "co2":                   return "co2";
            case "ocean_acidification":
            case "ocean_ph":              return "ocean";
            case "arctic_ice":            return "arctic_ice";
            case "kessler":
            case "satellites":            return "satellites";
            case "country_emissions":
            case "emissions":             return "emissions";
            case "black_hole":
            case "blackhole":             return "blackhole";
            case "sun":                   return "planets/sun";
            case "moon":                  return "planets/moon";
            case "mercury":               return "planets/mercury";
            case "venus":                 return "planets/venus";
            case "mars":                  return "planets/mars";
            case "jupiter":               return "planets/jupiter";
            case "saturn":                return "planets/saturn";
            default:                      return "timeline";
        }
    }

    private String sanitize(String input) {
        return input.replaceAll("[^a-zA-Z0-9_]", "_")
                    .toLowerCase()
                    .substring(0, Math.min(40, input.length()));
    }

    // =========================================================================
    // AUDIO PLAYBACK
    // =========================================================================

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
                    if (currentClip != null) {
                        currentClip.close();
                        currentClip = null;
                    }
                }
            });
            currentClip.open(audioStream);
            currentClip.start();
            System.out.println("Playing: " + path);
        } catch (Exception e) {
            System.err.println("Playback error: " + e.getMessage());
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

    public boolean isPlaying()  { return isPlaying.get(); }
    public boolean isSpeaking() { return isPlaying(); }

    public void shutdown() {
        stop();
        if (currentClip != null && currentClip.isOpen()) currentClip.close();
        currentClip = null;
        isPlaying.set(false);
        System.out.println("CoquiTTS narrator shutdown complete");
    }

    private void checkNarrationFiles() {
        File base = new File(narrationBaseDir);
        if (!base.exists()) {
            System.err.println("Narration directory not found: " + narrationBaseDir);
            return;
        }
        System.out.println("Narration system ready — base: " + narrationBaseDir);
    }
}