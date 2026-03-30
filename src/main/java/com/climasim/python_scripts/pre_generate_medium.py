#!/usr/bin/env python3
"""
Generate rich, detailed narration files (45-60 seconds each)
Only 12 files total - one per decade per pole
"""

import os
from TTS.api import TTS

PROJECT_ROOT = "D:\\c_backup\\desktop_C\\climasim-project"
VOICE_SAMPLE = PROJECT_ROOT + "\\src\\main\\java\\com\\climasim\\narration\\narrator_voice.wav"
OUTPUT_DIR = PROJECT_ROOT + "\\src\\main\\resources\\narration"

def get_north_text(decade):
    """Rich, detailed North Pole narrations - 45-60 seconds each"""
    
    texts = {
        "1979": """
            Year 1979. This is where our story begins. The Arctic sea ice extent at its September minimum measures 7.05 million square kilometers. 
            At this time, the Arctic is a world of multi-year ice - ice that survives through multiple summers, growing thicker and stronger each year. 
            Polar bears roam vast distances across this frozen landscape, hunting seals at breathing holes. 
            Indigenous communities have lived in harmony with this environment for thousands of years, their traditions and survival intimately connected to the ice. 
            Scientists are just beginning to establish monitoring stations across the region, unaware that they are documenting the start of unprecedented change. 
            This is our baseline. This is the Arctic we must remember as we witness what comes next.
        """,
        
        "1980-1989": """
            Welcome to the 1980s. Early signs of transformation are emerging across the Arctic. 
            Satellite observations now reveal that summer ice extent is decreasing, though still within natural variability. 
            Indigenous hunters in Alaska, Canada, and Greenland report something unprecedented: the ice is forming later in autumn and breaking up earlier in spring. 
            The thickness of multi-year ice is declining, making travel more dangerous for those who depend on the frozen ocean. 
            Scientists record the first evidence of the albedo effect - where darker ocean water absorbs more solar radiation, potentially accelerating warming. 
            The term 'climate change' begins appearing in scientific literature, though few could imagine the magnitude of changes to come. 
            The 1980s mark the beginning of our awakening to the Arctic's vulnerability.
        """,
        
        "1990-1999": """
            The 1990s. Evidence of Arctic warming becomes undeniable. Each year seems to bring a new record low for September ice extent. 
            In 1995, scientists make a shocking discovery: the thickness of sea ice has decreased by 40 percent since the 1960s. 
            The Northwest Passage, a fabled sea route that defeated explorers for centuries, becomes briefly navigable without icebreaker assistance. 
            Polar bears, the iconic symbol of the Arctic, show the first signs of stress - declining body condition and lower cub survival rates in some populations. 
            Global climate negotiations begin, with the Arctic serving as the planet's early warning system. 
            The term 'polar amplification' enters our vocabulary - the understanding that the Arctic warms at twice the global average rate. 
            By the end of the decade, it's clear: the Arctic we knew is disappearing.
        """,
        
        "2000-2009": """
            The new millennium brings alarming acceleration. In 2007, Arctic sea ice plummets to its lowest extent ever recorded - 39 percent below the long-term average. 
            The loss is so dramatic that scientists are caught off guard; their computer models had predicted this wouldn't happen for another 30 years. 
            Multi-year ice, once comprising 30 percent of the ice cover, now makes up less than 10 percent. The Arctic is becoming a seasonal ice zone. 
            Polar bear populations in some regions decline by 25 percent as their hunting platform disappears. 
            The albedo effect kicks into high gear - open ocean absorbs solar heat, which melts more ice, which creates more open ocean in a self-reinforcing cycle. 
            Permafrost begins thawing across vast areas of Siberia, Alaska, and Canada, releasing methane - a potent greenhouse gas. 
            Indigenous communities face an impossible choice: relocate or watch their traditional way of life vanish beneath their feet.
        """,
        
        "2010-2019": """
            The 2010s. The Arctic has entered an entirely new state. By mid-decade, we've lost over 50 percent of summer ice volume since 1979. 
            What remains is thin, young ice that melts easily and provides poor habitat for ice-dependent species. 
            In 2012, another record shatters previous lows - ice extent drops to 3.4 million square kilometers, half of what it was in 1980. 
            Scientists warn of 'tipping points' - thresholds beyond which changes become self-sustaining and irreversible. 
            The Greenland ice sheet begins losing ice at an accelerating rate, contributing directly to global sea level rise. 
            Arctic amplification reaches five times the global average in some regions. 
            The term 'global weirding' emerges as disrupted jet streams bring extreme weather to mid-latitudes: polar vortex breakdowns, abnormal cold snaps, and unprecedented heat waves. 
            What happens in the Arctic no longer stays in the Arctic.
        """,
        
        "2020-2025": """
            The 2020s. We are now living with the consequences. The Arctic summer is predicted to be functionally ice-free within decades - possibly as early as 2030. 
            The loss of reflective ice means the Arctic Ocean absorbs more heat than at any time in human history. 
            Greenland's melting now contributes over a millimeter per year to global sea level rise - a number that continues to accelerate. 
            Coastal communities from Miami to Mumbai face increasing flooding and storm surges. 
            Permafrost thaw has become a major concern, with the potential to release hundreds of billions of tons of carbon - a feedback loop that could overwhelm all human efforts at mitigation. 
            Indigenous cultures that survived for millennia face an existential crisis as the very landscape that defined them disappears. 
            Yet amid the危机, there is hope: renewable energy is cheaper than ever, international cooperation is strengthening, and we finally understand what's at stake. 
            The question is no longer whether the Arctic is changing, but whether we can change fast enough to preserve a livable planet.
        """
    }
    
    return texts.get(decade, "Arctic narration unavailable.")

def get_south_text(decade):
    """Rich, detailed South Pole narrations - 45-60 seconds each"""
    
    texts = {
        "1979": """
            Year 1979. Antarctica - the frozen continent. Here at the bottom of the world, September sea ice reaches its maximum extent of 18.2 million square kilometers. 
            Unlike the Arctic, this is a continent surrounded by ocean, capped by an ice sheet kilometers thick containing 70 percent of Earth's freshwater. 
            The ice here behaves differently, shaped by the powerful circumpolar current that isolates it from warmer waters. 
            Emperor penguins endure the brutal winter, breeding on stable sea ice when temperatures drop to minus 60 degrees Celsius. 
            Scientists at research stations peer into a world of mystery, studying ice cores that contain climate records stretching back 800,000 years. 
            The ozone hole will soon be discovered here, humanity's first warning that our reach extends even to this remote place. 
            For now, Antarctica sleeps, seemingly immune to the changes transforming the rest of the planet.
        """,
        
        "1980-1989": """
            The 1980s bring the first shocks. In 1985, British scientists announce the discovery of the Antarctic ozone hole - a catastrophic thinning of the protective ozone layer. 
            The cause? Chlorofluorocarbons from spray cans and refrigerators, chemicals humanity had sprayed carelessly into the atmosphere for decades. 
            This discovery proves that our actions can affect even the most remote places on Earth. 
            Meanwhile, scientists begin monitoring Antarctic sea ice, finding high variability but no clear trend - unlike the rapidly warming Arctic. 
            Research stations expand across the continent, drilling ice cores that will reveal Earth's climate history. 
            The Antarctic Peninsula shows the first signs of warming, with temperatures rising faster than almost anywhere else on Earth. 
            The sleeping giant begins to stir.
        """,
        
        "1990-1999": """
            The 1990s reveal Antarctica's complexity. While overall sea ice extent remains stable - in fact, slightly increasing in some areas due to changing wind patterns - 
            the Antarctic Peninsula tells a different story. Here, temperatures have risen by nearly 3 degrees Celsius, five times the global average. 
            Ice shelves the size of small countries begin to retreat. The Larsen A ice shelf collapses in 1995, followed by the dramatic breakup of Larsen B. 
            These floating ice shelves act as doorstops, holding back glaciers that flow from the continent. When they disappear, glaciers accelerate, dumping more ice into the ocean. 
            Scientists identify a new threat: warm circumpolar deep water creeping onto the continental shelf, melting ice shelves from below. 
            Krill, the tiny crustaceans at the base of the food web, show population declines in some regions. 
            Antarctica's response to warming is more complex than anyone imagined.
        """,
        
        "2000-2009": """
            The new millennium brings alarming discoveries in West Antarctica. The Pine Island and Thwaites glaciers, together containing enough ice to raise sea levels by over a meter, begin accelerating dramatically. 
            These glaciers are grounded on bedrock below sea level, making them vulnerable to a process called marine ice sheet instability. 
            Warm water melts them from below, causing them to thin, float, and retreat - a self-sustaining process that could lead to irreversible collapse. 
            In 2002, the Larsen B ice shelf shatters into thousands of icebergs in just 35 days - an event so rapid it stunned the scientific community. 
            East Antarctica, long thought stable, shows surprising changes as warm anomalies penetrate deep into its interior. 
            Scientists warn that if West Antarctica goes, global sea levels could rise by 3 to 5 meters over centuries - redrawing every coastline on Earth. 
            The sleeping giant is waking.
        """,
        
        "2010-2019": """
            The 2010s bring a cascade of revelations. Antarctica is now losing ice six times faster than in the 1980s. 
            Thwaites Glacier, nicknamed the 'Doomsday Glacier,' captures global attention. It's the size of Florida, and its collapse could trigger a chain reaction across West Antarctica. 
            In 2014, scientists discover that warm water has been melting Thwaites from below for decades - an invisible crisis unfolding beneath the ice. 
            Sea ice, which had been mysteriously increasing, suddenly plummets to record lows in 2016 and 2017, shocking researchers who thought Antarctic ice was immune to warming. 
            Emperor penguin colonies face breeding failures as early ice breakup separates chicks from their parents before they can swim. 
            Ice core drilling reveals that current warming is unprecedented in the context of the last several thousand years. 
            The message from Antarctica is clear: this continent is no longer isolated from global warming.
        """,
        
        "2020-2025": """
            The 2020s. Antarctica now dominates conversations about sea level rise. Satellite measurements show the continent is losing ice at a rate of 250 billion tons per year - enough to fill Lake Superior every two years. 
            The Amundsen Sea sector, home to Thwaites and Pine Island, shows signs of irreversible retreat. Scientists estimate that even if warming stops today, we've already committed to meters of sea level rise over coming centuries. 
            Coastal cities worldwide face a stark choice: build massive defenses or retreat inland. 
            Emperor penguins are now classified as threatened, with some colonies declining by 50 percent. Their fate is tied to sea ice that is disappearing decades earlier than predicted. 
            Yet there is also hope here. The ozone hole is healing, proof that global cooperation can solve environmental crises when we act together. 
            The Montreal Protocol, which banned ozone-depleting chemicals, serves as a model for climate action. 
            Antarctica, the most remote place on Earth, holds lessons for all humanity: our actions have consequences everywhere, and it's never too late to change course.
        """
    }
    
    return texts.get(decade, "Antarctic narration unavailable.")

def generate_all():
    print("=" * 70)
    print("🎙️ GENERATING RICH NARRATIONS (45-60 SECONDS EACH)")
    print("=" * 70)
    
    north_dir = os.path.join(OUTPUT_DIR, "north")
    south_dir = os.path.join(OUTPUT_DIR, "south")
    os.makedirs(north_dir, exist_ok=True)
    os.makedirs(south_dir, exist_ok=True)
    
    print("\n🔄 Loading TTS model (this takes 20-30 seconds)...")
    tts = TTS(model_name="tts_models/multilingual/multi-dataset/xtts_v2", gpu=False)
    print("✅ Model loaded!")
    
    decades = ["1979", "1980-1989", "1990-1999", "2000-2009", "2010-2019", "2020-2025"]
    
    # Generate North
    print("\n🌎 Generating NORTH POLE narrations:")
    for decade in decades:
        out = os.path.join(north_dir, f"{decade}.wav")
        if os.path.exists(out):
            print(f"⏩ Skipping north/{decade}.wav (exists)")
            continue
        
        text = get_north_text(decade)
        word_count = len(text.split())
        print(f"\n🔄 Generating north/{decade}.wav...")
        print(f"   Words: {word_count} (approx {word_count//3} seconds)")
        print(f"   Preview: {text[:150]}...")
        
        tts.tts_to_file(
            text=text,
            file_path=out,
            speaker_wav=VOICE_SAMPLE,
            language="en"
        )
        size_kb = os.path.getsize(out) / 1024
        print(f"✅ Done - {size_kb:.0f} KB")
    
    # Generate South
    print("\n🌍 Generating SOUTH POLE narrations:")
    for decade in decades:
        out = os.path.join(south_dir, f"{decade}.wav")
        if os.path.exists(out):
            print(f"⏩ Skipping south/{decade}.wav (exists)")
            continue
        
        text = get_south_text(decade)
        word_count = len(text.split())
        print(f"\n🔄 Generating south/{decade}.wav...")
        print(f"   Words: {word_count} (approx {word_count//3} seconds)")
        print(f"   Preview: {text[:150]}...")
        
        tts.tts_to_file(
            text=text,
            file_path=out,
            speaker_wav=VOICE_SAMPLE,
            language="en"
        )
        size_kb = os.path.getsize(out) / 1024
        print(f"✅ Done - {size_kb:.0f} KB")
    
    print("\n" + "=" * 70)
    print("✅ GENERATION COMPLETE!")
    print("📁 Files saved to:")
    print(f"   {north_dir}")
    print(f"   {south_dir}")
    print("=" * 70)

if __name__ == "__main__":
    generate_all()