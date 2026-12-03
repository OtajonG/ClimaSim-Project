#!/usr/bin/env python3
"""
Generate pre-recorded narration WAV files for ALL climate data types.
Each data type gets its own decade-by-decade audio narrative.
"""

import os
from TTS.api import TTS

PROJECT_ROOT = "D:\\c_backup\\desktop_C\\climasim-project"
VOICE_SAMPLE = PROJECT_ROOT + "\\src\\main\\java\\com\\climasim\\narration\\narrator_voice.wav"
OUTPUT_DIR   = PROJECT_ROOT + "\\src\\main\\resources\\narration"

# ── TEMPERATURE ───────────────────────────────────────────────────────────────
TEMPERATURE_TEXTS = {
    "1980-1989": """
        The 1980s. Global average temperature sits roughly 0.3 degrees Celsius above 
        the 1951 to 1980 baseline. Scientists at NASA and NOAA are assembling the first 
        comprehensive global temperature records from thousands of land stations and 
        ocean buoys. James Hansen testifies before the United States Senate in 1988, 
        declaring with 99 percent confidence that the Earth is warming due to human 
        greenhouse gas emissions. The Arctic is warming twice as fast as the global average. 
        This decade will later be recognized as the moment humanity first clearly measured 
        its own fever.
    """,
    "1990-1999": """
        The 1990s. The temperature anomaly climbs to 0.4 degrees above baseline. 
        1998 becomes the hottest year on record at the time, supercharged by 
        a powerful El Nino event. The IPCC Second Assessment Report concludes 
        that the balance of evidence suggests a discernible human influence on global climate. 
        Coral reefs experience their first global bleaching event as ocean temperatures spike. 
        Glaciers in the Alps, Himalayas, and Andes accelerate their retreat. 
        Each year of this decade is warmer than the average of the previous century. 
        The warming signal is no longer buried in natural variability. It is the signal.
    """,
    "2000-2009": """
        The 2000s. Temperature anomaly reaches 0.6 degrees. The decade as a whole 
        is the warmest on record, every single year surpassing the previous century's average. 
        Arctic sea ice reaches its lowest extent ever recorded in September 2007, 
        stunning scientists who had predicted this would not happen until 2050. 
        Permafrost across Siberia and Alaska begins to thaw, releasing ancient stores 
        of methane, a greenhouse gas 80 times more potent than carbon dioxide. 
        The feedback loops that climate models warned about are activating ahead of schedule. 
        We are no longer pushing the climate system. It is beginning to push back.
    """,
    "2010-2019": """
        The 2010s. The global temperature anomaly crosses 1.0 degree Celsius above 
        pre-industrial levels. Every year from 2015 through 2019 ranks among the five 
        hottest ever recorded. The Paris Agreement is signed in 2015, committing 196 nations 
        to limit warming to 1.5 degrees. Arctic summer sea ice is now 40 percent smaller 
        than in 1980. The Greenland ice sheet loses 280 billion tonnes of ice per year. 
        Ocean heat content reaches record levels, storing 90 percent of the excess energy 
        trapped by greenhouse gases. The Earth's energy imbalance is now measurable from space.
    """,
    "2020-2025": """
        The 2020s. We stand at 1.2 degrees of warming. 2023 is the hottest year 
        in 125,000 years of recorded climate history. Sea surface temperatures shatter 
        records by margins that leave scientists speechless. Antarctic sea ice hits 
        its lowest extent ever observed, one million square kilometers below the previous record. 
        The 1.5 degree threshold agreed in Paris will almost certainly be crossed 
        within this decade. The window to prevent catastrophic warming is not closing. 
        For many outcomes, it has already closed. What remains is the question of 
        how much worse we allow it to become.
    """
}

# ── DEFORESTATION ─────────────────────────────────────────────────────────────
DEFORESTATION_TEXTS = {
    "1980-1989": """
        The 1980s. Global forest cover stands at approximately 4,100 million hectares. 
        Tropical deforestation accelerates as Brazil opens the Amazon to agricultural expansion 
        through its Polonoroeste program. Satellite imagery from Landsat begins to reveal 
        the true scale of forest loss for the first time. The Congo Basin loses forest 
        to smallholder farming and charcoal production. Southeast Asian rainforests 
        fall to palm oil and timber concessions. Scientists calculate that deforestation 
        contributes 15 to 20 percent of global carbon dioxide emissions, 
        making it the second largest driver of climate change after fossil fuels.
    """,
    "1990-1999": """
        The 1990s. Forest cover falls to 4,050 million hectares. The Brazilian Amazon 
        loses an average of 17,000 square kilometers per year, an area larger than 
        the state of Connecticut consumed annually. The 1992 Earth Summit in Rio de Janeiro 
        produces the first international agreement on forest conservation, 
        but enforcement remains voluntary and largely ineffective. 
        Indonesia's forests burn catastrophically in 1997 and 1998, 
        releasing more carbon in a single year than Europe emits from fossil fuels. 
        Biodiversity scientists warn that tropical forests, home to half of all species, 
        are being destroyed faster than they can be catalogued.
    """,
    "2000-2009": """
        The 2000s. Global forest area reaches 4,000 million hectares. 
        The Brazilian Amazon deforestation rate peaks at 27,000 square kilometers in 2004, 
        then begins to fall following Brazil's Forest Code reforms and satellite monitoring. 
        This is one of the great conservation successes of the century. 
        But Indonesia, Malaysia, and Central Africa take up the slack. 
        Palm oil demand drives forest conversion across Borneo and Sumatra 
        at rates that destroy the last habitat of orangutans, tigers, and pygmy elephants. 
        The global carbon stock held in forests is estimated at 650 billion tonnes, 
        equivalent to 65 years of current fossil fuel emissions.
    """,
    "2010-2019": """
        The 2010s. Forest cover stabilizes near 4,000 million hectares globally, 
        but the composition has changed dramatically. Primary forests, 
        which store the most carbon and harbor the most biodiversity, 
        continue to disappear. The Brazilian Amazon deforestation rate, 
        which had fallen to 4,500 square kilometers per year by 2012, 
        begins rising again after 2015 as political will wavers. 
        The Cerrado, Brazil's tropical savanna and the world's most biodiverse savanna, 
        loses forest faster than the Amazon itself. 
        Every hectare of primary forest destroyed releases carbon accumulated over centuries 
        in a single act of burning or clearing.
    """,
    "2020-2025": """
        The 2020s. Global forest area approaches 3,950 million hectares. 
        The 2019 to 2020 Amazon fires under the Bolsonaro administration signal 
        a policy reversal that alarms conservation scientists worldwide. 
        The Congo Basin becomes the new frontline, with satellite alerts recording 
        unprecedented clearing rates. Yet there is also hope. 
        Reforestation commitments under the Bonn Challenge and REDD plus program 
        cover hundreds of millions of hectares. Indigenous land rights, 
        when respected and enforced, prove to be the most cost-effective 
        forest protection mechanism available. The forests that remain 
        are irreplaceable. The ones we are losing cannot be recovered in any human lifetime.
    """
}

# ── SEA LEVEL ─────────────────────────────────────────────────────────────────
SEA_LEVEL_TEXTS = {
    "1980-1989": """
        The 1980s. Sea level measurements from tide gauges around the world 
        show a consistent pattern: the ocean is rising at approximately 
        1.5 millimeters per year. This may sound insignificant. 
        Over a century, it adds 15 centimeters. Add storm surges, 
        and low-lying cities like Miami, Ho Chi Minh City, and Amsterdam 
        face catastrophic flood risk. Scientists identify two drivers: 
        thermal expansion of warming ocean water, which accounts for roughly half the rise, 
        and meltwater from glaciers and ice sheets. 
        The Maldives, a nation of 1,200 islands with an average elevation of 
        1.5 meters above sea level, begins considering its own extinction.
    """,
    "1990-1999": """
        The 1990s. The TOPEX Poseidon satellite launches in 1992, 
        providing the first precise global measurement of sea level from space. 
        The rate of rise is confirmed at 2.1 millimeters per year, 
        already higher than tide gauge records suggested. 
        The Pacific Island nations of Tuvalu and Kiribati begin formal negotiations 
        about relocating their entire populations as saltwater intrudes into freshwater supplies 
        and storm surges flood inhabited atolls. 
        Scientists warn that the 21st century could see sea levels rise by 
        one meter or more if ice sheet dynamics accelerate. 
        This warning is largely dismissed as alarmist. It will prove conservative.
    """,
    "2000-2009": """
        The 2000s. Sea level rise accelerates to 3.1 millimeters per year, 
        doubling the rate of the previous century. The acceleration is driven primarily 
        by increased melt from the Greenland and West Antarctic ice sheets, 
        which were previously thought to be relatively stable. 
        Hurricane Katrina's 2005 storm surge, amplified by higher baseline sea levels, 
        floods 80 percent of New Orleans. 
        Scientists revise their projections upward: a 2-meter rise by 2100 
        is now within the range of possibility under high emissions scenarios. 
        Two meters of sea level rise would displace 187 million people 
        and submerge coastal land currently home to 1 billion.
    """,
    "2010-2019": """
        The 2010s. Sea level rise reaches 3.6 millimeters per year. 
        The total rise since 1993 now exceeds 80 millimeters. 
        Sunny day flooding, where streets flood simply from high tides 
        with no rain or storm, becomes routine in Miami, Annapolis, and Charleston. 
        Jakarta, home to 10 million people, begins sinking into the Java Sea 
        at a rate of 25 centimeters per year due to groundwater extraction, 
        compounded by rising seas. Indonesia announces the relocation of its capital city. 
        The IPCC's Special Report on the Ocean and Cryosphere warns that 
        even if all Paris commitments are met, sea levels will rise 
        at least 30 centimeters by 2100, and possibly much more.
    """,
    "2020-2025": """
        The 2020s. Total sea level rise since satellite records began 
        now exceeds 100 millimeters, with the rate approaching 4 millimeters per year. 
        The Thwaites Glacier in West Antarctica, sometimes called the Doomsday Glacier, 
        is retreating at unprecedented rates. Its complete collapse, 
        which could happen within decades, would raise global sea levels by 65 centimeters alone. 
        Coastal cities around the world are spending billions on seawalls, 
        pumping stations, and managed retreat programs. 
        But no infrastructure can protect against the sea level rise locked in 
        by the carbon already in the atmosphere. 
        The ocean is not waiting for us to act. It is already acting.
    """
}

# ── CO2 ───────────────────────────────────────────────────────────────────────
CO2_TEXTS = {
    "1980-1989": """
        The 1980s. Atmospheric carbon dioxide stands at 338 parts per million, 
        already 20 percent above the pre-industrial level of 280 parts per million. 
        Charles David Keeling has been measuring carbon dioxide atop Mauna Loa, 
        Hawaii since 1958. His graph, now called the Keeling Curve, shows 
        an inexorable upward sawtooth, rising with each passing year, 
        dipping each northern hemisphere summer as plants absorb carbon, 
        rising again each winter. Scientists calculate that carbon dioxide 
        has not been this high in at least 800,000 years of ice core records. 
        Global emissions from fossil fuels reach 20 billion tonnes of carbon dioxide per year. 
        We are conducting an uncontrolled experiment on the only atmosphere we have.
    """,
    "1990-1999": """
        The 1990s. Carbon dioxide climbs to 360 parts per million. 
        The collapse of the Soviet Union temporarily reduces global emissions, 
        but the decline is brief. China's rapid industrialization begins 
        driving emissions to new records. The 1997 Kyoto Protocol 
        commits developed nations to binding emissions reductions, 
        but the United States Senate rejects it 95 to 0. 
        Scientists calculate that at current emission rates, 
        the 450 parts per million threshold considered dangerous 
        will be crossed within the century. 
        The ocean absorbs roughly 25 percent of all human carbon dioxide emissions, 
        slowing atmospheric warming but acidifying seawater and destroying marine ecosystems.
    """,
    "2000-2009": """
        The 2000s. Carbon dioxide reaches 385 parts per million. 
        China overtakes the United States as the world's largest annual emitter 
        in 2006, though America remains far ahead on cumulative historical emissions. 
        Annual global emissions pass 30 billion tonnes of carbon dioxide. 
        Scientists calculate that we have exhausted roughly half of the total 
        carbon budget consistent with keeping warming below 2 degrees Celsius. 
        The remaining budget is shrinking at 3 billion tonnes per year. 
        The 2008 financial crisis briefly reduces emissions, 
        but they rebound sharply in 2010, demonstrating that 
        economic cycles alone cannot solve a structural problem requiring 
        fundamental transformation of the energy system.
    """,
    "2010-2019": """
        The 2010s. Carbon dioxide crosses 400 parts per million in 2013, 
        a threshold not reached in at least 3 million years when 
        sea levels were 20 meters higher and forests grew on Antarctica. 
        By 2019, concentrations reach 411 parts per million and rising. 
        Global emissions hit 37 billion tonnes per year. 
        Renewable energy costs collapse, with solar and wind becoming 
        cheaper than coal in most markets. For the first time, 
        the technology to decarbonize the global economy exists and is cost-competitive. 
        Yet emissions continue rising. The gap between what is possible 
        and what is happening is a political and economic failure, not a technological one.
    """,
    "2020-2025": """
        The 2020s. Carbon dioxide stands at 422 parts per million and accelerating. 
        The brief dip during the 2020 pandemic lockdowns, the largest peacetime 
        emissions reduction in history, was followed by the largest single-year rebound. 
        The carbon budget for 1.5 degrees of warming will be exhausted 
        in approximately 6 years at current emission rates. 
        Every year of delay costs approximately 500 billion tonnes of additional 
        cumulative carbon dioxide equivalent. 
        Yet the energy transition is genuinely accelerating. 
        Solar capacity is doubling every three years. 
        Electric vehicle sales are growing exponentially. 
        The question is whether the transition can outrun the accumulation. 
        So far, it cannot. But the trajectory is changing.
    """
}

# ── ARCTIC ICE ────────────────────────────────────────────────────────────────
ARCTIC_ICE_TEXTS = {
    "1980-1989": """
        The 1980s. Arctic sea ice reaches its maximum winter extent of 
        approximately 16 million square kilometers and retreats to 
        7 million square kilometers each September. 
        These numbers have remained relatively stable for thousands of years. 
        Soviet and American submarines operating beneath the Arctic ice 
        during the Cold War collect the first systematic records of ice thickness. 
        The ice is on average 3.5 meters thick. 
        Scientists studying ice cores from Greenland and Antarctica 
        are assembling a picture of past climate that reveals how sensitive 
        the ice sheets are to even small temperature changes. 
        What they find is alarming: past warm periods produced far less Arctic ice 
        than the models project for our near future.
    """,
    "1990-1999": """
        The 1990s. The first signs of systematic Arctic sea ice decline appear in satellite data. 
        September extent averages 6.5 million square kilometers, 
        half a million less than the 1980s. The decline is well within natural variability, 
        but the trend is consistent: more ice is lost each summer than the previous decade recovered. 
        The Arctic is warming at twice the global rate, a phenomenon called Arctic amplification, 
        driven by the ice-albedo feedback: as white ice melts, 
        it exposes dark ocean water that absorbs more solar energy, 
        warming the ocean further and melting more ice. 
        This is not a linear process. It is a reinforcing feedback loop 
        with no natural brake.
    """,
    "2000-2009": """
        The 2000s. Arctic sea ice September extent falls to 5.5 million square kilometers on average. 
        Then September 2007 arrives. The ice retreats to 4.17 million square kilometers, 
        1 million below the previous record. Scientists gathering in Greenland 
        describe the event as shocking. Climate models had predicted this 
        would not occur until approximately 2050. 
        The Northwest Passage, the legendary route through the Canadian Arctic 
        that explorers died seeking for centuries, opens for commercial navigation 
        for the first time in recorded history. 
        Arctic ice thickness has decreased by 40 percent since the 1980s. 
        The old, thick multiyear ice is being replaced by thin, 
        first-year ice that melts easily each summer.
    """,
    "2010-2019": """
        The 2010s. September 2012 shatters all records: 
        Arctic sea ice reaches 3.41 million square kilometers, 
        roughly half of what existed in the 1980s. 
        The Arctic Ocean is now functionally ice-free for several weeks each summer. 
        Polar bears, walruses, and narwhals face habitat loss 
        unprecedented in their evolutionary history. 
        Permafrost thaw accelerates, releasing methane from ancient organic deposits. 
        Scientists estimate that permafrost stores 1.5 trillion tonnes of carbon, 
        twice as much as currently in the atmosphere. 
        Even partial thaw would add a carbon pulse that human emissions 
        budgets cannot accommodate.
    """,
    "2020-2025": """
        The 2020s. Arctic sea ice September extent averages 4.5 million square kilometers, 
        but with enormous year-to-year variability. 
        The trend line is unambiguous: the Arctic is losing sea ice 
        at 13 percent per decade since satellite records began. 
        Ice-free Arctic summers, meaning ice below 1 million square kilometers, 
        are projected to occur regularly within the next decade under any emissions scenario. 
        The Arctic Ocean's transformation from a frozen to an open sea 
        represents a fundamental change in one of Earth's great physical systems. 
        New shipping routes through ice-free Arctic waters will reduce 
        transit times between Asia and Europe by 40 percent, 
        opening the region to resource extraction and geopolitical competition 
        for which international law is wholly unprepared.
    """
}

# ── COUNTRY EMISSIONS ─────────────────────────────────────────────────────────
EMISSIONS_TEXTS = {
    "1980-1989": """
        The 1980s. Total global greenhouse gas emissions from human activities 
        reach approximately 35 billion tonnes of carbon dioxide equivalent per year. 
        The United States and Soviet Union together account for nearly 40 percent. 
        The Climate Action Tracker does not yet exist to rate national ambitions, 
        but if it did, almost every country on Earth would receive a rating of 
        critically insufficient. 
        Emissions from deforestation, particularly in Brazil and Indonesia, 
        add another 5 to 8 billion tonnes annually. 
        The world's poorest nations, responsible for less than 5 percent of cumulative emissions, 
        are already experiencing the consequences of a problem they did not create: 
        drought in the Sahel, flooding in Bangladesh, 
        coral bleaching in the Pacific island nations.
    """,
    "1990-1999": """
        The 1990s. Global emissions stabilize briefly following the 
        Soviet Union's economic collapse, then resume their upward trajectory. 
        China's emissions begin their rapid ascent. 
        The Kyoto Protocol establishes the principle of common but differentiated responsibilities, 
        acknowledging that industrialized nations bear the primary historical burden. 
        The Climate Action Tracker framework will later assess that 
        no major developed economy met even its Kyoto commitments in full. 
        The United States, the world's largest historical emitter, 
        signs but never ratifies the protocol. 
        Per capita emissions in the United States remain 
        more than 10 times those of India and 20 times those of Sub-Saharan Africa. 
        The equity dimensions of climate change are not abstract. 
        They are a matter of survival for billions of people.
    """,
    "2000-2009": """
        The 2000s. China's emissions surge past the United States in 2006, 
        making it the world's largest annual emitter. 
        But measured per capita, China emits one quarter of what Americans do. 
        And measured cumulatively since industrialization, 
        the United States has put more carbon dioxide into the atmosphere 
        than any other nation in history. 
        The Climate Action Tracker, established in 2009, begins systematically 
        assessing whether national policies are consistent with Paris Agreement goals. 
        Its early assessments are grim: the vast majority of major economies 
        are on trajectories consistent with 3 to 4 degrees of warming, 
        not the 1.5 degrees agreed in Paris. 
        The gap between rhetoric and action is wide and widening.
    """,
    "2010-2019": """
        The 2010s. Global emissions reach 55 billion tonnes of carbon dioxide equivalent per year. 
        The Climate Action Tracker finds that only a handful of small nations 
        have policies consistent with 1.5 degrees: Morocco, The Gambia, and a few others 
        whose combined emissions are less than 1 percent of the global total. 
        The world's top 10 emitters, China, United States, European Union, India, 
        Russia, Japan, Brazil, Indonesia, Iran, and Canada, 
        account for 70 percent of global emissions. 
        Each has made commitments under the Paris Agreement. 
        None is on track to meet them. 
        Renewable energy deployment accelerates dramatically in this decade, 
        driven by falling costs, but it is replacing added demand rather than 
        displacing existing fossil fuel capacity at the required rate.
    """,
    "2020-2025": """
        The 2020s. The Climate Action Tracker's 2024 assessment finds that 
        if all current national policies are implemented fully, 
        the world is on track for 2.7 degrees of warming by 2100. 
        If all current pledges and targets are met, 
        the projection falls to 1.9 degrees. 
        The 1.5 degree limit requires emissions to fall 43 percent by 2030. 
        Current policies achieve less than half of this. 
        China has committed to carbon neutrality by 2060 and peak emissions before 2030. 
        India has committed to net zero by 2070. 
        The United States oscillates between ambition and retreat with each election cycle. 
        Meanwhile, the countries bearing the greatest climate burden, 
        the small island states, the Sahel nations, the Arctic indigenous communities, 
        are the ones whose voices are least heard in the halls where decisions are made.
    """
}
# ── BLACK HOLE ────────────────────────────────────────────────────────────────
BLACKHOLE_TEXTS = {
    "journey": """
        You are approaching Sagittarius A-star, the supermassive black hole at the center 
        of our Milky Way galaxy. Its mass is 4 million times that of our Sun, 
        compressed into a region smaller than our solar system. 
        At the event horizon, the boundary of no return, 
        spacetime itself is so warped that all paths lead inward. 
        Time slows relative to a distant observer. 
        The accretion disk surrounding it glows at millions of degrees, 
        brighter than a billion suns. 
        This is one of the most extreme environments in the known universe. 
        And yet, compared to the changes we are making to our own small planet, 
        the forces here are simply physics. 
        What we do to Earth is a choice.
    """
}

# ── PLANETS ───────────────────────────────────────────────────────────────────
PLANET_TEXTS = {
    "sun": """
        The Sun. Our star. A G-type main sequence star 4.6 billion years old, 
        midway through its life. Its core temperature reaches 15 million degrees Celsius, 
        where nuclear fusion converts 600 million tonnes of hydrogen into helium every second, 
        releasing energy that reaches Earth 8 minutes later. 
        The Sun drives Earth's climate, powers its weather, and makes photosynthesis possible. 
        Changes in solar output affect Earth's temperature, 
        but scientists have confirmed that recent warming is not caused by the Sun. 
        Solar output has been flat or slightly declining since the 1980s 
        while Earth's temperature has risen sharply. 
        The energy imbalance is caused by greenhouse gases we have added to the atmosphere.
    """,
    "moon": """
        Earth's Moon. The fifth largest natural satellite in the solar system. 
        Formed 4.5 billion years ago when a Mars-sized body called Theia 
        struck the early Earth in a cataclysmic impact, 
        ejecting debris that coalesced into the Moon. 
        The Moon stabilizes Earth's axial tilt within a narrow range of 22 to 24.5 degrees, 
        preventing the wild climate swings that would otherwise occur. 
        Without the Moon, Earth's axis might tilt chaotically, 
        making stable climates and complex life far less likely. 
        The Moon's gravitational pull drives Earth's tides, 
        which mix ocean waters, distribute heat, and oxygenate coastal ecosystems. 
        This quiet companion has made Earth habitable.
    """,
    "mercury": """
        Mercury. The innermost planet and the smallest in the solar system. 
        Its surface reaches 430 degrees Celsius by day 
        and plunges to minus 180 degrees Celsius at night, 
        a temperature swing of more than 600 degrees in a single day. 
        The reason: Mercury has almost no atmosphere to retain heat. 
        Its thin exosphere, composed of atoms blasted off its surface by solar wind, 
        provides no insulation whatsoever. 
        Mercury is a reminder that atmosphere is not merely background. 
        It is the difference between a habitable world and a dead one. 
        Earth's atmosphere, just 0.01 percent of Earth's mass, 
        is the thin shell that makes all life possible.
    """,
    "venus": """
        Venus. Earth's twin in size and mass. And Earth's most urgent warning. 
        4 billion years ago, Venus may have had oceans of liquid water. 
        Then its carbon dioxide atmosphere thickened through volcanic outgassing, 
        trapping more solar heat, evaporating its oceans, 
        adding more water vapor to the atmosphere in a self-reinforcing feedback loop. 
        Today, Venus's surface temperature is 465 degrees Celsius. 
        Hot enough to melt lead. Hot enough that spacecraft survive only minutes. 
        This is the runaway greenhouse effect. 
        Earth is not headed for Venusian temperatures. 
        But the physics are the same. 
        We are adding greenhouse gases to a system that responds to them. 
        The difference between a livable planet and Venus is a matter of degree.
    """,
    "mars": """
        Mars. The red planet. 3.5 billion years ago, Mars had a thicker atmosphere, 
        liquid water on its surface, and possibly the conditions for life. 
        Then it lost its magnetic field. 
        Without magnetic protection, solar wind stripped away the Martian atmosphere 
        over hundreds of millions of years. 
        The water froze into polar ice caps and subsurface permafrost. 
        The surface became barren, irradiated, and cold, averaging minus 63 degrees Celsius. 
        Mars's ancient riverbeds, deltas, and lake beds tell a story 
        of a world that was once warmer and wetter. 
        Planetary climates are not fixed. They change. 
        Sometimes irreversibly. Mars is the reminder that habitability, 
        once lost, does not easily return.
    """,
    "jupiter": """
        Jupiter. The solar system's largest planet. 
        One thousand three hundred times Earth's volume, 
        yet composed almost entirely of hydrogen and helium. 
        Its Great Red Spot, a storm larger than Earth itself, 
        has persisted for at least 350 years, powered by heat rising from Jupiter's interior. 
        Jupiter's immense gravity has shaped the solar system. 
        It deflects comets and asteroids that might otherwise strike the inner planets, 
        acting as a gravitational shield for Earth. 
        Scientists calculate that without Jupiter's protection, 
        Earth would be struck by large impactors 1,000 times more frequently. 
        The stability that allowed life to evolve on Earth for 4 billion years 
        owes something to this distant giant.
    """,
    "saturn": """
        Saturn. The ringed wonder of the solar system. 
        Its iconic rings span 282,000 kilometers in diameter 
        but average only 10 meters in thickness: 
        a structure so flat, relative to its width, 
        that it would be thinner than a sheet of paper if scaled to a meter across. 
        Saturn is the least dense planet in the solar system. 
        Less dense than water. It would float in a sufficiently large ocean. 
        Its moon Titan has a thick nitrogen atmosphere denser than Earth's, 
        with clouds of methane, rivers of liquid methane, 
        and lakes of liquid ethane at minus 179 degrees Celsius. 
        Titan is the only world besides Earth known to have stable surface liquids. 
        It is a reminder that the chemistry of life may take forms 
        we have not yet imagined.
    """
}

def generate_blackhole(tts):
    out_dir = os.path.join(OUTPUT_DIR, "blackhole")
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, "journey.wav")
    if os.path.exists(out):
        print("  Skipping blackhole/journey.wav (exists)")
        return
    print("  Generating blackhole/journey.wav ...")
    tts.tts_to_file(text=BLACKHOLE_TEXTS["journey"].strip(),
                    file_path=out, speaker_wav=VOICE_SAMPLE, language="en")
    print(f"  Done: {os.path.getsize(out)//1024} KB")

def generate_planets(tts):
    out_dir = os.path.join(OUTPUT_DIR, "planets")
    os.makedirs(out_dir, exist_ok=True)
    print("\nGenerating Planets:")
    for planet, text in PLANET_TEXTS.items():
        out = os.path.join(out_dir, f"{planet}.wav")
        if os.path.exists(out):
            print(f"  Skipping planets/{planet}.wav (exists)")
            continue
        print(f"  Generating planets/{planet}.wav ...")
        tts.tts_to_file(text=text.strip(), file_path=out,
                        speaker_wav=VOICE_SAMPLE, language="en")
        print(f"  Done: {os.path.getsize(out)//1024} KB")


def generate(tts, texts, subdir, label):
    out_dir = os.path.join(OUTPUT_DIR, subdir)
    os.makedirs(out_dir, exist_ok=True)
    print(f"\nGenerating {label}:")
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
    generate(tts, TEMPERATURE_TEXTS,  "temperature",  "Temperature")
    generate(tts, DEFORESTATION_TEXTS,"deforestation", "Deforestation")
    generate(tts, SEA_LEVEL_TEXTS,    "sea_level",    "Sea Level")
    generate(tts, CO2_TEXTS,          "co2",          "CO2")
    generate(tts, ARCTIC_ICE_TEXTS,   "arctic_ice",   "Arctic Ice")
    generate(tts, EMISSIONS_TEXTS,    "emissions",    "Country Emissions")
    generate_blackhole(tts)
    generate_planets(tts)
    print("\nAll done. Files saved to:", OUTPUT_DIR)