# Trailer tooling: capture, assemble, export (2026-12-13)

Everything lives in `tools/trailer/` and writes into `build/trailer/` (ignored by git). Nothing touches the mods, the
pack or the shared CurseForge instance. Commands are PowerShell from the repository root.

| File | What it does |
|---|---|
| `tools/trailer/common.py` | paths, the pack palette, the Barlow font, finding ffmpeg (PATH, `FFMPEG_DIR`, or winget's folder) |
| `tools/trailer/title_card.py` | title, story-line and end cards, lower-third captions, the thumbnail: original, seeded |
| `tools/trailer/drone.py` | a seeded placeholder music bed (WAV) for test cuts |
| `tools/trailer/assemble.py` | cuts an edit list (JSON) into a 1080p60 mp4 plus a thumbnail |
| `tools/trailer/obs_record.py` | starts, stops and times OBS recordings over OBS's WebSocket |
| `tools/trailer/proof.json` | the 10-second proof (section 5) |
| `tools/trailer/animatic.json` | a timing sketch from the gallery stills; **not the trailer**, see section 4 |
| `tools/trailer/camera-proof-plan.txt` | a `CameraPath` plan: the 10-second Archive dolly that proves the tool (section 3d) |

## 1. Installed (checked 2026-12-13)

ffmpeg 9.1 (winget `Gyan.FFmpeg`, not on PATH until a new terminal; the scripts find it anyway), OBS Studio 32.1.2,
Python 3.12 with Pillow, numpy and obsws-python, Audacity, DaVinci Resolve 21.2. GPU: RTX 4060 Laptop.

**Known quirk:** ffmpeg 9.1 cannot open NVENC on this laptop ("Function not implemented"; probably the NVIDIA driver,
32.0.15.9166, is older than this ffmpeg's NVENC wants). `assemble.py --nvenc` notices and falls back to fast x264. OBS
has its own NVENC and is set to it; whether OBS records with it is the first thing to see in OBS. A driver update
would likely fix ffmpeg's.

## 2. One-time setup

**OBS** (once, by Sanchit):

1. Tools > WebSocket Server Settings: enable, port 4455, set a password.
2. Save the password, one line, in `%APPDATA%\obs-studio\trailer-ws.txt` (not in the repo, not in chat).
3. Sources: add **Game Capture**, mode "Capture specific window", the Minecraft window (`javaw.exe`). Add the game
   audio (Application Audio Capture of `javaw.exe`) so music can be laid over clean game sound later.
4. Settings > Output (the profile already has 1920x1080, 60 fps, NVENC, MKV, `C:\Users\sanch\Videos`): Recording
   Quality "Indistinguishable Quality" (Simple), or Advanced with NVENC, CQP 16, preset P7. Keep MKV.
5. Check: `python tools/trailer/obs_record.py status` prints the OBS version and "recording: False".

**Minecraft, for filming** (in the client used for the shoot, only once the shared instance is free):

- Options > Controls > Miscellaneous: bind **Toggle Cinematic Camera** (smooth mouse look). Lower mouse sensitivity.
- Video: View Bobbing off, FOV 70 to 80 (wider for space), render distance 16 to 24, GUI hidden with F1. Distant
  Horizons draws only pre-generated land (`PRE_EXISTING_ONLY`), so pre-generate vistas with Chunky first.
- Every scene: `/gamemode spectator`, `/gamerule doDaylightCycle false`, `/gamerule doWeatherCycle false`,
  `/time set <t>`, `/weather clear`. Fly speed: the mouse wheel in spectator. Caves: `/effect give @s night_vision`.
- The Moon's dust storm only on purpose: `/ascension worlds weather force`.

## 3. Capture

### 3a. Moving shots with OBS (the main way, today)

Start OBS (from its own folder, or it cannot find its files):

```powershell
Start-Process "C:\Program Files\obs-studio\bin\64bit\obs64.exe" -WorkingDirectory "C:\Program Files\obs-studio\bin\64bit" -ArgumentList "--minimize-to-tray"
```

Set the shot up in game (commands from `treatment.md`), then record a take of fixed length, named after the shot:

```powershell
python tools/trailer/obs_record.py take 15 --label s16-archive-dolly
```

It records 15 s, stops, and copies the file to `build/trailer/footage/s16-archive-dolly.mkv`. `start` and `stop` work
too for takes of free length. Record each shot 3 to 5 times longer than it is used, several takes, and keep the best.
OBS also needs no script at all: its own hotkeys work the same.

### 3b. Stills and set-ups with `GalleryShots` (exists)

`client/dev/GalleryShots` already plays a script of `cmd`, `tp`, `view`, `shot` lines in a copy of the test world
(`docs/technical/dev-environment.md`, "gallery-shots.txt"). For the trailer it is the **setup** tool: it puts the camera
and the world exactly where a shot starts. Its teleports cannot make smooth motion (20 steps a second judder at 60 fps).

1. Copy `run/server/runes-test` to `run/client/saves/gallery-world`.
2. Write the plan in `run/client/gallery-plan.txt` (example: `view s14 ascension_worlds:moon -145 45 2 170 -26 120`).
3. Create an empty `run/client/gallery-shots.txt`, then `./gradlew runDevClient`.

### 3c. Recording without OBS (fallback, not tried here)

ffmpeg can record the whole screen with Windows' desktop duplication:

```powershell
ffmpeg -f lavfi -i "ddagrab=output_idx=0:framerate=60,hwdownload,format=bgra" -c:v libx264 -preset ultrafast -crf 14 -t 20 build\trailer\footage\take.mkv
```

`gdigrab` (`-f gdigrab -framerate 60 -i title="<exact window title>"`) grabs one window, but it is CPU-bound and drops
frames at 1080p60. Use OBS when possible.

### 3d. Smooth scripted camera paths with `CameraPath` (seen in a client 2026-12-13)

`client/dev/CameraPath` (in `ascension-combat`, beside `GalleryShots`, merged into main) flies the shots marked **P** in `treatment.md`: the camera follows key frames on a smooth curve, the same every
take, and OBS starts and stops around it, so nobody needs to be at the mouse. It is dormant unless `camera-path.txt` is
in the game directory (deleted on start, so it arms one run).

1. Copy `run/server/runes-test` to `run/client/saves/gallery-world` (as for 3b), and have OBS open (section 2).
2. Write the plan in `run/client/camera-plan.txt` (an example: `tools/trailer/camera-proof-plan.txt`).
3. Create an empty `run/client/camera-path.txt`, then `./gradlew runDevClient`.

The plan, one command a line, `#` for comments:

| Line | What it does |
|---|---|
| any `GalleryShots` line | `size`, `fov`, `dist`, `hide`/`show`, `cmd`, `tp`, `ground`, `wait` (ticks), `shot`, `view`, `quit`: set the scene |
| `world NAME` | open this save instead of `gallery-world` |
| `key T DIM X Y Z YAW PITCH [FOV]` | a key frame T seconds into a path. **X Y Z is the camera's eye**, not the feet a `tp` line names (a floor whose top is y -9 wants about -7.4 for head height). A run of key lines is one path; a key in another dimension starts a new one |
| `ready [TICKS]` | teleport to the first key of the next path, take its FOV, and wait TICKS (default 200) for the chunks |
| `probe X Y Z` | log the free distance from an eye point along each axis and the nearest block: map a room before writing keys |
| `heights X1 Z1 X2 Z2 STEP` | log a grid of surface heights from the loaded chunks (`-` where none is loaded): lay a path over open ground |
| `at T cmd TEXT` / `at T emerge X Y Z` | between a path's keys: run a command, or raise a Warden, T seconds in (the ring lights mid-crane, the storm starts) |
| `follow NAME [look]` | the next path's keys are offsets from a player or custom-named entity; `look` adds yaw and pitch to the angles facing it |
| `watch NAME` | the next path's keys stay put and the camera turns to keep NAME centred; the done line says how close it came |
| `emerge X Y Z` | a Warden spawned as a shrieker spawns one, so it plays its rise (single player) |
| `server HOST[:PORT]` | join a server instead of opening a world; `cmd` lines are sent as the player's own commands (needs operator) |
| `fps N`, `vsync on\|off` | the frame limit (260 is unlimited) and vsync for this run |
| `ease` | the next path starts and ends at rest (without it, two keys make a steady straight move) |
| `rec start` | OBS starts recording; the plan waits until OBS reports it has |
| `rec stop [NAME]` | OBS stops; with NAME the file is copied to `run/client/camera-takes/NAME.mkv` |

```
cmd gamemode spectator
cmd time set 6000
vsync off                     # see "Why it is smooth" below
fps 260
ready 200
rec start
wait 20                       # a second of stillness to cut from
ease
key 0  ascension_worlds:moon -168.0 -6.5 -245   0  -6 70
key 5  ascension_worlds:moon -168.0 -6.3 -237   0   0 70
key 10 ascension_worlds:moon -168.0 -5.5 -229   0  12 70
wait 20
rec stop s16-archive-dolly
vsync on
fps 120
quit
```

How the curve behaves: Catmull-Rom through every key, timed by the keys' own seconds (uneven gaps are fine). A key
repeated at two times holds the camera still, easing in and out. Yaw takes the short way between keys, so a turn of
more than 180 degrees needs a key on the way. A key without a FOV keeps the one before; the last FOV of a path is held
until the next path or a `fov` line. The FOV is set exactly (FOV effects do not change it).

Why it is smooth: the camera is placed **every rendered frame** (NeoForge's `RenderFrameEvent.Pre`, after the ticks
and the mouse, just before drawing), position, rotation and the previous-frame copies of both on the local spectator,
so the renderer has nothing left to interpolate. A spectator's movement belongs to the client, so no server teleport
and no mixin is needed; the server follows the ordinary movement packets. Time is real time, so the speed is right
whatever the frame rate. Each path ends with a log line such as
`[camera] path from line 14 done: 601 frames in 10.00 s (60.0 fps), longest frame 17.4 ms`; a long frame there is a
hitch to look for in the take (usually chunks loading: fly the plan once without `rec` first so the chunks exist).

**Film with `vsync off` and `fps 260`.** OBS takes a frame every 1/60 s and keeps the game's latest; the camera's pose is
the moment that frame was drawn, so the older the frames can be, the less even the steps. On this laptop's 144 Hz screen
with vsync on and a 120 limit the game drew about 118 fps, and the change from one OBS frame to the next swung by up to
±50 percent; with vsync off and no limit it drew about 340 fps and the swing fell to about ±13 percent (the same path
recorded both ways, 2026-12-13: step spread 0.29 against 0.09, frames off by more than 30 percent 107 of 351 against 0).
Tearing is not a concern: OBS's game capture takes whole frames.

**Keeping out of walls.** Before a path flies, its curve is walked every 20 ms against the blocks around it and the
closest approach is logged: `[camera] clearance: closest at 7.60 s, 1.83 blocks from ascension_worlds:inscribed_gatestone
at -169 -4 -233, the whole path keeps 1.5 blocks` (a WARNING when under 1.5). While it flies, every frame whose eye is inside a
solid block is logged with the block and position, and the done line ends `no frame inside a block` or counts them. Map a
space first with `probe` lines (one launch, no recording), then write keys at least 1.5 blocks from everything.

Why OBS is called from the game and not from Python: the plan has to know when the recording has really begun, so the
move is all on the take and starts at the same moment every time. Asking OBS directly (its WebSocket, port 4455, the
password in `%APPDATA%\obs-studio\trailer-ws.txt`, the same as `obs_record.py`; JDK classes only, no new dependency)
gives that answer in one process. Printing markers for a Python script to act on would need a second program tailing
the log and could not hold the camera until OBS is ready. The markers are printed anyway (`[camera] rec start`, `[camera]
rec stop NAME`), and if OBS cannot be reached the plan says so and flies on, so hand-started recording still works.

**The proof (2026-12-13, `tools/trailer/camera-proof-plan.txt`):** the first take put the eye at standing height (the keys
were feet then, at -10, a block under the floor) and flew into the dais; the keys now name the eye, the corridor was mapped
with probes (floor top -9, ceiling about -2, pillar faces x -171, east wall -165, the orrery at -169 -8 -224) and the path
runs down its middle at x -168, eye 2.5 blocks above the floor, rising into the room and stopping five blocks short of the
orrery. Take: `run/client/camera-takes/proof-archive-dolly.mkv` (OBS's original in `E:\Recordings`), 12.3 s, 738 frames
at 1920x1080 60 fps, the move on frames 71 to 663; in game 3,425 frames in 10.00 s (342 fps), longest frame 42.2 ms,
closest approach 1.83 blocks, no frame inside a block, no repeated frame in the move. OBS handshake, start and stop all
worked from the game.

## 4. Assemble

An edit list is JSON: the shots in order, each a `card`, a `still` or a recorded `clip`, with its length, its
transition from the shot before, an optional caption, and the soundtrack. The full format is at the top of
`tools/trailer/assemble.py`. Paths are relative to the repository root.

```powershell
python tools/trailer/assemble.py tools/trailer/proof.json
```

- Each shot is rendered once into `build/trailer/segments/` and cached by its settings, so changing one shot
  re-renders only that shot. Then all are joined in one pass.
- `"clip": "build/trailer/footage/s16-archive-dolly.mkv", "start": 4.2, "seconds": 2` uses 2 s of a take from 4.2 s.
  `"speed": 0.5` slows it (60 fps footage slowed to half shows 30 distinct frames a second; record slow-motion shots
  slowly instead where possible).
- **Cutting to the song:** set `"bpm"` and give shots `"beats": 4` instead of seconds; use `"transition": "cut"` on
  the beat. Cross-fades overlap, so a faded shot needs `"extra": <fade seconds>`.
- `"letterbox": true` adds 2.39:1 bars.
- `"voice"` plus `"voice_start"` lays a voice and ducks the music under it.
- `--nvenc` for quick drafts (falls back to fast x264 here, see section 1).

**The animatic** (`tools/trailer/animatic.json`, built: `build/trailer/animatic.mp4`, 52 s) is the treatment's beats
timed with the 16 CurseForge gallery stills, story cards and the placeholder pad. It looks like a slideshow because it
is made of stills: it is for checking order and the text lines, nothing more. The trailer itself is made of clips.

**DaVinci Resolve** (optional) is for the last 10 percent by eye: a colour grade, frame-exact trims, a speed ramp.
Hand it the recorded takes, or the assembled mp4 to grade. Our scripts stay the source of the cut so it can be rebuilt.

## 5. Export

The final settings are what `assemble.py` writes without `--nvenc`:

| | |
|---|---|
| Video | H.264 High, 1920x1080, 60 fps, yuv420p, x264 preset slow, CRF 16, keyframe every 0.5 s, `+faststart` |
| Audio | AAC 320 kb/s, 48 kHz stereo, loudness-normalised to **-14 LUFS**, true peak -1.5 dBTP |
| Thumbnail | 1280x720 JPEG (YouTube's size; keep it under 2 MB), from a chosen frame: `"thumbnail": {"frame": ...}` or `{"at": seconds}` |

For a thumbnail on its own:

```powershell
python tools/trailer/title_card.py thumb --frame build/gallery/02-earth-from-orbit.jpg --out build/trailer/thumbnail.jpg
```

Check the result:

```powershell
ffprobe -v error -show_entries stream=codec_name,width,height,r_frame_rate -show_entries format=duration build/trailer/proof.mp4
```

## 6. The proof (built 2026-12-13)

`python tools/trailer/drone.py --seconds 11 --out build/trailer/audio/drone.wav`, then
`python tools/trailer/assemble.py tools/trailer/proof.json`:

- `build/trailer/proof.mp4`: **10.00 s, 1920x1080, 60 fps, H.264 + AAC 48 kHz stereo, 10.2 MB, measured -13.1 LUFS**
  (single-pass normalising on a 10 s clip lands within a dB of -14; fine for a trailer). A 4 s animated title card
  (our drawn planet limb, fading in, slow push), then two in-game frames from the gallery (Earth from orbit, the
  Archive corridor) with slow push-ins, captions fading in and out, cross-fades, the placeholder pad fading in and out.
  Built in 33 s.
- `build/trailer/proof-thumbnail.jpg`: 1280x720.
- Frames pulled from it were checked by eye (title, caption fade, the Archive); motion and sound were not, and need a
  watch by Sanchit.

## 7. Order of work

1. Sanchit: the song (WAV, its tempo), the decisions in `treatment.md`.
2. Sanchit says the shared instance is free; OBS set up (section 2).
3. Prove the camera-path tool in a client (3d, built), then use it for the shots marked P.
4. The shoot: shots by place, not by order (all Moon shots in one sitting, and so on), several takes each.
5. Claude writes `tools/trailer/trailer.json` from the takes, cut to the song's beats; drafts with `--nvenc`.
6. Sanchit watches; changes go back into the edit list; repeat.
7. Final export, thumbnail, Sanchit uploads.
