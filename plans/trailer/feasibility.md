# Can Claude make a video trailer? (2026-12-13)

**Short answer: not by itself, but it can do most of the work.** Claude cannot generate video footage: it has no camera,
no video model, and it cannot watch a video in motion or listen to audio. Every moving frame of the trailer has to be
recorded from the real game. Around that, almost everything can be done here, by scripts in `tools/trailer/` and by
driving the dev client: the script and on-screen text, the shot list, setting up each shot (commands, time, weather,
position), starting and stopping the recording, the cut, the titles, the transitions, the audio mix and the export.
The *flying* of a smooth camera move is the one hard piece; see "The camera" below.

What it should look like (Sanchit, 2026-12-13): **cinematic, about one minute, moving shots cut to music, showing the
game's idea and its different sides. Not a slideshow.** The gallery stills are only for timing sketches.

## Who does what

| Part | Claude | Sanchit |
|---|---|---|
| Treatment, shot list, on-screen text, the no-spoiler check | writes it (`treatment.md`) | approves the tone and lines |
| Setting up a shot (world, place, time, weather, mobs, gear) | commands and dev scripts (`GalleryShots`-style `cmd`/`tp`) | says when the shared instance is free |
| Flying the camera | today: no smooth way; later: a scripted camera path (follow-up) | today: flies the hand-held shots in spectator mode |
| Recording | starts and stops OBS from a script (`obs_record.py`) | opens OBS once, sets the WebSocket password |
| Editing: order, cuts, cross-fades, titles, captions, audio mix, export | `assemble.py` from an edit list | final taste, by watching it |
| Music | measures loudness and cuts to beat times it is given | **writes the song** (he is making songs for the pack) |
| Voice | none needed (text-only trailer recommended) | records it, if he wants one |
| Thumbnail | `title_card.py thumb` from a frame | picks the frame |
| Upload to YouTube, the description, the CurseForge link | drafts the text | uploads (it is publishing; his account) |

**What Claude cannot judge:** motion and pacing as a viewer feels it, or how the music sounds. It checks single frames
pulled out of the video, durations, resolution and loudness numbers. So every cut needs one watch-through by Sanchit
before it is final.

## What is installed on this machine (checked 2026-12-13)

| Tool | State | Where | Used for |
|---|---|---|---|
| ffmpeg 9.1 (gyan.dev full build) | installed by Sanchit (winget `Gyan.FFmpeg`) | `%LOCALAPPDATA%\Microsoft\WinGet\Packages\Gyan.FFmpeg_...\ffmpeg-9.1-full_build\bin` (not on this session's PATH; the scripts find it) | everything in the edit; has `libx264`, `h264_nvenc`, `xfade`, `zoompan`, `drawtext`, `loudnorm`, `ddagrab`, `gdigrab` |
| OBS Studio 32.1.2 | installed | `C:\Program Files\obs-studio` | recording the game; profile already 1920x1080, 60 fps, NVENC, MKV |
| obsws-python | installed here (pip) | user site-packages | `obs_record.py` talks to OBS's WebSocket server |
| Python 3.12.10, Pillow, numpy | installed | | title cards, captions, edit scripts |
| Audacity | installed here (winget) | `C:\Program Files\Audacity 4` | recording or cleaning a voice; checking a song |
| DaVinci Resolve 21.2 (free) | installed by Sanchit | `C:\Program Files\Blackmagic Design\DaVinci Resolve` | optional final grade and fine trims by eye |
| GPU | NVIDIA RTX 4060 Laptop | | NVENC recording and fast draft encodes |

**Missing:** nothing needed for the first cut. Optional: a scripted camera-path tool (it does not exist yet, see below).

## The camera: how smooth moving shots get made

A trailer lives on slow, steady camera moves (a push in, a crane up, an orbit around a gate). Options, best first:

1. **A scripted camera path in the dev client (recommended follow-up, needs mod code).** A dev-only class beside
   `client/dev/GalleryShots`, dormant unless a trigger file exists, that reads key frames (position, yaw, pitch, FOV,
   time) from a file and moves the spectator camera along a smooth curve **every rendered frame**, while OBS records.
   No mixin (spectator movement is client-side, so setting position and rotation each frame is enough); outside the
   mods' shipped behaviour. This is the only way Claude can "fly" a shot itself, repeatably, and redo it exactly. It is
   mod code, so it is not in this task; it needs Sanchit's go and its own session.
2. **Hand-flown in spectator mode, with vanilla's smooth camera.** Bind *Toggle Cinematic Camera* (Options > Controls >
   Miscellaneous; unbound by default), lower mouse sensitivity, set fly speed with the scroll wheel, hide the HUD with
   F1. Fine for drifting shots and for gameplay. Sanchit flies, OBS records, several takes, the best one is cut in.
3. **Teleport steps from a script (`GalleryShots` `tp`).** Not usable for motion: the server moves the player 20 times a
   second, so the picture judders at 60 fps. Good only for placing the camera before a shot.
4. **Replay Mod or Flashback.** These are the usual Minecraft cinematic tools, but as far as known they are Fabric mods,
   not NeoForge; not verified, and adding a mod to the shared instance is a pack change. Not planned.

**Recording**: OBS Game Capture of the Minecraft window, 1920x1080 at 60 fps, NVENC, MKV (a crash does not lose the
file). Claude starts and stops it with `python tools/trailer/obs_record.py take <seconds> --label <shot>`. Fallback without
OBS: ffmpeg's `ddagrab` (desktop duplication) can record the screen directly (`tooling.md` section 3c; not tried here).

**Limits for now**: Minecraft must not be launched until Sanchit says the shared **Ascension Dev** instance is free.
Ships between dimensions are being fixed by another session: no shot may depend on a ship crossing into space yet.

## Music

**Sanchit is writing songs for the pack (2026-12-13). That is the plan:** an original track is ours, needs no licence,
and cannot get a Content ID claim (unless the track is later registered with a distributor's Content ID; if so,
whitelist the channel). The cut is built to the song, not the other way round: give Claude the song as a WAV and its
tempo (or the times of the big hits) and the edit lands cuts on beats.

Until it exists, `tools/trailer/drone.py` writes a seeded placeholder pad for test cuts. It is original but it is not
trailer music.

If a third-party track is ever needed instead, only these are safe for a YouTube trailer:

| Source | Licence | Condition |
|---|---|---|
| YouTube Audio Library | YouTube's own terms: free in videos uploaded to YouTube, monetised too | some tracks require a credit line in the description (marked in the library); YouTube only |
| Incompetech (Kevin MacLeod) | CC BY 4.0 | the exact credit line in the description |
| Free Music Archive, others | only **CC0** or **CC BY** | never NC or ND (ND forbids putting it to picture) |
| Epidemic Sound, Artlist | paid subscription licence | the video must be published while subscribed |

**Never:** Minecraft's own soundtrack (C418, Lena Raine and others: copyrighted, Content ID matched), popular songs,
other modpacks' or mods' trailer music, "no copyright music" channels with no written licence.

## Voice

Recommended: **no narration**, short on-screen lines (`treatment.md`). It works with the sound off, which is how many
people first see a video, and it cannot sound amateur. If Sanchit wants a voice, he records it (Audacity, a quiet room,
a headset mic is enough; Claude can clean and duck the music under it: `assemble.py` `voice`). Synthetic voices are
left out: their licences for public use vary and are Sanchit's call.

## Art, footage and credits

- **Every title card, caption and the thumbnail are drawn by our own seeded script** (`tools/trailer/title_card.py`):
  starfield, planet limb and type are made there; the type is Barlow, already in the HUD module under the SIL Open
  Font License. No Minecraft logo, no other mod's logo or marketing art. The pack logo in progress
  (`tools/generate-pack-logo-art.py`, `generate-pack-logo-pixel.py`, unstaged) can go on the end card once Sanchit
  settles it; nothing here copies or changes those files.
- **Footage** is our own gameplay. Mojang's usage guidelines allow gameplay videos; the end card carries "Not an
  official Minecraft product. Not approved by or associated with Mojang or Microsoft." Other mods seen in the footage
  (Create, Create Aeronautics, Cataclysm, the shaders) are credited by name in the video description.
- **Shaders** (Complementary + Euphoria Patches) are optional and off by default in the pack. If shots use them, the
  description says "shown with optional shaders" and credits the shader authors (`docs/technical/pack-extras.md`).

## Honesty

Only show what works in the game as players will get it (`treatment.md` marks every shot). Filming a feature in
Sanchit's client counts as seeing it; if it misbehaves while filming, the shot is dropped, not faked.

## Lore

The trailer teases and never explains. No guarded word from `pack/quests/guarded-words.txt` appears on screen, and none
of the twists in `docs/lore/what-the-warden-keeps.md` is shown or hinted beyond what a player sees in the first hour.
