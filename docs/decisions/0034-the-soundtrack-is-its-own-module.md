# ADR-0034: The soundtrack is its own client-only Tier 1 module, `ascension-soundtrack`

- **Status:** Accepted, 2026-12-13 (Sanchit: "Yes, build it", after the plan in `docs/assets/music-plan.md` section 6)
- **Date:** 2026-12-13
- **Builds on:** [ADR-0003](0003-modular-architecture-and-compatibility-policy.md),
  [ADR-0007](0007-performance-contract.md), [ADR-0011](0011-tier-1-modules-share-contracts-through-core.md)

## Context

Sanchit is making the game's music with Suno (`docs/assets/music-plan.md`): a title theme, music for each world,
boss tracks, stingers and sung discs, eleven tracks for the alpha and about 25 in the end. He decided that boss music
is slow, and (2026-12-14, after first choosing that Earth play only ours) that **vanilla's music and ours take turns
everywhere vanilla has music**; our own worlds and the Warden, which have none, play ours only.

Three things pull against putting the audio in an existing module:

1. **Size.** 65-75 MB in `ascension-worlds` would make every code change ship the whole soundtrack again, and a
   dedicated server would download and load music it can never play.
2. **Choice.** A player, a server owner or someone using our mods outside the pack may want vanilla's music. The
   cleanest "off" is leaving a jar out.
3. **Who decides.** Music is chosen on the client from what the client already knows (screen, dimension, time,
   position, nearby entities, boss bars). It needs nothing from another module's code.

## Decision

**1. A new Tier 1 module, `ascension-soundtrack`, holds every track and every rule for when one plays.** It is
client-only (every dependency in its `neoforge.mods.toml` is `side = "CLIENT"`) and depends on no other Ascension
module, not even `core`: it needs no shared contract. It loads with only NeoForge present, so ADR-0003 rule 5 holds
trivially.

**2. When a track plays is data, in a client resource,** `assets/ascension_soundtrack/music_rules.json`: the title
screen, the dragon fight, a Warden nearby, and per dimension a track for underwater, underground, night, day or any
time. A situation with no rule keeps vanilla's choice. Because it is a resource, a resource pack can change or empty
it, and adding a planet's music means adding lines to it and to `sounds.json`, never a class (ADR-0007).

**3. The swap happens in NeoForge's client `SelectMusicEvent`, never by overwriting vanilla's `sounds.json`.** No
other mod or resource pack loses its music, and with the jar absent vanilla plays exactly as before.

**4. Taking turns with vanilla is data too.** Every rule has a `share`, the part of the picks that are ours. Each time a
track ends one roll decides whether the next is ours; on vanilla's turn vanilla's own choice stands, its biome music
included, so nothing of vanilla's is copied or lost. The roll holds until that track is over, because the game cuts a
playing track when the chosen music changes under it. (A first idea, pools in `sounds.json` listing vanilla's events
with `"type": "event"`, was dropped: it would have flattened vanilla's per-biome music into one pool.)

**5. Tracks stream from disk** (`"stream": true` on every music entry), so a three-minute song is never decoded into
memory whole. A Warden is noticed by keeping the entity ids of Wardens as they join and leave the client level
(ints, never the entities; cleared on logout and on a change of level), so there is no per-tick world scan
(ADR-0007 rules 1 and 3).

**6. The audio is made by a script.** `tools/build-music.py` reads `tools/music-tracks.json` (one entry per track:
the source file, trims, fades and a loudness target) and writes OGG Vorbis into the module with ffmpeg. The Suno
exports stay out of git (`design/music/`); the OGGs are committed, because without them nobody else can build the jar.

**7. One client setting** (`ascension_soundtrack-client.toml`): `enabled`. How often ours plays is the rules' `share`,
which a resource pack can change. (A `vanillaEarthMusic` switch existed for a day, while Earth was ours only.)

## Consequences

- One more jar in the pack. The server pack leaves it out (`build-server-pack.py`): a server never plays music.
- The OGGs are binary files in git, about 3 MB per three-minute track. If the history grows too heavy, Git LFS is the
  next step; not needed at 15 MB.
- Music that needs the server's knowledge (inside a structure such as the Lunar Archive, a stinger when a gate is lit)
  is not covered by client-only rules. That needs a small packet from the module that knows, carried through a
  contract in `core`, and gets its own decision when it is built.
- Licence and provenance: every kept track is recorded in `docs/assets/music-plan.md` section 8 (Suno link, date, plan).
