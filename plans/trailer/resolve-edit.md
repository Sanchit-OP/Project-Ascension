# The trailer in DaVinci Resolve

Cut 1 (ffmpeg only) was flat: slideshow cuts, captions that read like slides, no effects, and an ending that went back to
the Moon. Cut 2 follows Sanchit's story (2026-12-14) and has every effect baked into its shots, so Resolve needs no setup:
import, look, export. Resolve is there for hand-tweaks and the 4K export.

## Build it

```
python tools/trailer/resolve_timeline.py
```

Writes `build/trailer/resolve/` (`shots/`, `titles/`, `media/ascension-trailer.wav`, `trailer.fcpxml`) and
`build/trailer/trailer-cut2.mp4`, the same cut rendered straight away, to watch before opening Resolve. Change the cut in
the `SHOTS` and `TITLES` lists at the top of the script; a rerun only re-renders the shots that changed.

Baked into the shots: the colour look and vignette per kind of shot, the 2.39 letterbox, slow pushes and crop-ins, a white
flash on each of the song's hits, a shake as the Warden rises, a speed ramp on the lift-off, slow motion (frame-blended)
as the Dragon passes. No game audio: OBS recorded Minecraft's own music, which we cannot publish.

## The cut (70.3 s)

The song plays from 0 to bar 24 (52.11 s), then jumps to bar 91 (196.75 s), a hit, and runs to its end.

| Cut time | Song | Shots | Title |
|---|---|---|---|
| 0:00 | quiet | the spyglass on the Moon; a dead portal; the gate, dead | EVERY PORTAL IS DEAD. |
| 0:08.9 | the lift | the Warden rises | THE KEY SLEEPS BELOW. |
| 0:13 | | the gate lights; the mark | |
| 0:17.6 | the band | the ship built, lift-off, climb, space | BUILD YOUR WAY UP. |
| 0:34.8 | after the dip | the Moon, gate, storm, the Archive, the Nether, the belt, the Dragon | NO AIR. |
| 0:52.1 | the jump's hit | the axe; the Golem; the ship overhead, dimmed under their lines | 26 LEGENDARY ITEMS / NEW BOSSES AND MOBS / FULL PHYSICS |
| 0:58.8 | the quiet | black | MANY MORE COMING SOON. / ALPHA OUT FOR TESTING. |
| 1:03.6 | the last hit | the name, over space | PROJECT ASCENSION |

## In Resolve

1. **New Project.** Gear icon (bottom right) > Master Settings: Timeline resolution **3840 x 2160 Ultra HD**,
   Timeline frame rate **60**, Playback frame rate **60**. Save.
2. **File > Import > Timeline...**, choose `build/trailer/resolve/trailer.fcpxml`. Leave the boxes as they are, OK.
   Everything lands in place: shots on V1, titles on V2, the song on A1, markers on the hits.
3. If a title shows as a **black box**: in the Media Pool select the title clips, right-click > Clip Attributes >
   Video > Alpha mode > **Straight**.
4. **Deliver page** (rocket icon, bottom right) > **YouTube** preset > Resolution 3840 x 2160, Frame rate 60, Format MP4,
   Codec H.264, Encoder **NVIDIA** if listed, Quality **Restrict to 80000 Kb/s**, Audio AAC 320. Add to Render Queue >
   Render All. A 4K upload gets YouTube's better encoder, so even 1080p footage looks sharper.

Tweaking is optional: drag a cut, change a title's timing, nudge a colour on the Color page.

## Open

- **4K with shaders**: a re-shoot only if a test shows it is worth it; the camera paths replay the shots exactly.
- **Sound effects** (the Warden, thrusters, the Dragon) went with the game audio. A re-record with Minecraft's music off
  would bring them back.
- **The song's licence**: Suno gives commercial rights only on a paid plan; YouTube may flag it otherwise.
- **The ship** is creative-built (creative thrusters, the throttle set by command).
