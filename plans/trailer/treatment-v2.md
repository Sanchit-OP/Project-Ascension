# Trailer, second direction (2026-12-15)

Cut 3 was a feature list with footage behind it. Sanchit wants a **teaser**: the footage carries it, there are
almost no words, and the questions stay open. The planets must feel like **planets**, seen from space, not like
biomes. The film is re-shot **with shaders**, at the best resolution the laptop can hold.

Same song: `Ascension (Trailer).mp3`, played straight from 0. The name lands at bar 32 (69.38 s) and the song
fades under it, as in cut 3.

## Rules for this cut

- **Show, don't list.** Three lines of text in the whole film, no feature cards.
- **Mystery kept.** Tease the gate, the Warden, the mark and the Archive; never explain them. No guarded word
  (`pack/quests/guarded-words.txt`).
- **Every world is a planet.** Each one is first seen as a sphere from space, or left by a crash zoom out to space.
- **A person is in it.** Third person: a player walks to the ship, steps onto the Moon, and fights.
- **Combat shows only the cool moments,** never the whole system: the Wraithblade's blink, a dash, the hourglass
  stasis, a totem saving a life, the Warden's sonic boom, the Dragon.
- **Only what works.** Every shot is something the game really does.

## The film (about 74 s)

Song marks: lift 8.93 (bar 4), band 17.56 (bar 8), dip 31 to 34.84, loud from 34.84, name 69.38.

### I. Something is closed (0 to 17.6, the quiet start)

| # | Shot | How |
|---|---|---|
| A1 | Black. A slow push through dawn fog to the dead portal, light rays through the trees | P, shaders |
| A2 | The spyglass: the Moon fills the lens | first person, re-shot with shaders |
| A3 | Deep dark: only the Warden's chest light, pulsing; it turns its head toward the camera | P, `emerge` |
| A4 | **8.93, the lift:** white flash, the ring lights, the mark burns on a hand | P + hand shot |
| A5 | The ship built on its pad as a time-lapse, the sun crossing; the player walks up the ramp | P, third person |

Line 1 (over A2 or A3, to be chosen): one short line that asks a question and answers nothing.

### II. The journey (17.56 to 31, the band comes in)

| # | Shot | How |
|---|---|---|
| B1 | **17.56:** the propellers spin up, the ship lifts; the camera low on the ground, wide | P, `watch` the ship |
| B2 | The camera flies beside the ship up through the clouds | P, `follow` the ship |
| B3 | The sky goes black, the stars come out, Earth below as a sphere; the ship crosses into space | P in space, `follow` |
| B4 | The ship passes in front of the Moon and turns toward it | P in space |
| B5 | It comes down through the dust onto a crater | P on the Moon |
| B6 | Third person: the player steps off; Earth rises over the horizon | actor + P |

### III. The pull (31 to 34.84, the dip in the song)

| # | Shot | How |
|---|---|---|
| C1 | Over the player's shoulder on the Moon, then the camera shoots straight up, ever faster: the crater, then the whole face shrinks | P, a fast rising path, speed ramp, motion blur |
| C2 | A white blur, and we are in space pulling back: the Moon a small sphere, Earth beside it, the belt far off | P in space, joined on the blur |

Line 2 (over C2, small): about four worlds and more coming, worded once with Sanchit.

### IV. The worlds (34.84 to 69.38, the song at full)

A cut every bar or half bar. Each world is entered from space with a crash zoom, the reverse of C1 and C2.

| # | Shot | How |
|---|---|---|
| D1 | **34.84:** from space, a crash zoom into the red planet; down into the warped forest | space take + Nether take, joined on a blur |
| D2 | The Monstrosity rising in the open Nether | P |
| D3 | Wraithblade: the player blinks behind a mob and strikes; slow motion on the blink | actor, third person, ramp |
| D4 | A dash (Galeforce) or the Rocketbelt across a crater | actor |
| D5 | Zonia's Hourglass: the player frozen in gold while a boss swings | actor, ramp |
| D6 | A totem saves the player at the last hit | actor |
| D7 | The Warden's sonic boom, dodged | actor + P |
| D8 | A dust storm on the Moon swallowing the player | P |
| D9 | The Archive: carvings and tablets in torchlight, never read | P |
| D10 | From space, the belt of tumbling rocks; a crash zoom in to the island | space take + End take |
| D11 | The Dragon; an Elytra dive past it | actor + P |
| D12 | The last pull-back, slow now: the four lit planets small in the dark | P in space |

### V. The name (69.38 to the end)

Black. **PROJECT ASCENSION.** Under it, small: line 3, that the alpha is out for testing. The disclaimer.

## How it is filmed

- **Shaders:** Complementary Reimagined r5.9.3 with Euphoria Patches 1.10.5 is already in
  `run/client/shaderpacks` (Unbound is there too).
- **The shader test, done 2026-12-15** (`tools/trailer/shots/00-shader-test.txt`, stills in
  `run/client/screenshots/gallery-sh-*.png` and `gallery-sh2-*.png`, contact sheets in `build/trailer/shader-test/`):
  - Earth, the Nether, the End and the Archive look good with shaders.
  - With the pack as shipped, the Moon and space get a grey haze and the End's light beams. A second copy,
    `Complementary Ascension-space` (End beams, End flashes and End border fog off, End sky fog 0), clears space:
    black-purple sky, sharp stars, the belt good.
  - Still wrong with shaders: the planet spheres show their triangles (spikes on the upper rim, a pinwheel at the
    pole); on the Moon, Earth is gone from the sky and the ground is lit dark purple.
  - **So the Moon's surface and space are filmed without shaders** (our own sky renderers draw them right), and
    graded in the edit to sit with the rest. Shaders are on for Earth, the Nether, the End and the Archive.
  - The local pack copies also hide Euphoria Patches' "new update" text, which was printed on the frame.
- **Resolution (Sanchit, 2026-12-15):** no 4K. A sharp, high-bitrate 1440p or 1080p at 60 fps is enough if it looks
  good; Sanchit judges a first take and the bitrate is raised from there. His screen is 1440p, so no DSR. (Windows
  reported the display mode as 1920 x 1080 at 144 Hz on 2026-12-15: check before setting `size 2560 1440`.)
- **Third person (Sanchit, 2026-12-15): two instances.** Sanchit plays the actor; the camera client (shaders, OBS,
  CameraPath with `server HOST` and `follow` / `watch` on his name) is driven by Claude. Both join one world. The
  laptop has 24 GB of RAM, so a dedicated server and two clients must be sized with care.
- **The crash zooms** are two takes in two dimensions (CameraPath starts a new path when a key is in another
  dimension), joined in the edit on a speed ramp, motion blur and a white flash.
- **The ship's crossing** (B3, B4) needs a ship that really carries its crew into space and down to the Moon. Sanchit
  (2026-12-15): ship travel works when the ship is slow, so it is filmed slow and sped up in the edit.

## Order of work

1. The shader test: done (above).
2. The two-instance setup: a server, Sanchit's client, the camera client.
3. The unattended camera shots (P): A1, A3, A5, B1, B2, B5, C1, C2, D1, D2, D8 to D10, D12.
4. The actor shots: B6, D3 to D7, D11.
5. B3 and B4: the slow ship, sped up.
6. The edit with the same tools as cut 3 (`resolve_timeline.py`), with the crash-zoom joins added.
