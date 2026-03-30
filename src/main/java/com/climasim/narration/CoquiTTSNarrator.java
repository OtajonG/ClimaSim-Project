package com.climasim.narration;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sound.sampled.Clip;

public class CoquiTTSNarrator {
    
    private AtomicBoolean isPlaying = new AtomicBoolean(false);
    private final String northDir;
    private final String southDir;
    private Clip currentClip = null;  // ✅ NEW: Track current clip for shutdown
    
    public CoquiTTSNarrator() {
        String baseDir = "D:\\c_backup\\desktop_C\\climasim-project\\src\\main\\resources\\narration";
        this.northDir = baseDir + "\\north";
        this.southDir = baseDir + "\\south";
        checkNarrationFiles();
    }
    
    private String getFilenameForYear(int year) {
        if (year == 1979) return "1979.wav";
        if (year >= 1980 && year <= 1989) return "1980-1989.wav";
        if (year >= 1990 && year <= 1999) return "1990-1999.wav";
        if (year >= 2000 && year <= 2009) return "2000-2009.wav";
        if (year >= 2010 && year <= 2019) return "2010-2019.wav";
        if (year >= 2020 && year <= 2025) return "2020-2025.wav";
        return "1979.wav"; // fallback
    }
    
    private void checkNarrationFiles() {
        File north = new File(northDir);
        File south = new File(southDir);
        
        if (!north.exists() || !south.exists()) {
            System.err.println("⚠️ Narration directories not found!");
            return;
        }
        
        System.out.println("✅ Narration system ready (12 files total)");
    }
    
    private void playAudio(String path) {
        if (isPlaying.get()) stop();
        
        isPlaying.set(true);
        try {
            File file = new File(path);
            javax.sound.sampled.AudioInputStream audioStream = 
                javax.sound.sampled.AudioSystem.getAudioInputStream(file);
            
            // ✅ CHANGED: Store clip reference
            currentClip = javax.sound.sampled.AudioSystem.getClip();
            
            currentClip.addLineListener(event -> {
                if (event.getType() == javax.sound.sampled.LineEvent.Type.STOP) {
                    isPlaying.set(false);
                    if (currentClip != null) {
                        currentClip.close();
                        currentClip = null;  // ✅ Clear reference
                    }
                }
            });
            
            currentClip.open(audioStream);
            currentClip.start();
            
        } catch (Exception e) {
            System.err.println("❌ Playback error: " + e.getMessage());
            isPlaying.set(false);
            currentClip = null;
        }
    }
    
    public void narrate(boolean isNorth, int year) {
        System.out.println("🔍 DEBUG - CoquiTTSNarrator received isNorth=" + isNorth + " for year=" + year);
        
        String filename = getFilenameForYear(year);
        String filePath = (isNorth ? northDir : southDir) + "\\" + filename;
        
        File audioFile = new File(filePath);
        if (!audioFile.exists()) {
            System.err.println("❌ Narration not found: " + filePath);
            return;
        }
        
        System.out.println("🎙️ Playing: " + (isNorth ? "North" : "South") + " Pole, " + year + 
                        " (using " + filename + ")");
        playAudio(filePath);
    }
    
    // ✅ UPDATED: Properly stop audio
    public void stop() { 
        isPlaying.set(false);
        if (currentClip != null && currentClip.isRunning()) {
            currentClip.stop();
            currentClip.flush();
            System.out.println("🔇 Narration stopped");
        }
    }
    
    public boolean isPlaying() { 
        return isPlaying.get(); 
    }
    
    // ✅ NEW: Check if speaking (alias for isPlaying)
    public boolean isSpeaking() {
        return isPlaying();
    }
    
    public void narrateText(String text) {
        // Use same TTS pipeline as narrate() but with custom text
        // If your TTS accepts arbitrary text, call it here
        // Otherwise log it for now
        System.out.println("🔊 TTS: " + text);
    }
    public void shutdown() {
        try {
            stop(); // Stop any current playback
            
            if (currentClip != null) {
                if (currentClip.isOpen()) {
                    currentClip.close(); // Release audio line
                }
                currentClip = null;
            }
            
            isPlaying.set(false);
            System.out.println("✅ CoquiTTS narrator shutdown complete");
            
        } catch (Exception e) {
            System.err.println("⚠️ Error shutting down narrator: " + e.getMessage());
        }
    }
}