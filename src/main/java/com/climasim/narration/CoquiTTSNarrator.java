package com.climasim.narration;

import java.io.File;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;

public class CoquiTTSNarrator {

    private final AtomicBoolean isPlaying    = new AtomicBoolean(false);
    private final AtomicLong playbackGeneration = new AtomicLong();
    private final String        narrationBaseDir;
    private final String        dynamicCacheDir;
    private volatile Clip currentClip;
    private volatile AudioInputStream currentAudioStream;
    private volatile Process currentTtsProcess;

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
        final long generation;
        synchronized (this) {
            if (isPlaying.get()) return;
            generation = playbackGeneration.incrementAndGet();
            isPlaying.set(true);
        }

        System.out.println("TTS generating: "
            + text.substring(0, Math.min(60, text.length())) + "...");

        new Thread(() -> {
            Process proc = null;
            try {
                NarrationConfig.TtsRuntime runtime = NarrationConfig.findTtsRuntime().orElse(null);
                if (runtime == null) {
                    finishRequest(generation);
                    return;
                }
                String scriptPath = runtime.scriptPath().toString();
                String voicePath = runtime.voiceSamplePath().toString();

                // Ensure output directory exists
                File outputFile = new File(outputPath);
                File outputDirectory = outputFile.getAbsoluteFile().getParentFile();
                if (outputDirectory != null) outputDirectory.mkdirs();

                //  FIXED: positional args — text, speaker_wav, output_wav
                ProcessBuilder pb = new ProcessBuilder(
                    runtime.pythonCommand(),
                    scriptPath,
                    text,
                    voicePath,
                    outputPath
                );
                pb.redirectErrorStream(true);

                // Log TTS output for debugging
                pb.redirectOutput(new File(NarrationConfig.OUTPUT_DIR, "tts_log.txt"));

                proc = pb.start();
                currentTtsProcess = proc;
                if (generation != playbackGeneration.get()) {
                    proc.destroyForcibly();
                    if (currentTtsProcess == proc) currentTtsProcess = null;
                    return;
                }
                boolean finished = proc.waitFor(60, java.util.concurrent.TimeUnit.SECONDS);
                if (currentTtsProcess == proc) currentTtsProcess = null;

                if (!finished) {
                    proc.destroyForcibly();
                    System.err.println("TTS timed out after 60s");
                    finishRequest(generation);
                    return;
                }

                if (generation != playbackGeneration.get()) return;

                // Play the generated file if successful
                if (new File(outputPath).exists()
                        && new File(outputPath).length() > 1000) {
                    System.out.println("TTS generated, playing: " + outputPath);
                    playAudio(outputPath, generation);
                } else {
                    System.err.println("TTS output missing or empty — check "
                        + new File(NarrationConfig.OUTPUT_DIR, "tts_log.txt"));
                    finishRequest(generation);
                }

            } catch (Exception e) {
                System.err.println("TTS error: " + e.getMessage());
                finishRequest(generation);
            } finally {
                if (proc != null && currentTtsProcess == proc) currentTtsProcess = null;
            }
        }, "TTS-Thread").start();
    }

    /** Play a WAV/Java-Sound-supported narration resource from the application classpath. */
    public boolean playNarrationResource(String resourcePath) {
        long generation = playbackGeneration.incrementAndGet();
        InputStream source = getClass().getClassLoader().getResourceAsStream(resourcePath);
        try {
            if (source == null) {
                var fallback = Paths.get("src", "main", "resources").resolve(resourcePath);
                if (!Files.isRegularFile(fallback)) {
                    System.err.println("[NARRATION] resource unavailable: " + resourcePath);
                    finishRequest(generation);
                    return false;
                }
                source = Files.newInputStream(fallback);
            }
            AudioInputStream audio = AudioSystem.getAudioInputStream(new BufferedInputStream(source));
            return startAudio(audio, resourcePath, generation);
        } catch (Exception e) {
            closeQuietly(source);
            System.err.println("[NARRATION] could not open " + resourcePath + ": " + e.getMessage());
            finishRequest(generation);
            return false;
        }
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

    private boolean playAudio(String path) {
        return playAudio(path, playbackGeneration.incrementAndGet());
    }

    private boolean playAudio(String path, long generation) {
        try {
            AudioInputStream audioStream = AudioSystem.getAudioInputStream(new File(path));
            return startAudio(audioStream, path, generation);
        } catch (Exception e) {
            System.err.println("Playback error: " + e.getMessage());
            finishRequest(generation);
            return false;
        }
    }

    private boolean startAudio(AudioInputStream audio, String source, long generation) {
        Clip clip = null;
        synchronized (this) {
            if (generation != playbackGeneration.get()) {
                closeQuietly(audio);
                return false;
            }
            closeCurrentPlayback();
            try {
                clip = AudioSystem.getClip();
                currentClip = clip;
                currentAudioStream = audio;
                Clip playingClip = clip;
                AudioInputStream playingStream = audio;
                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP) finishClip(playingClip, playingStream);
                });
                clip.open(audio);
                isPlaying.set(true);
                clip.start();
                System.out.println("Playing: " + source);
                return true;
            } catch (Exception e) {
                if (currentClip == clip) currentClip = null;
                if (currentAudioStream == audio) currentAudioStream = null;
                closeQuietly(clip);
                closeQuietly(audio);
                isPlaying.set(false);
                System.err.println("Playback error: " + e.getMessage());
                return false;
            }
        }
    }

    private synchronized void finishClip(Clip clip, AudioInputStream audio) {
        if (currentClip != clip) return;
        currentClip = null;
        currentAudioStream = null;
        isPlaying.set(false);
        closeQuietly(clip);
        closeQuietly(audio);
    }

    private synchronized void finishRequest(long generation) {
        if (generation == playbackGeneration.get() && currentClip == null)
            isPlaying.set(false);
    }

    private synchronized void closeCurrentPlayback() {
        Clip clip = currentClip;
        AudioInputStream audio = currentAudioStream;
        currentClip = null;
        currentAudioStream = null;
        if (clip != null) {
            try { if (clip.isRunning()) clip.stop(); } catch (Exception ignored) {}
            try { clip.flush(); } catch (Exception ignored) {}
            closeQuietly(clip);
        }
        closeQuietly(audio);
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) return;
        try { closeable.close(); } catch (Exception ignored) {}
    }

    public void stop() {
        playbackGeneration.incrementAndGet();
        Process ttsProcess = currentTtsProcess;
        currentTtsProcess = null;
        if (ttsProcess != null && ttsProcess.isAlive()) {
            ttsProcess.destroyForcibly();
        }
        synchronized (this) {
            closeCurrentPlayback();
            isPlaying.set(false);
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
