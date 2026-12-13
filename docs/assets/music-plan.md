# Music plan: where music goes, and the Suno prompts for it

Drafted 2026-12-13 for Sanchit, who will make the tracks with Suno. Nothing here is built yet. This file says
**where** music belongs in the game, **what** each piece should feel like, and gives a ready Suno prompt for each.
Section 6 says how the tracks get into the game once they exist; section 7 lists what Sanchit has to decide.

## 1. The idea

Every world gets its own sound, and the sound is never loud. Minecraft's music works because it is quiet, sparse
and rare: a track every ten to twenty minutes, mostly piano and pads, lots of silence. Ours follows the same rule,
so a player hears the Moon *as* the Moon, and space as the loneliest place in the game.

One lore rule carries over neatly. In our story **words lie and pictures tell the truth**: every tablet is the voice,
every carving is the Sealers (`docs/lore/the-moon.md`, "The Archive, and its two layers"). Music follows it:

- **Instrumental music is honest.** It never explains anything; it only makes a place feel like what it really is
  (the Moon is a tomb, not a monument; the Archive is sad, not triumphant).
- **Songs with words are the voice.** The music discs (section 5) are sung, and like the tablets they say flattering
  things that are not true. A player who listens closely hears the lie.

One melody ties it all together: **the gate theme**, a short phrase first heard on the title screen, then again
when a ring wakes, at Earthrise, and at the end. Section 4.1 says how to keep it the same across Suno generations.

## 2. Before you generate anything

1. **Use a paid Suno plan for the month you make them.** As far as I know (check, Suno has been changing its plans
   since its 2025 settlements with the record labels): songs made on the free plan stay Suno's and are for
   non-commercial use only; songs made while on Pro or Premier are yours and may be used commercially. The pack is
   free, but CurseForge pays its authors reward points, which may count as commercial. Read Suno's current terms
   before the first track, and keep a screenshot of them with the date.
2. **Never name an artist, a game or a song in a prompt** (no "like C418", "Minecraft style", "Interstellar").
   Describe instruments and mood instead. This is the music version of our original-art rule
   (`docs/technical/art-guide.md`).
3. **Never upload audio you did not make** as a reference (Cover, Remix, Extend from upload). Uploading *our own*
   Suno tracks to make variations is fine and is how the gate theme is reused.
4. **Keep the record.** For every track you keep, note the Suno song link, the date, the plan you were on, and the
   prompt. A short table at the end of this file is enough (section 8). That is our proof of where it came from.
5. **Export WAV**, not MP3, if your plan allows it. I convert to the game's format (section 6).
6. **Turn on Instrumental** for everything except the discs, and put the "Exclude" text in Suno's exclude-styles
   box when it has one. Suno likes to add drums and a big finish; the exclude box is how you stop it.
7. **Make three or four takes of each and keep the quietest, emptiest one.** For ambient tracks the take that
   "does less" is almost always the right one.

## 3. Where music goes: the cue list

**Kind** says how the game would play it: *ambient* tracks rotate in a world with long gaps, like vanilla's;
*boss* replaces the ambient music during a fight; a *stinger* is a short one-off for a moment that happens once;
a *disc* is a jukebox record found in chests.

**When** says which release it is for. Alpha cues are the ones worth making first; the rest can wait.

| # | Id | Where / when it plays | Kind | Length | When |
|---|---|---|---|---|---|
| 1 | `menu.theme` | Title screen. Introduces the gate theme | menu | 3-4 min | alpha |
| 2 | `earth.first_light` | Earth, by day (replaces vanilla's music, see 7.1) | ambient | 2-3 min | alpha |
| 2a | `earth.green_hills` | Earth, by day | ambient | 2-3 min | alpha |
| 2b | `earth.far_ridge` | Earth, by day | ambient | 2-3 min | alpha |
| 3 | `earth.long_preparation` | Earth, evening and night | ambient | 2-3 min | alpha |
| 3a | `earth.lantern` | Earth, night | ambient | 2-3 min | alpha |
| 3b | `earth.stone_and_ore` | Earth, underground (no sky above the player) | ambient | 2-3 min | alpha |
| 3c | `earth.tide` | Earth, underwater | ambient | 2-3 min | alpha |
| 4 | `earth.deep_dark` | The Deep Dark and Ancient City, before the Warden is up | ambient | 2-3 min | alpha |
| 5 | `boss.warden` | While a Warden is hunting you | boss | 2-3 min, loops | alpha |
| 6 | `stinger.ring_wakes` | A gate ring is lit (the first time per ring) | stinger | 20-40 s | alpha |
| 7 | `stinger.past_the_clouds` | A ship crosses into space for the first time | stinger | 30-45 s | alpha |
| 8 | `space.between_worlds` | Space, anywhere | ambient | 3-4 min | alpha |
| 9 | `space.range_and_air` | Space, second track | ambient | 3-4 min | alpha |
| 10 | `moon.mare` | The Moon, the flat dark seas | ambient | 2-3 min | alpha |
| 11 | `moon.highlands` | The Moon, the mountains and craters | ambient | 2-3 min | alpha |
| 12 | `stinger.earthrise` | First time Earth rises over the Moon's horizon | stinger | 30-60 s | alpha |
| 13 | `moon.archive` | Inside the Lunar Archive | structure | 2-3 min | later (needs structure detection) |
| 14 | `nether.under_the_rot` | Planet 3, the open-skied Nether (mixed with vanilla's, see 7.2) | ambient | 2-3 min | alpha |
| 15 | `nether.gold_ward` | Planet 3, second track | ambient | 2-3 min | alpha |
| 16 | `nether.warped` | Planet 3, the warped forest where the gate is | ambient | 2-3 min | later |
| 17 | `end.the_belt` | Planet 4, the asteroid belt (mixed with vanilla's, see 7.2) | ambient | 3-4 min | alpha |
| 18 | `end.cloister` | Planet 4, second track (the ruins' mood) | ambient | 2-3 min | alpha |
| 19 | `boss.dragon` | The Ender Dragon fight (replaces vanilla's dragon music) | boss | 3 min, loops | alpha |
| 20 | `stinger.felled` | A boss of ours dies | stinger | 10-20 s | later |
| 21 | `disc.canvas_and_coal` | Disc: the airship crew's shanty. Earth chests, or a quest reward for the first ship | disc | 2-3 min | alpha |
| 22 | `disc.heir` | Disc: the voice's lullaby. Moon chests and the Archive | disc | 2-3 min | alpha |
| 23 | `disc.keep_the_gold` | Disc: a work song for the rot. Nether chests | disc | 2-3 min | alpha |
| 24 | `disc.the_fall` | Disc: the End's song, "the fall is a kindness". End chests | disc | 2-3 min | later (End lore awaits your nod) |
| 25 | `credits.a` / `.b` / `.c` | One per ending (`the-ending-and-names.md`) | credits | 4-5 min | later (endings not built) |

**Left alone on purpose:** the Moon's citadel bosses and the Netherite Monstrosity. Cataclysm already gives each of
them its own music, one track per phase (`cataclysm-common.toml`, `separate_phase_music`). We can replace it later;
for the alpha it is better than nothing we have.

**The Warden needs care.** The fight is about *hearing*: the Warden finds you by sound and you dodge by listening for
it. A loud track ruins that. `boss.warden` must be mostly silence and a slow pulse, with nothing in the frequencies of
the Warden's own sounds (the heartbeat and the sniff). If it masks them in testing, we cut it.

## 4. The Suno prompts

Each cue gives the **title**, the **Style** text (under 200 characters, so it fits every Suno version), the
**Exclude** text, and what to listen for when you pick a take. Instrumental is on unless it says otherwise.

### 4.1 The gate theme, and keeping it the same

Make cue 1 first. Of your takes, keep the one with an **opening phrase you can hum after one listen** (four to six
notes, slow, rising then falling a little). That phrase is the gate theme.

For cues 6, 12 and 25, start from that track instead of from nothing: upload it, or open it in Suno, and use
**Cover** (same melody, new style) with the style text given below. Suno renames these features from time to time;
what you want is "keep this melody, change the instruments". Cover keeps the tune; a fresh prompt never will.

### 4.2 Title screen

**1. `menu.theme`: "Ascension"**
- Style: `cinematic ambient, solo felt piano, slow warm strings join later, distant wordless choir pad, hopeful and lonely, wide reverb, 70 bpm, gentle build then fade`
- Exclude: `drums, vocals, electronic beat, guitar, epic trailer`
- Pick: the take whose first phrase is simplest. It should feel like dawn, not like a film trailer.

### 4.3 Earth

Earth's music replaces vanilla's (decided 2026-12-13, 7.1), so Earth carries the most hours of play and needs the
most tracks: three for the day, two for the night, one underground, one underwater, and the Deep Dark. Keep the
seven sounding like one family: the same felt piano runs through all of them, and only the instruments around it change.
Make 2 first, then use it as the reference for the others (or Cover it with their style text) so they match.

**2. `earth.first_light`: "First Light"**
- Style: `gentle ambient piano, sparse notes, soft nylon guitar, warm room tone, calm pastoral, long silences between phrases, 60 bpm`
- Exclude: `drums, vocals, bass drop, strings swell`
- Pick: this is the track a new player hears first. Calm, warm, a little lonely; nothing in it should demand attention.

**2a. `earth.green_hills`: "Green Hills"**
- Style: `pastoral ambient, felt piano with warm fingerpicked acoustic guitar, soft flute, gentle and curious, sparse, 65 bpm`
- Exclude: `drums, vocals, beat, strings swell`

**2b. `earth.far_ridge`: "Far Ridge"**
- Style: `slow ambient, airy felt piano and soft strings, wide open sky, distant mountains, calm awe, sparse, 58 bpm`
- Exclude: `drums, vocals, beat, choir`

**3. `earth.long_preparation`: "Long Preparation"**
- Style: `melancholic ambient, soft electric piano, slow cello swells, reflective dusk, patient, very sparse, 55 bpm`
- Exclude: `drums, vocals, beat, choir`

**3a. `earth.lantern`: "Lantern"**
- Style: `quiet night ambient, felt piano and soft music box, low strings, warm but uneasy, very sparse, 50 bpm`
- Exclude: `drums, vocals, beat, horror`
- Pick: night in Minecraft is when things come for you. Uneasy, never scary: the mobs are the scare.

**3b. `earth.stone_and_ore`: "Stone and Ore"**
- Style: `cave ambient, soft marimba and felt piano notes echoing, low drone, dripping water texture, curious, a little lonely, sparse`
- Exclude: `drums, vocals, beat, horror stinger`
- Pick: mining is long and repetitive; this must survive being heard for the twentieth time.

**3c. `earth.tide`: "Tide"**
- Style: `underwater ambient, muffled soft synth pads, slow bubbling texture, gentle bells, felt piano far away, calm and blue`
- Exclude: `drums, vocals, beat`

**4. `earth.deep_dark`: "What the Warden Keeps"**
- Style: `dark ambient, low cello drone, sub bass hum, sparse detuned music box notes, faint distant pulse, eerie, very quiet, cavernous reverb`
- Exclude: `drums, vocals, melody lead, jump scare, horror stinger`
- Pick: the quietest. You should be able to hear a sculk sensor click over it.

**Boss music is slow (Sanchit, 2026-12-13).** Our fights are long and drawn out, so boss tracks are heavy, slow and
patient, never fast or in your ears all the time: around 50-75 bpm, long swells, drums far apart, room to breathe.
A 140 bpm action track was tried for the Dragon and rejected.

**5. `boss.warden`: "Vibration"**
- Style: `slow dark ambient, deep heartbeat pulse, low cello and brass drones, huge drum hits far apart, dread, long silences, cavernous, 55 bpm`
- Exclude: `vocals, fast drums, rock, orchestral hit, melody`
- Pick: the one with the most space between hits. See the warning in section 3.

**6. `stinger.ring_wakes`: "The Ring Wakes"** (Cover of cue 1)
- Style: `short cinematic swell, the theme on strings and choir pad rising, one deep bell strike, awe, ancient, ends on a long held chord`
- Exclude: `drums, vocals, beat`
- Pick: Suno makes a minute or more; I trim it. Mark the second where the swell peaks and I cut there.

### 4.4 Space

**7. `stinger.past_the_clouds`: "Past the Clouds"**
- Style: `rising synth arpeggio, swelling strings, breathless wonder, climbs then drops into silence and one high glassy pad`
- Exclude: `drums, vocals, EDM, drop`
- Pick: the moment the strings stop and the pad is left alone is the moment the ship enters space.

**8. `space.between_worlds`: "Between Worlds"**
- Style: `deep space ambient, wide analog synth pads, slow evolving, glassy high tones, no rhythm, vast and still, long reverb`
- Exclude: `drums, vocals, beat, bass pulse, melody lead`

**9. `space.range_and_air`: "Range and Air"**
- Style: `space ambient, soft slow synth pulse like breathing, distant felt piano notes far apart, lonely, weightless`
- Exclude: `drums, vocals, beat, choir`
- Pick: the pulse should feel like a breath you are rationing. That is the oxygen tank in music.

### 4.5 The Moon

**10. `moon.mare`: "Mare"**
- Style: `lunar ambient, celesta and glass harmonica, thin cold pads, slow, lonely, airless silence between notes, quiet wonder`
- Exclude: `drums, vocals, bass, warm strings`

**11. `moon.highlands`: "Highlands"**
- Style: `slow minimal piano, low string drone, cold and grey, sparse, faint dusty wind texture, ancient and empty`
- Exclude: `drums, vocals, choir, beat`

**12. `stinger.earthrise`: "Earthrise"** (Cover of cue 1)
- Style: `the theme on warm strings and soft piano, swelling slowly, homesick and beautiful, ends quietly`
- Exclude: `drums, vocals, choir, synth`
- Pick: this is the most emotional cue in the alpha. It should make the player want to go home.

**13. `moon.archive`: "The Archive"** (later)
- Style: `sacred ambient, soft pipe organ drone, wordless choir pad, reverent and sad, one note slightly out of tune, slow, echoing hall`
- Exclude: `drums, vocals with words, triumphant, brass`
- Pick: the slightly wrong note matters. The Archive is where the voice lies to you; the music should feel a
  little off without saying why.

### 4.6 Planet 3, the Nether

These play in turn with vanilla's own Nether music (7.2), which is dark, slow and electronic, with a different track
for each biome. Ours must sit beside it without sounding like another game: keep the same weight and slowness, and
let the difference be the instruments (brass, bowed metal, reeds) rather than the mood. Listen to a vanilla Nether
track in game before you pick a take, and keep the one that would not make you look up if it followed it.

**14. `nether.under_the_rot`: "Under the Rot"**
- Style: `dark industrial ambient, low brass drones, bowed metal, slow, hot and heavy air, distant rumble, ominous but grand`
- Exclude: `vocals, metal guitar, fast drums, EDM`

**15. `nether.gold_ward`: "Gold Ward"**
- Style: `warm dark ambient, low hand drum far apart, breathy reed woodwind, crackling embers, weary, a glint of hope`
- Exclude: `vocals, rock, fast beat, choir`

**16. `nether.warped`: "Warped"** (later)
- Style: `eerie ambient, glassy teal synth tones, slow wavering pitch, alien forest, soft spores of sound, calm and wrong`
- Exclude: `drums, vocals, beat`

### 4.7 Planet 4, the End

These play in turn with vanilla's End track (7.2), a long, quiet, very sparse piece. Ours should be as quiet and as
patient, so the belt feels like one place whichever track is playing.

**17. `end.the_belt`: "The Belt"**
- Style: `crystalline ambient, harp and celesta, slow tumbling arpeggios, hollow airy pads, vast, dreamlike, cold starlight`
- Exclude: `drums, vocals, beat, bass`

**18. `end.cloister`: "Cloister"**
- Style: `soft pipe organ, wordless choir pad, sacred and sorrowful, very slow, echoing ruin, long fades`
- Exclude: `drums, vocals with words, brass, triumphant`

**19. `boss.dragon`: "Wings Over the Belt"**
- Style: `slow epic orchestral, heavy low brass and deep drums far apart, long string swells, distant wordless choir, grand and mournful, cold void, 70 bpm`
- Exclude: `EDM, dubstep, rock guitar, vocals with words, fast tempo, staccato strings, action trailer`
- Pick: it must loop. Choose a take without a big ending, or one where I can cut a clean loop in the middle.

### 4.8 Later

**20. `stinger.felled`: "Felled"**: `short brass and choir resolve, relief not triumph, one low bell, fades out`, exclude `drums, vocals`.

**25. Credits** (one per ending, all Covers of cue 1): A, The Eye Opens: `the theme slowed and distorted, low drones, beautiful and terrible, fades into silence`;
B, The Seal: `the theme on solo piano then full strings, bittersweet, peaceful, final`;
C, The Mirror: `the theme played backwards in feeling, mirrored phrases, glass and strings, uncertain, open ending`.
These wait for the endings themselves.

## 5. The music discs (sung, Instrumental off)

These are the voice, so they are allowed to be catchy. They follow the same rules as the tablets: they say what the
voice says, never what is really true. They use no word from `pack/quests/guarded-words.txt` except "Heir", which the
voice already says aloud on the Moon's tablets. Edit the lyrics freely;
they are drafts. In Suno, paste them into Custom mode's lyrics box with the bracket tags as written.

**21. `disc.canvas_and_coal`: "Canvas and Coal"**: the crew's shanty, the one cheerful thing in the game
- Style: `sea shanty, rough male crew vocals, call and response, accordion, fiddle, stomping and hand claps, rousing, 110 bpm`
- Exclude: `electronic, autotune, pop production`

```
[Verse 1]
Shear the sheep and stitch the wool,
Burn the coal and fill her full,
Three bars of titanium to make the bearing turn,
Lash her to the scaffold, lads, and let the burner burn.

[Chorus]
Heave away, the sky runs thin,
The air gives out where the stars begin,
Two tanks full and a hand on the wheel,
We're bound for the Moon on a creaking keel.

[Verse 2]
Past the clouds and higher still,
The propeller gasps but she climbs uphill,
Mind your valve and count your breath,
There's nothing up there but the cold and the rest.

[Chorus]

[Bridge]
And the old rings sleep in the dark below,
And the Moon hangs white where we've got to go,
So sing it loud while the air holds out,
For no one hears you once you're out.

[Chorus]
[End]
```

**22. `disc.heir`: "Heir"**: the voice's lullaby. Sweet on the first listen, wrong on the third
- Style: `haunting lullaby, soft intimate female vocal, music box, warm low strings, slow 3/4 waltz, tender but unsettling`
- Exclude: `drums, pop, autotune, choir`

```
[Verse 1]
Hush now, look down at your hand,
There is the first of the marks, as we planned.
You came the long way, by fire, like we,
So come in from the cold now, come in to me.

[Chorus]
Wake the ring, wake the ring,
Hear how the old stones sing,
Take back the key that the beasts stole away,
And the gates will remember the way.

[Verse 2]
A shadow came down from the far worlds outside,
It broke all our doors and it stripped out our sky.
We kept the record as long as we could,
Now you are the Heir, as we knew that you would.

[Chorus]

[Outro]
Sleep now... and then go.
Light every one... and go.
[End]
```

**23. `disc.keep_the_gold`: "Keep the Gold"**: a work song from the burning world
- Style: `slow folk work song, weary male and female voices together, hammer on metal rhythm, low drum, cello, gritty, 80 bpm`
- Exclude: `electronic, pop, autotune, bright`

```
[Verse 1]
Up in the morning, the sky's on fire,
The heat on your back and the ash in the air,
Pull on the gold, a ring or a band,
Before you go out to the burning land.

[Chorus]
Keep the gold, keep the gold,
Keep it close and keep it cold,
Lose your gold out under the sky
And you'll walk on still, but you won't know why.

[Verse 2]
We dig the debris and we beat it flat,
We sing to the hammer and the hammer sings back,
And the halls are empty and the halls are wide,
And we don't ask who was here inside.

[Chorus]
[End]
```

**24. `disc.the_fall`: "The Fall Is a Kindness"** (later, when you have approved `docs/lore/the-end.md`)
- Style: `ethereal slow ballad, breathy distant female vocal, harp, glass pads, vast reverb, floating, gentle and wrong`
- Lyrics: to be written from the Last Lamp tablet once the End's lore is settled.

## 6. Getting the tracks into the game

**Handing them over.** Put each kept WAV in `design/music/` named by its id (`moon.mare.wav`, `disc.heir.wav`) and add
its row to section 8. MP3 is fine if the plan gives no WAV. I do the rest: trim, fade, loop points, convert to OGG
Vorbis, and match loudness to vanilla's music.

*Measured 2026-12-13.* The first five Suno tracks (MP3, 48 kHz stereo, about 180 kbit/s) came in at -14 to -15 LUFS,
with peaks right at 0 dBFS. Vanilla 1.21's own music ranges widely: "The End" -24.4 LUFS, "Ancestry" -15.7,
"Deeper" -10.8. So Suno's level is inside vanilla's range, not far above it; what needs fixing is the peaks (they would
clip once re-encoded) and the quiet tracks' level (space and the Moon should sit lower than a boss fight). Targets:
ambient -18 LUFS, boss and menu -16, stingers -16, all with true peak at or under -1.5 dBTP. None of the five has any
real silence (no stretch over 2 s under -45 dB), so the gaps vanilla is known for come from the game's delay between
tracks, not from the files. Music is stereo; the discs
are made mono, because the game only plays a jukebox *from the jukebox* when its file is mono. `ffmpeg` is already
installed here (`ffmpeg -af loudnorm`). The WAVs stay out of git; only the OGGs ship.

**How each kind would be wired** (nothing built yet; this is the plan to check against the ADRs):

- **Ambient, Moon and space:** our biomes (`moon_mare`, `moon_highlands`, `space_void`) take a `music` entry in their
  `effects` block. Pure data, no code.
- **Ambient, Earth, Nether and End:** those are vanilla's biomes, so the planet JSON gets an optional `music` field and
  `ascension-worlds` answers NeoForge's client `SelectMusicEvent` with it. Adding a planet still means adding data, not
  a class (ADR-0007).
- **Earth replaces vanilla** (7.1) through that same event, never by overwriting vanilla's `sounds.json`, so no other
  mod or resource pack loses its music. In the Overworld, whatever vanilla would have picked (its day pool, its biome
  tracks such as the meadow's or the cherry grove's, creative, underwater) is swapped for ours: day, night,
  underground (the player cannot see the sky), underwater, or the Deep Dark, chosen from the player's own block and
  the time of day, never a scan. Menu, credits and the boss tracks are left for their own rules. Two guards keep it
  safe: the swap happens only when the soundtrack jar is loaded (without it, vanilla's music plays as before, not
  silence), and a client setting `vanillaEarthMusic` (default off) gives C418 back to anyone who wants it, which
  matters to people using our mods outside the pack.
- **Nether and End mix with vanilla** (7.2). Each planet's `music` names one pool, and the pool's entry in our
  `sounds.json` lists our tracks next to vanilla's own sound events (`"type": "event"`, so we point at vanilla's music,
  never copy it). The game then picks from both, track by track. In the Nether the pool is per biome: each of the five
  Nether biomes keeps its own vanilla track and adds ours, so a crimson forest still sounds like one. The share is a
  weight in the data: by default half the picks are ours. The pool is the same every tick, which matters because the
  game would cut a track off if the chosen music kept changing under it.
- **Boss:** the dragon fight already picks vanilla's dragon music; the same event swaps in ours. The Warden is noticed
  when one is loaded near the player (kept as a UUID, cleared on level unload, never a per-tick scan; ADR-0007).
- **Stingers:** played on the client from moments the code already knows: the gate lighting (`GatewayPortalActivation`),
  the crossing into space, Earthrise. One small packet each time, never per tick.
- **Discs:** 1.21's data-driven `jukebox_song` entries, a disc item each, and a line in the planet loot tables
  (ADR-0029, `tools/generate-planet-loot.py`).
- **Packaging:** the audio lives in its own assets-only jar, `ascension-soundtrack`, so the code jars stay small and a
  player or server can leave the music out. A missing sound plays as silence, so nothing hard-depends on it. Needs an ADR.

**Size.** About 25 tracks of 3 minutes at OGG quality 4 is roughly 65-75 MB. That is the cost to weigh in 7.3.

## 7. What Sanchit decides

1. **Earth: add to vanilla's music or replace it?** **Decided 2026-12-13 (Sanchit): replace.** Earth plays only our
   music, which is why it has seven tracks of its own (4.3); vanilla's stays one client setting away (section 6).
2. **Nether and End: ours only, or mixed with vanilla's?** **Decided 2026-12-13 (Sanchit): mixed.** Our tracks and
   vanilla's take turns in both worlds (section 6 says how). The Dragon fight still uses `boss.dragon` in place of
   vanilla's dragon music; that is a boss cue, not the End's ambient pool, so say if it should be mixed too.
3. **One soundtrack jar, or tracks inside the modpack's overrides?** Recommended: the jar (section 6). It can also be
   its own CurseForge project for people who want the music without the pack.
4. **Keep Cataclysm's boss music for the alpha?** Recommended: yes.
5. **The disc lyrics**: approve, change, or write your own.

## 8. The record of kept tracks

| Id | Suno link | Date | Plan | Notes |
|---|---|---|---|---|
| `menu.theme` "Ascension" | | 2026-12-13 | | MP3, 3:45 |
| `earth.first_light` "First Light" | | 2026-12-13 | | MP3, 3:00 |
| `boss.warden` "Vibration" | | 2026-12-13 | | MP3, 3:00, fades out at the end: loop cut needed |
| `boss.dragon` "Wings Over the Belt" | | 2026-12-13 | | MP3, 3:00, slow version; ends at full volume, loops well |
| `space.between_worlds` "Between Worlds" | | 2026-12-13 | | MP3, 3:00 |
