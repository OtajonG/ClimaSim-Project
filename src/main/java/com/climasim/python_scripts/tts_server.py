#!/usr/bin/env python3
"""
Persistent TTS Server - Pre-generates all narrations at startup
"""

import sys
import os
import json
import traceback
from TTS.api import TTS

def debug_print(*args, **kwargs):
    print(*args, **kwargs, file=sys.stderr, flush=True)

def generate_all_narrations(tts, voice_path, output_dir):
    """Pre-generate all possible narrations"""
    
    # All possible years and poles
    years = list(range(1979, 2026))  # 1979-2025
    poles = ["North", "South"]
    regions = {"North": "Arctic", "South": "Antarctic"}
    
    total = len(years) * len(poles)
    debug_print(f"\n📊 Pre-generating {total} narrations...")
    
    for pole in poles:
        region = regions[pole]
        for year in years:
            # Generate the exact same text format as your Java code
            if year == 1979:
                text = f"The year is 1979. This is where our story begins. The {region} ice cap extends 7.1 million square kilometers."
            else:
                # You'll need actual data values - these are placeholders
                extent = 7.1 - (year - 1979) * 0.1  # Example decreasing trend
                lost = 7.1 - extent
                text = f"The year is {year}. Ice extent: {extent:.1f} million square kilometers. Since 1979, we've lost {lost:.1f} million square kilometers."
                
                if year > 2000:
                    text += " The melting is accelerating. Coastal cities face rising seas."
            
            # Create filename
            filename = f"narration_{pole}_{year}.wav"
            filepath = os.path.join(output_dir, filename)
            
            # Skip if already exists
            if os.path.exists(filepath):
                debug_print(f"⏩ Skipping existing: {filename}")
                continue
            
            debug_print(f"🔄 Generating: {filename}")
            try:
                tts.tts_to_file(
                    text=text,
                    file_path=filepath,
                    speaker_wav=voice_path,
                    language="en"
                )
                debug_print(f"✅ Generated: {filename}")
            except Exception as e:
                debug_print(f"❌ Failed: {filename} - {e}")
    
    debug_print("\n✅ All narrations pre-generated!")

def main():
    if len(sys.argv) < 2:
        debug_print("Usage: python tts_server.py <voice_sample_path>")
        sys.exit(1)
    
    voice_path = sys.argv[1]
    output_dir = "D:\\c_backup\\desktop_C\\climasim-project\\narration_cache"
    
    # Create output directory if it doesn't exist
    os.makedirs(output_dir, exist_ok=True)
    
    debug_print("=" * 60)
    debug_print("🚀 TTS SERVER STARTING - PRE-GENERATION MODE")
    debug_print("=" * 60)
    
    # Load model once
    debug_print("🔄 Loading TTS model...")
    tts = TTS(model_name="tts_models/multilingual/multi-dataset/xtts_v2", gpu=False)
    debug_print("✅ Model loaded!")
    
    # PRE-GENERATE ALL NARRATIONS
    generate_all_narrations(tts, voice_path, output_dir)
    
    debug_print("\n🎧 Server ready! Listening for requests...")
    debug_print("=" * 60)
    
    # Now serve requests - just return file paths instantly!
    for line in sys.stdin:
        line = line.strip()
        if not line:
            continue
        
        try:
            request = json.loads(line)
            pole = request.get("pole", "North")
            year = request.get("year", 2025)
            
            # File is already pre-generated
            filename = f"narration_{pole}_{year}.wav"
            filepath = os.path.join(output_dir, filename)
            
            if os.path.exists(filepath):
                file_size = os.path.getsize(filepath)
                response = {
                    "status": "success",
                    "output_file": filepath,
                    "size": file_size,
                    "cached": True
                }
                debug_print(f"✅ Instant cache hit: {filename}")
            else:
                response = {
                    "status": "error",
                    "message": f"File not found: {filename}"
                }
                debug_print(f"❌ Cache miss: {filename}")
            
            print(json.dumps(response), flush=True)
            
        except Exception as e:
            debug_print(f"❌ Error: {e}")
            response = {"status": "error", "message": str(e)}
            print(json.dumps(response), flush=True)

if __name__ == "__main__":
    main()