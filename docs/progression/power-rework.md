# Runes, growth and magic: what I would change

**Accepted by Sanchit on 2026-12-24 at 5:30 pm ("I like the decisions you can build them as you metioned") and built the same evening** (ADR-0044; what each rune does now is in `docs/technical/rune-system.md`, the numbers as built in
`balance.md` section 3c). Below is the proposal as he read it. Two things came out differently: the burn is called **Slow Burn**, because Wax and Wane was named after a look he rejected at 5:15, and it has the quiet look of all damage over
time (`docs/technical/lingering-damage.md`) instead of the drawing below; and Ragefang does not come out even, as the proposal said (0.93 and 0.91 of the time sword and bow need): with the web's Attack Damage
counted in it needs 0.84 in the middle game and 0.71 late, about what it needed before, as long as nothing interrupts its hits (`balance.md` 3c). Measured
in a client: one star costs 0.05 ms a frame as it lands and four players' at once 0.11 to 0.27 ms, where the estimate below says 0.2 and 0.7.

## The two-minute version

**Settled by you:** magic gets its own stat, **Magic Power**. Few items carry it. The drawn look of Starfall is right.

### 1. Your burn: a main rune called **Wax and Wane**

*An enemy you hit wanes: it loses up to 2% of its full health as magic damage over three seconds. One waning on an enemy, whoever set it; a new hit starts it again. And you wax: your magic grows
2% stronger every second you fight, up to 10%.* It takes the main seat Scholar leaves, so Constellation is dropped.

**No flames:** the enemy loses its light. A dark edge like the shadow on the moon creeps over it, and pale flecks drift off it.

![Wax and Wane, a drawing](power-rework/wax-and-wane-proposed.jpg)

**Two changes to your numbers, so that it does not beat the other two:**
- **It starts at 1% and reaches 2% with 50 Magic Power,** which is a finished magic build. With 2% from the start, an iron-age player kills the Warden in 85 seconds; with Starfall it takes 123.
- **The growth counts for magic damage only.** For all damage it would be a small copy of Vanguard's Conqueror's Resolve.

| Late game, seconds to kill | Warden | Ignis | Wither | Ender Dragon |
|---|---|---|---|---|
| Alone: no main rune | 16 | 43 | 54 | 55 |
| Alone: Starfall | 12 | 37 | 47 | 47 |
| Alone: Arc | 13 | 37 | 47 | 47 |
| Alone: **Wax and Wane** | 14 | **36** | **45** | **45** |
| Four players, two of them magic with Starfall | 3 | 13 | 17 | 17 |
| Four players, two of them magic with Wax and Wane | 4 | 14 | 17 | 18 |

So: **Starfall for groups, Arc for crowds, Wax and Wane for the biggest bosses.** Because only one burn counts, a team wants one player with it, not four.
**Are both halves too much for one rune?** With these two changes, no. If you want it simpler, cut the growth: a flat 2% burn alone is already as good as Starfall on the big bosses.
**One thing to watch:** a single hit every three seconds keeps it going, so it is the best rune for somebody who mostly runs. Hitting a third as often, it kills the Dragon in 136 seconds, Starfall in 167.

### 2. Which items are magic

**One pure, three mixed, 22 physical or plain armour.**

| | Items |
|---|---|
| **Pure magic** | **Ragefang:** the blow itself becomes magic too; carries 12 Magic Power |
| **Mixed, and carry it** | **Darken Blade, Heartwood of Pallas:** steel blow or arrow, magic on top; 12 each |
| **Mixed, but do not carry it** | **Divine Sunderer:** half its big blow is magic already and grows with Attack Damage. It is how a sword player gets through heavy Armor, and it should not need a second stat |
| **Carry the stat only** | **Zonia's Hourglass, Wizard's Agony:** 12 each |

So a magic player finds one weapon of three, one off-hand and one pair of boots. The other 20 stay as they are. All 26 are in section 4.

### 3. Will the comet cost performance?

**No.** Your worry was fast attacks raining comets: they cannot. A player has **one star in the air at most and gets a new one every 4 to 5 seconds** however fast they hit, and never faster.
**Estimated, not measured:** one star is about 350 faces, and our measured pieces cost 0.5 ms for 961, so about 0.2 ms at the moment it lands. Four players landing theirs in the same frame: about 0.7 ms of the 16.7 a frame has at
60 pictures a second. On average, all four together: under 0.1 ms. It gets measured with `Meter` before you see it, and if it costs more than 1 ms for four, it is drawn simpler.

### What I still need from you

| | Question | My pick | Instead |
|---|---|---|---|
| **1** | Wax and Wane with the two changes? | **Yes** | Your numbers as they are, or the burn without the growth |
| **2** | The items as above? | **Yes** | Name the ones you want moved |
| **3** | Vein Breaker, Scholar and Cloudstep: where? | **A small World slot of their own.** Everyone has it and picks one of the three; it never costs a fighting rune | A small seat in each path, where it does cost one |
| **4** | Vanguard's empty main seat? | **Not Yet:** a third of each blow you take waits; keep hitting and much of it never comes | Leave Vanguard with two |

Everyone gets their growth points back once, to spend again. 26 of the 36 runes, the web's 56 nodes and its 41 points stay. No new items.

---

## 0. What was wrong (first round)

1. **Three runes sit in the wrong seat.** Vein Breaker (mining), Scholar (experience) and Cloudstep (jumping) take seats meant for fighting.
2. **The magic path does almost nothing.** Take the same player and weapon against Ignis: with no magic keystone the fight lasts 32 seconds, with Starfall 30. That is 5%. Vanguard's Conqueror's Resolve is worth 12%.
3. **Nobody can build a mage.** All magic grows with Attack Damage or Health, no item gives magic strength, and of the 56 growth nodes one touches magic.
4. **Magic is mostly an item.** What makes a magic player fast today is Ragefang, and any swordsman can carry it with no magic rune at all.

## 1. The new runes

**Not Yet** (Vanguard, keystone). *A third of every blow you take waits, and is paid over the next four seconds. Every full hit you land strikes 15% off what you still owe.*
Vanguard's promise is "keep hitting", and its two keystones only make you hit harder. This one makes hitting the way you stay alive: back off and you pay all of it, stay in and about 40%
never comes. It is worth 12 to 13% less damage for someone who lands 1.6 hits a second, and it turns a blow that would have killed you into one that almost did. On screen: the hearts you owe
are dark red, and you see them fill again as you hit. Considered and dropped: more attack speed the longer you fight (that is Ragefang), and hitting several enemies at once (Better Combat's
swings already do).

**Wax and Wane** (Aetherwright, keystone; Sanchit's idea, second round). The rules, so that nothing runs away:
- The burn is 1% of full health, plus 0.02% for each point of Magic Power, at most 2%, over three seconds in six steps, cut by Magic Resist. While one runs, a weaker one does not replace it.
- **Its steps set nothing else off:** they do not count as a magic hit for Unweave, Heavy Sky, Starfall or the enchantments, do not push the enemy and do not take the place of a real hit. Siphon does heal from them.
- The growth resets when the fight ends. On ordinary enemies the burn is worth one point of damage or less; that is meant.
- On screen it is a tint and a dozen flecks on one enemy, about 0.02 ms (estimated).

All its numbers, for early, middle and late, for each half alone and for both as first said, are at the end of `power-rework-numbers.txt`. Constellation, the first round's idea for this seat, is dropped.

**Heavy Sky** (Aetherwright, small). *Enemies your magic hits are 30% slower for a second and a half.* It keeps them where the star will land.

## 2. All 36 runes, one by one

**Keep** = right path, right size, somebody has a reason to pick it, and nothing else does the same.

| Path | Rune | Verdict | Why |
|---|---|---|---|
| **Vanguard** | Conqueror's Resolve | Keep | The one for long fights |
| | Cadence | Keep | The one for a team: everybody hits an Exposed boss harder |
| | Vein Breaker | **Move** to World | It has nothing to do with fighting |
| | Second Wind | Keep | Heals when you are low |
| | Momentum | **Change** | It heals from damage, and so does Blooded beside it. Instead: each quick hit gives 3% Move Speed, up to 15%, and at full you cannot be pushed. It keeps you on the target |
| | Blooded *(grows)* | Keep | The healing rune of this path |
| | Relentless Strikes | Keep | +16% on anything you keep hitting |
| | Killing Surge | Keep | For crowds |
| | Giant Slayer | Keep | For bosses |
| **Reaver** | Ambush, Deadeye, Predator | Keep all | One blow, one arrow, one stat turned into damage: three ways to play |
| | Pounce, Drop In, Vanish | Keep all | Jumping, dashing, hiding: three ways to open |
| | Finishing Blow, Overkill, Trophy Hunter | Keep all | Bosses, crowds, the long road |
| **Aetherwright** | Starfall | **Change** | Grows with Magic Power, new look |
| | Arc | **Change** | The same |
| | Scholar | **Move** to World | Experience is not magic |
| | Attunement | **Change** | +15% magic beats Unweave beside it against every enemy in the game, so Unweave has no reason to exist. Instead: **40% of your Attack Damage also counts as Magic Power**, so the path works with any weapon from the first iron sword |
| | Unweave | **Change** | Instead: each magic hit takes 3 Magic Resist off the enemy, up to 30, for everyone. For bosses and teams |
| | Cloudstep | **Move** to World | It is the best way to get about, and sat in a row about hitting harder |
| | Siphon | Keep | Healing |
| | Quickening | Keep | Actives sooner |
| | Gathering Charge *(grows)* | **Change** | +0.6 Magic Power for each new kind of enemy, up to 20 kinds, in place of a percent of nothing |
| **Bulwark** | Brace, Pack Leader, Overheal | Keep all | The wall, the pack, the shield |
| | Plating, Deep Roots | Keep | Hard hits; more health |
| | Unbowed | Keep, watch | The weakest of its row. If nobody takes it after a real boss fight, its numbers go up |
| | Riposte, Revitalize | Keep | The parry; the healer |
| | Challenge | **Change** | Alone it does nothing for you. Add: enemies you have challenged hurt you 10% less |

26 stay, 3 move, 7 change, and 3 new ones fill the 3 empty seats. Every path still has nine; the World slot holds three.

**Healing from damage adds up too far, and I would not touch it yet.** Growth can give 19%, Blooded 15%, Conqueror's Resolve 10%, Momentum 7.5%, Tasted Blood 8% and a weapon up to 7%: together
two thirds of all damage dealt comes back as health. Momentum's change takes one away. The rest should wait for a real fight, because until `cffe34fc` bosses lost most of their health when their
area unloaded, so nobody has fought one at full strength.

## 3. The 56 growth nodes

**The shape is right.** Points are few, nothing can be farmed, and no node is wasted on stats nobody reads. What is wrong is who it serves:

| Arm | Nodes today | Gives | Verdict |
|---|---|---|---|
| Power | 15 | Attack Damage, Lethality, a little Penetration | Its northern half becomes magic |
| Fury | 15 | Attack speed, healing from damage, some speed | Three of its six Tempo nodes and one Swiftness lie in that half; the rest stays |
| Guard | 13 | Health, Armor, Magic Resist | Keep |
| Wayfarer | 13 | Move speed, mining, safe falls, reach | Keep; with Vein Breaker in the World slot the two feed each other |

**The change: the web's north arm, eight nodes, turns to Magic Power.** No node moves and no line changes, so the screen stays as you approved it. Their icons and words change.

| Node | Today | Proposed |
|---|---|---|
| Edge, two Tempo, Swiftness, Might, Tempo (six small ones) | +3 Lethality; +3% attack speed each; +3% speed; +1 Attack Damage | **Spark:** +1.5 Magic Power each |
| Rampage (notable) | +1 Attack Damage, +6% attack speed | **Starlit:** +4 Magic Power |
| Sunder (capstone) | 10% Armor and 10% Magic Penetration | **Open Sky:** +6 Magic Power, 10% Magic Penetration |
| Piercing (outside the arm) | 3% Armor Penetration | 8%, so a swordsman does not lose the capstone's |

All together: 19 Magic Power, against the 11.5 Attack Damage that is left for a sword. Magic Power only feeds magic, so it has to be the larger number.

## 4. Magic

### What deals magic damage today, and what it grows with

| Source | Deals | Grows with today | Would grow with |
|---|---|---|---|
| **Starfall** | A star every 5 to 8 s | 150% Attack Damage | 10 + 160% Magic Power |
| **Arc** | Four strikes a bolt | 5% Attack Damage each | 0.8 + 5.5% Magic Power each |
| **Ragefang** | On every hit | 4.5 + 15% Attack Damage | 4 + 14% Magic Power; carries 12 |
| **Darken Blade** | A burst of the enemy's health | Attack Damage | Magic Power; carries 12 |
| **Heartwood of Pallas** | On every arrow | 4.5 + 22% Attack Damage | Magic Power; carries 12 |
| **Divine Sunderer** | Half of its blow | Attack Damage | Unchanged: it is a hammer |
| **Unending Despair** | A pulse | Your Health | Unchanged: it is a tank's |
| **Brace** | A shockwave | Your Armor | Unchanged |
| **Arcane Edge, Aether Tip** (enchantments) | On every hit | 4 + 12% Attack Damage a level | 4 + 12% Magic Power a level |

Two more pieces carry it: **Zonia's Hourglass** (+12) and **Wizard's Agony** (+12, and its Armor Penetration goes). With those a full magic set is worth 24 Magic Power where a sword's is worth
8 Attack Damage and 8 Lethality. The three weapons give up a little Attack Damage for theirs; how much is worked out weapon by weapon when it is built.

**The strongest magic in the game today is an enchantment on a sword.** Arcane Edge III adds 30 magic damage to every swing of a late swordsman; a whole bolt from Arc adds 9. It takes his Ignis from 38
seconds to 29. Growing with Magic Power it would still give him 12 a swing and 34 seconds, and more to a mage.

**Magic also lands more easily than steel.** Every boss has far less Magic Resist than Armor (Ignis 90 against 160), so the same number does 60% more as magic before Penetration. That is good: it is
what makes a mage worth having against late bosses. The proposal counts on it.

### All 26 items

| Item | Deals | Magic Power | Changes |
|---|---|---|---|
| **Ragefang** | **Pure magic** | 12 | The blow turns magic. So that it does not get stronger, its extra magic grows with 10% of Magic Power, not 14% |
| **Darken Blade** | Mixed | 12 | Gives up some of its 29 damage |
| **Heartwood of Pallas** | Mixed | 12 | Gives up some of its 21.5 Attack Damage |
| **Divine Sunderer** | Mixed | none | No |
| **Zonia's Hourglass** (off-hand) | Nothing | 12 | Gives up some Armor |
| **Wizard's Agony** (boots) | Nothing | 12 | Loses its Armor Penetration, keeps 12% Magic Penetration |
| Unending Despair (legs) | A magic pulse from your Health | none | No |
| Veigo's Blade, Darius's Axe, Spear of Shojin, Endless Hunger, Wraithblade | Physical (the Spear also true) | none | No |
| Mortal Reminder, Galeforce | Physical | none | No |
| The Protean Mask, Edge of Night (head) | Nothing | none | No |
| Gargoyle Stoneplate, Guardian's Wing (chest) | Nothing | none | No |
| Rocketbelt, Collector's Pants (legs) | As today | none | No |
| Mercury Treads, Ninja Tabi, Swifty, Berserker's Greaves, Tasted Blood (boots) | Nothing | none | No |
| Sterak's Harness (off-hand) | Nothing | none | No |

### Three players, the same standing, seconds to kill

`python tools/time-to-kill.py --players` prints all of it; the full output is in `power-rework-numbers.txt`. Sword: Vanguard with Spear of Shojin. Bow: Reaver with Mortal Reminder, twenty blocks off, one arrow in
three to the head. Magic: Aetherwright with Ragefang. Early is iron with a few points, middle a first legendary, late everything. The target stands still, everything hits, and enchantments are left out.

| | Early: sword / bow / magic | with Magic Power | Middle: sword / bow / magic | with Magic Power | Late: sword / bow / magic | with Magic Power |
|---|---|---|---|---|---|---|
| **Zombie** (25 health) | 2.5 / 2.0 / 1.3 | **1.0** | at once / at once / at once | **0.7** | at once / at once / at once | **at once** |
| **Piglin Brute** (65 health) | 6.3 / 6.0 / 6.3 | **5.0** | 0.7 / 1.0 / 1.0 | **1.0** | 0.6 / at once / 0.6 | **1.0** |
| **Warden** (975 health) | 126 / 139 / 145 | **123** | 19 / 16 / 17 | **19** | 10 / 12 / 9.6 | **12** |
| **Ender Golem** (1,625 health) | not yet | | 31 / 29 / 26 | **30** | 17 / 21 / 15 | **19** |
| **Ender Guardian** (2,080 health) | not yet | | 40 / 38 / 32 | **36** | 24 / 28 / 19 | **24** |
| **Netherite Monstrosity** (2,730 health) | not yet | | 53 / 52 / 41 | **46** | 31 / 38 / 25 | **31** |
| **Ignis** (3,380 health) | not yet | | 63 / 66 / 49 | **56** | 38 / 49 / 30 | **37** |
| **Wither** (4,225 health) | not yet | | 75 / 84 / 62 | **73** | 45 / 63 / 37 | **47** |
| **Ender Dragon** (4,550 health) | not yet | | 79 / 92 / 63 | **73** | 49 / 68 / 39 | **47** |

Against bosses a magic player today needs 82% of the time a sword or bow player needs in the middle game and 74% late; with Magic Power 93% and 91%. Early it is 109% today and 93% after. **So the proposal does not make magic
stronger overall. It makes it even, and moves the strength from one weapon into the path.**

**How much a keystone is worth in a late fight:** Starfall 5% today and 14% as proposed, Arc 4% and 13%, Conqueror's Resolve 12%.

**What this does not show:** real fights are slower for everyone, a star can miss somebody who walks away, and the simulation knows nothing of staying alive. Killing an ordinary late mob takes one
or two hits for all three, so there the difference is only how it feels.

### What Aetherwright should feel like

*You aim, and the sky does the rest. Every hit puts something in the air, and a moment later it comes down, so you win by where your enemies are going to be. Your blade is the
weakest of the four paths, and nobody wants to stand where you have been fighting.*

**Starfall** and **Wax and Wane** carry "a moment later", **Arc** carries the crowd, **Heavy Sky** keeps them there, and **Attunement** lets you start with any weapon you own.

## 5. Starfall and Arc: the look

**What is wrong today,** from a film of both, taken in the game on 2026-12-24 (`client/dev/RuneFilm`, four zombies standing still):

![Today](power-rework/today.jpg)

- **Starfall** is a dotted line of white squares. Through your own eyes it is one square above the enemy's head. Nothing on the ground says where it lands or how wide it reaches, and the three
  enemies it hits only flash red, as they do for any hit.
- **Arc** starts at your own eyes, so its first sparks are huge pink crosses across the middle of the screen, while the jump to the other enemies, the whole point of it, is a faint row of dots.
- Both use Minecraft's own firework and end-rod specks. Nothing about them is ours, and nothing has weight.

**What I want instead.** These are drawings, painted over shots of the game. None of it is in the game.

![Starfall as proposed](power-rework/starfall-proposed.jpg)

**Starfall:** a ring as wide as the star reaches appears on the ground and a second ring closes inside it, so you can read the second you have. A dark stone comes in at a slant with light only in its
cracks. When it lands, the ground breaks upward out to the ring. A star-chart mark stays for two seconds.

![Arc as proposed](power-rework/arc-proposed.jpg)

**Arc:** three small lights circle the weapon while it is charged, which today nothing shows. The bolt leaves the weapon, not your eyes, and is one jagged line you can follow from enemy to enemy.
Each one it strikes cracks with light for a moment.

**The budget, as for the other effects:** Starfall at most a quarter of the screen and the crosshair clear again 0.3 seconds after it lands; Arc 0.3 seconds and at most 5% of the screen, because it can go off
three times a second. Drawn as a few shapes and not as particles, nothing kept after the world unloads, one message to the players nearby for each star or bolt. Teammates see yours at reduced strength.
All of it is measured in the game before you are shown it.

## 6. If you say yes, in this order

1. **Magic Power** as a stat (character page, tooltips, items, enchantments, `time-to-kill.py` and `check-balance.py` with it), then the eight growth nodes and the points handed back.
2. **The World slot** and the three moves, on the rune screen and in the page's checks.
3. **Starfall and Arc:** the look and their sounds, made as the bow and the dashes were.
4. **The five other changed runes,** then **Not Yet, Wax and Wane and Heavy Sky.**

Each is seen in a client and checked on a dedicated server before the next. The stat comes first because everything else leans on it. ADR-0012's "no spells" holds: every bit of magic still starts with a hit from a weapon.
