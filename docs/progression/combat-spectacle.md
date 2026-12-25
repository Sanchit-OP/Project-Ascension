# Combat spectacle: abilities you can see, ultimates, finishers

**Status, 2026-12-24: sections 1 to 6 are the design, decided by Sanchit on 2026-12-22; what is built of it is in sections 7, 11, 12 and 13.** Ultimates and finishers go into 1.0
("I want both ult and finishers in 1.0 for sure"). **All four ultimates and all finishers, with their sounds, are set** (Sanchit, 2026-12-25: "I love all the ultimates and all the finishes"): do not change how they look or sound. Brief 5 of `plans/next-wave.md`. What sections 2 and 9 say of "today" was read from the code before any of it. The numbers in sections 4 to 6 come from `tools/time-to-kill.py`.

## The short version

- **Most of our combat is invisible.** 14 of the 20 item passives show nothing and make no sound. Of the 36 path runes, 26 draw nothing in the world. Before Heartwood (section 7) we had no sound and no particle of our own.
- **One rule fixes most of it: show the effect on the thing it happens to.** Today nearly every effect is a puff around the player who pressed the key, and the enemy just loses health.
- **Ultimates: your rune path decides the move, and your weapon decides how it looks.** Four moves to balance instead of eleven, and each is drawn with a giant copy of the weapon you hold. About once per boss fight.
- **Finishers: you can grab a normal mob when your next swing would have killed it anyway.** That gives a kill you had already earned, so it costs almost nothing in balance. Never bosses, never players.
- **First legendary to finish: Heartwood of Pallas.** Built 2026-12-22, on a branch, for you to judge. Section 7 says why it came first and what it does.

## 1. Six questions, all decided

**Decided by Sanchit, 2026-12-22: the first answer in each, the one in italics.** The other answers are kept to show what was turned down.

1. **Where do ultimates come from?** *Path and weapon together* (section 4). The others are one for each weapon, one for each boss heart, or one shared by the team.
2. **How rare?** *About once per boss fight:* 80 seconds of fighting fills it, then a 5 minute rest after use. Without the rest, a long Wither fight gives two or three.
3. **How does a finisher start?** *Sneak and right-click the mob*, so there is no new key. The other way is a key of its own.
4. **What does a finisher give?** *A small heal (5% of your health) and 5% ultimate charge*, at most every 20 seconds (10% each since 2026-12-25). Or nothing at all, only the show.
5. **Should Heartwood's Hunt really pierce?** *Yes.* Its tooltip always said the shot pierces, and now it does (section 7). A boss dies no faster; a line of mobs does. The other way is to correct the tooltip.
6. **Vanguard's ultimate:** *one giant copy of your weapon falls on the target*, or *every swing you missed in this fight lands at once* (wild idea 94)? They deal the same damage, so this is only about which you would rather watch.

## 2. What a player sees and hears today

"Nothing" means no particle, sound, mark or message of its own. The game's own hurt flash and hearts are not counted. A *chip* is the small HUD icon only you see.

### Item actives (7)

All seven show something, but mostly in the wrong place.

| Active | Today | What is missing |
|---|---|---|
| **Sunder** (Divine Sunderer) | 14 white sparks and a beacon sound when you press it | **The hit itself shows nothing**, and nothing says you are primed |
| **Blink** (Wraithblade) | Purple motes and an enderman sound where you left | No trail and no arrival |
| **Hunt** (Heartwood of Pallas) | An XP-orb ding when drawn; 6 soul particles on the hit, **the same as any arrow** | Everything: the shot, the flight, the payoff |
| **Gale Dash** (Galeforce) | A puff and a firework sound, then a plain arrow | No travel, no homing look, nothing on impact |
| **Stone Skin** (Gargoyle Stoneplate) | 25 crit sparks and golem repair | No stone, and the enemies that feed it are not marked |
| **Rocket Jump** (Rocketbelt) | 25 flames at launch | **The burst that deals the damage is invisible and silent** |
| **Stasis** (Zonia's Hourglass) | You rise, glow, totem particles, third person | The best of the seven. It looks like a totem, not like gold |

### Item passives (20)

| Shows nothing (14) | Shows something (6) |
|---|---|
| Veigo's Wither · Darius's Cleave · Shojin's Combo · Ragefang's Frenzy and Rage · Endless Hunger's Hunger and Bloodthirst · Wraithblade's Ghostly Edge · Protean Mask's Adaptive · Edge of Night's Spellshield and Slipstream · Collector's Looting and Execute · Sterak's Might | Darken Blade's burst (at **you**, not the target) · Mortal Reminder's wound (red swirls) · Heartwood's Corruption (6 souls and the text "Corruption: 7") · Guardian's Wing · Unending Despair (drawn at half its real radius) · Sterak's Lifeline |

The other six items are boots with stats only: nothing to draw.

### Runes (36, and 9 stat shards that are only numbers)

| Path | Draws something in the world | Only a chip or a message | Nothing at all |
|---|---|---|---|
| **Vanguard** | Cadence | Conqueror's Resolve, Second Wind, Momentum, Relentless Strikes, Killing Surge, Blooded | Giant Slayer |
| **Reaver** | Ambush, Deadeye (headshots), Vanish | Predator, Drop In, Trophy Hunter | Pounce, Finishing Blow, Overkill |
| **Aetherwright** | Starfall, Arc | Gathering Charge | Slow Burn, Heavy Sky, Attunement, Unweave, Siphon, Quickening |
| **World** (since 2026-12-24) | Cloudstep |  | Scholar, Vein Breaker (the blocks break) |
| **Bulwark** | Brace, Pack Leader (only the save), Riposte | Plating, Deep Roots | Unbowed, Revitalize, Challenge, Overheal (golden hearts) |

**Different things look the same.** The crit spark is Stone Skin, Brace, Ambush, Deadeye and an ordinary critical hit. The totem burst is both stases and a saved pet. The white rod is Sunder and Starfall.
**Marks are missing.** An Exposed boss takes 20% more from everyone, and nobody can see it.

## 3. One visual language

### The five rules

1. **Show it on the target.** The player gets the tell, the enemy gets the effect.
2. **Shape says whose it is, colour says what kind, size says how much.** A bigger hit is a bigger effect, so the player can read the damage without a number.
3. **Three beats:** a tell before, the strike, and something left behind. An effect with no tell feels random, and one with nothing left behind feels light.
4. **A state you can use must be visible.** Stacks, marks and "primed" show in the world for as long as they last, and fade just before they run out.
5. **Real material, not fireworks.** Dark solid shapes with light in the cracks: iron, thorn, stone, ash. No rainbow, no smoke puffs, no big glowing balls.

### The four paths

The colours are the ones on the rune screen. Teal stays the gateways' colour and is never used here.

| Path | Colour | Shape | How it moves | Sounds like |
|---|---|---|---|---|
| **Vanguard** | forged gold `#EBB848` | straight cuts with hot metal in them | heavy, sparks that fall | a hammer on an anvil |
| **Reaver** | crimson `#E2505A` | one thin slash on darkness | instant, then gone | a blade drawn, then silence |
| **Aetherwright** | violet `#A87CF0` | points joined by lines, like the orrery | hangs, then drops | struck glass |
| **Bulwark** | steel blue `#6EA0DC` | plates and rings | slow, closing round you | a low bell |

### Damage kinds

| Kind | On the target | Colour |
|---|---|---|
| **Physical** | a short hard cut along the swing, with chips | bone white, amber edge |
| **Magic** | cracks of light spreading over the body | blue `#6EA8FF`, the Magic Resist colour the hurt tint already uses |
| **True** | the outline of the target flashes once, with no colour | white on black |

### How long, and how much of the screen

| What | Lasts | Most of the screen it may cover |
|---|---|---|
| On-hit proc | 0.3 s | 5% |
| Active, keystone | up to 1 s | 25% at its peak; the crosshair is clear again within 0.3 s |
| Mark or stack on a mob | as long as the state | a thin ring or a surface pattern, never over the face |
| Finisher | 1.2 s | 35% |
| Ultimate | 2.5 s | 60% for half a second |

- **Camera:** only yours moves, only for your own actions, and never more than 2 degrees. A slider turns it off, and the game's own FOV and distortion settings are obeyed.
- **Flashes:** never full-screen, never more than three a second.

### What other players see

- The same shapes in the same place, because a teammate needs to see the mark on the boss. Their particle count is cut to 60%, with a slider down to 0. Marks are never cut.
- Another player's effect never moves your camera, tints your screen or changes your FOV.
- Beyond 48 blocks only ultimates are drawn.

### Shaders off and on

A shader pack replaces the game's own drawing programs. So we write none of our own and use only what the game already uses for mobs, glowing eyes and particles. **The dark solid shape must read with no glow at all**, because
packs treat glow differently: some bloom it and some lose it. Each finished item gets the same pictures twice, shaders off and with Complementary.

### Each legendary's own material

One material each, so a player can tell the weapon from the effect alone. This is what the other passes would build; none starts before you have seen the first one.

| Item | Material | What would be new |
|---|---|---|
| Veigo's Blade | pale grave mist | The bite: a pale wound that is larger the healthier the target is |
| Darken Blade | red-hot crack in black iron | The burst splits the target, not you; the blade heats when armed |
| Darius's Axe | split armour | Plates crack, one per stack, until bare |
| Endless Hunger | blood drawn in threads | Threads from the wound to you, thicker as you weaken |
| Ragefang | embers | The blade heats with speed; every third hit throws fire |
| Spear of Shojin | jade needle | Two needles hang in the target, the third drives them through |
| Wraithblade | torn shadow | An after-image left behind, a rip where you arrive |
| Divine Sunderer | gold light in a cut | The primed blade glows; the hit opens a line of gold |
| Mortal Reminder | black iron barbs | Barbs stay in the wound while healing is cut |
| Heartwood of Pallas | thorn | Section 7 |
| Galeforce | cut air | You are drawn along the dash; the arrow bends a line of wind |
| Protean Mask | shifting scales | Scales close over your shoulders, one for each stack |
| Edge of Night | black veil | A veil you can see while it is armed; it tears when it saves you |
| Gargoyle Stoneplate | stone | You turn to stone from the feet up, more with more enemies |
| Guardian's Wing | gold feathers | Wings close round you, and open when you rise |
| Rocketbelt | fuel fire | A burning line along the dash and a scorched ring for the burst |
| Collector's Pants | coin | The execute drops as one falling coin |
| Unending Despair | cold chain | Chains reach the real 6 blocks |
| Zonia's Hourglass | solid gold | You become a gold statue |
| Sterak's Harness | wolf-grey rage | A shell with a heartbeat while Lifeline holds |

### The runes that need a mark first

1. **Exposed** (Cadence): a gold split on the target, seen by the whole team.
2. **Overkill:** a crimson line from the kill to the mob it hit.
3. **Ambush primed:** the weapon goes dark at the edge until you spend it.
4. **Challenge:** a steel-blue link from the mob to you.
5. **Arc charged:** small violet points on the weapon until the fight ends.

Runes that are only numbers (Attunement, Giant Slayer, Quickening) stay silent on purpose. Showing everything shows nothing.

## 4. Ultimates

### Four systems compared

| | How it charges | How rare | Key | Comes from | For | Against |
|---|---|---|---|---|---|---|
| **A. One per weapon** | damage dealt with that weapon | every boss fight | the held-item key, held down | the item | The strongest identity, closest to League | 11 moves to design and balance. Armour builds and vanilla weapons get none |
| **B. One per boss heart** | fighting while wearing the heart item | every boss fight | a new key | the item | "The boss lends you its strength" fits our story | Only 6 items have a heart, 4 of them are not weapons, and 4 of the 6 bosses belong to Cataclysm |
| **C. Path and weapon** (my pick) | 80 s of fighting hostile mobs | about once per boss fight | a new key | the rune path gives the move, the weapon gives the look | 4 moves, but 11 looks and more. Works with any weapon, even an iron sword | Two players on the same path share a move |
| **D. One for the team** | everyone's fighting fills one bar | once per boss fight for the whole team | everyone presses together | neither | The best moment in a voice call | Solo it is only a slower A, and one player away from the keyboard spoils it |

**Why C.** `rune-system.md` already splits the jobs: items are what kind of fighter you are, runes are how you play. An ultimate is how you play. And one renderer serves all four moves, because each is **a giant copy of the weapon in your hand**.
Every weapon we finish later makes the ultimates look better for free.

**What follows is the first plan. How the four look and what they do now is in section 14.**

### The four moves

| Path | Name | What happens (2.5 seconds) |
|---|---|---|
| **Vanguard** | **Last Word** | Your weapon, ten blocks long and glowing from the forge, falls on the target and stands in the ground for a moment |
| **Reaver** | **Nobody Saw** | You vanish. Up to five enemies near you are cut in turn by copies of your weapon, and you step out behind the last |
| **Aetherwright** | **Falling Sky** | Points of light join into the shape of your weapon overhead, then come down one by one |
| **Bulwark** | **Hold Here** | A wall of shields stands up round you. Allies inside take a quarter of the damage for 3 seconds, and the wall falls outward |

**Idea 94** suits Last Word: every swing you missed in this fight comes back from all sides and lands together. The number of ghost weapons is the number you missed, and the damage is the same either way.

### The rules

- **Damage:** one number for each, worked out from your own stats and the same against everybody; true damage to a boss (section 6, Sanchit 2026-12-25; before, 8% of a boss's health and 5 times your Attack Damage to others).
- **Charge:** fills only while you are in combat with hostile mobs, 80 seconds from empty. It is kept between fights and through logout. Death takes half. After use it rests for 5 minutes.
- **It opens at your fifth milestone**, after the rune page's last slot, so a new player never meets it early.
- **Several players at once:** a second ultimate on the same boss within 20 seconds deals half, the third a quarter. That also stops four of them covering the screen together.
- **Being hit does not stop it.** You take damage as normal, except the Reaver, who cannot be targeted while gone.
- **Other players:** teammates take nothing. If player combat is on, it deals at most 30% of a player's health.
- **Key:** `G` in our pack. Curios uses `G` today to open its slots, which the inventory button also opens, so that one would lose its key.
- **On screen:** one small ring by the hotbar that fills, and a single pulse when it is ready.

## 5. Finishers

### When you can

**A mob can be finished when your next swing would kill it anyway.** A fixed line, such as "below 20% health", works badly with our weapons. The simulator says why (Normal difficulty, plain swings; `python tools/time-to-kill.py --finishers`):

| | Stone, iron, netherite swords | Five legendaries, Ragefang to Darius's Axe |
|---|---|---|
| Swings to kill a zombie | 4 to 6 | 1 to 3 |
| Swings to kill an enderman | 8 to 13 | 2 to 6 |
| Pairs of weapon and mob where a swing ever leaves it under 20% | 24 of 27 | 23 of 45 |

With a legendary, half of the mobs would never be "weakened": they die first. With the "next swing" rule the moment always comes, whatever you hold. A finishable mob shows a thin crack of light in your path's colour, seen only by you.

### What happens

1. **Sneak and right-click it**, within 3 blocks. This always aims at a mob, so it does not have the fault that killed Galeforce's old sneak and right-click.
2. The server checks everything, then locks both of you for **1.2 seconds**. The mob stops attacking, and you stand still.
3. At 0.8 seconds **the server kills it with your weapon's own damage**, so loot, experience, quests and on-kill runes work as they do for any kill.
4. You heal 10% of your health and gain 10% ultimate charge. Then 20 seconds before the next one.

**Two physical animations to start:** one-handed (pull in and drive through) and two-handed (hook, drop and split). The path adds its cut on top.

**The magic version, Unmaking.** Used by any bow, by the weapons that deal magic, and by anyone whose primary path is Aetherwright. It reaches 8 blocks, and you do not touch the mob. It is lifted off the ground, light opens along its joints, and it comes apart
into pieces that go out one at a time. The timing and the rules are the same.

### Every awkward case

| Case | What happens |
|---|---|
| **Bosses** | Never. The boss tier and every mod's `#c:bosses` are excluded, and our own tag can exclude more |
| **Other players** | Never, in any setting |
| **Teammates** | Anyone may still hit the held mob. If they kill it, they get the kill and you are let go. If two people grab at once, the first request the server reads wins |
| **Pets, villagers, named or leashed mobs, riders** | Never |
| **Big mobs** | Not above 2 blocks wide or 3.5 tall. A ravager is under that and allowed; an iron golem is not a hostile mob |
| **You are hit** | You are **not** invulnerable. A hit above 15% of your health breaks the hold: the mob is freed with the health it had, and you get no reward |
| **You die, log out, teleport or change world** | The hold ends at once and the mob is freed. The hold is never saved |
| **Lag** | The server's clock decides. A client that hears late starts the animation part of the way in, and never makes it longer. If the packet is lost, the mob still dies on time |
| **No animation mod** | The kill, the light and the sound still happen. Only the body movement is missing |
| **Standing on a ship** | Not known yet. A moving ship has its own coordinates, so the first version holds the mob where it stands and does not pull it in. To be tested |

### Candidates from the other two sessions

None of these is picked yet, by you or by this document.

- **The Returned** (mobs, the Nether) gets up again until you finish its bones. A finisher would be a natural way to keep it down.
- **The Kite** (mobs, Planet 5) grabs *you*. While something holds you, you cannot grab.
- **The Stilt** is six blocks tall, so it is too big to grab.
- **Wild idea 46:** endermen gather to watch, and hold up dirt when a finisher is broken. It is a cheap joke that would only need the End.

## 6. What an ultimate does

**One number for each, worked out from your own stats and the same against everybody** (Sanchit, 2026-12-25: "I also don't like that all ultimates do the same damage ... it should be constant for all the places ... towards bosses that do
true damage instead of normal damage"). It took 8% of a boss's health before, so all four did the same and better gear changed nothing.

| Ultimate | Its number | Early sets | Middle | Late |
|---|---|---|---|---|
| **Last Word** | 12 x Attack Damage | 84 to 156 | 372 to 628 | 697 to 762 |
| **Nobody Saw**, to each of up to five | 8 x Attack Damage + 3 x Lethality | 89 to 153 | 392 to 568 | 548 to 729 |
| **Falling Sky**, all its pieces together | 50 + 9 x Magic Power | 167 | 437 | 545 |
| **Hold Here**, less because it protects | 1.5 x your Health + 1 x Armor | 114 to 134 | 239 to 321 | 356 to 445 |

The sets are the twelve of `tools/setups.py`, three to a path. The rune screen says all this on the card of each path: name, what it does, the sum and what it comes to with what you wear now (seen in a client, both looks). The numbers stand once, as named constants in `UltimateRules`; the rune screen's cards and `tools/time-to-kill.py` read them from there.

- **To a boss** (`tier/boss` and `#c:bosses`) **it is true damage:** neither Armor nor Magic Resist takes from it, and no rune adds to it. A second ultimate on the same boss within 20 seconds does half, the third a quarter.
- **To everybody else it is magic**, so Magic Resist takes its part; from another player never more than 30% of their health.
- **Healing from it** (Omnivamp, Siphon) counts the health that was there to take, not 700 from a zombie that has 20.
- **A finisher** heals 10% of your health and fills 10% of your ultimate (5% each before).

**Measured on a dedicated server** (`UltimateChecks`, 2026-12-25): what left the health bar, with the stats of an early set and of a late one. Last Word and Falling Sky were laid 24 blocks off, as far as they go.

| Boss (health on Normal) | Last Word | Nobody Saw | Falling Sky | Hold Here |
|---|---|---|---|---|
| The Warden (975) | 156, 762 | 113, 729 | 167, 545 | 132, 445 |
| Ignis (3,380) | 156, 762 | 113, 729 | 167, 545 | 132, 445 |
| Ender Guardian (2,080) | 156, 762 | 113, 729 | 167, 545 | 132, 445 |
| Netherite Monstrosity (2,730) | 156, 762 | 113, 729 | 167, 545 | 132, 445 |
| The Wither (4,225) | 156, 762 | 113, 729 | 167, 545 | 132, 445 |
| The Ender Dragon (4,550) | 156, 762 | 113, 729 | 167, 545 | 132, 445 |

Two rules of the bosses' own stood in the way, and neither needed a mixin (`TrueDamage`):

- **The Ender Dragon** takes a quarter of what misses her head. Our strikes already went to the head, so she never took less; now the number is also put back after whatever she makes of it.
- **Cataclysm's bosses took less from far away, and nothing from one and a half times their distance** (off in the pack since the afternoon of 2026-12-25; this stays for whoever plays with Cataclysm's own file; Guardian 12 blocks, Ignis 15, Monstrosity 18). From 24 blocks Ignis and the Guardian took 0 of 762. The rule asks who dealt the hit and how
  far off they stand, so a blow that is refused before the game hears of it falls once more without saying whose it is, and says so as soon as the game asks. The kill is the player's.
- **Ignis can neither parry nor counter an ultimate**, because nobody's own hand struck him. Read in his code, not seen in a fight. What makes a boss untouchable for a moment (a Wither that is still growing, the Guardian's great blow) still does.

**How much sooner a boss dies**, `python tools/time-to-kill.py --ultimates`, full kit, at the strongest: it is full when you arrive and kept for the killing blow.

| | Last Word | Nobody Saw | Falling Sky | Hold Here |
|---|---|---|---|---|
| Standard boss (1,000 health) | 12 to 48% | 10 to 46% | 40 to 69% | 25 to 55% |
| The Wither (4,225) | 0 to 22% | 0 to 18% | 6 to 35% | 1 to 27% |

Of a late boss's health that is 8 to 23%, where it was 2 to 4%. **Who comes back to the Warden (975) in a late set takes three quarters of it with one Last Word**; with an early set, as one meets it, it is 9 to 17%.
Falling Sky looks strongest here because every weapon is given the 55 Magic Power of a late Aetherwright. `tools/check-balance.py` passes with 0 problems; weapons, items and runes are unchanged.

What the simulator does not cover: Bulwark's protection, the finisher's heal, and a real fight, where people miss.

## 7. The first legendary: Heartwood of Pallas

**Why this one.** The gap between what it does and what it shows is the widest of the 26.

- Hunt takes 2% of the target's missing health **for each stack, with no cap**. Ten stacks on a Wither at half health is a hit of about 420 before Magic Resist. It looks and sounds exactly like a normal arrow.
- It has every kind of beat we need to prove: a stack that builds, a long draw, a projectile, an impact that must grow with the damage, and a cooldown. What works here is reused by most of the others.
- It is a bow, so there is no sword animation in the way, and a single player can test all of it.

**Runner-up:** Divine Sunderer. It is the most satisfying melee hit to fix, but it is one moment, so it would prove less.

### What you would see

The material is thorn: black-violet wood with magenta light in the cracks, taken from the bow's own colours.

| Beat | Now | Then |
|---|---|---|
| **Each arrow** | 6 souls and the text "Corruption: 7" | A **thorn grows in a ring round the target**, one per stack, so you can count them. Dark veins spread over its body at 1, 4, 8 and 13 stacks. In the last 1.5 of the 5 seconds the ring wilts, so you see you are about to lose it |
| **Drawing** | nothing | The view narrows slowly, splinters of light are pulled into the grip, the wood creaks for as long as the pull lasts |
| **Ready (1.75 s)** | an XP-orb ding | The draw dies away into the small creaks of a bow held bent. The core of the bow lights up and stays lit while you hold |
| **Loosing** | the normal bow sound | A deep snap, a small kick of the camera, a thin ring where the arrow left |
| **In flight** | a plain arrow | A dark bolt with a crimson edge and a tail that fades behind it |
| **The hit** | 6 souls | The ring closes, and **thorn branches burst out of the far side of the target**, hold for half a second and crumble to embers. The number and length of the branches follow the share of health it took |
| **A miss** | nothing | A few dead thorns where it landed and a dull knock. The stacks stay, and now you can see that they do |
| **Other players** | 6 souls | The ring, the veins, the bolt and the burst. Not the camera or the screen edge |

The sounds are made by our own script, like the art. **I cannot hear them**, so I can check their level and shape, but you have to say whether they are good.

### Built, 2026-12-22

All of the table above is built, on the branch `claude/combat-spectacle-0370c0`. No number or cooldown changed.

- **Hunt's size on screen:** 5 to 14 branches and 1.2 to 3.2 blocks of reach on a person-sized target, by the share of its health the hit took. Most of them lean out sideways, because the shooter stands straight in front and would not see them otherwise.
- **More than 13 stacks:** a second ring outside the first, up to 26 thorns. Past that the ring stops growing and the stacks do not. The number itself is no longer shown anywhere.
- **Limits:** one packet per moment and none per tick; at most 64 marked targets, 32 bolts and 24 bursts drawn at once; at most 32 particles in the first tick of a hit and 8 a tick after.
- **Hunt pierces** (question 5): it goes through everyone in its way until it meets a block. Each pays for their own stacks, once, and gets their own burst. A boss alone takes exactly what it took before, and a boss made of parts, like
  the Ender Dragon, is struck through one part only. As with the game's own Piercing, a raised shield does not stop it.
- **Settings:** `cameraMotion` and `otherPlayersEffects` in `ascension_combat-client.toml`.
- **Where:** `client/spectacle/` draws, `internal/spectacle/` names the moments, `tools/generate-combat-effects.py` and `tools/generate-combat-sounds.py` make the art and the sounds.
- **A fault this turned up, fixed:** Heartwood and Galeforce drew the same picture in every state. Their drawn models inherited the resting model's loader, and NeoForge's layered loader keeps the first textures it is given.

### Smooth legendaries (Sanchit, 2026-12-22)

Sanchit asked for the legendaries to look less pixelated, and after seeing Heartwood said to go on with all of them. The state of that work is section 11.

## 8. How it would be built

- **One small packet per moment**, never per tick: which moment, who, where, which way, how strong. Every later item adds a moment, not a packet. The server still decides all of it.
- **Tier 1** (`ascension-combat`): the drawing, particles, sounds, camera and settings, with the game's own rendering and NeoForge's events. No mixin and no third-party mod.
- **Tier 2:** only the body animation of a finisher. player-animation-lib is MIT-licensed, and Better Combat already brings it into the pack. A small jar of its own (`ascension-compat-playeranimator`) is cleaner than hiding it in the Better Combat one, because
  it would also work without Better Combat. The animations are our own.
- **ADR-0007:** the client remembers entity numbers, never entities. It forgets them on leaving a world, and there is a fixed ceiling on live effects.
- **Mobs drawn by GeckoLib** do not take the veins, since they do not use the game's own mob renderer. The thorn ring works on any mob, so the count is never lost. Seen on an Enderman Overhaul enderman.
- **Order:** Heartwood, then you see it. Then the marks from section 3, the other actives, and the passives. Ultimates and finishers are approved as designed (2026-12-22) and start in a later turn.

## 9. Found on the way, not fixed

Read from the code. Only the first has been looked at in a game.

1. **Fixed with section 7: our three bows never showed their drawn pictures and never zoomed.** The game registers "is being drawn" for its own bow only, and we never registered ours. One fix covers Heartwood, Galeforce and Mortal Reminder, and all three were seen drawing in a client.
2. **Fixed: Hunt did not pierce**, though its tooltip says so (question 5).
3. **Unending Despair is drawn over 3 blocks and hits over 6.**
4. **Riposte says "stunned"**, but the attacker is only slowed very heavily and can still hit you.
5. **Grievous Wounds has no icon**, so a player who has it may see a missing texture.
6. **Guardian's Wing's 5 minute rest is shown nowhere.**

**Was a fault after all, mended 2026-12-24:** Rocketbelt and Galeforce said "dash" and teleported. Sanchit wants the player seen travelling, so both are real movement now (section 12, "The dash"). Wraithblade stays a blink.

## 10. What was checked

| | |
|---|---|
| Read in the code | Section 2, section 9, and the drawing hooks section 8 relies on |
| Run | `time-to-kill.py` (two new options, `--ultimates` and `--finishers`) and `check-balance.py`: 0 problems |
| Seen on a dedicated server | 444 checks, 0 failures (`damage-checks.txt`). 23 are Heartwood's: each moment is told once, Hunt still takes 2% of the missing health for each stack, it goes through three zombies in a line, and it takes no more from a Wither or a Warden than one hit. The Ender Dragon's parts were checked without a real shot |
| Seen in a client, shaders off | Every row of section 7 in pictures: the bow at rest, drawn and ready, 1 to 13 stacks, wilting, flight, hit, crumble, miss, night, four other mobs |
| Seen in a client, shaders off, after Hunt pierced | One Hunt through three husks in a line, each with its own burst, the bolt going on to the wall |
| Seen in a client, Complementary on | The same stages of section 7, but not the piercing, and before the last three fixes (each bow state's own picture, no bolt inside the shooter's view, a tail that reaches the target) |
| **Not seen** | A second player's view. Moving targets and a real boss. The camera kick and the narrowing view as motion: only stills were taken. The settings turned down |
| **Not heard** | All 15 sounds. The script checked only their length, level and pitch |

## 11. Smooth legendaries: done, seen and next

Each weapon becomes a 3D model swept along curves with a 128x128 texture, and a 64x64 icon drawn from the same model. `tools/generate-smooth-weapons.py` has one section for each (add `--preview DIR` to see it without the game),
`tools/smooth_weapon.py` holds what they share, and `WeaponClient.smooth()` lists them for the game. In a dev client `/classic` switches all of them to the old 16x16 items (or, for the last three, the box models of `tools/generate-combat-models.py`) and back; a released game cannot. `bow-pairs.txt` takes old and
new pictures of the items named in `SpectacleShots.COMPARED` and times forty of each.

| Item | Built | Seen in a client |
|---|---|---|
| Heartwood of Pallas | Model, drawn shape, ready light, icon, the player's arms in first person | All of it, with shaders off and on. Its own smaller hand on the string too (2026-12-23): the target stays clear |
| Galeforce | Model, drawn shape, icon, arms | The same |
| Mortal Reminder | Model, drawn shape, icon, arms | All of it, with shaders off, and drawn in third person with shaders on |
| Divine Sunderer | Model, icon | First person at rest, third person, on the ground, in the inventory, third person with shaders. Swinging, through Better Combat, in first and third person (2026-12-23) |
| Darken Blade | Model, icon; held smaller and further out in first person since 2026-12-23 | First and third person, on the ground, in the inventory, third person with shaders. The new hold in first person, old and new side by side, shaders off. Swinging, through Better Combat, in first and third person (2026-12-23) |
| Wraithblade | Model, icon | First and third person, on the ground, in the inventory, third person with shaders. Not while swinging |
| Endless Hunger | Model, icon | First and third person, on the ground, in the inventory, third person with shaders. Not while swinging |
| Ragefang | Model, icon | First and third person, on the ground, in the inventory, third person with shaders. Swinging, through Better Combat, in first and third person (2026-12-23) |
| Veigo's Blade, Darius's Axe, Spear of Shojin | Model, icon, in place of the box models of October. The axe and the spear are held a little smaller, so that the edge stays off the crosshair and the whole claw shows | First and third person, on the ground, in the inventory, shaders off (2026-12-23). Not with shaders on, and what they cost has not been timed. Swinging, through Better Combat, in first and third person (2026-12-23) |

The worn and off-hand items keep a flat icon, now 64x64, painted by `tools/generate-sharp-icons.py`; `/classic` switches them too.

| Icon | Built | Seen in a client |
|---|---|---|
| All fifteen | Yes | In the inventory, old and new (2026-12-23) |

No legendary shimmers any more, enchanted or not (Sanchit, 2026-12-23): `CombatContent.legendary()` sets the game's own override to false. The gold name, the Legendary line and the drop beam come from elsewhere and stay. `DamageChecks` holds all 26 to it (496 checks, 0 failures, 2026-12-23), and enchanted ones were seen without it in a client, beside an enchanted vanilla sword that keeps its own.

**Next:** the weapons, icons and swings are approved (Sanchit, 2026-12-23), and Darius's Axe keeps its leap. Section 12 has what came after.

**Cost**, forty husks in view, milliseconds for a frame (6.8 with empty hands for the first three, 5.6 to 6.0 in a later run for the others):

| | Old | New |
|---|---|---|
| Heartwood of Pallas | 8.3 | 11.7 |
| Galeforce | 8.2 | 10.6 |
| Divine Sunderer | 7.6 | 11.3 |
| Mortal Reminder | 6.6 | 8.8 |
| Darken Blade | 8.2 | 8.5 |
| Wraithblade | 6.6 | 7.8 |
| Endless Hunger | 6.6 | 7.5 |
| Ragefang | 6.5 | 9.4 |

So a smooth weapon costs 0.05 to 0.12 ms, and an old one 0.02 to 0.06. It was 0.35 before all of a kind were drawn in one piece and those past 7 blocks got a lighter shape.

**The kick of 2026-12-23: our script's doing, not a bug a player can meet.** A click in the picture script got the test player disconnected with "Attempting to attack an invalid entity".

- *What was attacked:* the player themself. The server disconnects anyone who attacks a dropped item, an experience orb, an arrow or themself.
- *Who chose it:* the game's crosshair. It aims from whatever holds the camera and leaves out only that. The script had put the camera in a stand-in 2.6 blocks away, looking at the player. Better Combat passes on what the crosshair is on, without asking whether it is the player.
- *Is it the weapon?* No: a vanilla diamond sword clicked from the same stand-in is kicked too.
- *Can a player do it?* Not found possible. In play the camera is the player, in F5 as well, and none of the 68 mods in the dev client moves it to anything else (read from their class files; Cataclysm's grabs only hand it back to the player, and Create's Ponder swaps it for one drawing call). Four clicks each with Veigo's Blade and a diamond sword at husks among dropped items, arrows and experience did nothing.
- *Since then:* the script swings from beyond reach, and every dev script closes the game when it is disconnected, so a kick cannot hold up the machine. `swings.txt` runs the swings and this test; its last click is meant to be kicked.

**Open:**
- The smooth weapons have not been seen with a second player or in the left hand.
- Darius's Axe: the second hit of its combo is Better Combat's heavy slam, a leap that leaves the player flat behind the axe for most of a second. Its data chose that in October, and Sanchit keeps it (2026-12-23).
- The dev client does not load `ascension-compat-bettercombat`: it is missing from the list in `modules/compat/chunky/build.gradle.kts`, so there our weapons swing the vanilla way. Players have the jar.

## 12. Gold, sound and things worn (Sanchit's wishes of 2026-12-23)

**Status: built. What has been seen in a client is in the table at the end of this section.**

### Dropped legendaries

The beam that could be seen across the map is gone. The item itself shines, a soft golden light stands round it, and the blocks beside it are lit a little.
Sanchit picked this one, the halo, on 2026-12-24; the turning rays and the bright ground are out of the code. A dev client's `/classic` still shows the old beam.

**It can still be found:** the item is drawn out to 48 blocks (the game stops at 16), and from about 12 to 96 blocks it carries a small star of light. `LegendaryDrops`, `GroundLight`.

### Stasis: Zonia's Hourglass and Guardian's Wing

The player turns to gold in the pose they were caught in, with their armour and what they hold, and shines: a halo, rays, a clock's dial at their feet, light on the ground, gold motes that hang still in the air. At the end the gold runs off them in scales, from the head down, in half a second, and the motes fall.
The player's own screen gets gold edges and the camera glides out to show the statue; with camera motion turned off in the settings it stays.
**Guardian's Wing** is the same gold with two feathered wings that arch behind the player while it lasts and open wide as they come back.

- **The rules are the same:** 3 seconds, 30 seconds' rest.
- **The player no longer rises two blocks.** A statue stays where it was caught. They cannot jump either.
- **A bug is gone:** quitting the game in stasis saved the player invulnerable for good. Leaving now lets go, and anybody saved that way is freed at their next login.
- **Frozen means frozen** (Sanchit, 2026-12-24). In stasis nothing works: no blow, no bow, no food, no item used, no block placed or broken, no ability, no
  ultimate, no Cloudstep jump, no dropping, no swapping hands, no open chest. A bow that was drawn is let down. The server refuses each of them
  (`Stasis.holds`), and the player's own game lets go of the keys so that nothing even looks started. All of it works again the moment it ends.

`Statues` draws the player once, keeps what was drawn, and replays it in gold, so armour from any mod turns to gold as well. `Stasis` is the server's side.

### Sound

`tools/generate-combat-sounds.py` makes all of it from nothing: no recording, League's or anybody's. Stasis is the **bell** (Sanchit's pick, 2026-12-24): a beginning,
a shimmer that loops while it lasts, and an end. `--listen DIR` writes short .mp3 files to listen to.

**Heartwood is a bow of old dry yew** (Sanchit's pick out of three, 2026-12-24). He did not like the first sounds: nothing in them was a bow, least of all the draw.
`tools/generate-bow-sounds.py` works them out of the physics: wood fibres and string that take up strain and slip. The thorn, the burst and the miss are the old ones.
The other two directions, a living limb and a cord of sinew, are out of the tool; commit `407e7dc` still has them.

| What the player does | What is heard |
|---|---|
| Pulls the string | One sound as long as the pull, 35 ticks. Let go early, or with another item taken in hand, it is gone within a tenth of a second |
| Keeps it drawn | The bent wood creaks on, round and round, until it is let go |
| Looses a Hunt | The string and limbs, then the shot going by: that sound travels with the arrow and stops when it does |
| Strikes somebody, or the ground | The bolt going home, with the burst if there were thorns, or with the dead thorns of a miss |
| Looses an ordinary arrow | The same string, softer |

Chosen without Sanchit, each easy to turn round (`client/spectacle/HeartwoodSounds`):

- **The heartbeat at "ready" is gone.** The shot he heard and picked had none. What tells the ear now is that the draw ends and the wood goes quiet; the core still lights.
- **Every draw is heard,** also in the fifteen seconds while the Hunt rests, at 60%. A bow that creaks only sometimes sounds broken.
- **Ordinary arrows leave with this bow's string** in place of the game's own bow sound, at 60%, so that it is one bow. No other bow is touched.
- **Other players are heard drawing** too, within 16 blocks, as loud as the setting for other players' effects says.

### Sterak's Harness

A plated fist over the player's own forearm, on the off hand, whether it is held there or lies in the relic slot. The other hand's weapon is not touched. When **Lifeline** gives its shield the stone on its back bursts into red light and the whole fist glows; while the shield holds it beats like a heart.

**Better Combat empties the off hand while a two-handed weapon is held** (Veigo's Blade, Darius's Axe, Spear of Shojin, Darken Blade): the mod answers "nothing"
to whoever asks what is in it. So Sterak's Harness and Zonia's Hourglass do nothing in the off hand beside one of those four, and do not show either. In the
**relic slot** they work beside every weapon. Sanchit left that as it is (2026-12-24): relics beside a two-handed weapon count from the relic slot only.

**It holds things.** Worn out of the relic slot with a shield, a torch or a tool in that hand, the player's arm reaches up into view with the gauntlet closed
round it. The game shows no arm there by itself, so until 2026-12-24 the thing in the hand hid the gauntlet. Food, maps and bows keep the game's own hands or ours.
Seen from outside, a torch was inside the fist from end to end, because this fist is twice as wide as a hand. Small flat things are held four pixels further out now (`WideFist`).

### Zonia's Hourglass, the item

A smooth hourglass of gold and glass with sand that glows, held upright in the hand. Out of the relic slot it hangs at the belt.
`tools/generate-worn-models.py zonias_hourglass` writes it.

### Worn legendaries

All thirteen were flat 64x32 pictures on the game's armour boxes. Each is now a shape of its own with a 256x256 texture, on whoever wears it: players, armour stands, zombies. A child keeps the boxes, because its body has other proportions.
`tools/worn_armour.py` has the shapes and the paint, `tools/generate-worn-models.py` writes them (`--preview DIR` draws them on a mannequin), and `WornArmour` hangs them on the body.

### The dash

Galeforce and Rocketbelt carry the player six blocks in a quarter of a second, along the way they face; looking up or down changes nothing.

- **It is walking, only faster:** walls and steps of a whole block stop it, slabs and stairs do not, and a sneaking player stops at an edge.
- **It is no trick against falling:** what was fallen before still counts, and past an edge the fall goes on.
- **On an elytra** it carries the player on without making the glide faster.
- **Not from a boat, a seat or a bed.** The key then does nothing, and no cooldown is spent.
- Everybody sees the player travel, with cut air behind Galeforce and burning fuel behind Rocketbelt.
- Ambush and Drop In count it, as they did the teleport.

**When something is in the way:**

| In the way | What happens |
|---|---|
| A wall, a shut door, a fence or its gate, a step of a whole block | The player stops dead in front of it, unhurt; the rest of the dash is lost. A door stays shut |
| A wall met at a slant | They slide along it, as long as they go more along it than into it (up to 60 degrees off); steeper than that they stop |
| A slab, a stair, a carpet | Up and on, if they are on the ground. In a jump a slab stops them like a step |
| A mob or another player | They go through it, as walking does. It neither stops nor hurts, but the mob can hit |
| Water | Not slowed |
| A cobweb | Caught in it |
| A ledge | On at the same height until the dash is over, then they fall, with the usual damage. Sneaking, they stop at the edge |

The cooldown is spent in full whatever is in the way, because the server starts it with the key and is never told how far the player got. For the same reason Galeforce's
shot flies and Rocketbelt's burst goes off half a second after the key, wherever the player stands then.

**Through the player's own eyes** (2026-12-24, after Sanchit asked to see it):

- Soft streaks of air, or of fire down at the belt, hang along the way still to go and rush past on every side, never in the middle (`DashRush`). Before, the dasher saw nothing
  of their own trail: it lies behind them.
- The view widens by up to 18% (it was 12% and slow to come), by the game's own setting for that and by ours for camera motion.
- The dash counts no strides. It counted a block and a half of them in one tick, which made the view jump up and down and ran five footsteps together.
- Galeforce's arrow leaves from the bow and the launch's puff stays behind. Both were right in front of the eyes. Close to a wall the arrow still leaves from the eyes.
- A dash out of a run or a jump runs out into the speed it came from. In the air it ended a quarter slower than the jump had been.
- A mob the eyes pass through is not drawn while they are inside it, or its red inside would fill the view.

The server decides and says so once (`Dash`, `DashPayload`); the player's own game does the moving (`client/Dashes`), because that is what moves a player in this game.
**Why the first dash never moved anybody:** it pushed the player on the server and never told their game. That is why it became a teleport on 2026-09-20.

### Ultimates, the server's side

The rules of section 4 are in `internal/ultimate`: 80 seconds of fighting hostile mobs, five minutes' rest, half the charge lost with a death, the four moves, half and a quarter for the second and third on one boss within 20 seconds, at most 30% of a player's health.
How they look, their key and their sounds are in section 13. Until then they were off; now they are on (`ascension_combat-ultimates-server.toml`, `allowed`).
Two things the design left open were chosen here: with nobody to hit, nothing starts and nothing is spent; and a fourth ultimate on the same boss is halved once more.

### What has been seen

| | In a client | On a dedicated server |
|---|---|---|
| Dropped legendaries, the halo | Yes, 2026-12-24: day, night, cave, 30 blocks; shaders off, Complementary, our own pack | Nothing to check: only drawn |
| Thirteen worn pieces, front and back, two full sets | Yes, 2026-12-23, shaders off | Nothing to check: only drawn |
| Stasis, from outside and through the player's own eyes; Guardian's Wing | Yes, 2026-12-23: shaders off, Complementary, our own pack. The wings' last pose with shaders off only | See the next rows |
| Sterak's gauntlet beside a free hand, a bow and Darius's Axe; Lifeline's flare; the 3D hourglass | Yes, 2026-12-23, the flare with shaders off only | The shield's rule, as before |
| Stasis: locks, no harm, released at logout, old saves freed | | Yes, seven checks |
| Frozen: each thing refused in Zonia's and in Guardian's Wing's stasis, and working again after it | Only that the keys are let go | Yes, 2026-12-24 |
| The gold running off | Yes, 2026-12-24, day and night | Nothing to check: only drawn |
| The dash | Yes, 2026-12-24, by a scripted client on a dedicated server with 100 ms each way: 23 checks, no failures (open ground, wall, step, slab, fence, gate, door, water, cobweb, a zombie, a wall at a slant, a ledge while sneaking and not, a fall, elytra, boat, paraglider). Not on a ship's deck, and no second player has watched one | The rules around it, in part: see "Open" |
| The dash through the player's own eyes, on free ground, out of a jump, into a wall and a zombie and over a ledge; both items | Yes, 2026-12-24, shaders off, at 120 pictures a second of the game's time | |
| The gauntlet with a shield, a torch, a stone, a pickaxe and an apple in that hand | Yes, 2026-12-24, through the player's own eyes and from outside | Nothing to check: only drawn |
| Heartwood's sounds follow what the player does | Yes, 2026-12-24: 20 checks of what the game played and for how long, no failures. **No person has heard them in the game yet**, only the .mp3 files | |
| Ultimates' rules, finishers' rules | Section 13 | Yes, section 13 |

`damage-checks.txt` as a whole: 572 checks on 2026-12-24, no failures.

**Cost** (dev client, 1600x900, shaders off, RTX 4060 laptop; other sessions used the machine at the same time, so read these as about right):

| What is in view | Adds to a frame |
|---|---|
| Twelve dropped legendaries, the halo | 0.5 to 0.6 ms more than the same twelve with the old beam |
| The same, by part | the items made brighter 0.06 (it was 0.60), light on the ground 0.09, halos and stars 0.06 |
| One legendary's picture in the hotbar or a menu | 0.002 ms. It was 0.018, so a full hotbar took 0.16 |
| One of the smooth weapons in the player's own hand | 0.2 to 0.4 ms |
| Sterak's gauntlet on the own hand | about 0.5 ms, with 961 faces; it had 1,578 and looks the same |
| A player close by in a full set | about 1 ms; past seven blocks a simpler shape is drawn |
| A golden statue in a full set | 1.8 to 2.7 ms, for the three seconds it stands |
| None of these in view | nothing |

**Where the drops' time went:** a picture with a layer that glows calls itself three-dimensional, so those were still drawn whole, rim and all: a sliver for every step along
the edge of a 64x64 picture, some hundreds of faces an item. The same slivers were drawn in the hotbar and in every menu, where nobody can see a rim; there a legendary is its flat
front now (`models/item/<name>_flat.json`, written by the two icon tools).
**Tried and taken out again:** leaving out the faces of weapons and worn pieces that turn away from the eye. It left holes one could see and saved nothing that could be measured.

Nearly all of it is the processor's work and not the graphics card's (0.03 ms for the drops). `client/dev/Meter` times one piece at a time and takes the middle one of all frames.

**Open:**

- Sanchit has not heard any of our sounds in the game, nor said yes to the four choices under "Sound".
- The two dash sounds are Sanchit's picks (2026-12-24): a gust for Galeforce, a turbine for Rocketbelt with a vent for the burst half a second later. They stay on the player, so that a dash does not run
  away from its own sound. What the other legendaries play, and what they should, is in `legendary-sounds.md`. Runes, growth and magic: a proposal waits for his answer in `power-rework.md`.
- That a dash goes through mobs has his yes.
- A dash on a moving ship's deck, and one seen by a second real player.
- The pale column in our test world, which we had put down as unknown, is FTB Chunks' marker in the world, not ours: it was gone with that mod's `in_world_waypoints` off, and the mod itself has left the pack since.

**Next, in this order** (written 2026-12-24, 7:30 am):

1. **Sanchit looks and listens:** Heartwood's sounds as the game played them (`combat-window-2` in the shared notes folder) and the dash through the player's own eyes (`combat-window-3`).
   He likes the dash from outside, and is content with the end of the stasis and with the claws through a shield as they are.
2. **A dash on a moving ship's deck,** which needs a ship in the test world.
3. Ultimates and finishers: section 13.

## 13. Ultimates and finishers, built (2026-12-24)

**Both are in the game and on.** Sanchit wants both in 1.0. The rules are those of sections 4 and 5; this section says how they look, what was decided on the way, and what has been seen.

### Ultimates

| Part | What it is |
|---|---|
| Key | **G** in our pack, none by default for anybody who uses the jar alone. Curios gave it up (`docs/technical/controls.md`) |
| Ring beside the hotbar | The move's own sign in a ring that fills while you fight, in your path's colour. Full: it glows, pulses once, sounds once and names its key. Resting: grey, and the minutes, then the seconds. Nobody sees it before the fifth milestone |
| **Last Word** | A mark on the ground, and a ring that closes in on it as the time runs out. Your weapon forges itself from its tip up, hanging before you, and falls. The ground breaks into slabs, the iron stands there, cools, and burns away |
| **Nobody Saw** | You are gone, shadow and all. A dark crimson copy of your weapon cuts each foe in turn, and you step out behind the last one |
| **Falling Sky** | A piece of night with stars that join into your weapon's outline. It comes down as eight dark stones that stay stuck in the ground |
| **Hold Here** | Eight copies of your weapon plant themselves round you and a ring of plates lies between them. After five seconds they close in on you, and the blow goes out from there |

Decided on the way:

- **Nobody Saw always makes five cuts.** With fewer than five enemies it goes round again, and each takes no more for it. Against a boss alone it was one cut, and then two seconds of nothing.
- **An ultimate's blow is not a hit with your weapon.** The weapons' own effects do not answer it. Falling Sky's eight stones with Veigo's Blade would each have taken 4% of what the target had left, on top of what
  was agreed. Checked with every weapon we have.
- **Dark first, light upon it.** Light can only brighten, so against a bright sky violet and crimson turned white. Each cut and each falling stone lies on a dark shape of its own, and it is put on the screen at once,
  because Iris otherwise sorts it on top of the light.
- **An ordinary item takes the colour itself.** An iron sword is nearly white already, and light added to white is not seen.
- **The server's setting has a new name** (`allowed`, not `enabled`): a server that ran a beta has a file that says "off".

### Finishers

A mob that your next swing would kill shows a jagged crack of light on its breast, in your path's colour, for your eyes only. The first time, a note at the top right says what to press.

| Weapon | What happens |
|---|---|
| One-handed | A dark copy of your weapon comes from over your shoulder and goes through it |
| Two-handed (axes, the mace, Darius's Axe, Veigo's Blade) | It stands up beside the mob and comes down through it |
| Bows, Ragefang, Darken Blade, Divine Sunderer, or the Aetherwright path with anything | **Unmaking**, from up to eight blocks: it is lifted, light opens at its neck, shoulders, waist and knees, and it comes apart in dark pieces that go out one at a time |

- **The mark is only sent when something is hurt,** never on a timer. It goes when the mob heals, when you change weapon, or after twenty seconds.
- **Tags for pack makers:** `ascension_combat:finisher_immune` (mobs), `ascension_combat:unmaking` (weapons). Those for the kinds of weapon are in section 14.
- **Your body does not move yet.** It does since the same evening, for Last Word and the sword: section 14.
- **The view leans in a little** while you stand still. The game took the standing still for a great slowness and zoomed to half.

### What has been seen

| | In a client | On a dedicated server |
|---|---|---|
| The ring, three states, four paths | Yes, 2026-12-24 | |
| Four moves, through the player's own eyes and from outside, with eight weapons | Yes, 2026-12-24, by day, shaders off, on flat ground against four zombies | Rules: yes |
| Finishers: all three, own eyes and from outside, six weapons | Yes, 2026-12-24: mark, note, weapon, cut, death, the 5% health | Rules: yes, 22 checks |
| All damage checks | | 661 checks, no failures |
| **Not seen** | Shaders on. Night, slopes, caves, water. A real boss. A second player's view of either. On a ship | A real second player |
| **Not heard by anybody** | Fifteen new sounds. The game started each at the right moment, and the films carry them | |

**Cost** in the middle frame (dev client, 1280x720, shaders off, RTX 4060 laptop): Hold Here, eight weapons for five seconds, 0.6 to 0.7 ms of the processor's time; Last Word 0.17 to 0.32; the other two 0.12 to 0.15; at most 0.06 ms of the graphics card's.
Nothing at all while none is shown.

## 14. The character acts (from the evening of 2026-12-24)

Sanchit's review of section 13 (`plans/combat-review-2026-12-24.md`): the ideas stay, but the player has to do something. A copy of a weapon that acts by itself beside somebody who stands still "looks very odd".
Last Word and the sword's finisher came first. **He loves both (2026-12-25): they are set.** The other three ultimates and a finisher for each kind of weapon followed in their way in the same night:
the character acts, the view stands low behind, there is one held moment and one great image. Section 13 tells what was there before.

### Aiming

| What you do | What happens |
|---|---|
| **Tap G** (up to a fifth of a second) | The ultimate starts at once: on what you look at; or else, of the enemies in front of you, on the one with the most others round it; or else on the nearest |
| **Hold G** | The view draws back over your right shoulder. A mark on the ground shows where it lands and how wide, and everybody it will hit has a red ring underfoot and a sign overhead. Grey means nobody. It locks on to an enemy you look at |
| **Let go** | It happens there. With nobody in it nothing happens, and nothing is spent |
| **Right-click or Escape** | It is let be. Nothing is spent, no menu opens, and letting go of G afterwards does nothing |

- The client only says where it aimed. **The server decides:** within 24 blocks, in sight, somebody hostile there. Checked: through a wall, too far, a cow, a place that is no place.
- After the move the view glides back to what you had, first person or third, front or back. In a tight place it is drawn in, and it chooses the side that has room.
- `ultimateCamera` in `ascension_combat-client.toml` switches the drawn-back view off; `cameraMotion` turns the shaking down, up to 5 degrees for an ultimate and 2 for everything else.

### Last Word

| Tick | You | The world |
|---|---|---|
| 0 to 10 | Raise your weapon in both hands, point down, and arch back | The mark on the ground |
| 14 | **Drive it into the ground** | Small slabs break up round it, dust, and a crack of glowing iron runs from it to the mark |
| 16 | Hold on to it with both hands | What stands on the mark is pressed down and cannot leave. The sky opens over it |
| 18 to 26 | Hold on, straining | The great weapon slides out of the sky, and stops |
| 30 | | **It comes down.** For three ticks nothing in the whole move is moving. The server's blow falls at 31, when it is seen |
| 33 | Are pushed back by it | The wave, slabs, dust, a little blood; everything small is thrown |
| 42 to 54 | Stand up and pull your weapon out | The great one cools, and burns away until tick 88 |

- The player **stands still for 2.7 seconds** ("rooted"), **takes half damage, and nothing pushes them.** They cannot strike meanwhile. It needs firm ground: not in the air and not from a saddle.
- **The mark goes along with whom it was laid on** until just before the blow, so that nobody walks out of it by chance. Something big gets a bigger weapon out of a higher sky (10 blocks long for a zombie, up to 19).
- **Aboard a ship** the mark lies on the deck and all of it goes along with the ship; under a roof the hole opens in the roof. Sable answers a ray with the place where the ship's blocks are kept, so `Sight` asks again with half the line until it knows how far away the deck is; nothing here depends on Sable.
- Everybody near sees all of it, and within 16 blocks their view shakes a little too, half as much as yours at most.

### Nobody Saw

| Tick | You | The world |
|---|---|---|
| 0 to 8 | Sink into a low stance, the blade far out behind you | It darkens. They stand still |
| 8 | **Are gone**: your outline stays for a moment and breaks up | |
| 10 to 28 | Flicker up behind one and then the next, five times, one cut each, shared among whoever is near | A thin line of light where each cut went. Nobody is hurt, and nobody has noticed |
| 29 | | One black picture |
| 31 to 42 | Stand behind all of them, with your back to them, and lay the weapon on your shoulder | Quite still |
| 43 | Do not look round | **All five cuts open at once**, jagged and black with a burning rim, larger than a house. All the damage falls in this tick |

- Rooted for 2.6 seconds, and nothing can hit you while you are gone. Alone against one boss all five cuts are its own.

### Falling Sky

| Tick | You | The world |
|---|---|---|
| 0 to 12 | Rise a little above the ground, the weapon goes up | A star chart lies on the ground under them. They are held for 1.9 seconds, and look up |
| 14 | Hold up a hand with a star in it | |
| 17 to 21 | | **The sky cracks like a pane of glass**, and its pieces come loose. Behind them is another sky, deep, that moves as you walk past |
| 21 to 30 | Take hold: threads of light run from your hand to the pieces | They hang there, with the day still on them |
| 31 | **Pull it down** with both arms | The splinters come down one after another, through whoever stands there |
| 41 | | The last one, as tall as a tree. It stays standing in the ground |

### Hold Here

| Tick | You | The world |
|---|---|---|
| 0 to 12 | Turn your weapon over and drive it into the ground | |
| 13 to 20 | Stand up behind it, both hands on it, the chin up | **Twelve steel shields, twice as tall as you, break out of the ground round you.** Whoever is no friend is set outside |
| 20 to 57 | Stand your ground | They beat on the wall, and it does not mind. Friends inside take a quarter of the damage, and so do you |
| 58 to 66 | Lift it. For a breath nothing moves | The grooves of the shields light up |
| 71 | Bring it down | **The whole wall falls outward**, on everybody who stood before it, out to eight blocks |

- Rooted for 4.1 seconds, instead of being free in a ring that lasted five. Bosses are not kept out and not thrown.

### Finishers by weapon

What is in the hand decides (`FinishStyle`). A bow always shoots; with everything else somebody whose main rune path is Aetherwright takes it to pieces from afar, as before.

| Weapon | Name | What happens | Seconds, kill at |
|---|---|---|---|
| Swords, and everything not named below | *Already dead* | Below | 1.9, 1.6 |
| Axes, Darius's Axe | **Headsman** | The axe hooks its leg away. Your foot on its back, the axe goes up slowly, and comes down. It stays standing in the ground while you stand up; then you take it back | 2.7, 1.5 |
| The mace | **Nail** | You sweep its legs away and put a foot on it. The mace held out over it in one hand. The hand opens | 2.5, 1.6 |
| Bows and crossbows, from eight blocks | **Without looking** | You shoot straight up, turn round and walk. Three steps later the arrow comes down through it behind you | 2.5, 1.8 |
| The trident, Spear of Shojin | **Pinned** | You throw it, and it hangs on the spear in the ground. You walk up without hurry, set a foot against it and pull the spear out | 2.4, 1.9 |
| Endless Hunger | **Three more steps** | Low past it with one cut, and the blade held out flat while it drips. It walks three more steps before it comes apart | 2.4, 1.7 |
| Darken Blade, Divine Sunderer, Ragefang | *Unmaking* | From eight blocks, as in section 13 | 1.2, 0.8 |

- **Tags for pack makers** (`ascension_combat`, items): `finisher_axe`, `finisher_mace`, `finisher_spear`, `finisher_sickle`, `unmaking`. The first two and the trident come with the game's own weapons; our Cataclysm jar adds its spears and hammers.
- **The weapon can leave the hand.** A motion file says so in its channel `held`; what flies, falls or stands in the ground is the item itself, drawn from exactly where the hand let go of it.
- **The mob's body is the move's** from the moment it falls: a likeness of it lies, hangs or comes in two, and the game's own picture of it is not drawn. What walks on four legs rolls on to its side instead of falling over its feet, and
  keeps its head. If something saves its life after all, it stands there again.
- You walk by yourself in two of them. A wall or an edge stops you, and the move goes on from where you are.
- **Without the library that moves the body** (our own pack always has it) everything happens at the same moments and is seen from the same places, but you stand upright in it: the game's own swing marks each stroke, and the spear that
  sticks in the mob is drawn although one is still in your hand.

### How they go

Whoever falls by a finisher or by an ultimate lies there, sinks into the ground with a little dust of its colour, and is gone. The game's white cloud is left out: it came when the view was back at the player's eyes and filled the picture
(`QuietEnd`, 2026-12-25). It takes no mixin: the server tells of the cloud twenty ticks after the death, and this client lets go of the mob four ticks before that. What it drops, what it is worth and when it is gone for the server stay as they
are. Bosses (`c:bosses`, `finisher_immune`) keep the end they have.

### The sword's finisher

You stop, bring the blade up before your face, and light runs along its edge. One step through the enemy, and one cut. You stand with your back to it. It does not know yet. You shake the blade off, and it falls.

- 1.9 seconds instead of 1.2; the kill comes at 1.6. Until the cut a hard blow still breaks it, as before; after the cut nothing does.
- The game shows another player's steps a few ticks late, so for a bystander the cut is drawn two ticks later than for the one who makes it.
- The cut leaves its light where the real blade passes, so without the library that moves the body there is a line of light and no arc.

### What has been seen, and what it costs

Films in the notes folders `combat-window-8/` and `combat-window-9/` (night of 2026-12-24 to 25), taken in a running client on a meadow made level, with a stand-in as the second player.

| | |
|---|---|
| **Seen in a client** | Last Word and the sword's finisher on the player's own screen and from a bystander's eyes, by day and at dusk with Film on, against seven mobs, the Netherite Monstrosity and a Ravager. Last Word on a ship that lies still, on one that sails, under a roof three blocks high, and by a left-handed player. Nobody Saw, Falling Sky and Hold Here on the player's own screen, by day, shaders off, against seven mobs. The five finishers by weapon on the player's own screen against a zombie; Headsman and Nail against a Ravager too; Headsman and Pinned from a bystander's eyes. The quiet end after all four ultimates and six of the finishers, on the player's own screen, on mobs of ordinary size |
| **Seen with two real clients** (2026-12-25, `two-players.txt` in `docs/technical/dev-environment.md`) | A dedicated server and two clients, each with its own player: the four ultimates and the seven finishers from a second player's eyes, by day, shaders off. That player sees the body move, the weapon and the effects, hears every sound of the move, and their view never leaves their own eyes. Hold Here and Headsman on a hillside of steps; Falling Sky and Nail at night with Film on. The caster leaving the game, dying or changing world in the middle of a move, 12 ways: nothing is left on either screen, in either body, or in the other world. A second player who strikes the mob that is being finished: a blow that does not kill counts and the finisher goes on; one that kills ends the finisher at once and the mob dies in the ordinary way. Two players who finish the same mob: the first one does. Last Word's killing blow on the Netherite Monstrosity: it collapses in its own way for 59 ticks, for both players |
| **Tried in a client** | The key, 11 checks: nothing is spent on nobody, by a right-click or by Escape; the view goes back to what it was; a short tap |
| **Tried on a dedicated server** | Where one may aim, the stance (rooted, half damage, no push), nothing hurt before the blow lands, the throw, bosses not thrown, the cut that nothing saves from; who is held, kept out and shielded by the three newer ultimates; every kind of finisher: when it kills, what breaks it off, what is left when the weapon is changed. 828 checks in all, no failures |
| **Tried without Player Animator and Better Combat** | A client without the two: Last Word, Nobody Saw, the sword's finisher, Headsman, Nail, Pinned and Three more steps. Nothing breaks, and the picture can be read |
| **Not seen yet** | The three newer ultimates and the finishers by weapon on a ship; Nobody Saw, Hold Here and four of the finishers by weapon with shaders on; other shader packs. The quiet end on a Ravager and without Player Animator. A connection that is slow: both clients ran on the server's own machine |

Three things to know when several play:

- **Bosses can be brought to an end by an ultimate, never by a finisher**, so a boss always keeps its own end.
- **Friends of one party cannot be hurt by an ultimate; other players can** (Last Word took 6 of 20 health from one), as with any weapon, when the server allows players to fight. Without a party everybody is a team of one.
- **An ultimate ends when its caster changes world.** Until 2026-12-25 it went on there and fell upon whoever stood at the same place, the caster stayed rooted, and one who had vanished in Nobody Saw stayed unseen to themselves.

Cost of a frame while it is on the screen (`Meter`, the dev machine): Last Word 0.15 to 0.22 ms of the processor and at most 0.02 ms of the card, with Film up to 0.66 ms and 0.10 ms; the finisher 0.04 to 0.06 ms and 0.001 ms, with Film up to 0.16 ms and 0.02 ms.

Two rules for whoever draws the next one: a dark shape goes through `AddedLight.shade` (Iris turns whatever is drawn as eyes into light), and a picture of light has alpha 0 where it is black (Film lays haze on it).

### Ideas for the others, to choose from

His picks (2026-12-25): Headsman, Nail, Without looking, Pinned and Three more steps. The rest stays here for later.

**Swords**
1. *Already dead.* The one that is built.
2. *Arm's length.* You catch it by the throat with your free hand, hold it off for a breath, push the blade through slowly, and look past it while it slides off.
3. *Kneel.* One low cut and it is on its knees. You walk round it without hurry, lay the blade on its shoulder, and then the stroke.
4. *Not worth turning round.* It swings, you turn your back, spin the sword in your hand and drive it backwards under your own arm without looking.

**Two-handed axes and maces**
1. *Headsman.* The axe hooks its leg away. Your foot on its back, the axe goes up slowly and comes down, and stays standing in the ground until you come back for it.
2. *Drag.* You walk up with the axe trailing through the earth, sparks behind it. One swing from below lifts it off the ground, and over your shoulder it goes down behind you.
3. *On the shoulder.* The axe rests on your shoulder. You let it come, stop it with one hand on its head, swing once from the side, and it leaves the picture. The axe goes back on the shoulder.
4. *Nail* (mace). You put your foot on it, hold the mace out over it in one hand, and open the hand.

**Bows**
1. *Point blank.* The arrow at its brow, fully drawn, and you wait until it stops moving. You have turned away before it hits the ground.
2. *Without looking.* You shoot straight up, turn round and walk. Three steps later the arrow comes down through it behind you.
3. *Three.* One arrow nails its foot down, the second the other. The third you take your time with.

**Spears**
1. *Lifted.* You run it through, lift it on the spear against the sky, hold it there, and swing it off.
2. *Pinned.* You throw it, and it hangs on the spear in the ground. You walk up without hurry, set a foot against it and pull your spear out.
3. *The point at the throat.* The spear goes round your body once, the butt takes its knees, the point comes to rest under its chin. A breath. Then a push with one hand.

**Sickles**
1. *From behind.* The hook pulls it close and turns it round, you stand behind it with an arm round it, one draw across, and you lay it down almost gently.
2. *Shears.* Both blades crossed at its neck, forehead to forehead, and then you pull them apart.
3. *Three more steps.* You pass low beside it with one cut and hold the blade out flat while it drips. It walks three more steps before it comes apart.

