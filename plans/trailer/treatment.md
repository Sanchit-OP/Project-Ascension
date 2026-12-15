# Trailer treatment and shot list (draft 1, 2026-12-13)

**Brief (Sanchit):** cinematic, about **60 seconds**, moving shots cut to music, showing what the game *is* and its
different sides. Not a slideshow. The music will be one of Sanchit's own songs for the pack.

## The idea in three lines

The trailer has to land these, in this order, without a single explaining sentence:

1. **You start with nothing, and every portal is dead.** Primitive Earth survival; the way out is not magic.
2. **You build your way up.** Engineering (Create, a ship of your own) is the road off the planet.
3. **Every world wants you dead in its own way**, and something out there has been waiting for you.
   Vacuum on the Moon, the rot under an open Nether sky, the void of a broken End. Bosses, legendary gear, runes,
   growth, friends.

Tagline (end card, optional): **No portals. Build your way up.**

## Shape: four movements, cut to the song

The edit follows the song's sections, whatever their exact times turn out to be. The times below assume a ~100 to 120
BPM track with a drop around 0:30; they move to the real beat once the song exists.

| Movement | Time | Feel | What it says |
|---|---|---|---|
| I. Nothing | 0:00 to 0:12 | quiet, slow, long shots, cold dawn | dead portals, bare hands, the dark below, a ring that wakes |
| II. Up | 0:12 to 0:30 | building, rhythm enters | the mark answers; machines; a ship lifts; **hard cut to silence in space** |
| III. Worlds | 0:30 to 0:50 | the drop, cuts of 1 to 2 s on the beat | the Moon, the Archive, a boss, the Nether opened to the sky, the belt, the Dragon, gear, runes, friends |
| IV. Title | 0:50 to 1:00 | music falls away, one last image, title | the player small against Earth; one glimpse; title card |

**Cinematic rules for every shot**

- The camera always moves: slow push-ins, crane ups, orbits, side tracks. No static frame longer than a beat.
- HUD hidden (F1) except shots that are *about* the HUD (oxygen, the mark, gear).
- Fixed time of day and weather per shot (`/gamerule doDaylightCycle false`, `/gamerule doWeatherCycle false`,
  `/time set`), so takes match.
- Match cuts where shapes rhyme: the gate's ring to the Moon's disc; the ship's balloon to Earth's sphere; a lava
  glow to a lit tablet.
- Sound: game sound under the music where it hits (portal click that does nothing, the Warden's heartbeat, the
  compressor hiss, the Dragon's roar), then silence for the space cut.
- Optional 2.39:1 letterbox bars (`assemble.py` `"letterbox": true`) for the film look.
- Shaders (Complementary Reimagined + Euphoria) suit the ground shots; check planet edges before using them in space
  (the 2026-10-21 test saw toothed edges and clouds in space with shaders on). Description then says
  "shown with optional shaders".

## Status words (honesty rule)

Only what works in the game as players get it may be shown. Filming in Sanchit's client counts as seeing it; a shot
that misbehaves while filming is dropped, not faked.

| Word | Meaning |
|---|---|
| **SEEN** | Sanchit has seen it work in his client (date given) |
| **PHOTOGRAPHED** | rendered in a client by a script (the CurseForge gallery, 2026-10-22); nobody played it there |
| **BUILT** | exists, never seen in a client; **filming it is the test** |
| **BLOCKED** | do not shoot yet |

**BLOCKED today: a ship crossing from a planet into space or down onto another world.** Another session is fixing ship
transfers between dimensions right now. The cut below never shows the crossing: the ship climbs into cloud on Earth,
then a hard cut to space. If the fix is seen working before the shoot, shot 12 can become a real crossing.

## Capture method

- **H**: hand-flown by Sanchit in spectator with vanilla's cinematic camera on (feasibility.md, "The camera").
- **P**: wants a scripted camera path for a perfect move (the follow-up tool); can be hand-flown meanwhile.
- **G**: plain gameplay in first person, HUD as needed.

## Shot list

Times are positions in the cut; lengths are what is used, so record each shot 3 to 5 times longer than its length.
Coordinates are x z (or x y z) in the dimension named. Moon places are fixed by the structure sets (journey.md, row 14).
Space positions are the planets' centres in `ascension_worlds:space` (from `planet/*.json`): Earth 0 0, Moon 4000 0,
Nether 10324 14745, End -10945 30070; the height for a good framing is found while setting up.

### I. Nothing (0:00 to 0:12)

| # | Time | Len | Image | Camera | Where / how | On screen | Status | Cap |
|---|---|---|---|---|---|---|---|---|
| 1 | 0:00 | 2.5 | A ruined portal at blue dawn, mist. A hand strikes flint and steel. Sparks. Nothing. | low push-in to the frame | Overworld, `/locate structure minecraft:ruined_portal`, `/time set 23300`, clear | **Every portal is dead.** | SEEN (dead portals, 2026-10-06) | P |
| 2 | 0:02.5 | 1.5 | Bare-handed tree punch, then a stone pick cracks stone | first person, slight handheld | any forest edge | | vanilla + our HUD (SEEN) | G |
| 3 | 0:04 | 2 | Torchlight down a deep shaft; a diamond pick breaks **titanium ore** | first person descending | Overworld, y -64 to 0 | | BUILT (ore generates; never mined by hand) | G |
| 4 | 0:06 | 3 | The Deep Dark: sculk pulses, a shrieker screams, **the Warden rises** out of the floor | slow pull back as it stands | an Ancient City (`/locate structure minecraft:ancient_city`); trigger a shrieker three times in survival for the real emergence (a summon does not play it); Night Vision or shaders for exposure | **Something below has the key.** | vanilla Warden; our tendril drop is BUILT | H |
| 5 | 0:09 | 3 | Earth's ring, dark; then glyphs ignite across the 20-block frame | crane up the ring as it lights | Overworld, ring placed with `/ascension worlds gateway build`, lit with `/ascension worlds gateway light <planet>` (or a tendril) | | SEEN (2026-10-06) | P |

### II. Up (0:12 to 0:30)

| # | Time | Len | Image | Camera | Where / how | On screen | Status | Cap |
|---|---|---|---|---|---|---|---|---|
| 6 | 0:12 | 1.5 | The mark burns onto the back of the hand | first person, hand raised | right after shot 5 | **Something answered.** | SEEN (2026-10-10) | G |
| 7 | 0:13.5 | 2 | Night: through a spyglass, our Moon in Earth's sky | spyglass view, tiny drift | Overworld night, `/time set 18000` | | SEEN (our Moon, 2026-10-10); a light on it after a gate lights is BUILT, check while filming | G |
| 8 | 0:15.5 | 2.4 | Three cuts on the beat: a water wheel, a mechanical press stamping a sheet, a belt of ingots | macro side tracks | any Create build | **No portals.** | Create (third-party, normal play) | H |
| 9 | 0:18 | 1 | The **Air Compressor** hisses; a tank fills with Liquid O2 | push-in | any Create-powered compressor | | SEEN (Oxygen v2) | H |
| 10 | 0:19 | 2.5 | A ship on a meadow: the envelope fills, propellers spin up, it lifts | low orbit as it rises | Overworld, Sanchit's Aeronautics ship (or a pack-built one) | **Build your way up.** | ship flight inside Earth SEEN (Sanchit's ship, alpha.3 tests) | P |
| 11 | 0:21.5 | 2.5 | The ship climbs through sunset clouds | track alongside | Overworld, y 200 to 300; a friend pilots while Sanchit films, or a helm POV | | as 10 | H |
| 12 | 0:24 | 3 | **Hard cut to silence.** Earth's lit sphere fills the frame; the Moon small beyond | very slow drift | `ascension_worlds:space` near Earth (0 0), spectator tp | | SEEN (2026-10-11); no crossing shown (BLOCKED rule) | P |
| 13 | 0:27 | 3 | Boots on grey dust; the oxygen bar starts to fall; Earth rises behind | first person, then tilt up | Moon, near the ring (-160 0), arrive by gate (`/ascension worlds gateway travel`) or tp | **No air.** | SEEN (vacuum since M1; Earthrise 2026-10-10) | G |

### III. Worlds (0:30 to 0:50), the drop

| # | Time | Len | Image | Camera | Where / how | On screen | Status | Cap |
|---|---|---|---|---|---|---|---|---|
| 14 | 0:30 | 2 | The Moon's dark gate under the Earth | push in | Moon, camera near -145 45 facing 170 (gallery spot) | | SEEN | P |
| 15 | 0:32 | 1.5 | A dust storm rolls across the plain | static-ish, the storm moves | Moon, `/ascension worlds weather force` | | SEEN | H |
| 16 | 0:33.5 | 2 | The Archive: down the black corridor, teal glyph floor | dolly forward | Moon, inside at -169.5 -10 -237 facing 0 (Archive at -160 -256) | **It has been waiting.** | SEEN (2026-10-10) | P |
| 17 | 0:35.5 | 1.5 | The Ender Golem's slam in the citadel | low, a hit of shake | Moon, the citadel at 800 0 | | SEEN (2026-10-05) | G |
| 18 | 0:37 | 2 | The Nether with no roof: crane up from a lava sea to open sky | crane up | `minecraft:the_nether`, any lava sea | **Wear gold.** | PHOTOGRAPHED (whole-world client test still owed) | P |
| 19 | 0:39 | 1.5 | Gold boots through a teal forest toward the golden gate | low track behind | Nether, the gate ruin near -224 -240 | | PHOTOGRAPHED | H |
| 20 | 0:40.5 | 2.5 | The asteroid belt from space: tumbling rocks slide past, the bright core | slow lateral drift | `ascension_worlds:space`, near -9845 90 29470 facing 61 (gallery spot), End centre -10945 30070 | | SEEN (dev client, 2026-10-25) | P |
| 21 | 0:43 | 2 | Obsidian pillars; the Ender Dragon sweeps over the lens | tilt up as she passes | `minecraft:the_end`, pillars round 0 0 (ships land at 224 0) | **At the edge, something circles.** | the End SEEN (Sanchit played it 2026-10-21); the Dragon fight in our pack not confirmed | H |
| 22 | 0:45 | 1 | A legendary weapon: gold name, a swing, its particles | first person | `/give @s ascension_combat:darius_axe` (others in `balance.md`) | | stats SEEN (2026-10-17); tooltips, particles and beam BUILT | G |
| 23 | 0:46 | 1 | The rune orrery: a keystone clicks in | screen capture | press R | | SEEN | G |
| 24 | 0:47 | 1 | The skill web: a node lights | screen capture | press K | | SEEN | G |
| 25 | 0:48 | 2 | Three players against a boss | wide, low | our server or a world with friends | **Bring your friends.** | friends played alpha.3 together on the server (2026-10-25) | H |

### IV. Title (0:50 to 1:00)

| # | Time | Len | Image | Camera | Where / how | On screen | Status | Cap |
|---|---|---|---|---|---|---|---|---|
| 26 | 0:50 | 3 | The player, small, on the Moon's rim, looking at Earth; the mark glows faintly | slow pull back and up | Moon, a ridge near the ring | | SEEN | P |
| 27 | 0:53 | 0.8 | One glimpse in the dark: a painted wall in the Archive, half lit | barely moves | Moon, the Archive's murals | | SEEN (2026-10-10) | H |
| 28 | 0:54 | 6 | Title card: PROJECT ASCENSION, then "Alpha · free on CurseForge", the Mojang disclaimer | slow push | `title_card.py end` (ours) | | ours | — |

About 60 seconds, 28 shots. None is BLOCKED (the crossing is never shown). Filming is the test for these: titanium
mined by hand (3), the light on the Moon (7), the legendary effects (22), the Nether (18, 19, PHOTOGRAPHED only) and
the Dragon in our pack (21).

## On-screen text (all of it)

Every portal is dead. / Something below has the key. / Something answered. / No portals. / Build your way up. /
No air. / It has been waiting. / Wear gold. / At the edge, something circles. / Bring your friends. /
PROJECT ASCENSION. Alpha, free on CurseForge.

Checked against `pack/quests/guarded-words.txt`: none used. "Wear gold." is the game's own line. "It has been waiting"
is already public (the CurseForge gallery).

## The lore line we hold

The trailer shows the first hour's mystery and stops: dead portals, a key in the deep, a ring that wakes, a mark that
answers, an Archive that has been waiting. It never names who is speaking, never shows a tablet changing, never says
the mark counts anything, never shows the ending. Shot 27 (a painted wall) is a half-second glimpse for players who
look twice, with no text. If Sanchit thinks even that says too much, cut it and hold on shot 26.

## What Sanchit decides

1. The song (and whether it is ready before the shoot, so the shots can be timed to it).
2. Text-only (recommended) or his voice.
3. Shaders on for the ground shots: yes or no.
4. Whether to build the scripted camera-path tool (mod code, a follow-up) or hand-fly the whole shoot.
5. Who pilots the ship in shots 10 and 11 while he films, and which friends join shot 25.
6. Shot 27: keep or cut.
