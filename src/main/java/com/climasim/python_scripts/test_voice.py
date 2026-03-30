#!/usr/bin/env python3
"""
Test Coqui TTS installation and voice cloning
Run this to verify everything is working before Java integration
"""

import os
from TTS.api import TTS
import soundfile as sf

def test_tts():
    print("=" * 60)
    print("TESTING COQUI TTS INSTALLATION")
    print("=" * 60)
    
    # Test 1: Load model
    print("\n[1/3] Loading TTS model...")
    try:
        tts = TTS(model_name="tts_models/multilingual/multi-dataset/xtts_v2", 
                  gpu=False)
        print("✅ Model loaded successfully!")
    except Exception as e:
        print(f"❌ Failed to load model: {e}")
        return False
    
    # Test 2: Check voice sample
    print("\n[2/3] Checking voice sample...")
    voice_sample = input("Enter path to your voice sample WAV file: ").strip()
    
    if not os.path.exists(voice_sample):
        print(f"❌ Voice sample not found: {voice_sample}")
        return False
    
    print("✅ Voice sample found!")
    
    # Test 3: Generate test narration
    print("\n[3/3] Generating test narration...")
    test_text = "The Arctic ice is melting rapidly. This is a climate emergency. We must act now to save our planet."
    output_file = "test_narration.wav"
    
    try:
        tts.tts_to_file(
            text=test_text,
            file_path=output_file,
            speaker_wav=voice_sample,
            language="en"
        )
        print(f"✅ Test narration generated: {output_file}")
        print(f"   You can play this file to hear the voice!")
        
        # Check file size
        file_size = os.path.getsize(output_file)
        print(f"   File size: {file_size:,} bytes")
        
        if file_size > 10000:
            print("\n" + "=" * 60)
            print("SUCCESS! Everything is working!")
            print("You can now use this with Java integration.")
            print("=" * 60)
            return True
        else:
            print("⚠️  File seems too small, might be an error")
            return False
            
    except Exception as e:
        print(f"❌ Failed to generate narration: {e}")
        return False

if __name__ == "__main__":
    test_tts()