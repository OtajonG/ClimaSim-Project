package com.climasim.narration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

class NarrationConfigTest {
    @Test
    void pythonCommandCanBeConfiguredWithoutCheckoutPaths() {
        assertEquals("C:/tools/python.exe",
            NarrationConfig.resolvePythonCommand(" C:/tools/python.exe ", "python-env", "Windows 11"));
        assertEquals("python-env",
            NarrationConfig.resolvePythonCommand("", "python-env", "Linux"));
        assertEquals("python3",
            NarrationConfig.resolvePythonCommand(null, null, "Linux"));
        assertEquals("python",
            NarrationConfig.resolvePythonCommand(null, null, "Windows 11"));
    }

    @Test
    void ttsAssetsArePackagedOnClasspath() {
        assertNotNull(NarrationConfig.class.getClassLoader().getResource("python_scripts/tts_narrator.py"));
        assertNotNull(NarrationConfig.class.getClassLoader().getResource("narration/narrator_voice.wav"));
    }
}
