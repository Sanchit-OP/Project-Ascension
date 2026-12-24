# ADR-0036: Planet 5 keeps track of the player and hunts the mark

- **Status:** Accepted (Sanchit, 2026-12-22: The Hunt, one sense for each breed, then "yes to all six" of the remaining questions in
  [`planet-5.md`](../lore/planet-5.md)). Nothing is built.
- **Date:** 2026-12-22

## Context

ADR-0028 gave slot 4 to the End and moved the predator world to Planet 5, and settled nothing else about it. The End's lore and one of its
carvings then fixed the start of its story: the Sealers bred the keepers there, and the last cages were shipped back to it. The CurseForge page
promises players that something hunts them there and that it has new armour materials.

The worlds we have each ask the player to bring something (air, gold) or to mind the edge. None of them reacts to what a player does.
`docs/lore/planet-5.md` weighs three designs that differ in kind: a world that plays against you, a land made of walking giants, and a world where you raise an animal.

## Decision

1. **Planet 5 is a dimension of our own**, built like the Moon's, not a vanilla one. Its air is breathable. Its position is the one already laid out,
   `[-48296, 12941]`.
2. **Its survival rule is "do not be followed".** The server keeps, for each player on it, one of four steps (Quiet, Heard, Followed, Hunted) and a short trail
   of positions. Noise and time raise the step; water and distance lower it. Players are told by sound, not by a meter.
3. **The animals hunt the mark.** Each lit gate makes the steps come sooner. With no gate lit, animals leave a player alone unless one is hurt.
   Each breed hunts by **one sense only**, and hiding from one exposes a player to another (`docs/progression/mobs.md` section 1).
4. **The boss leaves its lair to find you.** It is stored as a position that moves along a trail, and becomes an entity only near a player. It holds the key to this
   planet's gate. The boss bar names it *The Devourer* until a player is close enough to read the collar: *Pip*. The key can also be had
   **without killing it**, which is built after the fight.
5. **The unique resource is hide**, dropped by the animals and never mined. It makes quiet armour whose last step waits for Planet 6's forge, and a glove that covers
   the mark.
6. **No hard gate either way** (ADR-0018). Sneaking, cover, food and a boat, all from Earth, are the whole answer to its rule. Planet 6 gets
   reasons to visit, never a requirement.
7. **Which worlds hunt is data,** so another world or another pack can use the system without a class (ADR-0004, ADR-0007).
8. **A pup can be raised and taken home.** It warns of danger on every world and stands in the way of a player who goes to open the seal. Built last.
9. **The planet's display name is *The Garden*,** the voice's name for it.
10. **Story:** Tacita grew up here and raised the boss as a child. The outline in `planet-5.md` section 4 is agreed; prose and tablets follow from it.

## Per-planet design fields (`planets.md`)

| Field | Planet 5 |
|---|---|
| Fantasy | You are not exploring this forest. It is looking for you |
| Threat | Animals bred to find people, and one very old one nobody called off |
| Constraint | Everything you do leaves a trail, and trails are followed |
| Objective | Reach the house in the Kennels and take the key from the boss's collar |
| Prize | Hide armour, the handlers' horn, later a pup |
| Mastery loop | Hide, break the trail, lay false ones, then call it on purpose |
| Orbit purpose | Choose to come down loud and fast, or slow and unheard |
| Surface survival mechanic | Do not be followed |
| Movement wrinkle | Rivers are the roads: water holds no trail |
| Unique resource | Hide |
| Core structure | The Kennels |
| Boss | Pip, shown as "The Devourer" |
| Permanent travel improvement | The lit gate, 50,000 blocks from home |

## Consequences

- **It needs our first animals.** The Mobs session proposes a Tier 1 module, `ascension-creatures`, for them; this world is not playable for real until
  at least one hunter exists. The Hunt itself can be tried with a stand-in.
- **`core` gains one small contract**: how many gates are lit. `ascension-worlds` knows it and nobody else can ask (ADR-0011).
- **The planet `hazard` field is not used.** It can only test worn items, so the Hunt sits beside it.
- **Performance (ADR-0007):** NeoForge already raises one event for every game sound, so nothing scans. State is a step, block positions and UUIDs, dropped when the
  player leaves. The boss loads no chunks while it is far away.
- **The mark now has an effect on play**, not only on looks. A server that has lit many gates gives a newcomer a harder Planet 5.
- **The numbering follows ADR-0028:** forge world Planet 6, war machines Planet 7. `planets.md` is corrected to match.

## Alternatives weighed

- **The Walking Country** (the land is moving giants). The most unusual to look at, but every giant is a Sable structure in motion, which nothing of ours does yet, and Tier 1
  may not depend on Sable (ADR-0003).
- **The Litter** (raise one animal). Good, but the whole world rests on one animal being lovable, and it suits one player better than six. Its
  prize, the pup, is kept as a late reward.
- **An ocean under ice.** The Moon's tablets promise "seas under ice", so it is worth a planet, but it is a different place more than a different kind of thing. Left for a later world.
- **A worn ward, as in the Nether.** Cheapest, and it would make Planet 5 a second Nether.
