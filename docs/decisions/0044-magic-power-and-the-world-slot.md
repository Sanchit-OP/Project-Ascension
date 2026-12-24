# ADR-0044: Magic has a stat of its own, and world runes a seat of their own

- **Status:** Accepted
- **Date:** 2026-12-24
- **Amends:** [ADR-0020](0020-rune-pages.md) (a page has a ninth pick, the world rune) and [ADR-0021](0021-player-growth.md) (the web's north arm). ADR-0012's "no spells" stands: every
  bit of magic still starts with a hit from a weapon.

## Context

Sanchit, 2026-12-24: the runes, the character and magic thought through again. What the review found (`docs/progression/power-rework.md`):

- **Nobody could build a mage.** All magic grew with Attack Damage or Health, no item gave magic strength, and one of 56 growth nodes touched magic.
- **The magic path did almost nothing.** Starfall was worth 5% in a late fight, where Vanguard's Conqueror's Resolve was worth 12%.
- **Three runes sat in seats meant for fighting:** Vein Breaker mines, Scholar gives experience, Cloudstep jumps.

He answered "I like the decisions you can build them as you metioned" (5:30 pm).

## Decision

**Magic Power is a stat** (`ascension_combat:magic_power`, `magic_power` in data), a flat number that only feeds magic. **Five items carry it, 12 each:** Ragefang, Darken Blade,
Heartwood of Pallas, Zonia's Hourglass, Wizard's Agony. Ragefang is pure magic: its blow itself is magic, through the item tag `#ascension_combat:magic_weapon`. Divine Sunderer stays
mixed and carries none; the other twenty are as they were.

**What grew with Attack Damage and is magic grows with Magic Power:** the three weapons' effects, Starfall, Arc, Arcane Edge and Aether Tip. Attunement turns 40% of Attack Damage into Magic Power, so
the path still works with the first iron sword.

**The World slot.** Everyone has it from the start; it holds Vein Breaker, Scholar or Cloudstep and costs no fighting rune. Changing it costs what changing a rune costs.

**The two seats they left:** **Not Yet** (Vanguard: a third of every blow waits, and full hits strike it off) and **Slow Burn** (Aetherwright: his own idea, 1% of the enemy's health over three
seconds, 2% with 50 Magic Power, and up to 10% more magic damage the longer the fight). **Heavy Sky** takes Cloudstep's.

**The growth web's north arm turns to Magic Power:** eight nodes change what they give, none moves. **Everybody's points come back once,** at their first login.

## Consequences

- **Pages from earlier builds load.** A moved rune goes to the World slot if that is empty; its old seat is left empty and costs nothing to fill.
- `GrowthState` is saved with an edition number, so the points come back exactly once. A later change of the web can do the same by raising it.
- `tools/check-balance.py` holds who carries Magic Power and how much; `tools/time-to-kill.py` knows the stat. As built, Darken Blade and Heartwood put a magic player
  beside a sword player (1.06 and 1.17 times the time). Ragefang stays ahead as it was (0.81 late), but only in a fight nobody interrupts; `balance.md` 3c has the table. (Corrected 2026-12-25; this said "even".)
- Two enchantments of old swords are weaker without Magic Power: Arcane Edge III gives a late swordsman 12 a swing, where it gave 30. That was the strongest magic in the game, and it was on a sword.
- **Sweeping Edge** still grows with Attack Damage. It was not in the plan.

**Considered:** a world rune in each path, where it costs a small rune (he took the slot of its own); a new item for mages (no new items: one weapon of three, an off-hand and boots are enough to
start from).
