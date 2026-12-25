# The HUD

Status: **design and mockups, 2026-10-18; nothing built.** Branch `combat-hud`.
Brief: [`plans/session-prompts/6-hud-overhaul.md`](../../plans/session-prompts/6-hud-overhaul.md).
Decision: [ADR-0024](../decisions/0024-the-hud-is-its-own-module.md), `ascension-hud` is a Tier 1
module depending only on `core`; other modules contribute elements through a contract in `core`.
Mockups: [`design/hud/`](../../design/hud/), made by `tools/render-hud-mockups.py` (seeded, our own
colours, glyphs and stand-in font from the rune art kit).

## 1. What is decided

- Who owns it: `ascension-hud` owns layout, theme, frame, config (Sanchit, 2026-10-18).
- It ships the vanilla-only elements (health, food, level); other modules register theirs.
- One client config switch gives vanilla's HUD back.

## 2. Still open (Sanchit decides)

- Does the stat block retire `CharacterSheetScreen` (V)? The block is now deliberately simple, so
  recommendation: **keep the sheet** for sources and names, reached from the block or key V.
- Which runes' state is shown, and does a full stack make a sound? Recommendation: show only what the
  equipped page makes live; a soft tick on a stack topping out, off by default.
- Does food stay visible? Recommendation: keep, as a short bar, not ten icons.
- Default positions, and what a pack author may switch off. Recommendation: every element has its own
  on/off, anchor and opacity in the client config.

## 3. Research

Sources were thin on the web (searches turned up engine forums and mod pages, not UX write-ups), so
this leans on the games and mods themselves.

- **League of Legends:** the stat column is the model Sanchit named: icon plus number, colour by stat,
  full detail on hover. Its target frame lists health, resource, AD, AP, armor, MR, attack speed,
  haste, crit and move speed ([wiki](https://wiki.leagueoflegends.com/en-us/Target_Frame)).
- **Overflowing Bars (Minecraft):** stacks extra health into layers with one highlight colour and a
  counter, instead of more rows; adds an armour-toughness bar
  ([moddex](https://moddex.gg/mod/overflowing-bars)). Right idea (one row), but layers hide the
  magnitude; we prefer one bar with ticks.
- **Absorption in HUD mods:** eXc BetterInfo gives it its own row; Njol's HUD draws it in or behind
  the bar with a cap on stacked bars ([moddex](https://moddex.gg/mod/njols-hud)). We draw it as a gold
  strip on the bar's top half.
- **AppleSkin-style food:** a saturation outline and a held-food preview. Worth a later increment,
  not a first one.
- **Health-scale plugins** render a fixed number of hearts regardless of real health
  ([Modrinth](https://modrinth.com/mod/healthscale)). Fine for servers, wrong for us: it hides how
  much health a player has.
- **Diablo globes, Souls bars, Hades, Terraria, Path of Exile:** the habits worth borrowing, from
  general knowledge and not checked against sources here: a bar that **grows in length** with the
  maximum (Souls), a **pale "lost" trail** that drains after a hit, flashing at low health, and
  showing resources as shapes before numbers.

**What we add:** a trail, ticks per 100 HP, absorption strip, one oxygen gauge with two sources,
rune chips, a stat column with buff and debuff colours, a damage-reduction readout.
**What we should add (later):** food preview, a held-key expand, a low-health edge pulse.
**What we leave alone:** the hotbar and the boss bar (Cataclysm draws its own), Jade, JEI.

## 4. The proposed layout (v2, after Sanchit's notes of 2026-10-18)

Sanchit's direction: **premium, smooth, not pixel art; no bars for oxygen; a League-style stat block
just left of the hotbar, simple and with no detail.** Sizes below are GUI units.

| Element | Proposal |
|---|---|
| **Stat block** | Two columns of three, icon plus number only, in a glass panel bottom-aligned just **left of the hotbar** (League's block). Offence left (Attack Damage, Attack Speed, Omnivamp), defence right (Armor, Magic Resist, Move Speed, shown as a boot). A buff turns the number green, a debuff red. No names, no expanded view, no key to hold. Details live in the tooltip and the character sheet. |
| **Health** | One smooth bar above the hotbar, a subtle tick every 100 HP, numbers above its left end. **Green is health now, always, even when low.** After it, left to right: **white = shield**, **grey = health about to regenerate** (shown only when known, e.g. a Regeneration effect's remaining heals), **red = health just lost**, fading out. `+N` labels above the right end. Same bar from 20 to 1,000. |
| **Level** | A round badge on the bar's left end; its ring is the XP progress. Always visible (levels are spent). |
| **Hunger** | A round badge at the bar's right end, mirroring the level badge. Its ring is the food level; it glows green at 18+ (natural regeneration allowed) and reddens when low, so a player sees at a glance why they are or are not healing. |
| **Oxygen** | **No bar.** A large **O₂** emblem rises above the hotbar only as air runs low: the outer ring is the lungs, an inner amber ring is the tank. It reddens and glows as it empties, shows seconds beneath only when low, and the screen edge reddens. In fine air in space it is a small quiet badge. Pressurising and share-air are marks on the emblem. |
| **Runes** | Round glass discs right of the hotbar, the orrery's glyphs and path colours. Live = bright with a glow; idle = dim. Stacks are a number badge, a charge is a ring that fills, a cooldown is a sweep. |
| **Armor, Magic Resist numbers** | In the stat block. Vanilla's armour icons are hidden. |
| **Unspent skill points, item abilities, status effects, boss bar** | Not in the mockups yet; moved only if they collide. |

**How we get "premium" in Minecraft** (decided in principle, to prove in a client): no mod is
needed. Panels, rings, icons and glows are **high-resolution textures drawn smoothly** by our seeded
generator (rounded 9-slice panels, ring and glow sprites, vector icons) and shown with linear
filtering; the text uses a **bundled open-licence TTF** through Minecraft's own font system, so it is
smooth rather than blocky; round gauges are drawn by a small number of textured fans or a shader,
and the shader route is tested with Iris first. A helper mod would break ADR-0003 (Tier 1 takes no
third-party dependency), so if one proves necessary it goes in a Tier 2 compat jar, optional.
**Risk to check early:** the orrery and skill-tree screens are pixel-styled; the HUD will be smooth,
so the two should be put side by side and Sanchit asked if the screens follow later.

## 5. Mockups (v2)

`design/hud/`, made by `tools/render-hud-mockups.py` (vector, drawn at 3x, stand-in font):
`calm-scale3`, `fight-scale3` (low health, absorption, buffed stats, three runes), `vacuum-scale3`
(O₂ critical, screen edge red), `vacuum-mid-scale3` (O₂ at 42%), `vacuum-ok-scale3` (the quiet
badge), `fight-scale2` / `fight-scale4`. Known gaps: the rune glyphs are still the pixel art
smoothed up, so they should be redrawn as vector; the real font is not chosen; skill points, status
effects and share-air are not drawn.

## 6. Build status

Built and seen in a client (2026-10-18), each photographed at GUI scales 2 to 4:

1. **Shell:** the contract in `core` (`HudElement`, `HudAnchor`, `HudRegistry`, `HudTheme`, `HudIcon`),
   the `ascension-hud` module, a layout (`HudLayout`, 8 tests) and a client config (`enabled`, `opacity`).
2. **Health row** (hud): level badge, health bar (green now, white shield, grey regeneration, red just
   lost), hunger badge. Vanilla hearts, armour, food and XP are hidden while the HUD is on.
3. **Stat block** (combat): two columns, icon and number, left of the hotbar. Move Speed ignores the
   sprint boost; Attack Speed reads against the bare hand (1.00); a number turns green or red for three
   seconds after a buff or debuff.
4. **Oxygen emblem** (atmosphere): a big O2 that rises as air runs low, amber then red with the screen
   edge reddening; a quiet badge in good air. Atmosphere's plain bar remains as the fallback when no
   HUD host is installed.
5. **Rune chips** (combat): a round chip for each equipped rune with running state, right of the
   hotbar; delta-synced (`RuneHudSyncPayload`, sent only when the list changes, only to the owner).
   Stacks and charges fill a ring and carry a number; a cooldown refills its ring; a window drains it.
6. **Skill points note** (combat): gold, above the health row, only while points are unspent.

7. **Lungs and tank** on the oxygen emblem (atmosphere): the outer ring is the lungs, an inner amber ring
   is the tank, once the player carries one (`OxygenSyncPayload` now carries the lungs' share).
8. **Config** (`config/ascension_hud-client.toml`): `enabled`, `opacity`, `scale` (0.6 to 1.6) and
   `hiddenElements` (a list of element ids). Hiding the health row gives vanilla's hearts back.
9. **Smooth rune glyphs** for the chips (`tools/generate-hud-rune-glyphs.py`), tinted by path.
10. **The pilot's chart** (worlds, 2026-12-15; `SpaceChartElement`, id `ascension_worlds:space_chart`): top right, only in the space
    dimension. A small radar with the player at the centre and the way they look at the top: a dot in each world's colour at its bearing,
    the nearest world named with the distance to its approach shell (where a ship comes down to it), a faint ring round that shell, a north
    mark, and a rim that zooms as the nearest world nears (`SpaceChartMath`, 10 tests). A world beyond the rim is drawn on it, dimmer. It
    needs **no packet and no `core` contract**: the planets are a synced registry, so the client already has every world's place and colour; the
    element copies them into plain arrays when the player arrives in space and drops them on leaving or logging out. With a status effect
    showing it steps below vanilla's icons. Hide it with `hiddenElements`. **Seen in a client 2026-12-15** (screenshots toward the Moon, near it,
    away from it, toward the End, with effects, and on Earth where it is absent). Not built: a key to show it larger, and ship heading in
    place of the player's look (a ship's own heading would need Sable).

**Left alone on purpose, with reasons** (until 2026-12-24, see section 8)**:** the **hotbar** (it is the player's inventory strip and other mods
hook it), the **boss bar** (Cataclysm and FTB draw their own at the top centre, clear of everything here),
**status effects** (vanilla's top-right, clear of everything here) and **item abilities** (they already show
their cooldown on the item itself, `AbilityCooldownDecorator`). Revisit if they collide in play.

**Not yet:** position offsets per element (only global scale and per-element hiding); a dedicated-server check
with **two players** (the server boots and registers the packet, but a second client has not been used); a
relog check by script; the frame-cost reading in `performance-log.md` (needs Spark with the HUD on and off);
smooth glyphs for runes that have no state to show (they have no chip).

## 7. How it is checked

Dormant dev scripts photograph the real HUD without a person playing. Each is armed by an empty file
in `run/client/` and deletes it when it starts, then opens the `runes-test` world, sets states on the
server, photographs at several GUI scales, and quits:

| Trigger file | Script | Photographs |
|---|---|---|
| `hud-screenshots.txt` | `ascension-hud`'s `HudScreenshots` | health row and oxygen emblem |
| `rune-hud-screenshots.txt` | combat's `RuneHudScreenshots` | rune chips |
| `space-chart-screenshots.txt` | worlds' `SpaceChartScreenshots` | the pilot's chart in space (opens the world `chart-test`: copy any world to `run/client/saves/chart-test`) |

Launch with `./gradlew :modules:hud:runClient` (it also loads combat, atmosphere and worlds; `-PhudOnly` runs
the HUD with nothing but core). Pictures land in `run/client/screenshots/hud-*.png`. Only one of the
two scripts should be armed at a time.

## 8. The smooth HUD (2026-12-24): two looks, a setting

Sanchit: the bars look "like a 1900s game" beside the new pages and weapons. So everything a player sees while playing is drawn again as one
piece, for the pixels of the screen it is on. Two looks are built, **forged** (steel, worn brass, a little light in it) and **clean** (thin lines, dark
glass, much air). **Players choose on the mod's settings page (Mods, Ascension HUD, Config) or with
`look` in `config/ascension_hud-client.toml`; what they get without choosing is one line, `HudLook.DEFAULT`** (forged: Sanchit's
pick, 2026-12-25). The first start writes it into the file, so a pick made after a release reaches only new players. Both sheets together are 7 MB in the jar, clean alone 3 MB; only the sheet of the look and GUI
scale in use is in memory. The old drawing is still there as the **plain** one, for a sheet that cannot be read. In a dev client `/hudlab forged`,
`clean` and `plain` try a look on, and `/hudstate` puts runes, an owed blow, resting actives and so on the screen without a fight.

**What it covers.** The health row, the stat block, runes, the ultimate, skill points (now a star, a number and a key), oxygen, the chart; and four
things that were vanilla's: the **hotbar** (same slots in the same places, so what other mods hang on it still fits), the **name of the item** in hand,
the **status effects** (same grid in the same corner, now with a ring that shows the time left) and the **bosses' bars**. This replaces the "left alone on
purpose" of section 6. What a thing means and where it stands has not changed: green is health even when it is low, white is the shield, grey is
what regeneration will bring, red is what a blow took, and it flashes as it lands.

**Four things that had no place of their own before.**

- **A mount** (`ascension_hud:mount`, `MountElement`): its health in a slim copper bar over the health row, with its number, and under it the thread that
  fills while the jump key is held, white at its best. Vanilla's hearts and jump bar are gone while it draws, so the level and the hotbar stay in sight.
- **The world you look at in space** (`ascension_worlds:space_names`): name and distance beside it, in the HUD's own letters. It belongs to the view and
  not to a row (`HudAnchor.SCREEN`) and takes no room: it stands under the world, over it where the HUD is in the way, never on the crosshair (`SpaceView.nameTop`).
- **The actives of what you wear** (`ascension_combat:abilities`): Gargoyle Stoneplate, Rocketbelt and Zonia's Hourglass, a ring each, with the key while
  it is ready and the seconds while it rests. Nothing showed that before. Signs by `tools/hud_looks/abilities.py`. The bow's stays on its slot.
- **Runes** stand in two rows where one would run off the screen.

**Little health left.** Below three tenths of the bar (what Not Yet owes counts as gone) a red light breathes slowly round the bar and in its empty part, and the
figure turns to red. The bar itself stays green, as decided.

**Nothing lies on anything else.** What stands beside the hotbar goes a row up when it does not fit. `HudLayoutTest` puts everything on the screen at
once, at 1920x1080 and 2560x1440 with GUI scale 2, 3 and 4 and an off hand on either side, and fails if two things meet, if one leaves the screen or if one
covers the crosshair. The host tells vanilla how high its stack is (`Gui.leftHeight`), so the line of words over the hotbar goes above it.
**F1 hides all of it.** NeoForge sends `RenderGuiLayerEvent.Pre` for vanilla's layers with the HUD hidden too and leaves them out only after that, so whatever draws in that event has to ask
`options.hideGui` itself, and so does every layer of our own (`RegisterGuiLayersEvent`, `RenderGuiEvent`). The Moon's dust storm stays: it is weather.
**The chat** is lifted over the health row and what is stacked on it, but only where its lines are long enough to reach them (GUI scale 3 and 4 at 1080p; at 2 it
stays in vanilla's place). The air ring is drawn over it and hides a few letters of a long line, but the chat stays
above the seconds of air under the ring. At GUI scale 4 (1080p) the skill points and seven lines of chat
bring its dark ground up to the crosshair. Seen in a dev client in both looks and the plain drawing. An opened chat stays in vanilla's place, because clicks on its words are looked
for there.

**Seen in a dev client on 2026-12-25**, both looks: calm, a fight on snow (Film off and on), the Nether, an owed blow, little health, on a horse, space with nine seconds
of air, GUI scales 2, 3 and 4, and with the HUD switched off (all of vanilla's is back, with the plain air gauge and the plain name in space). In a fight it takes
0.27 ms a frame, the plain drawing 0.58. Not seen: a camel's rest, the second page of the settings, a real fight by a person.

**How it is drawn.**

- `tools/hud_looks/` draws every piece and every letter once for each GUI scale (2 to 6) onto one sheet, `textures/gui/hud/<look>_<scale>.png`, with a
  `.json` beside it that says where each piece lies and where on the row things belong. A pixel of the sheet is a pixel of the screen.
  `build.py --into DIR` writes them, `--check` compares, `preview.py` lays the HUD over any picture without starting the game.
- `HudSheets` holds the one sheet in use and reads another in the background when the GUI scale changes. `HudPen` collects all quads and letters and draws
  them in two goes, with other modules' signs and the items between them. Letters are Barlow, from the sheet; a word with a letter it lacks (another
  language) is written in Minecraft's font instead.
- Other modules still know only `core`: `HudTheme` has `write`, `measure`, `sign`, `circle`, `dot` and `smooth()` (all with defaults, so another host need not
  have them). An element that draws everything through the theme says so with `HudElement.themed`, and is then drawn together with the rest.
  `HudItemRests` tells a host that draws the hotbar which items rest (the bows' own cooldowns).
- Vanilla's layers are handed over in `RenderGuiLayerEvent.Pre`, last of all listeners: whoever hides the hotbar hides ours too. `enabled = false` gives all of
  vanilla's HUD back, and the small plain gauges that modules bring themselves (air, the names in space), for `HudRegistry.hostPresent()` is false then.
  A boss bar that another mod draws by itself is left to it.
- Status effects have our own signs, 31 of them (`tools/hud_looks/effects.py`); an effect without one shows its own mod's picture.

