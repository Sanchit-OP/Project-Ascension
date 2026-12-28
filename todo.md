# Todo

Open questions only. **Settled decisions live in [`docs/decisions/`](docs/decisions/)** — check
there before reopening anything. Milestone work in flight lives in [`plans/`](plans/) — currently
[`plans/m3-vertical-slice.md`](plans/m3-vertical-slice.md). **The wave after beta.2 (seven sessions, 2026-12-22):** [`plans/next-wave.md`](plans/next-wave.md). **What must be finished before the alpha
launch (2026-10-19):** [`plans/alpha-checklist.md`](plans/alpha-checklist.md). **Planet 4 (the End): built on branch `planet-4-end` 2026-10-20 (ADR-0028), client run pending: [`docs/technical/planet-4-client-checklist.md`](docs/technical/planet-4-client-checklist.md).** **Planet 4 (the End) session prompt:**
[`plans/session-prompts/9-planet-4-the-end.md`](plans/session-prompts/9-planet-4-the-end.md); what every planet needs:
[`docs/technical/new-planet-checklist.md`](docs/technical/new-planet-checklist.md).

Last reviewed: 2026-10-06.

---

## Resolved — moved out of this list

See the register or the linked doc for reasoning:

- ~~Define what requires a custom mod~~ → ADR-0002
- ~~Target Minecraft and loader version~~ → ADR-0001
- ~~Planet framework approach~~ → ADR-0004
- ~~v1 scope~~ → ADR-0005
- ~~Whether oxygen is custom or mod-based~~ → ADR-0003 / M1
- ~~Atmosphere API review questions (UI visibility, rescue, `drainMultiplier`, units)~~ →
  settled when the API froze, 2026-09-05; [`atmosphere-api.md`](docs/technical/atmosphere-api.md)
- ~~Optimisation mods at the M2 boundary, and Spark~~ → installed;
  [`optimisation-stack.md`](docs/technical/optimisation-stack.md)
- ~~Is orbit a separate dimension or a high-Y band?~~ → ADR-0010, one shared space dimension
- ~~`ascension-compat-chunky`~~ → built and confirmed live 2026-09-06; pre-generates every planet
  on server start rather than per arrival (see `architecture.md`)
- ~~Does a custom dimension work with Distant Horizons?~~ → yes, with
  `distantGeneratorMode = PRE_EXISTING_ONLY`; see `optimisation-stack.md`
- ~~Where do ancient gateways physically exist?~~ → one portal per planet at a fixed coordinate,
  M3.2 in `plans/m3-vertical-slice.md`
- ~~Moon terrain tuning~~ → crater clipping and mountain pillars fixed and confirmed live;
  [`moon-terrain-tuning.md`](docs/technical/moon-terrain-tuning.md)

## After 1.1.0

- [ ] **Smoke and flames off the drawing thread** (Sanchit, 2026-12-26: "yeah we can try that ... i will tell you when to work on it": **do not start before he says so**). Small clouds of smoke and flame are 13% of
  the drawing thread's work at the base with Create (`docs/technical/performance-log.md`, 2026-12-26). Their movement and the building of their shapes can be prepared on other threads; the orders to the graphics
  card stay on the one thread (OpenGL). At best about 118 to 135 frames a second there: worked out, not measured. How: look first whether a finished mod does it well with Sodium, Iris, Create and Colorwheel (asking
  before any download), else a small client jar with an ADR (ADR-0003, as ADR-0046 did). Try it on a copy of the played world, the same spot and shaders, on and off several times, pictures side by side.
  It stays only if the gain is clear and nothing breaks.
- [ ] **Creatures and chests** (17% of that thread) come after it, if at all: more to gain, more risk, because many mods draw their own.
- [ ] **A team that shares the work cannot finish Spin, Breath or Wings** (found 2026-12-26 on the real server, in its saved files). Every quest before the finale counts for the team, but the finale is an advancement
  (`data/*/advancement/project/spin.json`, `breath.json`, `wings.json`) that wants **one** player to have held all its parts: press, mixer and fan for Spin. There one player had held the press and the fan and another
  the mixer, so it stayed open with everything done. Until then: one player takes each part into the inventory once. The mend: let the parts add up over the team, and give the point to teams that already have
  them all. Say in the quest's text what it wants. Brass, Crude and Skyline ask for one thing only and are fine.
- [ ] **A bow tapped quickly is too strong on bosses** (found 2026-12-26 while answering a question; worked out from the 1.1.0 files, not tried in the game; **not decided**). An arrow carries the whole Attack Damage
  (`PhysicalDamage.applyArrowAttackDamage`) and the whole of Aether Tip and Spellburst, however short the draw, and on a boss every arrow counts (`ArrowsOnBosses`). With the magic set on Earth against the Warden:
  a full draw 89 damage a second, a crossbow with Quick Charge III 126, half a second of drawing 130, a third of a second 198, a fifth 272 (5 blocks far), as much as two knives. Ordinary monsters are spared by
  their half second. The likely mend: let the added damage grow with the draw, as the arrow's own does; the crossbow stays as it is, its bolts are always full.

- [ ] **A liquid or solid burner placed by a schematic never gets hot** (found 2026-12-28 in Sanchit's single player save, Create: Propulsion 1.1.5). The schematic copies the burner without its heat store, so it is loaded
  with a capacity of 0 (`HeatBuffer.Capacity`), burns fuel for ever and gives no heat; breaking it and placing it by hand gives it its 600 back (seen in the save). The likely mend is one tag file in
  `ascension-compat-create`: add `createpropulsion:liquid_burner` and `createpropulsion:solid_burner` to the block tag `create:safe_nbt`, so that Create copies the whole block. Not tried. A ship or a refinery from
  a schematic needs it.

## Still open from milestone planning

- **What is the exact order and identity of the seven mandatory off-world steps?**
  (`planets.md`, `tech-tree.md`.) The Moon covers one; Planet 3 (M3.3) will be the second.
- **How are failed landings handled?** Deliberately deferred to v2 at M2.6 — landing damage
  belongs to whichever module ends up owning ships/landing, not `worlds` (see
  `SpaceMechanics.descendTo`'s javadoc).
- **What ended the gateway civilisation?** The premise is settled (an interplanetary civilisation,
  something happened, the Moon is the lore anchor; `docs/lore/world.md`). The answer itself, and
  how lore reaches the player, are not.

## Outstanding before calling the server multiplayer-ready

- **Two clients has never been tested.** Deferred by Sanchit (2026-10-06) to the alpha release. It is in M1's definition of done
  ([`plans/m1-atmosphere.md`](plans/m1-atmosphere.md)) and still unticked. Oxygen is
  per-player state with per-player sync, and every session so far has had exactly one player.
  Two bars that drain independently is not a thing we have observed.
- **`online-mode=false` on the dev server must not survive onto a real one.** Offline mode
  authenticates nobody — anyone can connect as any username, an operator's included. See
  [`serverpack/README.md`](serverpack/README.md).
- **Share-air rescue is built (2026-10-05) and unverified.** Right-click a player with an oxygen
  tank to fill their lungs from it (`AirSharing`). It only means anything with two players, so it
  is verified by the same two-client session as the item above, not before.

## Design questions, not yet blocking

**Progression:**
- Define mandatory tech families on the critical path versus optional optimisation
- Define late-game planets after the gun unlock step
- Guns currently land at planet 6 of 7 — only one world left to use them in. Move earlier, or
  make planets 7+ substantial?
- Define the repair and gateway lore arc
- Define gun-world identity beyond industrialisation
- Define the exact scope of advanced suit modules

**Combat:**
- Define late-game boss anti-cheese rules in implementable terms
- Which boss pressure types are mandatory across the campaign?
- Should some planet completions use non-boss victory conditions?

**Movement:**
- **Gravity per planet.** Noticed but not designed — excluded from the M2 planet schema on
  purpose (`worlds-api.md`'s "no field lands here until something reads it") and listed as an
  open question in `movement.md`. Natural shape once `gear` exists: the same pattern as
  atmosphere — `worlds` publishes a per-planet multiplier through a `core` contract, `gear`
  reads it and applies the movement effect, and the two never depend on each other directly
  (ADR-0011). Not a blocker for M2 v0.1, which is Earth-gravity Moon and Planet 3 throughout.

**Worldgen:**
- **Curate Earth's modded ore spawns** once Create and whichever other mods actually land add
  their own overworld ores. Mechanism is already proven: `neoforge:remove_features` biome
  modifiers, the mirror image of the `add_features` one that placed Titanium Ore — see
  `docs/technical/datapacks.md`. Deliberately not started now, per Sanchit's call 2026-09-06:
  nothing to remove yet.
- **Real textures.** `ascension-worlds` is done: original art, generated in-house by
  `tools/generate-gateway-art.py` and `tools/generate-moon-materials-art.py`, never copied from
  another mod or pack (Sanchit, 2026-10-06). Combat's items got theirs on 2026-10-07, in League
  likeness, worn armour included (`combat-art.md`), and a held 3D model for Veigo's Blade
  (redone, drawn by combat's own weapon renderer), not yet seen in a client; the Darkin Blade,
  the Black Cleaver and the other swords are next (`plans/combat-art-3d.md`). Still on vanilla
  placeholders:
  atmosphere's oxygen tank, emitter and refill station.

**Systems gaps identified 2026-09-05:**
- **Portal removal had a recipe debt (ADR-0014, 2026-10-06). The Nether half is paid
  (2026-10-11):** Planet 3 is the real Nether, reached by airship, and a fresh world's roofless
  Nether has blaze spawners in its fortresses, nether wart, glowstone (under overhangs and in
  caves, y 32 to 100+), ancient debris, quartz, soul sand and magma, checked headless. **The End
  half is paid on paper (2026-10-20, Planet 4, ADR-0028; unverified in play):** the End is a planet reached by ship, so
  End stone, chorus, purpur, shulker shells, dragon breath, the Dragon egg and the Elytra (End city ships, on the outer
  islands) are all obtainable; Aeronautics' `levitite_blend` and `end_stone_powder` are no longer blocked. Our own recipes
  were never in debt: the gateway keystone uses Deep Dark materials (`gateway-portal-design.md`).
  Still to watch: any later recipe that reaches for End items, or puts a Nether item on the road
  before Planet 3 (eyes of ender need blaze powder).
- **The late-joiner gap.** "Joins at the team's current tier" collides with "unique planetary
  resources gate progression" — they get the dimension unlocked and no gear to survive it.
  Needs a catch-up mechanism, not just a permission flag.
- **Fallback ship experience without Sable** — created by ADR-0006. What do players who do not
  install the optional physics jar actually get?

## Pack-level polish

- **(Fixed 2026-12-24, on `claude/relaxed-hopper-69cf69`, not in either beta.) The client kept a world when you left it with a ship in sight,** about 80 MB each time, because
  Create Aeronautics 1.3.2 keeps every ship it has drawn until the ship is marked removed. `ShipsLeftBehind` in `ascension-compat-sable` now marks them when the client drops the world
  (Sanchit's pick). Ships left behind stay, are drawn and fly, on a dedicated server too. Aeronautics has not been told: a report to them would be Sanchit's to send.
- **On a dedicated server the client keeps every world it leaves (found 2026-12-24; Distant Horizons', not fixed, waits for Sanchit).** With or without a ship, about 20 MB a trip, also
  after quitting to the title screen; single-player does not have it. Distant Horizons 2.4.5-b uses the world itself as the key of a map it never clears (`ClientOnlySaveStructure`), and old
  requests to the server for far terrain wait in its queue. Both betas have it. Numbers: `docs/technical/performance-log.md`, 2026-12-24. The choices:
  - A newer Distant Horizons is ruled out (Sanchit, 2026-12-24: he keeps 2.4.5, because land looked broken far away with the newer one).
  - **A small teardown in `ascension-compat-distanthorizons`:** take a world out of that map when the client drops it. It has to reach into a private field, so it can break with any
    update of theirs, and it does not cover the waiting requests.
  - **Report it to Distant Horizons** and leave it until they fix it: a restart of the game clears it.

- **Distant Horizons 2.4.5 stays (Sanchit, 2026-12-24), measured.** A new world loads for about seven and a half minutes at half of plain Minecraft's frames; after that the pack is level with plain, Film on or off, and it
  remembers: a second start is finished within a minute and a half. Without it the pack has twice plain's frames, and no far land. Numbers: `docs/technical/performance-log.md`, 2026-12-24. Open:
  - **The freezes** have not come back since the laptop was restarted without Overwolf, Wallpaper Engine, Discord and Steam. Next: Sanchit starts them one at a time while the same scenes run.
  - **The near sea is a paler patch in the far sea with Film,** seen from above (our shader's side).
  - **The Moon's land ends in a cut edge about 900 blocks away,** where no land has been made. Making more of it in advance, or something to hide the edge, is not decided.
  - Not measured: distances 8 and 16 with it, a well-travelled world, ZGC while a new world loads.
- **Frame rate, next** (2026-12-24): the End loses a millisecond a frame to plain and nobody knows to what; shaders against Complementary; take the other mods out in halves without Distant Horizons.

- **Remove FTB Chunks in the next version** (Sanchit, 2026-12-22: two map mods, one had to go; Xaero's stays). **Prepared 2026-12-24 on `claude/no-ftb-chunks`,
  not merged and not seen in a game.** What it takes with it, and what was checked: `docs/technical/pack-extras.md`, "Removed 2026-12-24: FTB Chunks". Left:
  - One dedicated server start on a copy of a beta.2 world with a party, a claim and a kept chunk, and one client joining it (the list is in that section).
  - With the release: tell players before they update (the text is in the changelog), set the version, and take the jar out of the Ascension Dev instance (Sanchit).
- **First-launch defaults for players.** The dev build seeds `options.txt` via
  `seedDevGameOptions`, but that only covers our run directories. The shipped pack should
  ship the same defaults so players never see the accessibility onboarding prompt before the
  main menu. Decide whether this is a bundled `options.txt`, a config mod, or our own module.

## Atmosphere follow-ups

Captured during M1.6 testing; none block v0.1.

- **(Built 2026-10-19 as Oxygen v2, see `docs/technical/oxygen-v2.md`; kept for history.) Emitter becomes a three-block Create chain** — generator (rotation or addon electricity)
  feeds a buffer tank, tank feeds a pressuriser that holds the volume. Direct generator-to-
  pressuriser is the cheap early setup. Belongs in `ascension-compat-create` (Tier 2); the
  standalone emitter stays so the module works with no Create installed. Design recorded in
  `docs/technical/atmosphere-api.md` section 7b.
- **Airlocks need solid blocks.** Doors, trapdoors, slabs and panes are not full collision cubes,
  so they leak by the current sealing rule. Either accept it, or add a sealing door block.
- **No general block-change event** means external world edits are not seen until something else
  near the volume changes. Fails safe, but worth revisiting if it bites.

## Oxygen v2 (Sanchit, 2026-10-18; built 2026-10-19, merged to main, branch and worktree removed)

**Status:** A–F are built and Sanchit saw the art, tanks, compressor, pipes and dispenser work in his client (2026-10-19). **Not yet verified:** ships, a dedicated server, a reload. Open: `OxygenChecks` (server check), the unverified Sable
assumptions in `oxygen-v2.md` (plot transform direction, edit events in plots, carry to space), the compressor's spinning-shaft
visual (it is a plain block model now), and the book's flight lines ("A long flight", "Share your air"), left alone until a
ship has been seen to hold air. Sanchit's answers 2026-10-19: air depends on Create, old emitter and station are legacy, no hatch in v2.


First item, decided: **a ship is a closed space, so the Oxygen Emitter aboard a ship pressurises it.** Today that is unbuilt and
unseen (journey.md, "Decided by Sanchit"). Needs: the Sable side of `AtmosphereAnchor.Region` / `AnchorSpace` (the seam exists in
the API, nothing registers it); an emitter and a refill station that work aboard; a cabin that stays valid as the ship's blocks
change; doors and hatches that seal (see "Airlocks need solid blocks" above). With it, tanks are only for walking outside and the
ship-speed limit on reaching the Nether goes away. **The quest book's "A long flight" and "Share your air" lines change when it
lands.** Also queued by Sanchit: helium as a better tank or as a fuel (undecided; build paths also use helium).

**Sanchit's Oxygen v2 list (2026-10-19), written up as `plans/session-prompts/8-oxygen-v2.md`:** (1) redraw the tank, the refill
station and the room block (they use vanilla textures today); (2) helium as the upgrade material for a level-2 tank that holds more
(the fuel half is done, ADR-0025); (3) the oxygen station becomes a Create-powered machine, more rotation giving more air and more
area; (4) air becomes a fluid Create's tanks and pipes can carry, with a new Air Dispenser (fed by a mechanical pump) that
pressurises the room instead of the station; (5) the same working aboard a ship. His session starts from that prompt.

## Missing documentation

- Quest and onboarding design — FTB Quests appears in the mod list with no design behind it. In
  a campaign this authored, the quest book is effectively the game's UI.
- Multiplayer and server operations
- ~~Resource ledger~~ → **built 2026-10-12:**
  [`docs/progression/resource-ledger.md`](docs/progression/resource-ledger.md), generated by
  `tools/resource-ledger.py` and checked by every build. Why it exists:
  [`resource-economy.md`](docs/progression/resource-economy.md).
- Testing and playtest plan

## Parked from the balance session (2026-10-19)
- **One legendary carried, weapons only** (Sanchit): how to enforce (stop pickup/craft, with a sweep as the tank has), whether a dual-wield pair is the exception, and a retune of the weapons if it lands. He will decide uniqueness after testing.
- **Flat versus percent weapons on late bosses** (`balance.md` section 3): the Wither takes flat weapons 3 to 4 times longer. Options A and B are worked out in the session; revisit after a client test.
- **Cataclysm weapons** keep what the mod gave them; their real speeds are known (read from the jar).

## Planet 4 design and lore (2026-10-21, branch `end-design`)

- Sanchit to read `docs/lore/the-end.md` (prose, with what changed from the outline at its end) and the eight tablets in `tools/archive-lore.py`; edit there.
- One batched client run: the belt from space at three distances beside the Moon and the Nether, each ruin, every tablet, the three carvings, the glyph wall in the Quiet Cell, the outer-island ruins, a reload (`docs/technical/end-art-format.md`, section 5).
- The End's sky and haze (`ascension_sky/the_end.json`) are still the placeholder (`end-art-format.md` section 2). The quest-book `end` sprite is now the belt (2026-10-21, `belt_sprite`), unseen in the book.
- Ideas not built: a plinth at each pillar's foot (needs a structure placed relative to a vanilla feature); a beam of light from the belt's core; the glyph wall lighting as gates light (the Cell's `mark_glyph` blocks are unlit).

## Planet 4 follow-ups (2026-10-20)

- The art session for the End (`design/end/design-session-prompt.md`): face from space, sky, haze, quest sprite.
- Lore prose for `docs/lore/the-end.md` (outline only), and optional End tablets.
- Growth totals: 41 points against a 56-node web; Sanchit's call whether to re-balance.
- A ship that falls out of the bottom of the End is not carried to space (only players are); decide.
- Measure the outer islands' pre-generation cost with `spark` and update `serverpack/README.md`.
- The Elytra in an End city ship has not been seen; confirm Caelus/Icarus behave with it.
- A pre-generated decoration around the exit portal (the contract's section 3) if wanted.
