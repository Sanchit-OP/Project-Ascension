# ADR-0037: Our own start screens, from the first window to the pause menu, always with a way back

- **Status:** Accepted (Sanchit picked First Light and asked for a fallback, 2026-12-23)
- **Date:** 2026-12-23

## Context

From double-clicking the game to standing in the world, a player saw NeoForge's and Minecraft's screens. About 30 of the
first 40 seconds are NeoForge's first window alone, before any normal mod exists. FML lets a jar replace that window
(`earlyWindowProvider` in `config/fml.toml`), but it catches no error from it: a mistake of ours there would stop the game
from starting. `docs/technical/start-screens.md` has what was read and what was seen.

## Decision

**1. Two modules, one picture.** `ascension_firstwindow` is an early service jar that opens the first window.
`ascension_startscreens` is a normal client-only mod with the second part of loading, the title, the world list and the
pause menu. The two live in different module layers and cannot share classes, so the sky painter's source is kept once, in
the first, and the build copies it into the second under its own package name. They meet by one class name
(`FirstWindowBridge`) and plain Java types. Each works without the other. Neither depends on `core` or on any other mod.

**2. A guard first, the art behind it.** What FML talks to (`FirstWindowProvider`) owns no graphics and catches everything:

| What fails | What takes over |
|---|---|
| Starting, or drawing before Minecraft starts | NeoForge's own window |
| NeoForge's window as well | Minecraft's plain window |
| Drawing after Minecraft took the window over | Our drawing stops; Minecraft's own loading screen shows the rest |
| The process dies while our window opens (a graphics driver) | A note on disk makes the next launch use NeoForge's window, the one after tries ours again, and two in a row keep ours off until the jar changes |
| One of our screens, while drawing | Minecraft's own screens until the game is restarted |

`-Dascension.firstwindow.break=<point>` breaks it on purpose, and `tools/start_screens/prove_first_window.py` plays every
case in a real client.

**3. Our screens extend Minecraft's** (`TitleScreen`, `SelectWorldScreen`, `PauseScreen`) and are swapped in as they open
(`ScreenEvent.Opening`, last in line, only for Minecraft's exact classes). Minecraft makes its buttons and we redraw them, so
every action, warning and question stays its own. A widget we do not know goes to a row called "From other mods". No mixin, no
access transformer.

**4. Loading moves by what really happened.** FML gives no overall number in the first part, so the light follows its real
milestones, at the pace of this computer's last launch, slows down before a milestone that is late, and never goes back.
The second part follows Minecraft's own number.

**5. The worlds are data** (`assets/ascension_startscreens/worlds.json`: dimension, name, two pictures, in the order of the
road). A new planet is one line and two pictures.

**6. One switch,** `ourScreens` in `ascension_startscreens-client.toml`, also a button in Options and in the mod list. The
first window reads the same line by itself, so it follows at the next start.

**7. Mojang's rules:** the copyright line and its credits link, Realms, the version line and "not an official Minecraft
product" are always on the title.

## Consequences

- Without `ascension_firstwindow` in `mods/` but with our name in `fml.toml`, FML opens Minecraft's plain window, not
  NeoForge's: our guard is in the missing jar. The game still starts.
- The painter leaves Minecraft's OpenGL state as it found it (`GlState`); a new state it touches must be added there.
- A server needs neither jar; `tools/build-server-pack.py` leaves both out, by what the jars themselves say.
- Graphics memory for the menus is given back when a world opens.
