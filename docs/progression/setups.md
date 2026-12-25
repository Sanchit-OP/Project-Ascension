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
- **Healing decides the late game.** A sword set steals back 50 to 80 health a second; Ignis takes 5 to 15, the new damage included. What kills now is a row of
  blows while you cannot hit, or one mistake in a thin set.
- **Support for friends is Cadence and Unweave alone.** They weaken the enemy for everybody. No rune heals, shields or strengthens a teammate; Pack Leader does it for
  pets only.
- **The World slot:** Vein Breaker saves time every single day, Scholar pays only for who enchants much, Cloudstep is worth about 2% damage in a fight but changes how
  you move. Most will take Vein Breaker; who loves moving takes Cloudstep.
- **Before the Warden the keystones hardly differ:** two of his blows kill nearly everybody. Only Starfall on groups and Cadence on one enemy can be felt.

## The numbers

"Clean blows in a row": how many plain blows of that boss a player survives from full health without hitting back. **The seconds for Ignis are without
Cataclysm's own limit** on what its bosses can be dealt (last section); with it the real fight is much longer.

### At the Dragon: the full set, 35 skill points

| Keystone | Damage a second: one boss / four mobs | Seconds to kill: Warden, Ignis, Wither, Ender Dragon / four elites of 150 health | Health behind armour: blows / magic | Heals / loses a second | Clean blows in a row: Ignis, Wither, Ender Dragon |
|---|---|---|---|---|---|
| **Cadence** | 170 / 220 | 5, 20, 25, 27 / 2.3 | 234 / 197 | 63 / 12 | 7, 8, 6 |
| **Conqueror's resolve** | 88 / 100 | 10, 38, 48, 49 / 5.1 | 410 / 360 | 79 / 9 | 11, 14, 11 |
| **Not yet** | 82 / 281 | 7, 41, 59, 67 / 1.8 | 270 / 249 | 53 / 11 | 4, 6, 4 |
| **Starfall** | 72 / 102 | 11, 47, 66, 64 / 4.9 | 217 / 205 | 16 / 12 | 5, 6, 4 |
| **Arc** | 125 / 171 | 9, 27, 33, 33 / 3.1 | 161 / 169 | 21 / 11 | 4, 6, 3 |
| **Slow burn** | 74 / 68 | 17, 46, 55, 53 / 8.1 | 352 / 380 | 29 / 9 | over 60, 13, 6 |
| **Ambush** | 118 / 395 | 5, 29, 41, 45 / 1.1 | 202 / 176 | 22 / 13 | 6, 8, 6 |
| **Deadeye** | 90 / 72 | 8, 38, 49, 53 / 7.3 | 267 / 209 | 13 / 12 | 7, 8, 7 |
| **Predator** | 162 / 370 | 3, 21, 30, 34 / 1.3 | 182 / 159 | 55 / 12 | 6, 8, 5 |
| **Brace** | 56 / 59 | 18, 60, 76, 75 / 9.4 | 390 / 326 | 32 / 5 | over 60, 47, over 60 |
| **Overheal** | 120 / 150 | 8, 28, 35, 38 / 3.5 | 370 / 343 | 70 / 15 | over 60, 11, 13 |
| **Pack leader** | 58 / 97 | 14, 59, 79, 85 / 5.2 | 564 / 501 | 16 / 9 | over 60, 21, 33 |

### After the Nether: the weapon and one more legendary, 18 points

| Keystone | Damage a second: one boss / four mobs | Seconds to kill: Warden, Ignis, Wither, Ender Dragon / four piglin brutes | Health behind armour: blows / magic | Heals / loses a second | Clean blows in a row: Ignis, Wither |
|---|---|---|---|---|---|
| **Cadence** | 101 / 118 | 9, 34, 40, 42 / 1.7 | 114 / 99 | 31 / 12 | 2, 4 |
| **Conqueror's resolve** | 74 / 76 | 13, 46, 56, 56 / 2.6 | 261 / 187 | 62 / 11 | 7, 8 |
| **Not yet** | 35 / 122 | 16, 98, 140, 162 / 1.8 | 182 / 156 | 18 / 11 | 3, 5 |
| **Starfall** | 54 / 93 | 15, 63, 78, 78 / 1.1 | 91 / 81 | 10 / 14 | 2, 3 |
| **Arc** | 105 / 99 | 11, 32, 42, 40 / 2.2 | 129 / 124 | 0 / 15 | 2, 5 |
| **Slow burn** | 53 / 58 | 22, 64, 75, 73 / 3.8 | 231 / 200 | 14 / 10 | 4, 7 |
| **Ambush** | 83 / 255 | 7, 41, 53, 61 / 0.5 | 119 / 103 | 14 / 12 | 2, 4 |
| **Deadeye** | 65 / 63 | 12, 52, 68, 74 / 3.1 | 169 / 132 | 8 / 12 | 3, 4 |
| **Predator** | 94 / 141 | 5, 36, 51, 59 / 1.4 | 97 / 84 | 14 / 11 | 2, 3 |
| **Brace** | 44 / 51 | 22, 77, 92, 92 / 4.3 | 250 / 198 | 23 / 9 | 6, 7 |
| **Overheal** | 66 / 87 | 15, 51, 65, 72 / 2.5 | 182 / 156 | 32 / 14 | 3, 4 |
| **Pack leader** | 33 / 63 | 21, 102, 136, 151 / 3.1 | 303 / 240 | 5 / 10 | 5, 6 |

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

**The calculation is right about the blows, and about the time against a boss that can be reached.** Run on a dedicated server on 2026-12-25 (`setup-checks.json`,
`docs/technical/dev-environment.md`), everything on Normal, once with the numbers of before and once with today's: 108 rows of clean blows each time.

| Clean blows in a row, lowest / middle / highest of the twelve | Before | Now: the real game | Now: calculated |
|---|---|---|---|
| Warden, after the Nether | 2 / 5 / 16 | the same | 3 / 5.5 / 16 |
| Ender Golem, after the Nether | 7 / 14 / over 60 (in the pack about 5 / 9.5 / 52) | 2 / 5 / 14 | 2 / 5 / 13 |
| Ender Guardian, after the Nether | 3 / 6 / 15 (in the pack about 2 / 4.5 / 11) | 2 / 5 / 13 | 3 / 5 / 12 |
| Netherite Monstrosity, after the Nether | 2 / 4 / 11 | the same | 2 / 4 / 10 |
| Ignis, after the Nether | 3 / 5 / 15 | 2 / 3 / 8 | 2 / 3 / 7 |
| Ignis, full set | 6 / 12 / over 60 | 4 / 7 / 42 | 4 / 7 / over 60 |
| Wither, after the Nether | 9 / 17 / 49 | 3 / 4.5 / 9 | 3 / 4.5 / 8 |
| Wither, full set | 22 / 38.5 / over 60 | 6 / 8 / 14 | 6 / 8 / over 60 |
| Ender Dragon, full set | 17 / 38.5 / over 60 | 3 / 6 / 20 | 3 / 6 / over 60 |

- Every setup without Unending Despair is within one blow. The calculation is too kind to the four full sets that wear it (Slow Burn, Overheal, Pack Leader, Brace), up to twice as many
  blows and more, because it heals a little too much between two blows; and to **Brace** most, whose shield it lifts and the stand-in in the game does not (10 blows of the Wither instead of over 60).
- **The largest plain blow** took 50% of a middle player's health (Ignis) and 37% of a late one's (the Dragon). In fights with an Ignis that uses all his moves the largest
  took 54%; nothing went over the 60% line.
- **Seconds to kill** a boss that stands still, real and calculated: Wither 27 / 25 (Cadence), 32 / 34 (Arc), 59 / 59 (Not Yet), 89 / 79 (Pack Leader); Dragon at her head
  33 / 27, 31 / 33, 67 / 67, 106 / 85.
- **A boss that fights back is much harder for somebody who only stands there.** The Wither flies out of a sword's reach and lands a skull a second: the four setups lived
  13, 6, 11 and 65 seconds and hardly struck him. That is without one step aside, a bow or a potion, so it is the floor, not the fight.

**Cataclysm limits what its bosses can be dealt. Our pack switches that off since 2026-12-25** (Sanchit: "I want our max HP damage and all those things to matter, because we increase their HP").
What it was: `cataclysm-common.toml`, `cap_config` of each boss (Cataclysm 3.33, read from its code): a boss has a bucket of `damage_cap` that empties by `dps_cap` a second, and what does not fit in is thrown away, counted before Armor.

| Boss | Most at once | Most a second, before Armor |
|---|---|---|
| Ender Golem | no limit | no limit |
| Ender Guardian | 22 | 13 |
| Netherite Monstrosity | 25 | 20 |
| Ignis | 20 | 14 |

Late sets against an Ignis that fights back, both standing there (he also turns blows from the front aside with his shield, which stays either way):

| Keystone | Damage a second with the limit (up to beta.2) | Without it, first try | Without it, with the pack's own file on 2026-12-25 | Calculated, standing still |
|---|---|---|---|---|
| Cadence | 13 | 58, killed him in 63 s | 68, killed him in 55 s | 170 |
| Arc | 12 | 22 | 40, died after 18 s | 125 |
| Not yet | 4 | 20 | 33, died after 89 s | 82 |
| Pack leader | 7 | 19 | 20, died after 87 s | 58 |

One fight each, and he picks his moves by chance, so a third more or less means little. **He is no easy boss without the limit:** three of the four died in front of him, because nobody in these fights ever steps aside.

At 4 to 13 a second his 3,380 health lasted four to fourteen minutes of steady hitting, whatever the player wore: the better the weapon, the more of it was thrown away. Now `damage_cap` and
`dps_cap` stand at 999999 in `pack/config/cataclysm-common.toml` for all nine bosses that had a limit (these three, and the six that wait for later planets), and `tools/check-balance.py` fails if one of
them gets it back. The seconds for Ignis in the tables above, and for Ignis, the Guardian and the Monstrosity in `balance.md` section 5, were always worked out without it. **A server that is already
running keeps its own `cataclysm-common.toml`:** the lines have to be set there too. The rule about distance (`range_cap`; read from
`LLibrary_Boss_Monster.hurt`: in full up to 12 blocks for the Guardian, 15 for Ignis, 18 for the Monstrosity and 8 for the Ender Golem, nothing from one and a half times that) is off too since the afternoon of 2026-12-25 (Sanchit: far
arrows do full damage). It never asked what kind of hit it was, so magic from afar counts in full as well. Asked on a server: an arrow of 100 arrives whole from 24, 40 and 60 blocks at all four.

**Asked on a server with the pack's file (2026-12-25, `checkNothingHeldBack` in the damage checks):** Ignis, the Guardian and the Monstrosity themselves say 999,999 at once and a second. A blow of 100, one of a fifth of
their health, and twenty of 100 in the same tick all arrive whole, before Armor. **Percent of health reaches them in full**, cut only by Magic Resist: an ultimate's 8% took 145 of Ignis's 3,380, a beat of 1% took 18. Veigo's Blade's 4%
arrives whole too, and always did: it is added after the place where the limit stood.

**What still holds a player's damage back on a boss.** All of it is the bosses' own rules or the game's; none of it is changed.

| Boss | What a player notices |
|---|---|
| All of them | A tamed wolf's bite within half a second after any other hit counts only for what it has more than that hit, usually nothing: the game's own rule. **It no longer holds for a player's arrows** (`ArrowsOnBosses`, 2026-12-25, below). Blows with a weapon in the hand are let through by Better Combat (`allow_fast_attacks`), also those of several players, and so are our runes, ultimates and damage over time |
| The Cataclysm bosses | Distance, as above. It counts from the player and not from the arrow, and for magic and damage over time too: whoever sets Slow Burn and walks away burns nobody. When they have lost everybody, ten seconds after the last blow, they heal 25 a second |
| Ignis | His shield, while it is up, takes every blow and arrow from the front; magic goes past it. Below two thirds and below one third of his health hits count half until he has changed; while he changes, and while he strikes back, nothing counts |
| Ender Guardian | No arrow does anything until its helmet is broken. Nothing counts during its great blast |
| Netherite Monstrosity | Nothing counts while it changes. A hit on its head counts one and a half times |
| Ender Golem | Half of every hit while it sleeps |
| Wither | No arrow does anything below half its health. Nothing counts while it charges up at its birth |
| Ender Dragon | A quarter of a hit anywhere but the head (26 of 100). No arrow does anything while it sits on its perch |
| Warden | Only that nothing counts while it digs in or out |

**Arrows count in full on a boss** (Sanchit, 2026-12-25: "arrows should always do full damage to bosses"). A player's arrow, bolt or thrown trident, on the bosses of `#ascension_combat:tier/boss` only, neither loses to the hit
before it nor takes anything from the hit after it. A piercing arrow through a wing and the head of the Dragon is still one arrow. Ordinary mobs, players and mobs' own arrows keep the game's half second. Late sets, real arrows at a boss
that stands still, body shots, up to 40 seconds, damage a second (`tools/setups.py --server FILE --only bow`):

| Bow, from how far | Ignis alone: before, now | Ignis beside a fast sword: before, now | Wither alone: before, now | Wither beside a fast sword: before, now |
|---|---|---|---|---|
| Heartwood of Pallas with Starfall, 12 blocks | 63, 63 | 12, **63** | 61, 61 | 11, **61** |
| Mortal Reminder with Deadeye, 12 blocks | 62, 61 | 1, **61** | 61, 61 | 1, **62** |
| Galeforce with Deadeye, 12 blocks | 91, **108** | 0, **109** | 73, **84** | 0, **83** |
| Crossbow with Multishot and Quick Charge III, 12 blocks (one bolt of three hits) | 38, 38 | 0, **38** | 34, 34 | 0, **34** |
| The same at 2.5 blocks (all three hit) | 37, **117** | 0, **117** | 34, **101** | 0, **101** |
| For comparison, the strongest sword: Spear of Shojin with Cadence | 121 | | 159 | |

"Beside a fast sword" is a friend's blow of 80 every seven ticks; the friend's own damage is not in the numbers. **None ends above the strongest sword.** The crossbow with its muzzle at the boss comes close on Ignis (117 to 121), at a
bolt every twelve ticks without a pause or a miss. Ignis takes half below two thirds of his health while he stands still like this, bow and sword alike, so his numbers are for comparing and not for a real fight. The Wither's end at half
his health, below which no arrow counts.

Not seen: the Warden striking back (put into the test world by hand he only tries to dig away; his fist is in the table), and any of it with a real player.
