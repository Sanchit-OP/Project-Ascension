# ADR-0043: Damage over time is one shared piece, and its beats are no hits

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

Sanchit, on the first drawing of a burn: it "look to much too extra", "Dot effect dont look like that", and "we need a class or fuction which we can use as we
need this effort everyehere right". Two runes need damage over time at once: Slow Burn deals it, Not Yet makes the player pay for a blow with it. Written twice, they
would differ in when they beat, what they set off and how they look, and a third would be written again.

Three things make damage over time go wrong in Minecraft:

- the half second after a hit in which the next one counts only for what it has more, so a burn and a sword eat each other's damage;
- everything that answers a hit (weapon effects, runes, enchantments, shields) answers a beat as well, and with a burn of six beats a hit that runs away;
- a weapon that sets it again five times a second restarts it, and then it never beats, or flashes without end.

## Decision

**One ledger for each world, and kinds that are data.** `LingeringDamage` (`com.ascension.combat.api.lingering`) sets, eases and ends it; a kind is a JSON file with its damage
type, colour, length, interval, amount, what a stat adds, and what a second hit does (`one`, `each`, `stack`, `add`).

**A beat is no hit.** Whatever answers a hit asks `LingeringDamage.isBeat()` first. Siphon is the one exception, because healing from a burn is what it is for.

**A beat keeps its time.** Setting it again makes it last longer and may make it stronger. It never moves a beat and never shows.

**A beat is dealt inside the half second** and gives the target its own half second back afterwards (`QuietDamage`): no red flash, no cry, no push, and nothing taken from
the hit before or after it. This needs to read and set `LivingEntity.lastHurt`.

**One quiet look for all of it,** in the kind's colour: a few motes at the beat, a breath of tint, a small number.

## Consequences

- **`ascension-combat` has an access transformer, the first of the project** (`lastHurt`, one field). It is no mixin and changes no code of the game, so ADR-0003's rule stands. It is
  part of the jar and works in any pack.
- Nothing is saved: whoever leaves the world, or dies, or whose chunk unloads, is rid of it (ADR-0007). The debt of Not Yet goes the same way.
- Cataclysm's cap on damage in a second does not count beats: one tag entry in the Cataclysm compat jar.
- Vanilla's poison, wither and fire and Cataclysm's own burns stay as they are.
- The next one is a JSON file and one call.

**Considered:** a `MobEffect` for each kind (saved, shown as an icon, cleared by milk, one for each target whoever set it, and its beats are ordinary hits); dealing it with
`setHealth` (no kill credit, no death message, and it passes every other mod's rules by).

How it is used and what was measured: [`docs/technical/lingering-damage.md`](../technical/lingering-damage.md).
