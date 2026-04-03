#!/usr/bin/env python3
"""
Generate pre-recorded narration WAV files for all climate data types.
Run once to generate all files. Hybrid system: pre-recorded first, TTS fallback.
"""

import os
from TTS.api import TTS

PROJECT_ROOT = "D:\\c_backup\\desktop_C\\climasim-project"
VOICE_SAMPLE = PROJECT_ROOT + "\\src\\main\\java\\com\\climasim\\narration\\narrator_voice.wav"
OUTPUT_DIR   = PROJECT_ROOT + "\\src\\main\\resources\\narration"

DECADES = ["1980-1989", "1990-1999", "2000-2009", "2010-2019", "2020-2025"]

# ── Extreme weather texts ─────────────────────────────────────────────────────
WEATHER_TEXTS = {
    "1980-1989": """
        The 1980s. A decade of awakening. Global natural disasters are recorded at roughly 
        120 to 150 events per year. Floods, droughts, and tropical storms dominate headlines, 
        but scientists are only beginning to connect these events to a warming atmosphere. 
        The term climate change is entering scientific vocabulary. Bangladesh faces catastrophic 
        flooding. The Sahel endures a decade-long drought, displacing millions. 
        Hurricane Alicia devastates Texas in 1983. These events feel like natural variability. 
        They are not. They are the opening notes of a symphony of disruption.
    """,
    "1990-1999": """
        The 1990s. The frequency of extreme weather events climbs to nearly 200 per year, 
        a 40 percent increase from the previous decade. The 1991 Bangladesh cyclone kills 
        138,000 people in a single night. The Great Midwest Flood of 1993 inundates 
        20 million acres of American farmland. Hurricane Mitch in 1998 kills 11,000 people 
        across Central America and erases decades of development. 
        Scientists now confirm what indigenous communities have long observed: 
        the storms are stronger, the droughts longer, and the floods deeper. 
        The Intergovernmental Panel on Climate Change issues its second assessment, 
        stating clearly that human influence on the climate is now detectable.
    """,
    "2000-2009": """
        The 2000s. Disaster counts surge past 300 events per year. 
        The European heat wave of 2003 kills 70,000 people in a continent 
        unequipped for such temperatures. Hurricane Katrina in 2005 becomes 
        the costliest natural disaster in American history, exposing the deadly 
        intersection of climate vulnerability and social inequality. 
        The 2004 Indian Ocean tsunami, though not climate-related, reveals 
        how unprepared coastal communities are for ocean-driven catastrophe. 
        Wildfires consume record areas across Australia, Canada, and the American West. 
        Insurance companies begin refusing to write policies in flood zones. 
        The economic toll of extreme weather crosses 100 billion dollars per year.
    """,
    "2010-2019": """
        The 2010s. We cross 400 recorded disasters per year. The pattern is undeniable. 
        The 2010 Pakistan floods submerge one fifth of the country, affecting 20 million people. 
        Typhoon Haiyan in 2013 generates 315 kilometer per hour winds and a 6 meter storm surge, 
        killing more than 6,000 people in the Philippines. 
        California experiences its worst drought in 1,200 years, followed by its worst wildfires. 
        Houston floods three times in three years. 
        Scientists calculate that climate change has made extreme heat events 
        five times more likely, and extreme rainfall 40 percent more intense. 
        The language of climate change shifts: these are no longer natural disasters. 
        They are climate disasters.
    """,
    "2020-2025": """
        The 2020s. We have entered the age of compound disasters. 
        Record-breaking events arrive in clusters: simultaneous heatwaves on three continents, 
        wildfires burning in regions that never burned before, 
        Category 5 hurricanes following one after another through a single season. 
        The Australian Black Summer of 2019 to 2020 burns 18 million hectares, 
        killing 3 billion animals. 
        The Pacific Northwest heat dome of 2021 kills hundreds in a region 
        that had no air conditioning because temperatures like 49 degrees Celsius 
        were considered impossible. 
        Global economic losses from extreme weather exceed 300 billion dollars annually. 
        Yet the technology to prevent further warming exists. 
        The question is no longer can we act, but whether we will.
    """
}

def generate(tts, texts, subdir, label):
    out_dir = os.path.join(OUTPUT_DIR, subdir)
    os.makedirs(out_dir, exist_ok=True)
    print(f"\n Generating {label}:")
    for decade, text in texts.items():
        out = os.path.join(out_dir, f"{decade}.wav")
        if os.path.exists(out):
            print(f"  Skipping {decade}.wav (exists)")
            continue
        print(f"  Generating {decade}.wav ...")
        tts.tts_to_file(text=text.strip(), file_path=out,
                        speaker_wav=VOICE_SAMPLE, language="en")
        print(f"  Done: {os.path.getsize(out)//1024} KB")

if __name__ == "__main__":
    print("Loading TTS model...")
    tts = TTS(model_name="tts_models/multilingual/multi-dataset/xtts_v2", gpu=False)
    print("Model loaded.")
    generate(tts, WEATHER_TEXTS, "weather", "Extreme Weather")
    print("\nAll done. Files saved to:", OUTPUT_DIR)