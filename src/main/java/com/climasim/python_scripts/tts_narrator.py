#!/usr/bin/env python3
"""
Coqui TTS Narrator - Called by Java to generate narration
Usage: python tts_narrator.py "text to speak" "path/to/voice_sample.wav" "output.wav"
"""

import sys
import os
import traceback

# Force print to flush immediately
def debug_print(*args, **kwargs):
    print(*args, **kwargs, file=sys.stderr, flush=True)

try:
    from TTS.api import TTS
    TTS_AVAILABLE = True
except ImportError as e:
    TTS_AVAILABLE = False
    IMPORT_ERROR = str(e)

def generate_narration(text, speaker_wav_path, output_path):
    """
    Generate narration audio using voice cloning
    """
    try:
        debug_print(f"📝 Text: {text[:50]}...")
        debug_print(f"🎤 Voice sample: {speaker_wav_path}")
        debug_print(f"💾 Output: {output_path}")
        debug_print(f"Current directory: {os.getcwd()}")
        
        # Check if TTS is available
        if not TTS_AVAILABLE:
            debug_print(f"ERROR: TTS module not installed. Please run: pip install TTS")
            debug_print(f"Import error: {IMPORT_ERROR}")
            return None
        
        # Check if speaker file exists
        if not os.path.exists(speaker_wav_path):
            debug_print(f"ERROR: Speaker file not found: {speaker_wav_path}")
            # List directory contents
            speaker_dir = os.path.dirname(speaker_wav_path)
            if os.path.exists(speaker_dir):
                debug_print(f"Files in {speaker_dir}:")
                for f in os.listdir(speaker_dir):
                    debug_print(f"  - {f}")
            return None
        
        debug_print(f"✅ Voice file exists: {os.path.getsize(speaker_wav_path)} bytes")
        
        # Initialize TTS model
        debug_print("🔄 Loading TTS model (this may take a moment)...")
        tts = TTS(model_name="tts_models/multilingual/multi-dataset/xtts_v2", 
                  gpu=False)
        debug_print("✅ Model loaded successfully")
        
        # Generate speech with voice cloning
        debug_print(f"🎙️ Generating speech for {len(text)} characters...")
        tts.tts_to_file(
            text=text,
            file_path=output_path,
            speaker_wav=speaker_wav_path,
            language="en"
        )
        debug_print("✅ tts_to_file completed")
        
        # Verify file was created
        if os.path.exists(output_path):
            file_size = os.path.getsize(output_path)
            debug_print(f"✅ Audio generated: {output_path} ({file_size:,} bytes)")
            print(output_path, flush=True)  # Java reads this
            return output_path
        else:
            debug_print(f"ERROR: Output file was not created at {output_path}")
            # Check if we can write to the directory
            test_file = os.path.join(os.path.dirname(output_path), "test_write.tmp")
            try:
                with open(test_file, 'w') as f:
                    f.write("test")
                os.remove(test_file)
                debug_print("✅ Directory is writable")
            except Exception as e:
                debug_print(f"❌ Cannot write to directory: {e}")
            return None
        
    except Exception as e:
        debug_print(f"❌ ERROR: {str(e)}")
        debug_print("Traceback:")
        traceback.print_exc(file=sys.stderr)
        return None

if __name__ == "__main__":
    debug_print(f"Arguments received: {sys.argv}")
    if len(sys.argv) < 4:
        debug_print("Usage: python tts_narrator.py <text> <speaker_wav> <output_wav>")
        sys.exit(1)
    
    text = sys.argv[1]
    speaker_wav = sys.argv[2]
    output_wav = sys.argv[3]
    
    result = generate_narration(text, speaker_wav, output_wav)
    if result:
        sys.exit(0)
    else:
        sys.exit(1)