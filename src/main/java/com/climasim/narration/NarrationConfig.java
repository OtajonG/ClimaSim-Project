package com.climasim.narration;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Configuration for TTS Narration System
 */
public class NarrationConfig {
    
    // ✅ UPDATE THESE PATHS FOR YOUR SYSTEM!
    
    // Python executable (try "python3" on Mac/Linux if "python" doesn't work)
    public static final String PYTHON_COMMAND = "python";
    
    // Path to TTS script (relative to project root)
    public static final String TTS_SCRIPT_PATH = "python_scripts/tts_narrator.py";
    
    // Path to narrator voice sample
    public static final String VOICE_SAMPLE_PATH = "src/main/resources/narration/narrator_voice.wav";
    
    // Output directory for generated audio
    public static final String OUTPUT_DIR = "narration_output";
    
    // Settings
    public static final boolean CACHE_AUDIO = true;  // Save generated audio to reuse
    public static final long NARRATION_COOLDOWN_MS = 5000;  // Min 5 seconds between narrations
    
    /**
     * Get absolute path for a relative path
     */
    public static String getAbsolutePath(String relativePath) {
        return Paths.get(relativePath).toAbsolutePath().toString();
    }
    
    /**
     * Initialize output directory
     */
    public static void initialize() {
        Path outputPath = Paths.get(OUTPUT_DIR);
        if (!outputPath.toFile().exists()) {
            outputPath.toFile().mkdirs();
            System.out.println("📁 Created narration output directory: " + OUTPUT_DIR);
        }
    }
}