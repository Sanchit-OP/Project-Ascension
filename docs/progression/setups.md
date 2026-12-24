# Twelve setups, one for each keystone (2026-12-25)

Sanchit: "I want to see like each type of setups is viable or not, or is it exciting enough or not, and what people can do." After reading the runes he
decided that they stay as they are ("that makes it fun actually"), so there are no proposals here. What followed is that bosses and later worlds hit harder
(`balance.md` sections 2 and 5); the tables are with that.

Worked out by `tools/setups.py` from the game's own files, held against real bosses on a server (last section). Everybody stands still and hits all the time; no
enchantments, food, potions, ultimates or finishers; a swing reaches two of four enemies, an arrow one. Nobody dodges, so it compares setups and does not
foretell a fight.

## The verdicts

| Keystone | What the hands do | What no other can | Verdict |
|---|---|---|---|
| **Cadence** (The Drummer) | Stay on one enemy: one, two, and the third blow cracks it open. | Whoever strikes the cracked enemy deals 20% more, friends too. | **Strongest against a boss**, and the one keystone a friend feels: the fastest keystone in nine of the twelve late sets. |
| **Conqueror's resolve** (The Conqueror) | Walk in, keep swinging, do not leave; after ten seconds you are at your strongest. | Grows with the length of the fight and heals the most at full strength. | **Good.** Slower than Cadence, but heals the most and is hard to kill. |
| **Not yet** (The Debtor) | Two blades, three hits a second: take the blow and strike the debt away before it is due. | A third of every blow can be fought off after it landed. | **Good once there are two blades.** With one Endless Hunger after the Nether it is slow on a boss (98 s for Ignis). The blows in a row do it injustice: it pays its debt by hitting, and there it does not hit. |
| **Starfall** (The Star Caller) | One full blow calls the stone; step back, let it fall, strike again. | One blow hurts everything within three blocks, from the first hour on. | **Good on groups, thin.** The best start of all (four zombies in 1.1 s); needs Siphon to live, and later one mistake is dear. |
| **Arc** (The Storm) | Never stop: every hit is faster than the last, and from the fourth on lightning jumps. | Hurts four enemies at once without choosing one. | **Strong and the thinnest.** Fast on everything, the fifth clean blow of Ignis kills it. |
| **Slow burn** (The Ember) | Touch each enemy once and keep it burning; every eight seconds a burst and a shield. | A share of the enemy's health, so no boss is too big, and it goes on while you run. | **Good against bosses, slow on groups.** The only magic set that can stand in front. |
| **Ambush** (The Shadow) | Blink in, one huge blow, and out again until the blink is back. | The largest single blow in the game. | **Good, the most fun to time.** Largest single blow (about 230 on the Warden); the fastest on a group. |
| **Deadeye** (The Long Shot) | Twenty blocks away, breathe, aim for the head. | Deals its damage where nothing reaches it. | **Good.** Middling numbers, but it deals them from where little reaches it, which the table cannot show. |
| **Predator** (The Hunter) | Kill the small ones first and carry the five marks to the big one. | Sharper with every kill: the fastest through a crowd that has a boss at its end. | **Very strong.** Same blade as Ambush and faster on a boss; the hands differ (keep killing, against in and out), so it is not the same thing twice. |
| **Brace** (The Wall) | Wait behind the shield, block, and strike in the three seconds after. | Blocks and answers with a shockwave: takes the least of all. | **Safest and slowest:** loses the least, needs three times as long as Cadence for Ignis. Worth it for who likes to block. |
| **Overheal** (The Bloodwell) | Strike while you are full: what you heal too much becomes a shield. | A shield that comes back with every hit, before the next blow. | **Very strong.** Fast, heals much, and a shield on top. |
| **Pack leader** (The Pack) | Send four wolves, stand before them, take the blows meant for them. | The only one that does not fight alone when nobody else is there. | **Weakest alone:** the wolves add about 7% of the damage. Viable because it is the hardest to kill; the wolves need fights with many small enemies. |

**All twelve are playable; none is dead.** What stands out:

- **Cadence is the best keystone for a boss** in nine of the twelve late sets, whatever the weapon: 21% less time in its own. Conqueror's Resolve and Slow Burn come
  next; Deadeye wins only with a bow.
- **Healing decides the late game.** A sword set steals back 50 to 80 health a second; Ignis takes 9 to 14, the new damage included. What kills now is a row of
  blows while you cannot hit, or one mistake in a thin set.
- **Support for friends is Cadence and Unweave alone.** They weaken the enemy for everybody. No rune heals, shields or strengthens a teammate; Pack Leader does it for
  pets only.
- **The World slot:** Vein Breaker saves time every single day, Scholar pays only for who enchants much, Cloudstep is worth about 2% damage in a fight but changes how
  you move. Most will take Vein Breaker; who loves moving takes Cloudstep.
- **Before the Warden the keystones hardly differ:** two of his blows kill nearly everybody. Only Starfall on groups and Cadence on one enemy can be felt.

## The numbers

"Clean blows in a row": how many plain blows of that boss a player survives from full health without hitting back.

### At the Dragon: the full set, 35 skill points

| Keystone | Damage a second: one boss / four mobs | Seconds to kill: Warden, Ignis, Wither, Ender Dragon / four elites of 150 health | Health behind armour: blows / magic | Heals / loses a second | Clean blows in a row: Ignis, Wither, Ender Dragon |
|---|---|---|---|---|---|
| **Cadence** | 170 / 220 | 5, 20, 25, 27 / 2.3 | 234 / 197 | 63 / 12 | 7, 9, 6 |
| **Conqueror's resolve** | 88 / 100 | 10, 38, 48, 49 / 5.1 | 410 / 360 | 79 / 9 | 11, 18, 11 |
| **Not yet** | 82 / 281 | 7, 41, 59, 67 / 1.8 | 270 / 249 | 53 / 11 | 4, 7, 4 |
| **Starfall** | 72 / 102 | 11, 47, 66, 64 / 4.9 | 217 / 205 | 16 / 12 | 5, 6, 4 |
| **Arc** | 125 / 164 | 9, 27, 33, 33 / 3.2 | 161 / 169 | 21 / 12 | 4, 5, 3 |
| **Slow burn** | 74 / 68 | 17, 46, 55, 53 / 8.1 | 352 / 380 | 29 / 9 | 6, 13, 6 |
| **Ambush** | 118 / 395 | 5, 29, 41, 45 / 1.1 | 202 / 176 | 22 / 13 | 6, 8, 6 |
| **Deadeye** | 90 / 72 | 8, 38, 49, 53 / 7.3 | 267 / 209 | 13 / 12 | 7, 10, 7 |
| **Predator** | 162 / 370 | 3, 21, 30, 34 / 1.3 | 182 / 159 | 55 / 13 | 6, 7, 5 |
| **Brace** | 56 / 59 | 18, 60, 75, 75 / 9.4 | 385 / 333 | 32 / 5 | 23, 20, 11 |
| **Overheal** | 120 / 150 | 8, 28, 35, 38 / 3.5 | 370 / 343 | 67 / 14 | 8, 14, 9 |
| **Pack leader** | 58 / 97 | 14, 59, 77, 85 / 5.2 | 553 / 509 | 16 / 8 | 14, 24, 15 |

### After the Nether: the weapon and one more legendary, 18 points

| Keystone | Damage a second: one boss / four mobs | Seconds to kill: Warden, Ignis, Wither, Ender Dragon / four piglin brutes | Health behind armour: blows / magic | Heals / loses a second | Clean blows in a row: Ignis, Wither |
|---|---|---|---|---|---|
| **Cadence** | 101 / 118 | 9, 34, 40, 42 / 1.7 | 114 / 99 | 31 / 12 | 2, 2 |
| **Conqueror's resolve** | 74 / 76 | 13, 46, 56, 56 / 2.6 | 261 / 187 | 62 / 11 | 7, 9 |
| **Not yet** | 35 / 122 | 16, 98, 140, 162 / 1.8 | 182 / 156 | 18 / 11 | 3, 5 |
| **Starfall** | 54 / 93 | 15, 63, 78, 78 / 1.1 | 91 / 81 | 10 / 18 | 1, 2 |
| **Arc** | 105 / 99 | 11, 32, 42, 40 / 2.2 | 129 / 124 | 0 / 16 | 2, 3 |
| **Slow burn** | 53 / 58 | 22, 64, 75, 73 / 3.8 | 231 / 200 | 14 / 10 | 4, 7 |
| **Ambush** | 83 / 255 | 7, 41, 53, 61 / 0.5 | 119 / 103 | 14 / 13 | 2, 2 |
| **Deadeye** | 65 / 63 | 12, 52, 68, 74 / 3.1 | 169 / 132 | 8 / 13 | 3, 3 |
| **Predator** | 94 / 141 | 5, 36, 51, 59 / 1.4 | 97 / 84 | 14 / 12 | 2, 2 |
| **Brace** | 44 / 51 | 22, 77, 92, 92 / 4.3 | 248 / 203 | 23 / 9 | 6, 7 |
| **Overheal** | 66 / 87 | 15, 51, 65, 72 / 2.5 | 182 / 156 | 30 / 14 | 3, 4 |
| **Pack leader** | 33 / 63 | 21, 102, 136, 151 / 3.1 | 299 / 245 | 5 / 11 | 5, 7 |

### Before the Warden: diamond, a plain sword or bow, 4 points

| Keystone | Damage a second: one boss / four mobs | Seconds to kill: Warden / four zombies | Health behind armour: blows / magic | Heals / loses a second | Clean blows in a row: Warden |
|---|---|---|---|---|---|
| **Cadence** | 19 / 38 | 50 / 2.0 | 32 / 28 | 1 / 41 | 1 |
| **Conqueror's resolve** | 17 / 38 | 58 / 2.0 | 32 / 28 | 3 / 41 | 1 |
| **Not yet** | 9 / 25 | 104 / 3.5 | 32 / 28 | 1 / 29 | 1 |
| **Starfall** | 11 / 49 | 92 / 1.1 | 32 / 28 | 1 / 41 | 1 |
| **Arc** | 12 / 22 | 81 / 3.9 | 32 / 28 | 0 / 41 | 1 |
| **Slow burn** | 10 / 19 | 100 / 4.6 | 32 / 28 | 1 / 41 | 1 |
| **Ambush** | 13 / 38 | 76 / 2.0 | 32 / 28 | 0 / 41 | 1 |
| **Deadeye** | 16 / 12 | 62 / 7.3 | 32 / 28 | 0 / 41 | 1 |
| **Predator** | 7 / 19 | 139 / 4.6 | 32 / 28 | 0 / 41 | 1 |
| **Brace** | 6 / 19 | 157 / 4.6 | 36 / 32 | 0 / 25 | 1 |
| **Overheal** | 6 / 19 | 157 / 4.6 | 69 / 60 | 1 / 31 | 2 |
| **Pack leader** | 11 / 22 | 91 / 3.9 | 57 / 52 | 0 / 25 | 2 |

## What they wear

| Keystone | Minors | Second path | World | Weapon | Second legendary | Full set |
|---|---|---|---|---|---|---|
| **Cadence** | Blooded, Giant slayer | Reaver: Drop in, Finishing blow | Vein breaker | Spear of shojin | Collector's pants | Edge of night, Guardian wing, Berserker's greaves, Sterak's |
| **Conqueror's resolve** | Blooded, Giant slayer | Bulwark: Plating, Revitalize | Vein breaker | Divine sunderer | Sterak's | Protean mask, Guardian wing, Collector's pants, Mercury treads |
| **Not yet** | Blooded, Relentless strikes | Bulwark: Deep roots, Revitalize | Vein breaker | Endless hunger (a pair) | Tasted blood | Protean mask, Guardian wing, Collector's pants |
| **Starfall** | Attunement, Siphon | Reaver: Vanish, Finishing blow | Scholar | Heartwood of pallas | Wizard's agony | Edge of night, Guardian wing, Collector's pants, Zonia's Hourglass |
| **Arc** | Attunement, Gathering charge | Vanguard: Momentum, Giant slayer | Cloudstep | Ragefang | Zonia's Hourglass | Edge of night, Guardian wing, Rocketbelt, Wizard's agony |
| **Slow burn** | Unweave, Siphon | Bulwark: Plating, Revitalize | Scholar | Darken blade | Zonia's Hourglass | Protean mask, Guardian wing, Unending despair, Wizard's agony |
| **Ambush** | Drop in, Finishing blow | Vanguard: Momentum, Giant slayer | Cloudstep | Wraithblade | Rocketbelt | Edge of night, Guardian wing, Swifty, Sterak's |
| **Deadeye** | Drop in, Finishing blow | Vanguard: Momentum, Giant slayer | Cloudstep | Mortal reminder | Collector's pants | Edge of night, Guardian wing, Swifty, Sterak's |
| **Predator** | Vanish, Trophy hunter | Vanguard: Blooded, Giant slayer | Vein breaker | Wraithblade | Collector's pants | Edge of night, Guardian wing, Berserker's greaves, Sterak's |
| **Brace** | Plating, Riposte | Vanguard: Second wind, Giant slayer | Vein breaker | Divine sunderer | Gargoyle stoneplate | Protean mask, Unending despair, Ninja tabi, Shield |
| **Overheal** | Deep roots, Revitalize | Vanguard: Blooded, Giant slayer | Vein breaker | Veigo's blade | Tasted blood | Protean mask, Guardian wing, Unending despair, Sterak's |
| **Pack leader** | Deep roots, Challenge | Reaver: Vanish, Finishing blow | Scholar | Darius's Axe and four wolves | Gargoyle stoneplate | Protean mask, Unending despair, Mercury treads, Sterak's |

## If healing should ever be cut

Not built, not proposed for now. The softest way is a **wound**: after a hard hit of a boss (say a fifth of your health) your healing is halved for three seconds. It leaves
the numbers on items and runes alone, small fights feel as before, and it makes the boss's big blow the moment to step back. It would take one short timer on the
player, set where a boss's hit lands (`MobBlows`) and read where healing passes (`GrievousWoundsHealing` already halves healing for enemies, the same way), a small
mark on the health bar, and one line in the tooltip of what steals life. By the tables a sword set would drop from 50 to 80 health a second to 25 to 40 while wounded.

## Held against the real game

Not yet: the run waits for the machine (`setup-checks.json`, `docs/technical/dev-environment.md`).
