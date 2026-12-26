# Decision Register

Every locked decision for Project-Ascension, with the reasoning that produced it.

## Why this exists

`todo.md` records what is still **open**. This register records what is **settled** and why.
Without it, decisions get relitigated every time work resumes in a new session or after a
break, and the reasoning behind a constraint is lost the moment the person who set it
forgets it.

## How to use it

- **Starting a new session?** Read `docs/decisions/` top to bottom before touching anything else.
  It is the fastest path to full project context.
- **About to make a structural choice?** Check whether an ADR already covers it.
- **Disagree with an ADR?** Do not silently work around it. Supersede it with a new ADR that
  states what changed and why. Set the old one's status to `Superseded by ADR-XXXX`.

## Status values

- `Accepted` — in force.
- `Superseded by ADR-XXXX` — replaced; kept for the historical reasoning.
- `Proposed` — under discussion, not yet binding.

## Index

| ADR | Title | Status |
|---|---|---|
| [0001](0001-target-minecraft-version-and-loader.md) | Target Minecraft 1.21.1 on NeoForge | Accepted |
| [0002](0002-custom-mods-not-curated-modpack.md) | Build custom mods, not a curated modpack | Accepted |
| [0003](0003-modular-architecture-and-compatibility-policy.md) | Modular architecture and compatibility policy | Accepted |
| [0004](0004-fully-custom-dimensions.md) | Fully custom dimensions | Accepted |
| [0005](0005-v1-scope-vertical-slice.md) | v1 scope is a three-world vertical slice | Accepted |
| [0006](0006-sable-integration-posture.md) | Sable is an optional integration, never a hard dependency | Accepted |
| [0007](0007-performance-contract.md) | Performance contract | Accepted |
| [0008](0008-build-and-test-cadence.md) | Build-and-test-in-game cadence | Accepted |
| [0009](0009-carry-limits-enforced-on-the-player.md) | Carry limits are enforced on the player, not on containers | Accepted |
| [0010](0010-orbit-is-one-shared-space-dimension.md) | Orbit is one shared interplanetary space dimension | Accepted |
| [0011](0011-tier-1-modules-share-contracts-through-core.md) | Tier 1 modules share contracts through `core` | Accepted |
| [0012](0012-ascension-combat-module.md) | `ascension-combat` — a new Tier 1 module for stats, items, and runes | Accepted |
| [0013](0013-mixins-in-ascension-compat-cataclysm.md) | `ascension-compat-cataclysm` uses mixins, the project's first | Accepted |
| [0014](0014-vanilla-nether-and-end-portals-are-dormant.md) | Vanilla Nether and End portals are dormant | Accepted |
| [0015](0015-the-road-to-space-is-by-airship.md) | The road to space is by airship | Accepted |
| [0016](0016-mixin-in-ascension-compat-sable.md) | One mixin in `ascension-compat-sable`: ship slots unique across dimensions | Accepted |
| [0017](0017-planet-3-is-the-nether-opened-to-the-sky.md) | Planet 3 is the real Nether, opened to the sky | Accepted |
| [0018](0018-no-world-is-required.md) | No world is required; players go where they choose | Accepted |
| [0019](0019-item-stats-are-data.md) | Item stats are data, for every item from every mod | Accepted |
| [0020](0020-rune-pages.md) | Rune pages: three keystones, two rows, shards, a cost to change, and runes as data | Accepted |
| [0021](0021-player-growth.md) | Player growth comes from milestones, kept as advancements and applied as attribute modifiers | Accepted |
| [0022](0022-enchantments-are-stat-sources.md) | Enchantments are stat sources, as data | Accepted |
| [0023](0023-teams-are-ftb-teams-parties.md) | Teams are FTB Teams parties; progress has three owners (world, team, you) | Accepted |
| [0024](0024-the-hud-is-its-own-module.md) | The HUD is its own Tier 1 module, `ascension-hud`, with a contract in `core` | Accepted |
| [0025](0025-rockets-are-thruster-ships.md) | Rockets are ships with thrusters (Create Simulated Thrusters), and helium is their fuel | Accepted; the thruster mod is superseded by 0030 |
| [0026](0026-air-is-a-fluid.md) | Air is a fluid, and a dispenser holds the room | Accepted |
| [0027](0027-max-health-ceiling-is-raised.md) | Max Health's ceiling is raised past vanilla's 1,024, so bosses can have the health the balance gives them | Accepted |
| [0028](0028-planet-4-is-the-end.md) | Planet 4 is the End, an asteroid belt; its gate is the Dragon's exit portal; the predator world slides to Planet 5 | Proposed |
| [0029](0029-planet-loot-is-added-by-two-shared-loot-types.md) | Planet loot is added to every chest by two loot types (a chest condition and a junk strip) that live in core | Accepted |
| [0030](0030-rocket-parts-are-create-propulsion-and-aeroworks.md) | Rockets use Create Propulsion's thrusters, ships steer with Aeroworks, power comes from Crafts & Additions | Accepted |
| [0031](0031-crude-oil-and-the-refinery-are-create-petrochem.md) | Crude oil and the refinery are Create: Petrochem; kerosene, diesel and gasoline fuel the liquid Thruster | Accepted; its Nether-tier consequence is amended by 0032 |
| [0032](0032-oil-and-the-first-ship-without-the-nether.md) | Oil and the first ship do not need the Nether: the book gives three Blaze Burners, tin is an Earth recipe, quartz is Create's own | Accepted |
| [0033](0033-the-quest-book-is-nine-projects.md) | The quest book is nine projects (Dr. Stone's roadmaps), each a blueprint sheet; six finales pay one skill point, taken from six discoveries so the total stays 41 | Accepted |
| [0034](0034-the-soundtrack-is-its-own-module.md) | The soundtrack is its own client-only module, `ascension-soundtrack`; when music plays is a client resource, chosen through `SelectMusicEvent`, never by overwriting vanilla | Accepted |
| [0035](0035-a-crossing-waits-for-the-far-side.md) | A ship's crossing waits until the chunks it needs on the far side are ticking, the ship crosses before its crew, and no faster than 32 blocks a second | Accepted |
| [0036](0036-planet-5-hunts-you.md) | Planet 5 keeps track of the player and hunts the mark: four steps from Quiet to Hunted, a trail that water breaks, one sense for each breed, a boss that leaves its lair | Accepted |
| [0037](0037-our-own-start-screens-with-a-way-back.md) | Our own start screens in First Light: an early jar for the first window with NeoForge's window behind it, and a client-only mod whose title, world list and pause menu extend Minecraft's own; one switch turns them off | Accepted |
| [0038](0038-version-1-is-four-worlds.md) | The next release is 1.0.0 with Earth, the Moon, the Nether and the End; Planet 5, its boss and new mobs are parked until nothing else is left; a play test comes first (replaces ADR-0005's scope) | Accepted |
| [0039](0039-a-thrusters-flames-are-made-where-the-ship-is-drawn.md) | A thruster's flames and smoke are made on each client, where the ship is drawn: two mixins into Create Propulsion in `ascension-compat-sable` | Accepted |
| [0040](0040-a-player-is-loaded-on-their-own-world.md) | A second mixin in `ascension-compat-sable`: a player who logs in aboard a ship is put on the world they are saved in before their place aboard is looked up | Accepted |
| [0041](0041-ships-are-drawn-by-a-clock-that-waits-for-late-news.md) | One client-only mixin into Sable: the clock ships are drawn by rests in the middle of its bounds, so a packet that comes late no longer makes a ship stand still for a tick | Accepted |
| [0042](0042-a-players-body-is-moved-by-a-bridge.md) | In ultimates and finishers the player's body acts: combat works out the poses from its own files, and the optional client jar `ascension-compat-playeranimator` moves the body through Player Animator, which Better Combat brings along | Accepted |
| [0043](0043-damage-over-time-is-one-shared-piece.md) | Damage over time is one shared piece: kinds are data, a beat is no hit, setting it again never moves a beat; the project's first access transformer | Accepted |
| [0044](0044-magic-power-and-the-world-slot.md) | Magic Power is a stat that five items carry and all our magic grows with; Vein Breaker, Scholar and Cloudstep get a World slot that costs no fighting rune; Not Yet, Slow Burn and Heavy Sky take their seats; growth points come back once (amends 0020 and 0021) | Accepted |
| [0045](0045-a-server-keeps-a-journal.md) | A dedicated server keeps a journal in its own module, `ascension-journal`: one small compressed file per session, told by the other modules through `core.api.journal`, with names and places and never an address, uuid, token or chat; nothing is sent anywhere | Accepted |
| [0046](0046-other-mods-draw-less-often.md) | Where another mod does the same work for every frame, a small client jar has it do so less often: shadows sixty times a second (`ascension-compat-iris`), far land unpacked beside the drawing (`ascension-compat-distanthorizons`) | Accepted |
