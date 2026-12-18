package com.climasim.narration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Portable paths and runtime discovery for optional external Coqui TTS. */
public final class NarrationConfig {
    public static final String OUTPUT_DIR = Path.of(
        System.getProperty("user.home", "."), ".climasim", "narration", "cache").toString();
    private static final String SCRIPT_RESOURCE = "python_scripts/tts_narrator.py";
    private static final String VOICE_RESOURCE = "narration/narrator_voice.wav";

    private NarrationConfig() {}

    public record TtsRuntime(String pythonCommand, Path scriptPath, Path voiceSamplePath) {}

    static String resolvePythonCommand(String property, String environment, String osName) {
        if (property != null && !property.isBlank()) return property.trim();
        if (environment != null && !environment.isBlank()) return environment.trim();
        return osName != null && osName.toLowerCase(java.util.Locale.ROOT).contains("win")
            ? "python" : "python3";
    }

    public static Optional<TtsRuntime> findTtsRuntime() {
        String python = resolvePythonCommand(System.getProperty("climasim.tts.python"),
            System.getenv("CLIMASIM_TTS_PYTHON"), System.getProperty("os.name", ""));
        if (!isExecutableAvailable(python)) {
            System.err.println("[NARRATION] TTS unavailable; configure climasim.tts.python or CLIMASIM_TTS_PYTHON");
            return Optional.empty();
        }
        try {
            Path script = extractResource(SCRIPT_RESOURCE, "tts_narrator.py");
            Path voice = extractResource(VOICE_RESOURCE, "narrator_voice.wav");
            if (script == null || voice == null) {
                System.err.println("[NARRATION] TTS script or voice sample is missing from the classpath");
                return Optional.empty();
            }
            return Optional.of(new TtsRuntime(python, script, voice));
        } catch (IOException e) {
            System.err.println("[NARRATION] Could not prepare TTS assets: " + e.getMessage());
            return Optional.empty();
        }
    }

    static boolean isExecutableAvailable(String executable) {
        Process process = null;
        try {
            process = new ProcessBuilder(executable, "-c",
                "import importlib.util, sys; sys.exit(0 if importlib.util.find_spec('TTS') else 1)")
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            return process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    private static Path extractResource(String resourcePath, String fileName) throws IOException {
        Path assetDirectory = Path.of(OUTPUT_DIR).resolve("tts-assets");
        Files.createDirectories(assetDirectory);
        Path target = assetDirectory.resolve(fileName);
        if (Files.isRegularFile(target) && Files.size(target) > 0) return target;
        try (InputStream input = NarrationConfig.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (input == null) return null;
            Path temporary = Files.createTempFile(assetDirectory, "tts-asset-", ".tmp");
            try {
                Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
        return Files.isRegularFile(target) && Files.size(target) > 0 ? target : null;
    }

    public static void initialize() {
        try {
            Files.createDirectories(Path.of(OUTPUT_DIR));
        } catch (IOException e) {
            System.err.println("Could not create narration cache directory: " + e.getMessage());
        }
    }
}
