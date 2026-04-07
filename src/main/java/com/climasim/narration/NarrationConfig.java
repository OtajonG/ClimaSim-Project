package com.climasim.narration;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Configuration for TTS Narration System
 */
public class NarrationConfig {

    // Python executable
    public static final String PYTHON_COMMAND = 
        "D:\\c_backup\\desktop_C\\climasim-project\\tts_env\\Scripts\\python.exe";

    // ✅ FIXED: Correct path to tts_narrator.py
    public static final String TTS_SCRIPT_PATH =
        "src/main/java/com/climasim/python_scripts/tts_narrator.py";

    // ✅ FIXED: Voice sample path (absolute-safe via project root)
    public static final String VOICE_SAMPLE_PATH =
        "src/main/java/com/climasim/narration/narrator_voice.wav";

    // Output directory for dynamically generated audio
    public static final String OUTPUT_DIR = "narration_cache/dynamic";

    // Settings
    public static final boolean CACHE_AUDIO = true;
    public static final long NARRATION_COOLDOWN_MS = 5000; // 5 seconds

    public static String getAbsolutePath(String relativePath) {
        return Paths.get(relativePath).toAbsolutePath().toString();
    }

    public static void initialize() {
        Path outputPath = Paths.get(OUTPUT_DIR);
        if (!outputPath.toFile().exists()) {
            outputPath.toFile().mkdirs();
            System.out.println("Created narration output directory: " + OUTPUT_DIR);
        }
    }
}