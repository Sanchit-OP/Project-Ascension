# The fight against Pip and his four hunters

**Status: a proposal on paper (2026-12-24). Nothing is built, and nothing here has been played.** **The three first looks were turned down on 2026-12-24.**
The new look, the new bodies (Hark for the Wardhound, Mire for the Stilt) and what they change in the fight are proposed in [`the-pack.md`](the-pack.md) (2026-12-26). The numbers and the code plan here hold for it. The story is in [`planet-5.md`](../lore/planet-5.md), the rules of the planet in [ADR-0036](../decisions/0036-planet-5-hunts-you.md).

## The short version

- **Every hunter teaches one habit.** Be quiet for the hound, stand still for the Stilt, stay healthy for the Gaunt, stay under cover for the Kite. Pip then asks for all four.
- **Every attack shows itself 0.7 to 1.8 seconds before it lands,** as a shape, a sound and a subtitle. Difficulty changes health and damage, never the time you get.
- **Every attack can be answered with your legs alone.** Trees, water and noise give a better answer, so the fight works wherever it finds you.
- **Your own behaviour picks the attack.** Pip uses the sense you feed most: noise, moving, blood, or open sky.
- **About 5½ to 8½ minutes alone, 4 to 5 for four players.** That is an estimate.
- **In a team they take less damage instead of having more health.** More health would make some of our weapons four times as fast as others (section 3).
- **The Wardhound comes first, then the whole fight with hound bodies as stand-ins.** That shows whether it is fun before three more bodies are made.

## What Sanchit has decided

All on 2026-12-24 unless marked. **Everything else on this page is my proposal.**

1. Five bodies: Pip, "The Devourer", and four hunters, one each for hearing, movement, blood and sight.
2. First the four hunt, and Pip does not fight. When the last one is down, Pip comes with all four senses and an attack from each of them, on top of his own.
3. Pip is seen at the edge of the first part and howls when a hunter falls.
4. **At most two hunters attack one player at once.**
5. Each borrowed attack is announced by the sign of the hunter it came from.
6. The fight can end in sparing him. Killing and sparing give the same key and the same skill points (2026-12-22).
7. The Wardhound is built first, as a normal animal of the planet and as the first part of the boss.
8. One breed, one sense. The boss comes to find you, and is stored as a position while it is far away (2026-12-22, ADR-0036).

---

## 1. The hunters and Pip

The signs below are those of direction 3. The other two change only what you look at:

| Sense | 1. The old breeds | 2. One litter | 3. The empty leads |
|---|---|---|---|
| Hearing | the throat fills | ears go up | the **bell** rings |
| Movement | a foot goes up | the back hair stands up | the **ribbons** stand out |
| Blood | a red line from the nose | the nose opens, red | the **red rag** drips |
| Sight | its shadow falls on you | the eyes light up | the **glass** flashes |

**In direction 2 all five are dogs on the ground.** The stomp becomes a pounce to the same spot, and the dive becomes a charge by the one that sees you. The answers stay the same.

Damage is on Normal before Armor or Magic Resist. *Opening* means: it cannot move, and hits count double.

### How it starts

- **He finds you.** At the last step of the Hunt everything goes silent and one low note sounds (`planet-5.md` section 3). Pip stands between the trees, howls, and the four come from four sides. In direction 3 this is when he opens his mouth
  and the leads fall.
- **Or you go to him.** By day he lies on the step of the house. Touch the door or hit him, and it starts there. That is also how a player without the mark can have the fight.
- **The circle** is 40 blocks around the place where it began. Whoever is inside is in the fight, whatever team they are on.
- **Once it has started, dawn does not end it.**
- **The boss bar** shows the four hunters as one bar in the first part, then *The Devourer*. It turns to *Pip* once you have been close enough to read the collar, as agreed.

### The Wardhound: hearing

It goes for the last sound it heard, not for you.

| Attack | The sign | Time | Hit | How you answer |
|---|---|---|---|---|
| **Leap at the sound** | the bell rings, and a pale ring lies where the sound was | 1.2 s | 30 physical, 1.5 blocks wide | leave the ring; it does not move again |
| **Howl** | it sits back and its throat fills | 1.6 s | 30 magic, a cone of 8 blocks | get beside or behind it |
| **Bite** | the mouth opens | 0.7 s | 20 physical, 2.5 blocks | step back |

- **Use its hearing:** sneak, and throw a snowball or shoot an arrow. In Minecraft a sneaking player's steps and shots make no sound that mobs can hear, but the landing does. The ring goes where you threw.
- **Opening:** put the ring beside a trunk, a post or a wall. It crashes into it and lies there for 3 seconds.
- **The catch:** eating and drinking can be heard, sneaking or not.

### The Stilt: movement

It has no eyes and no ears. It feels the air move.

| Attack | The sign | Time | Hit | How you answer |
|---|---|---|---|---|
| **Stomp** | a foot goes up, the ribbons stand out, and the foot's shadow runs ahead of you | 1.6 s | 45 physical, 2.5 blocks | **stop.** It lands where you would have been. The spot is fixed for the last 0.4 s |
| **Feeling for you** | a stomp missed and nobody near it moves: the head comes down | lasts 4 s | 20 physical if you walk within 3 blocks of the head | stand still and hit it. Swinging a weapon is not moving |

- **Use its sense:** stand still on purpose, and its head comes to you.
- **Opening:** the head while it feels for you. It also buckles at every quarter of its health lost, and kneels for 4 seconds.

### The Gaunt: blood

It runs only at somebody who bleeds. **You bleed below half your health, and for 6 seconds after any hit from the pack.**

| Attack | The sign | Time | Hit | How you answer |
|---|---|---|---|---|
| **Red run** | a red line from its nose to you | 1.4 s | 30 physical along the line, 14 blocks | step out of the line, which is fixed for the last 0.4 s, or stop bleeding and it breaks off |
| **Rake** | it rears up | 0.8 s | 20 physical, 3 blocks | step back |

- **Stop bleeding** by getting back above half your health (food, potions, lifesteal), or at once by stepping into water. The pack has no bandage item, and this does not need one.
- **Use its sense:** the red line shows its path before it runs. Whoever bleeds decides where it goes, so lead it past a teammate.
- **Opening:** a run that misses skids and shows you its back for 3 seconds.

### The Kite: sight

It sees you when there is open sky above you.

| Attack | The sign | Time | Hit | How you answer |
|---|---|---|---|---|
| **Dive** | its shadow slides over you, then the glass flashes | 1.8 s | 30 physical, 2 blocks | get under leaves or a roof and it climbs again, or step aside at the end |
| **Snatch** | the glass flashes twice and the shadow stays on you | 1.8 s | lifts you for 2 s, then 30 physical when it drops you | cover, step aside at the end, or hit it three times and it lets go |

- **Use its sight:** stand in the open in front of a trunk. It hits the trunk and lies there for 5 seconds.
- **Opening:** every dive that misses ends on the ground for 3 seconds. Without a bow, that is your chance.
- **Snatch is built last and may be dropped.** It is the only attack that takes control away from a player.

### Why two at a time is a puzzle

| Pair | What pulls against what |
|---|---|
| Hound and Gaunt | you heal to stop bleeding, and the hound hears you eat |
| Stilt and Gaunt | one says stand still, the other says step aside |
| Stilt and Kite | you stand still in the open |
| Hound and Kite | you run for the trees, and running is loud |

Two signs on the same player therefore never start less than **1.2 seconds** apart.

### Pip

**First part:** he walks the edge of the fight, 25 to 30 blocks away, and cannot be hurt. When a hunter falls he howls, and nothing attacks for **8 seconds**. In direction 3 he picks up its lead then.
That is the time to eat, and you see on him how many are down.

**Second part:** he howls once, everybody close is pushed back, and he comes.

| His own attacks | The sign | Time | Hit | How you answer |
|---|---|---|---|---|
| **Rush** | head down, one paw scrapes | 1.2 s | 36 physical, 3 blocks wide, 12 long | step to the side |
| **Jaws** | the mouth opens | 0.8 s | 36 physical, 3 blocks | step back |

**A borrowed attack is always announced in the same three steps:**

1. **The hunter's token moves by itself** and makes that hunter's sound (0.4 s). In direction 1 it is his own throat, foot, nose or shadow; in direction 2 his ears, hair, nose or eyes.
2. **The hunter's own sign follows,** in the same place and just as long as you learnt it.
3. **Then his version.** The same answer works.

| Token | His version | Hit |
|---|---|---|
| Bell | leaps at the last sound | 36 physical |
| Ribbons | both front paws come down ahead of you, 3 blocks wide | 50 physical |
| Red rag | runs down the red line | 36 physical |
| Glass | jumps out of sight and comes down, shadow first. Cover stops him: he cannot come through a roof | 50 physical |

- **He uses the sense you feed most.** Make noise and you get the bell. Keep running and you get the ribbons. He never uses the same one twice in a row.
- **From 100% to 60%:** one borrowed attack at a time, his own in between. **From 60% to 15%:** two borrowed in a row; the second sign starts when the first hit lands.
- **Openings:** a leap or run into a trunk or post is 3 seconds, a missed stomp or fall 2.
- **From three players on,** a borrowed attack marks two players at once.

### How it ends

At **15% health** Pip stops fighting and limps home, however far that is, and lies down on the step of the house. Nothing attacks any more. You follow his trail, for once (`planet-5.md`, pitch 1). He lies there
until the next dawn, and it is your choice:

- **Hit him,** and he gets up and fights to the end with everything, without a pause. You get his heart, the key and the 3 skill points.
- **Sound the horn called *Dream*,** and he lies down for good. In direction 3 he puts the leads down. You get the key and the same 3 points, and later the pup in place of the heart.
- **Do neither,** and at dawn he is well again, and the whole fight starts from the beginning another time.

**What you get** is worked out in [`mobs.md`](mobs.md#drops-for-the-legendaries-sanchit-2026-12-23): five pieces from the hunters whichever way it ends, and his heart or his lead, which do the same in a recipe. They lie on the step at the end, not where a hunter falls.

**What is new here:** `planet-5.md` agreed on sparing him at the door at dawn, without a fight. That stays. The second way, after the fight, is my addition, because most players will only understand him once they have fought him.
*Dream* is one of Minecraft's eight goat horns, and only screaming goats give it, so the planet needs a place where you find one.

---

## 2. At most two hunters on one player

**Decided:** the limit. **Proposed:** how it works.

**Every player has two places.** A hunter needs a place on you to attack. It keeps it for a **turn of two attacks, about 12 seconds** (9 in a team of four), then gives it back and another takes over.

1. When a place is free, the hunter that has waited longest is asked first.
2. It looks for the player its sense finds most easily: the loudest, the one who moves most, the one who bleeds, the one under open sky.
3. If that player's places are full, it takes the next best. If it senses nobody, it does nothing, and the next hunter is asked.
4. If nobody has been sensed for 6 seconds, the pack howls, and each hunter takes the nearest player. So hiding gives you a rest, not a way to stop the fight.

| Players | Attacking at once | Signs per player and minute | Pause between a hunter's attacks |
|---|---|---|---|
| 1 | 2, and 2 wait | 20 | 3.5 s |
| 2 | 4, two on each | 20 | 3.5 s |
| 3 | 4, spread 2, 1, 1 and changing | 16 | 2.5 s |
| 4 or more | 4, one on each | 13 | 2 s |

**What the waiting ones do.** They stay 12 to 18 blocks away, always in view, and do no damage. The hound stands and turns its head towards every sound. The Stilt stands among the trunks like a tree. The Gaunt walks up and
down where the light ends, and comes closer when somebody bleeds. The Kite circles high up. You can go and hit one: it backs off, and it gets the next free place. So a good player chooses the pair.

**When one player falls,** their places are gone and the others keep two each at most. When only one hunter is left, it attacks alone.

**If nobody can be reached** for 10 seconds (a tower, a ship above the trees), the pack leaves and the fight is over. Otherwise the safest way to win would be to shoot from a roof.

---

## 3. Numbers

Printed by `python tools/hunters-fight.py`, which uses the weapons' real numbers through `tools/time-to-kill.py`. **Kill times are for a target that stands still and never hits back**, like every table in [`balance.md`](balance.md).

### Health

| | Health, Easy / Normal / Hard | Armor | Magic Resist | Seconds to kill, full kit: fastest / middle / slowest | Netherite sword, no kit |
|---|---|---|---|---|---|
| **Wardhound** | 935 / 1,100 / 1,375 | 80 | 40 | 12 / 26 / 34 | 153 |
| **Gaunt** | 1,020 / 1,200 / 1,500 | 70 | 60 | 13 / 25 / 37 | 156 |
| **Kite** | 765 / 900 / 1,125 | 60 | 60 | 9 / 20 / 26 | 109 |
| **Stilt** | 1,445 / 1,700 / 2,125 | 140 | 40 | 29 / 51 / 60 | 358 |
| **Pip** | 3,060 / 3,600 / 4,500 | 180 | 100 | 53 / 104 / 155 | 1,002 |
| **All five** | 7,225 / 8,500 / 10,625 | | | 116 / 227 / 312 | 1,778 |
| *The Ender Dragon* | *3,868 / 4,550 / 5,688* | *190* | *90* | *62 / 128 / 211* | *1,358* |

- `planet-5.md` asks for a place above the Dragon on the ladder. **The whole fight is: about 1.8 times her time with a middle weapon.** No single body is, and that is on purpose.
- Easy and Hard use the same steps as our other bosses (85% and 125% of Normal).
- **Several small bodies help the flat weapons.** Darius's Axe, Wraithblade and Endless Hunger trail on every late boss, because the others take a share of a large health bar. Here half the fight is against small bars.

### Damage

A late player has about 100 health and 100 Armor (`growth.md`). I assumed 80 Magic Resist. Netherite is 60 health, 69 Armor and 49 Magic Resist.

| Hit | Before defences | Late player loses: Easy / Normal / Hard | Player in netherite loses: Easy / Normal / Hard |
|---|---|---|---|
| Light (bite, rake) | 20 physical | 5 / 10 / 18 | 6 / 12 / 22 |
| Normal (leap, run, dive) | 30 physical | 7 / 15 / 27 | 9 / 19 / 33 |
| Howl | 30 magic | 8 / 17 / 31 | 10 / 21 / 38 |
| Heavy (stomp) | 45 physical | 10 / 22 / 40 | 12 / 28 / 50 |
| Pip, normal | 36 physical | 8 / 18 / 32 | 10 / 22 / 40 |
| Pip, heavy | 50 physical | 11 / 25 / 45 | 14 / 31 / 56 |

- **Nothing kills from full health in one hit,** on any difficulty, with netherite or better.
- Our rows would say -15%, 0 and +20%. The game's own rule comes on top: about half on Easy, one and a half times on Hard. The table includes both.
- **I first wrote hits nearly twice as hard and took them back.** At 20 signs a minute, a player alone would have had to read almost every one of them.
- **How many you may miss, alone on Normal:** of about 156 signs, 16 if you heal 20 health a minute, 29 at 45 a minute, 57 at 100 a minute. So one in ten to one in three.

### How long it takes

| Players | They take | First part | Pip | Together |
|---|---|---|---|---|
| 1 | full damage | 3:04 to 4:54 | 2:27 to 3:29 | **5:31 to 8:23** |
| 2 | 1/1.8 | 2:46 to 4:24 | 1:57 to 2:14 | **4:42 to 6:38** |
| 3 | 1/2.6 | 2:29 to 3:27 | 1:51 to 2:05 | **4:20 to 5:32** |
| 4 | 1/3.4 | 2:20 to 3:01 | 1:46 to 1:56 | **4:06 to 4:56** |

The shorter time uses one opening in four signs, the longer one none, both with a weapon in the middle of the table. **It rests on guesses about how people play** (they are listed in the script), and the first real fight replaces it.
It leaves out the 8-second rests, half a minute in all, and the way to the house.

**With a netherite sword and nobody to help, it would take 40 minutes to an hour.** No world is locked (ADR-0018), so you may try, but this is a fight for legendary weapons. The Dragon is already the same: 23 minutes of hits without a miss.

### How it grows with the team

**Each further player adds 0.8 of a fight.** None of our own rules makes a boss grow with the team today. There are two ways to do it, and the obvious one is wrong for us. Four players, seconds against Pip:

| Weapon | 3.4 times the health | Damage taken divided by 3.4 |
|---|---|---|
| Divine Sunderer | 28 | 75 |
| Spear of Shojin | 29 | 71 |
| Veigo's Blade | 30 | 69 |
| Darken Blade | 52 | 107 |
| Darius's Axe | 116 | 118 |
| Endless Hunger | 132 | 132 |

A weapon that takes a share of the target's health hits harder when there is more health, so a team with the wrong weapons would take four times as long. **I recommend dividing the damage they take.** The order of the weapons
stays as it is, and the boss bar looks the same. The price: damage numbers on screen are smaller in a team, and lifesteal heals less, because it heals a share of the damage dealt.

- **Counted twice:** at the start, and again when Pip comes. Joining or leaving in between changes nothing.
- **Six players are the most that count.**
- **Known and not solved here:** Divine Sunderer heals its whole bonus, which against Pip is more than 150 health every 5 seconds (`balance.md` section 3b has the same fault for the Wither).

---

## 4. How we would make it

One new Tier 1 module, **`ascension-creatures`**, needing only `core`, as `mobs.md` section 6 proposes. No mixin, no GeckoLib, no other mod (ADR-0003).

### What is data and what is code

| Data, changed without a build | Code |
|---|---|
| Health and damage per difficulty, Armor, Magic Resist: rows in the files our bosses already use | What a sense *is*: hearing, movement, blood, sight. Four small classes behind one interface |
| Every attack: sign time, damage, physical or magic, reach, width, opening | What an attack *does*: leap, stomp, run, dive, cone, bite. Six kinds, each told its numbers |
| The fight: which hunters, places per player, turn, pauses, the 0.8, the 60% and 15%, distances | The fight itself: who has a place, when Pip comes, how it ends |
| Models, textures, animations and sounds, written by our Python scripts | One reader for our models |
| Where the animals live (a biome tag each), what they drop | |
| The 3 skill points: an advancement and a milestone file | Granting it when he is spared, since nothing was killed |

**Which entities:**

| | Classes | Entity types |
|---|---|---|
| Directions 1 and 3 | 5 (Wardhound, Stilt, Gaunt, Kite, Pip) on one shared base | 9: four wild, four elders, Pip |
| Direction 2 | 2 (the litter, Pip) on the same base. **The planet's own four animals come on top** | 5, and the wild ones |

**The elder is its own entity type but not its own class.** Our health, Armor and difficulty rows go by entity type, so an elder needs its own name to have a boss's numbers.

### Hearing, movement, blood, sight

| Sense | Where it comes from | Cost |
|---|---|---|
| Hearing | the game's own vibration system, which the Warden uses. Sneaking and wool are then already solved | only when something makes a sound |
| Movement | where each fighter stands now against half a second ago | one comparison per player, 4 times a second |
| Blood | the event of a player being hurt; ends by time, by healing or in water | only when somebody is hurt |
| Sight | is there anything above the player: one look into the height map the game keeps anyway. One ray before a dive | per player, twice a second, only while the Kite or Pip needs it |

### Animation without another mod

Checked in the source of the version we build against (NeoForge 21.1.249):

- **Animations are JSON files.** NeoForge reads them from `assets/<mod>/neoforge/animations/entity/`, and reloads them with the resource packs. The game plays keyframes itself; the Warden works that way.
- **Models can be files too.** Minecraft expects box models in Java, but it asks for them again at each resource reload, so a small reader can take them from JSON. We already do this for our 3D weapons.
- **One source for all of it.** The script that drew the sheet and the walk already knows every box and joint. It can write the model, the texture and the animation. Still to write: the export, and a rule that keeps the feet on the ground.
- **What the client is told:** three values per hunter, sent only when a new attack starts: which attack, where, and at which game time. The client draws the ring, the line or the shadow from them. A player who comes into view late still
  sees the sign at the right moment.

### What the server does each tick

| When | What | Size |
|---|---|---|
| No fight running | nothing | |
| Every tick | count down the attack each hunter is in; the game moves the bodies | 5 bodies |
| 4 times a second | compare positions | up to 6 players |
| Twice a second | give out places; look for cover; choose new paths | 4 hunters, 6 players |
| Once a second | who is still in the circle; the boss bar | up to 6 players |
| On events | a sound, a hit, a death, a horn | |

No chunk or world is searched. **Target: under half a millisecond of server time per tick with all five.** That is a target to measure, not a measurement.

### Who holds what, and how it is let go

The fight is one object on the world it happens in, as our Moon weather is. It holds ids of players and hunters, positions and times, and never a player, an animal or a world (ADR-0007).

| What happens | What the fight does |
|---|---|
| **Everybody is dead or gone** for 10 seconds | the hunters run for the trees and vanish. The bar goes, nothing drops, and next time it starts from the beginning |
| One player dies, leaves or logs out | their two places and their bar go. They may come back while a teammate is still fighting |
| A hunter disappears without being killed (its chunk unloads, `/kill`, Peaceful) | the fight ends as above, without a reward |
| **The world unloads or the server stops** | **nothing is saved.** The elders are entities the game never writes to disk, so a restart cannot leave half a fight or a lost hunter behind |
| `/reload` | the running fight keeps its numbers, the next one gets the new ones |
| The fight is won | the advancement saves it, as for every boss |
| Pip limps home | the fight is over and let go. The Hunt (ADR-0036), which already saves where Pip is, remembers one thing more: he lies hurt at home until the next dawn |

**Two traps in our own code, found while reading:**

- **A health bonus for teams would be lost.** `MobStats` sets a boss's health to the written total *whatever else it has*, on every join and `/reload`. Dividing damage does not touch that.
- **A saved boss probably comes back hurt.** Our extra health is not saved with a mob, and the game cuts a loaded mob's health to the maximum it knows at that moment. A Warden with 975 would return with 500, the Dragon with 200 of 4,550.
  Read from the code, **not tried in a game**. It touches the bosses we have, not this fight, so I left it alone and reported it.

### A test ground without the planet

- **A flat arena of 64 by 64 blocks,** written by a script like our other structures: trees on one side, open ground on the other, a stream between them, four posts, and a door with a step.
- **One command for testers:** start the fight, start it at Pip, stop it, and show who has which place.
- **A run by itself on a dedicated server,** armed by a file (`hunter-checks.txt`) like our damage and team checks, with one to four stand-in players. It checks:
  1. never more than two hunters on one player, over a whole fight, with one, two and four players;
  2. every hit comes after its sign, and never sooner than the file says;
  3. a player who stands still is not stomped, one under a roof is not dived at, one in water is not run at;
  4. the numbers on Easy, Normal and Hard, and what a hit takes;
  5. everybody dies, everybody leaves, the server stops: no hunter, no bar and no fight left;
  6. both endings give the key and the points once.
- **What it cannot check is whether a sign can be read and whether it is fun.** That needs people in a client. The places, the choice of player and the timing are plain arithmetic, so they also get unit tests.

---

## 5. The order of building

Each step ends with something you can see in the game. Every third step is followed by a clean-up with nothing new (ADR-0008).

| Step | What you see | What it proves |
|---|---|---|
| **1. The Wardhound walks** | one hound beside you: it stands, walks and howls. No brain yet | our drawings can become a moving animal without another mod, and what twenty of them cost per frame |
| **2. It hears** | sneak past it; throw a snowball and it runs there | whether hiding from one sense is fun at all |
| **3. It attacks** | bell or throat, leap, howl, bite, the crash into a tree; drops, difficulty | that a sign can be read, and that picture and hit arrive together on a server |
| *Clean-up* | | |
| **4. One elder on the arena** | the circle, the boss bar, a win, a death, a restart in the middle | that the fight starts and ends clean. The riskiest part of the code |
| **5. Four hounds, four senses** | all four hunters, each with its own sign and attack, **all in the hound's body** | **whether two at a time is fun, before three more bodies are made. Stop here and change the rules if it is not** |
| **6. Pip as a big hound** | the second part, borrowed attacks and all, in the same body at twice the size | that you recognise a hunter's sign on somebody else |
| *Clean-up* | | |
| **7. The Gaunt** | the first stand-in replaced | a second body is quicker than the first |
| **8. The Stilt** | the giant you walk under, buckling | tall legs that stay on the ground |
| **9. The Kite** | the flier; Snatch only if the rest is good | flight, and holding a player, with two real clients |
| *Clean-up* | | |
| **10. Pip himself** | he watches from the edge, howls, and comes | the look of the whole fight |
| **11. The house** | the walk home, the step, the horn or the blow | both endings, and the points once per team |
| **12. A real team** | two, then four people on a server | the team numbers, and the measurement for `performance-log.md` |

**After step 3 we have a finished animal,** whatever happens to the boss. **Steps 4 to 6 need no new art.** With direction 2, steps 7 to 9 are only new heads, and the planet's own animals become a job of their own.

---

## 6. Questions for Sanchit

For 2, 3 and 4 the main session agrees with my picks and works with them for the night (2026-12-24, `plans/next-wave.md`). **Sanchit has not answered yet.**

1. **Which direction?** 1, 2 or 3. My pick is 3, the empty leads. Nothing is built before this.
2. **May the fight have a second way to spare him, at the end?** My pick is yes, beside the agreed one at the door.
3. **When everybody dies, do they start from the beginning?** My pick is yes. Keeping fallen hunters down would let a team win by dying often enough.
4. **Does the fight happen wherever Pip finds you?** My pick is yes, with the yard at the Kennels as the best ground for it. The other way is a fixed arena like our other bosses have, which is easier to balance but takes away what is new.
