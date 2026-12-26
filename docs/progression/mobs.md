# New mobs and monsters

**Status: a shortlist for Sanchit to choose from (2026-12-22, designs and other people's mods added 2026-12-24). Decided: "one breed, one sense" for Planet 5, and Pip with his four hunters as our first own boss, with their look still open. The Moon's Ringwright and Tender wait. Nothing is built or downloaded.** Brief 3 of `plans/next-wave.md`.
Facts about the pack were read from its jars and the game's source, not watched in a running game.
Ideas marked "wild idea" are from `docs/ideas/wild-ideas.md`, read with its own first marks for mobs but before its judge had sorted it.

## The short version

- **Our first own boss is Pip with his four hunters, on Planet 5** (Sanchit, 2026-12-24). The three rough directions below were turned down the same day; **the new look is proposed in [`the-pack.md`](the-pack.md) (2026-12-26), with pictures.**
- **The Tender**, on the Moon, waits with the Ringwright. It was my first pick for a small mob: a waist-high stone keeper that polishes the Sealers' carvings, attacks your marked hand, and ignores you during a dust storm because the mark goes dark.
- **Planet 5's idea is "one breed, one sense".** One hunts by sound, one by movement, one by blood, one by sight from the sky. Hiding from one exposes you to another.
- **Each other world gets a mob that attacks something the game leaves alone today:** your light and your animals on Earth, your air on the Moon, your gold in the Nether, your wings in the End.
- **Our bosses need no new mod and no GeckoLib.** NeoForge itself reads entity animations from plain JSON files.
- **Small mobs may come from other people's mods** (Sanchit, 2026-12-23). My pick of three is in section 9: Mowzie's Mobs, Variants&Ventures and End Watchers. Nothing is added until he says so.
- **Three things are nearly free:** vanilla's unused Illusioner in raids, Cataclysm's Endermaptera on the End's islands, and tier tags for other mods' mobs, which today skip our difficulty settings altogether (section 7).

**If you pick only six, in this order:** Tender (Moon), Wardhound with Tallow as its prey (Planet 5), Illusioner (Earth), Returned (Nether), Hollow (End), Snuffer (Earth).

## How we make mobs (Sanchit, 2026-12-23)

- **Our own models, animation and effort go into bosses.** He does not want to spend much on normal mobs.
- **Small and normal mobs may come from other people's mods,** niche ones included. This changes "we need no new mod" above: section 9 is the new shortlist.
  Wanted: a shortlist for Minecraft 1.21.1 on NeoForge that says, for each mod, which mobs fit which of our worlds, whether its licence and page allow it in a CurseForge pack,
  whether it is still maintained, what else it brings (bosses, gear, structures) and whether that can be switched off. Adding a mod is his choice, one by one; nothing is downloaded before.
- **The Tender is the first mob, designs first.** He wants to see rough drawings before anything is built, because of the work in the model and its animation. Three rough
  directions on one sheet, each from the front and the side with a player beside it for size: the waist-high keeper as written here, a taller guardian, and a large one that could be a
  boss of the Moon. With each, the movements it would need and what it would cost to make.

## The Tender: three rough directions (2026-12-24)

![The three directions, each from the front and the side beside a player](../../design/mobs/tender-directions.png)

Drawn by `tools/render-mob-sketches.py` as box models at the game's own density, so the sizes and piece counts are true to the drawing. Shapes and sizes only: nothing is built, and no
movement has been tried. Materials are the Moon's own (basalt, pale anorthosite, titanium) with helium's peach-to-violet light and Frost's pale metal. **Chosen on 2026-12-24: number 3, for later.**

| | 1. The Tender | 2. The Doorward | 3. The Ringwright |
|---|---|---|---|
| **Idea** | A lantern on three legs that still cleans the old carvings | The guard in the Archive's Keeper mural, made as a door that stands up: posts for arms, a lintel for shoulders, a staff across the way | The machine that cut the Moon's gate, still carrying a ring it never finished. The Tenders are its helpers |
| **Size** | 1 block, waist high | 3 blocks | 8 blocks to the top of the ring |
| **Movements** | 5: walk, polish, notice you, slap, fold up | 8: stand guard, walk, sweep, thrust, block, lift the staff, stagger, fall | 11: wake, walk, stamp, cutting beam, roll the ring, call Tenders, kneel, three staggers, fall |
| **In a fight** | Charges a marked hand. The lamp is the weak point. In a storm the mark goes dark and it goes back to work | Stops every hit from the front. Get behind it, or come in a storm, when it lifts the staff and lets you by | Break the three lamps on its ring. Tenders climb up and mend them. **A storm turns against you here:** it stops fighting, and they get a quiet minute to mend |
| **Model** | 28 pieces | 21 pieces | 50 pieces, and a ring that comes off and rolls |
| **New work** | One rule (mark and storm) | Blocking from one side; finding and holding a doorway | Damage by part, phases, a rolling ring that pushes players, helpers that repair, an arena, music, a boss bar, loot |
| **Tests** | One client, a dedicated server | The same, and in every kind of ruin | Two clients on a server, and a line in the performance log |
| **Cost** | The lowest (size M in section 6) | In between (M to L) | The highest by far (above L) |

**What I would build: the Ringwright, as our first own boss, with the Tender built first.** You want our effort in bosses, and this one could only come from our game: its weapon is a gate ring
and its weather is our storm. The Tender is not a detour on the way. The boss needs it as its helper, and it tries out the same three legs, lamp and storm rule on 28 pieces before we do it on 50. If the Tender
looks wrong in the game, we learn that cheaply.

**Leave the Doorward out for now.** It is the best tie to the old mural, but the Ender Golem already does the job of a big guard on the Moon. It could come back as the Citadel's own guard if we ever replace that boss.

**What the Ringwright needs from you before anyone builds it:**

- *A place.* I would give it a crater quarry of its own with a half-cut ring in the floor. It would be a third Moon boss that you may skip: it holds no key and locks nothing (ADR-0018). That is one more structure.
- *The story.* The voice says the destroyer walled up the Moon's gate; the Sealers did it. This is the machine they did it with. That is new lore and it is not agreed.
- *A drop.* The six boss hearts keep their place, so it needs a seventh or something of its own.

### Our first own boss (Sanchit, 2026-12-24)

- **The Moon:** of the three drawings he picked **the Ringwright** (`design/mobs/tender-directions.png`), and set it aside: the Moon has a boss for now. It waits until we know that we can
  make something that grand. The small Tender waits with it.
- **The first one we make is the hunters: Pip and his four, one boss fight for Planet 5,** our first planet of our own. League's Naafiri is where the idea comes from, not something to copy.
  Bosses for the other planets come after it.
- **The fight, decided by Sanchit, 2026-12-24:** "pip leader with 4 hunters with him. when all 4 (4 senses) die then pip comes with full force and all the abilities and attacks from all the
  ones already defeated."
  - **Five bodies.** Pip, "The Devourer" (`planet-5.md`, ADR-0036), and four hunters, one for each sense of the planet: hearing, movement, blood, sight. The four are the planet's own
    breeds (Wardhound, Stilt, Gaunt, Kite) in a stronger form, or hunters drawn anew: the drawings are to show both.
  - **First part:** the four hunt, Pip does not fight yet. **Second part:** when the last of them is down, Pip comes, with all four senses and an attack from each of them, on top of his own.
  - **Also decided (Sanchit, 2026-12-24: "yes to all three suggestions"):** Pip is seen at the edge of the fight during the first part and howls when a hunter falls; at most two hunters attack one player at once;
    in the second part each borrowed attack is announced by the sign of the hunter it came from, so that a player who learnt the four can read Pip.
  - The choice not to kill Pip, and the name on his collar, stay as written in `planet-5.md`.
  - The Wardhound is built first: a normal mob of the planet and the first part of the boss, so it shows early whether we can do this.
- **Drawn on 2026-12-24:** three directions for Pip and his four hunters, below. **Not chosen yet, and nothing is built.**
- **The fight itself, on paper:** [`hunters-fight.md`](hunters-fight.md). Every attack with its sign and its answer, two hunters to a player, numbers, how we would make it, and the order of building. It holds for all three directions.

### Pip and his four hunters: three rough directions (2026-12-24)

![Pip and his four hunters in three directions, with their signs](../../design/mobs/hunter-directions.png)

Drawn by `tools/render-hunter-sketches.py` as box models at the game's own density, so the sizes and piece counts are true to the drawing. All of it is ours. The animals are **pale, like things that live in
caves**, because nothing on that world has a colour meant to be seen (`planet-5.md` section 5). It also keeps them far from League's dark dagger hounds. The one colour is blood.

| | 1. The old breeds | 2. One litter | 3. The empty leads |
|---|---|---|---|
| **Idea** | The planet's own animals, the oldest of each. The forest has begun to grow on Pip | Pip's own litter, each with one sense grown huge. A child named them: Flap, Bristle, Snout, Blink | Pip was told to stay and mind the others. He still holds their leads. The fight starts when he opens his mouth and lets go |
| **Shapes** | Four bodies, four faces | One body, four faces | Four bodies, one face: all of them have Pip's head |
| **Hearing** | The throat fills like a frog's | Ears go up | The **bell** on its collar rings |
| **Movement** | A foot goes up, and a ring shows where it will land | The hair on its back stands up | The white **ribbons** on its neck stand out |
| **Blood** | A red line runs from its nose to whoever bleeds | Its nose opens, red | The **red rag** on its collar drips |
| **Sight** | Its shadow falls on you first | Its eyes light up | The **glass** on its chest flashes |
| **Pip with all four** | Does what they did, with his own throat, foot, nose and shadow | Grows their ears, hair and nose, and the eyes that were put out | Picks up a lead each time one falls, and in the end wears all four tokens |
| **Pieces** (all five; Pip alone at the end) | 158; 54 | 189; 58 | 203; 68 |
| **To build** | 5 bodies, about 32 movements. The planet needs the four animals anyway | 2 bodies and 4 heads, about 24 movements. The cheapest fight, but the planet's animals still have to be made as well | 5 bodies, about 34 movements. The animals of 1, one head made once for all five, a collar, four tokens, four leads |
| **To draw, per frame** | About 23 zombies, then 8 | About 27, then 8 | About 29, then 10 |

*The zombie count is pieces divided by the seven of the game's own zombie. It is a guess to compare the three with, not a measurement, and a shader pack that draws shadows draws all of it twice.* The movement
counts are guesses too: walk, sign, attack, stagger and fall for each hunter, and about twelve for Pip.

**Sizes on the sheet:** Pip four blocks at the shoulder, Wardhound 1.6, Gaunt 2.5, Stilt 7.4 to the top of its crown, Kite 9 blocks from wing to wing (7.5 in direction 3), the litter 1.9.

**My pick: number 3, the empty leads.**

- **You can read it.** A bell, ribbons, a rag and a glass differ in shape, colour and sound, so nobody depends on seeing colours or on hearing. You learn four things on the hunters and meet the same four on Pip.
- **It counts for you.** You see on Pip how many are down.
- **Four different fights.** One on the ground, one over your head, one that follows whoever bleeds, one in the air. In number 2 it is five dogs on the ground, and that is also the closest to League's pack.
- **Nothing is made twice.** The four are the planet's own animals with a collar on. The wild ones wear nothing.
- **The story already has it.** The last carving on that world shows the handlers leaving, "carrying empty leads" (`planet-5.md` section 4). A lead, a bell and a name tag are things every player knows. And if you let Pip go
  at the end, he can put the leads down.

**What it would add to the story, and is not agreed:** that Pip was left holding the leads; that the four breeds come from his line, so they share his face; and the four tokens.

**Build the Wardhound first,** as you decided. In number 3 that also makes the head all five share. About 30 pieces without its collar, throat and bell, and six movements: walk, run, listen, howl, bite, fall. It is a normal animal of the planet first,
wild and without a bell. The hunter is the same model a little larger, with the collar on. If the walk and the howl look right in the game, the rest is more of the same. If they do not, we have lost one animal and not a boss.

![The Wardhound of direction 3 walks, stops to listen, and howls](../../design/mobs/wardhound-walk-and-howl.gif)

*A rough walk and howl, ten seconds, made by the same script (`--walk`). It shows what our own animation could look like. It is not the game's: there the movement is written in the game's own animation files, and it has to be seen in a client.*

**Limits I would keep to:** 40 pieces for a hunter and 70 for Pip, one texture per animal, and a line in the performance log with all five in view before the second one is made.

## Questions for Sanchit

1. **Is the Tender the first mob? Decided, yes** (Sanchit, 2026-12-23), designs first. **Then parked** (2026-12-24): he picked the Ringwright for the Moon, for later, and the small Tender waits with it.
2. **Does "one breed, one sense" stand for Planet 5? Decided, yes** (Sanchit, 2026-12-22).
3. **Should Earth get worse as gates are lit?** My pick is yes: new Earth mobs arrive with the first, second and third gate, and a player who lights nothing keeps today's Earth.
4. **Does coming back from death cost the player anything in the story?** The Remnant, your own body walking home to you, says it does. `the-nether.md` left this open on purpose.
5. **Pip and his four: which of the three directions?** My pick is 3, the empty leads. If it is 3: may the story have the three additions named there? Four more questions about the fight are in [`hunters-fight.md`](hunters-fight.md) section 6.
6. **Which of the rest do you want?** Six are my order above. Cross out or add. With small mobs coming from mods, section 9 says which of mine they could replace.
7. **Which mods, if any, may be added?** My three are in section 9. Each is a yes or no of its own.
8. **Do the drops for the legendaries stand as proposed?** They are at the end of this page. The one real choice: Pip's heart finishes one item (my pick), or stands in for any boss's heart.

---

## 1. Planet 5, the predator world

### The idea: one breed, one sense

The Sealers made the Warden blind on purpose, because the Observers deceive through the eyes and through words (`what-the-warden-keeps.md`). It
follows that they had to try other things first. **Planet 5 is where they tried them.** Each breed was given one sense and nothing else, so
that the Observers would have only one thing to lie to. The Warden, which hears, is the one that worked. The rest went into the cages, the cages went from the End's
quay to this world, and nobody was left to say stop.

That gives the planet a rule a player can learn, and no other world of ours has one like it:

| Breed | Hunts by | What hides you | What that costs you |
|---|---|---|---|
| Wardhound | hearing | sneaking, or making the noise somewhere else | you are slow, and still moving |
| Stilt | movement | standing completely still | the hounds walk to where you were last heard |
| Gaunt | blood | staying healthy, or washing in water | healing takes time and food |
| Kite | sight, from above | staying under the trees | the trees are where the other three live |

No single habit keeps you safe from all four. That is the planet's mastery loop, and it needs no new meter on the HUD.

**The pictures teach it.** Every picture is true (the lore's own rule), so a Sealer carving at each old pen shows the breed with one thing marked: an ear, a
running figure, a drop, an open sky. A player who reads the pen knows how to survive the animal. The tablets call them wild beasts of a green world.

### The shortlist

| Mob | Its job, which nothing else here has | Tier, first health and hit | Make it how | Size |
|---|---|---|---|---|
| **Wardhound** | The pack. Punishes noise | light, 34 health, 6 physical; the howl is magic | our own | M |
| **Stilt** | The giant you walk under. Punishes running | heavy, 200 health, 18 physical | our own | L |
| **Gaunt** | The one that follows you home. Punishes being hurt | medium, 70 health, 9 physical | our own | M |
| **Kite** | The sky. Punishes open ground, and grabs you | medium, 60 health, 8 physical | our own | L |
| **Tallow** | The prey. Feeds everything, and warns you | none (peaceful), 40 health | our own | S |
| *Trapjaw* | The ground. Punishes not looking down | medium, 80 health, 12 physical | our own | M, first to cut |

Health and damage are first guesses before our difficulty scaling; Armor and Magic Resist come from the tier (`balance.md` section 2). What the sizes mean is in section 6.

**Wardhound.** A blind, low-built hound with a wide ribbed throat, three to five in a pack.
- *Behaves:* it stands and listens. A hound that hears something howls and runs to **the place the sound came from, not to you**. The rest follow the howl. If three
  reach you, they howl together: a short burst of magic damage in front of them, an unfinished version of the Warden's sonic boom.
- *You beat it:* sneak past, or throw something. An arrow, a snowball or a bell sends the whole pack the wrong way. In a fight, split them with sound and kill them one at a time.
- *Drops:* **keeper hide**, the planet's armour material (`planets.md`: new armour materials whose full strength waits for Planet 6's forge).
- *Story:* the Warden's line. The Sealers called themselves the Wardens (`the-ending-and-names.md`), and these were their hounds. They failed because they follow any sound, so anything could call them away.
- *How it is built:* the game's own vibration system, which the Warden, the allay and sculk already use. It is driven by events rather than scans, so a pack costs next to nothing while the world is quiet.

**Stilt.** Six blocks tall, a small body on four legs that look like tree trunks. You have usually walked under one before you notice.
- *Behaves:* it has no eyes. It stands among the trees and feels the air move. Walk or run near it and a leg comes down on you. Stop, and it loses you after a few seconds and lowers its head to feel for you, which is the frightening part.
- *You beat it:* strike a leg until it buckles. It drops to its knees for a few seconds with its head in reach, where hits count double. Or stand still and let it pass.
- *Drops:* four to six keeper hide, and a fair chance of a build-path component. It is the planet's best normal kill, so it is worth the risk of moving.
- *Story:* the guard for open gates. It failed because anything that stood still could wait beside it.

**Gaunt.** A thin, long-headed animal, always alone, usually seen at the edge of the light.
- *Behaves:* while you are healthy it only follows, far off. Below half health it comes. It tracks the places where you bled for a few minutes, so running wounded leads it to your door.
- *You beat it:* heal, and it backs off. Cross water, and the trail ends. Turn on it at full health and it runs, which is the only time you see its back.
- *Drops:* keeper hide, and a **scent gland** (now called Blood Gland, see [the drops](#drops-for-the-legendaries-sanchit-2026-12-23)): crafted with meat into a thrown lure that pulls predators to a spot. It is the tool that lets a team set animals on each other.
- *Story:* bred to find marked people who had been hurt and got away. It failed because it hunted the Sealers' own wounded first.

**Kite.** A wide, silent glider with a pale underside.
- *Behaves:* it circles over open ground, and its shadow crosses you before it does. It dives, grabs, climbs, and drops you.
- *You beat it:* get under the canopy, or shoot it in the dive. If it has you, hit it and it lets go early. A paraglider or an Elytra turns the drop into an escape.
- *Drops:* **kite skin**, which mends an Elytra better than phantom membrane does. The End gave you wings, and this world keeps them in the air.
- *Story:* the only breed given real eyes, so the Observers reached it first. It is the one animal here the voice speaks well of.

**Tallow.** A heavy, slow herd animal with moss on its back.
- *Behaves:* grazes in groups of four to eight. Every predator here hunts it. When something is near, the herd lifts its heads and then bolts away from it.
- *What it is for:* it is the alarm. Watch the herd and you know where the danger is. Lead a pack to it and they forget you.
- *Drops:* meat, and **tallow**, which makes candles and burns as fuel.
- *Story:* feed stock. It is the only thing the Sealers brought here that was meant to be eaten.

**Trapjaw** (cut this first). Buried in soft ground with a ring of loose soil above it. It closes on whatever runs across and holds it for the others. You beat it by looking at the ground, or by throwing
something onto it. It overlaps the Stilt, since both punish running, so it only earns its place if the planet has large open mud or sand.

### For the Planet 5 session

- **The boss should be the exam.** One keeper that never got sent, in the main pen, that changes sense as the fight goes on: it hears, then feels movement, then smells blood. Every answer the player learned outside is used
  once inside. The name to beat is **the Dam**, the old word for a mother animal.
- **Let it know your song** (wild idea 39). If you ever played a tune on note blocks on Earth, something very large hums it in the trees when you land. The Wardens passed it down through the rock.
- **A boss for free, if you want one early.** Cataclysm's Ancient Remnant, the skeleton of a huge long-tailed beast, is in the pack and nothing spawns it (its pyramid is switched off). Standing in the main pen it could be the Dam's bones until we build the Dam. It is already
  counted as a boss by our Armor rules, and it would need its own health row like the other four.
- **What the breeds ask of the land:** broken tree cover with open clearings (Kite against the rest), tall trunks (Stilt), water that crosses paths (Gaunt), herds in the clearings (Tallow). A closed forest or an open plain kills half the design.
- **It works in any of your three pitches** as long as the planet has cover and open ground. If your pitch has no trees, tell the main session and the Stilt's disguise changes to rock.
- **Order to build:** Wardhound and Tallow first (one hunter and its prey already show the idea), then Gaunt, Kite, Stilt.

---

## 2. Earth

Earth already has the most mobs, so a new one has to do something vanilla's do not. Nearly all of vanilla's attack *you*. None goes for your light, turns your animals, or minds that you came back from the dead.

**Earth should get worse because of what you did.** The lore already says so: every gate you light undoes a lock, and the rot leaks further (`what-the-warden-keeps.md`, "The horror"). So these arrive as gates are lit, and a
player who has lit nothing plays the Earth they know.

| Mob | Its job, which nothing else here has | From | Tier, first health and hit | Make it how | Size |
|---|---|---|---|---|---|
| **Snuffer** | Attacks your light | 1 gate lit | swarm, 10 health, 2 physical | our own | S |
| **Rotted herd** | Attacks your animals, and teaches that gold wards the rot | 2 gates | light, 20 health, 4 physical | our own, on the game's cow, sheep and pig shapes with our textures | S |
| **Illusioner** | The raider who lies to your eyes | 2 gates | medium, 32 health, arrows | **reuse**: it is in vanilla, finished, and nothing spawns it | S |
| **Remnant** | Brings back what dying cost you, and frightens you doing it | 3 gates | none (never fights), 20 health | our own, on the player's shape and your own skin | S |

**Snuffer.** A small, long-armed, hunched thing that walks on its knuckles.
- *Behaves:* it creeps up to a torch at night, takes it, and carries it off into the dark. It never opens chests and never breaks what you built. Look at it and it freezes, then bolts.
- *You beat it:* look at it, keep a cat, or use lanterns, which it cannot lift. Kill it and you get every torch it took.
- *Drops:* what it stole, and a little glowstone dust, which on Earth only witches and traders give.
- *Story:* the Observers cannot bear to be seen, so the first thing they do near a house is put the light out. It obeys the `mobGriefing` rule, so a server can switch the stealing off.

**Rotted herd.** In a field of cows, one is standing apart, facing a wall.
- *The tell* (wild idea 25): it stands facing one way, always the same way. Turn it and it turns back. It is pointing at the hole under the Ancient City (found once per world and remembered, since that search is slow). After your third gate, it faces you.
- *Behaves:* it hides among ordinary animals by day and bites one of them at night. A bitten animal turns in a minute unless there is gold near it.
- *You beat it:* kill the wrong one early, hang gold in the barn, or cure an animal the way you cure a villager (weakness and a golden apple).
- *Drops:* rotten flesh, leather, and now and then a gold nugget from an old ear tag.
- *Story:* the rot takes people. Nobody told you it takes anything else. It teaches the Nether's rule, *wear gold*, before the player gets there, where a mistake costs a cow.

**Illusioner.** An illager who blinds you, goes invisible behind four copies of himself, and shoots a bow.
- *You beat it:* none of the four is him. Shoot back along the arrows, or let a wolf or a golem find him.
- *Drops:* nothing today (his loot table in the game is empty), so we write one: emeralds, and a chance of one of our enchantment books.
- *Story:* the voice's own illager, showing you things that are not there. The same trick, in person.
- *How:* NeoForge lets a mod add a raider type to raids, so he can join the later waves with a small amount of code and no mixin.

**Remnant.** Your own body, grey and wet, walking home. This is wild idea 26, "It Walked Home", and it beats the hostile ghost I had here.
- *Behaves:* some nights after you die, there is a knock. It is you. It holds out the experience you lost, a little at a time, then walks past you to your bed, lies down, and is gone in the morning.
- *You beat it:* you do not. It never fights. Kill it on the road and what it was carrying is lost.
- *Story:* the gift of coming back has a price, and the Nether's wither skeletons are where it ends (`the-nether.md`). That document leaves open whether the gift is costing the player anything yet, so **this one needs your yes on the
  story**, not only the mob.
- *How:* it is not really simulated walking for days, which would keep chunks loaded. The game notes the death, waits, and spawns it a short way from your bed.
- *A free look first:* the Gravestone mod already has a ghost in the dead player's skin, switched off (`spawn_ghost = false`). Turning it on for one evening shows how it feels to meet yourself.

**For the zombies we already have:** wild idea 75, "The Zombies Sit Down When You Bake". Bake bread at night and the zombies outside stop and sit on the grass for as long as it is warm. The lore says a zombie is a person with nobody left inside, and this says *nearly* nobody. It needs one small
behaviour added to vanilla's zombie, no new mob, and it gives a beginner a way through a bad night.

**For the villagers, later:** wild idea 23, "The Rehearsal". Creep into a village at three in the morning and one of them is practising being you while the rest watch. Villagers are the ancients' children and you are the only human left, so the story
already explains it: they are trying to remember how. No fight and no drop, so it comes after the real mobs.

---

## 3. The Moon

The Moon needs new mobs more than any world we have. All three of our biome files (two Moon, one space) have empty spawn lists, and the only thing that spawns in the open is one Enderman Overhaul
enderman. That one is rarer than we meant: we gave it the lowest weight and a spawn cost, and its own code then refuses 19 tries out of 20 and needs darkness (`EndIslandsEnderman.checkMonsterSpawnRules`, read from the jar).
So most players have probably met nothing on the Moon but its bosses.

| Mob | Its job, which nothing else here has | Tier, first health and hit | Make it how | Size |
|---|---|---|---|---|
| **Tender** | The guard that leaves you alone when your mark goes dark | medium, 45 health, 7 physical | our own. **Recommended first mob** | M |
| **Gasper** | Attacks your air, not your health | light, 26 health, 2 physical and about 15 seconds of air | our own, on a humanoid shape | M |
| **Glim** | Harmless light that leads you to helium | none (peaceful), 4 health | our own | S |
| **Porter** (here already) | Carries the Sealers' lost record | as today | **reuse**: Enderman Overhaul's End Islands Enderman, finished as the lore describes | S |

**Tender.** A waist-high keeper of stone and titanium on three legs, with one helium lamp where a face would be.
- *Behaves:* it walks slowly round the ruins and polishes the carvings. When it sees a marked hand, the lamp turns white and it charges. Come to the Moon before lighting any gate and it ignores you, because you have no mark. **In a dust storm it stops attacking and goes back to work.** The mark on your hand already goes dark in a storm, so the clue is on
  the screen, and a player who works it out can walk through a guarded ruin in a storm.
- *You beat it:* the lamp is the weak point, from the front. Or wait for weather: a storm comes every two or three minutes on average and lasts one (`planet/moon.json`).
- *Drops:* raw titanium and raw helium, which every Moon component asks for, and rarely a finished Moon component. It gives fighters another way to the materials miners dig for.
- *Story:* the Sealers' smallest keeper, still cleaning their pictures so that somebody can read them. Killing one is a little sad, which is right for this world.

**Gasper.** A colonist in the remains of a suit, bent forward, one hand out.
- *Behaves:* it is slow, and it comes for air. Its hits take seconds off your tank. A group will gather at the wall of a sealed room and knock.
- *The tell* (wild ideas 22 and 24): there is no sound on the Moon. Close the hatch, let the air back in, and you hear what followed you: two pairs of boots.
- *You beat it:* fight it in the open before it reaches you, or give it what it wants. Let air out near one and it stops, breathes, lies down and does not get up. That also counts as a win, and pays the same.
- *Drops:* gold nuggets melted from an old ward, and a chance of an oxygen tank with some air left in it. On a world where air is the clock, that is worth stopping for.
- *Story:* the people of the burned domes. The great craters are where they lived (`the-moon.md`).
- *Cost to know about:* the air rules live in `ascension-atmosphere`, and Tier 1 modules may not depend on each other, so this needs a small shared contract in `core` first (ADR-0011).

**Glim.** A thumb-sized amber light that drifts.
- *Behaves:* gathers near helium ore and scatters if you rush it. Follow it slowly and it goes home.
- *What it is for:* it finds helium for people who look instead of dig. Caught in a bottle it could become the helium lamp the lore already promises, which shows hidden carvings.
- *Story:* lamplight that got loose from the Sealers' lamps.

---

## 4. The Nether

Vanilla's mobs cover the ground here well, and ADR-0017 kept it to those for v1. What is missing is anything that attacks the planet's own rule (wear gold), and anything that shows the player what the gift does.

| Mob | Its job, which nothing else here has | Tier, first health and hit | Make it how | Size |
|---|---|---|---|---|
| **Returned** | Gets back up, the way you do | medium, 40 health, 8 physical and wither | our own, on the game's wither skeleton shape | S |
| **Slagmite** | Eats metal, your gold first | swarm, 8 health, 1 physical | our own | S |
| **Cinder eel** | Makes the lava seas dangerous to cross | heavy, 120 health, 14 magic | our own | L, last |

**Returned.** A wither skeleton in the rags of a champion's armour.
- *Behaves:* when it falls, the bones lie still for ten seconds and then it stands up, a little more burnt. It does that twice.
- *You beat it:* finish the bones. Soul fire on them ends it, and so does a third kill. In a group, one player fights and one carries the fire.
- *Drops:* a much better chance of a wither skeleton skull than the ordinary skeleton, only if you ended it with soul fire. Skulls gate both the Wither and Executioner's Calling.
- *Story:* the Openers' champions had your gift (`the-nether.md`). A Sealer carving in the soul sand valley already shows a soldier falling and rising. This is him.

**Slagmite.** Fist-sized lumps of hot slag that arrive in tens.
- *Behaves:* each bite costs worn metal some durability, gold first. Lose your last gold piece and the planet's rot gets in. They also eat dropped metal.
- *You beat it:* throw a gold nugget and they all go for it, or wear netherite, which they cannot chew and which is also a ward.
- *Drops:* nuggets of whatever they ate, and magma cream, which the build paths use.
- *Story:* the colony's slag fields brewing small hungry things, as `the-nether.md` already says of the deltas.

**Cinder eel.** A long back that breaks the surface of the lava behind your strider.
- *Behaves:* it hunts riders and low ships' shadows on the lava seas, and has to breach to bite.
- *You beat it:* reach rock, then hit it when it comes up.
- *Drops:* a hide that would need a job before we add it. Swimming in lava needs new movement code, so it is the most expensive mob in this list after the Stilt, and I would leave it until the others are in.

---

## 5. The End

The belt has endermen, shulkers and the Dragon. Nothing here ever challenges the Elytra, which is this world's prize, and falling off the belt is safe (you drift back to space), so **this is the one world where knocking a player out of the air is fair**.

| Mob | Its job, which nothing else here has | Tier, first health and hit | Make it how | Size |
|---|---|---|---|---|
| **Latch** | Closes your wings | light, 24 health, 4 physical | our own | M |
| **Hollow** | Must be watched, in a world where endermen must not be | medium, 60 health, 12 physical | our own | S |
| **Endermaptera** | Comes at you along walls and undersides | as Cataclysm made it, plus a tier tag | **reuse**: in the pack, today only in the Moon's citadels | S |
| **The last cage** | A look at Planet 5 before you go | the Wardhound's | **reuse** of our own Wardhound | S, after it |

**Latch.** A shulker that outgrew its box: pale, flat, all hooks.
- *Behaves:* it clings under an island's edge and jumps at anything gliding past. If it lands on you, your wings fold.
- *You beat it:* shoot it off the rock before you cross, or shake it with a rocket. On the ground it is weak.
- *Drops:* a shulker shell, less often than a shulker does. The shells are this world's own resource (ADR-0028).
- *Story:* the stores' locks learned to guard themselves and kept learning (`the-end.md`). This is what they learned next.

**Hollow.** The outline of an enderman with nothing behind the eyes.
- *Behaves:* it only moves while nobody is looking at it, and then it is very fast. You never see it take a step, only that it is closer.
- *You beat it:* two players back to back, or water beside it. Still water is a mirror, and the lore already says endermen cannot bear one, so it freezes there whether you watch or not.
- *Why it works here:* an enderman punishes looking, and this punishes looking away. Put both on one island and every fight is a new problem.
- *Drops:* two to four ender pearls, and a chance of an End component for the build paths.
- *Story:* a porter with no porter left in it, only what looks out. Known idea: Minecraft 1.21.4 added a mob that moves the same way (the Creaking). It is not in 1.21.1, and the reason and the counters here are ours.

**Endermaptera.** Cataclysm's climbing void insect. Today it spawns only inside the Ruined Citadel on the Moon. One data file in our Cataclysm compat jar puts it on the belt's outer islands, where a thing that walks up from under the edge suits the
place. In the story it is what lives in the cut faces of the rock.

**The last cage.** The Mooring has seven open cages. Put a closed one in a rare copy, with something in it that turns its head when you make a sound. No tablet explains it. It costs nothing once the Wardhound exists.

**For the endermen we already have:** wild idea 46, "The Endermen Came to Watch". A small island beside the Dragon's has rows of seats, full of endermen with their backs to you, and after the fight each holds up a block as your score. The Observers
show through the endermen (`the-end.md`), so an audience that will not meet your eye is exactly right. One always holds up dirt. It needs one structure and one small behaviour.

---

## 6. How we would build our own

**The first mob: the Tender.** It is the test of our own model, animation and AI, and it is the right one because:

- It uses every part of the pipeline once: our own body, a glowing lamp layer, five animations (walk, polish, notice, strike, fold up), one AI rule that reads the world, data-driven spawns, a tier, loot, and a synced state to check on a dedicated server.
- It is stone. Stiff movement reads as character on a machine and as a bug on an animal, so the first set of animations can be rough.
- Almost nothing else lives on the Moon, so if it works or fails you see it at once.
- It waits on nobody. Planet 5's story is not agreed yet, and the Wardhound also needs a pack.
- Its one rule is already half on screen: the mark on your hand goes dark in storms today.

The Wardhound comes second. It reuses all of that and adds hearing and a pack. *Done* for the Tender means: seen in a client walking, polishing, attacking, and going back to work when a storm arrives; seen on a dedicated server; still there after a reload; and a line in the performance log.

**We do not need GeckoLib.** Checked in the game source we build against (NeoForge 21.1.249):

- Minecraft itself has keyframe animation (`net.minecraft.client.animation`, `HierarchicalModel`). The Warden, the camel, the sniffer and the breeze use it.
- NeoForge adds a loader on top that reads those animations from plain JSON files in `assets/<mod>/neoforge/animations/entity/` and reloads them with the resource packs
  (`net.neoforged.neoforge.client.entity.animation.json.AnimationLoader`). So an animation is data, and our Python scripts can write it the way they already write textures, models and structures.
- Hearing is the game's `VibrationSystem`, which any mob can use.

**One new Tier 1 module**, `ascension-creatures`, needing only `core`. How it stays inside our rules:

| Rule | How |
|---|---|
| Works alone, for other people (ADR-0003) | Each mob has a biome tag of its own, for example `#ascension_creatures:spawns/tender`. Ours lists the Moon as an optional entry, so the module loads without `worlds`, and any pack adds a mob to a world by adding a biome to a tag |
| No module depends on another (ADR-0011) | Three facts mobs need from elsewhere become small contracts in `core`: how many gates are lit, whether a storm is veiling this world, and take air from this player. The first mob needs only the first two |
| No leaks (ADR-0007) | A target or a trail is stored as a `UUID` and a short list of block positions, never a `Player` or a `Level` |
| No scans | Hearing is event-driven. Everything that has to look around does it on a slow, staggered timer |
| Balance | Each mob joins a tier tag, so difficulty, Armor and Magic Resist reach it with no code. Every hit is sorted physical or magic (`damage-kinds.md`) |
| Economy | A new drop needs a use before it is added, or the ledger fails the build. That is why most mobs here drop things we already have |

**What the sizes mean**

| Size | Model | Animations | Behaviour | Test |
|---|---|---|---|---|
| S | a vanilla shape with our texture, or a handful of boxes | 0 to 3 | the game's own goals and one small rule | one client look |
| M | our own body | 5 to 6 | one new rule, with a synced state | client, and a dedicated server |
| L | our own, large or in several parts | 6 or more | new movement, or it holds a player | two clients on a server |

Every mob also needs about four sounds. For a first version they can play the game's own sounds by name at another pitch, which copies nothing.

**What balance says about health.** `tools/time-to-kill.py` run on mob-sized targets with the tiers' own Armor and Magic Resist: one legendary weapon kills a
medium mob of 90 health in 1 to 3 seconds and a heavy one of 220 in 4 to 9, where a netherite sword needs 8 and 24. More health alone will
not make these frightening to a geared player. That is why every one of them has a rule instead.

---

## 7. What the pack holds today

Read from the 68 jars in `run/client/mods` and our own data on 2026-12-22. Not watched in a running game. Only two mods bring mobs (Cataclysm and Enderman Overhaul); Gravestone has one more.

| World | Lives there today | Notes |
|---|---|---|
| **Earth** | All of vanilla's | Enderman Overhaul takes vanilla endermen out of 23 biomes (the Nether's four enderman biomes among them) and puts 11 kinds of its own on Earth |
| | Koboleton (desert, savanna, badlands); Kobolediator and Wadjet (desert ruins); Draugr, Royal Draugr, Elite Draugr and Aptrgangr (snowy plains ruins); Amethyst Crab (lush caves); five Deeplings and the Coral Golem (deep oceans) | Cataclysm. Its Earth **bosses** are held back, but these smaller mobs are live |
| **Moon** | End Islands Enderman, almost never; Endermaptera, Ender Golem and Ender Guardian in the citadels | |
| **Space** | Nothing | |
| **Nether** | Vanilla's, with four Enderman Overhaul endermen in place of vanilla's | |
| | Ignited Berserker (fortresses); Ignited Revenant and Ignis (Burning Arena); Netherite Ministrosity and Monstrosity (Soul Black Smith) | Cataclysm |
| **End** | Vanilla's; End Enderman and End Islands Enderman | |

**In the jars, and spawned by nothing:**

| Mob | Why it is unused | What I would do with it |
|---|---|---|
| The Harbinger (boss), The Prowler, The Watcher | Ancient Factory switched off | **Keep for Planet 7**, the war-machine world. They are machines already |
| Ancient Remnant (boss) | Cursed Pyramid switched off | Planet 5's first boss, see section 1 |
| Maledictus (boss) | Frosted Prison switched off | Keep for Planet 6 |
| The Leviathan (boss), Coralssus | Sunken City switched off | Keep. They need deep water |
| Scylla (boss), Hippocamtus, Cindaria, Clawdian, Urchinkin, Drowned Host, Symbiocto | Acropolis switched off | Keep. They need a sea |
| Illusioner (vanilla) | The game never spawns it | Raids, see section 2 |
| Mushroom Fields Enderman | It asks for a biome tag that no mod in the pack provides | One tag file would fix it. Low value |
| The player's ghost (Gravestone) | Its setting is off | A free look at the Remnant's idea, see section 2 |
| Baby Leviathan, Modern Remnant, three pet endermen | Pets, made with items | Leave |

### Two faults found on the way

1. **Mobs from other mods skip our balance.** Difficulty, Armor and Magic Resist go by tier tag, and besides bosses only vanilla mobs have one. Nineteen live mobs from Enderman Overhaul and nineteen from Cataclysm have none, so on Normal and Hard they stay
   at their own health and damage with no Armor from us. In 23 biomes that includes every enderman. It fits what you said after alpha.3, that mobs are too easy. The fix is a few lines of tags.
2. **The Moon's enderman hardly exists** (section 3). Our compat jar can replace its spawn rule.

This session writes only this document, so I changed nothing.

---

## 8. The survey: mob mods for NeoForge 1.21.1

**Written on 2026-12-22, before Sanchit opened the door to other people's mods for small mobs. Section 9 is the newer answer; this one stays for its facts.** My pick then was to add none. Reasons after the tables. Versions, dates and licences were read from Modrinth on 2026-12-22, and each name links to its page. CurseForge, where our pack is published, was not
checked, so a mod below still needs a CurseForge page before it could go in. "One by one" says whether you can keep one mob and leave the rest; it was read from each mod's public code,
whose main branch is not always the 1.21.1 one.

| Mod | What it adds | Newest for us | Licence | One by one? |
|---|---|---|---|---|
| [Mowzie's Mobs](https://modrinth.com/mod/mowzies-mobs) | Foliaath, Ferrous Wroughtnaut, Frostmaw and others: few, each with one weakness to discover. The closest to how I want ours to feel | 1.8.2, 2026-03-15 | its own licence, not read | not confirmed |
| [Alex's Mobs Continued](https://modrinth.com/mod/alexs-mobs-continued) | About 116 animals and monsters. An unofficial port; the original stopped at 1.20.1. A [second port](https://modrinth.com/mod/alexs-mobs-1.21.1) exists | 2.3.0, 2026-11-07 | GPL-3.0 | not confirmed |
| [Alex's Caves Continued](https://modrinth.com/mod/alexs-caves-continued) | Five rare cave biomes with their creatures. Unofficial port, with a [second one](https://modrinth.com/mod/alexs-caves-unofficial-port) | 1.1.3, 2026-10-19 | LGPL-3.0 | not confirmed |
| [Born in Chaos](https://modrinth.com/mod/borninchaos) | Many aggressive mobs, a boss, structures, weapons. Its page says it works with Better Combat | 1.7.6, 2026-06-17 | all rights reserved | **yes**, by its own game rules |
| [Illager Invasion](https://modrinth.com/mod/illager-invasion) | Nearly a dozen illagers in raids and new structures | 21.1.6, 2025-05-03 | MIT | no spawn files found, so probably set in code |
| [Mutant Monsters](https://modrinth.com/mod/mutant-monsters) | Giant versions of the zombie, skeleton, creeper and enderman, plus gear | 21.1.1, 2025-11-17 | AGPL-3.0 | no spawn files found, so probably set in code |
| [The Graveyard](https://modrinth.com/mod/the-graveyard-fabric) | Graveyards, crypts, ghouls, reapers, a boss, and 36 pages of its own lore | 4.0.1, 2026-10-27 | GPL-3.0 | **yes**, one spawn file and biome tag per mob |
| [Creeper Overhaul](https://modrinth.com/mod/creeper-overhaul) | A creeper for each biome, from the makers of Enderman Overhaul | 4.0.6, 2025-01-04 | all rights reserved | **yes**, one spawn file per kind |
| [Friends&Foes](https://modrinth.com/mod/friends-and-foes-forge) | Mob-vote losers: Iceologer, Wildfire, the Illusioner, crabs | 5.0.9, 2026-12-19 | CC BY-NC-ND 4.0; its page welcomes any modpack | **yes**, one biome tag per mob |
| [Variants&Ventures](https://modrinth.com/mod/variants-and-ventures) | Zombies and skeletons by biome | 1.0.31, 2026-12-15 | CC BY-NC-ND 4.0 | **yes**, one biome tag per mob |
| [Caverns & Chasms](https://modrinth.com/mod/caverns-and-chasms) | Deepers, Peepers and Mimes underground, with new ores | 3.1.2, 2026-12-20 | its own licence, not read | **yes**, one spawn file per mob; the ores come too |
| [Knight Quest](https://modrinth.com/mod/knight-quest) | Hostile mobs, a three-phase boss, over 30 armour sets | 1.9.4, 2026-11-07 | GPL-3.0 | **yes**, one spawn file per mob |
| [Goety](https://modrinth.com/mod/goety) | Necromancy, minions, structures. Really a magic mod | 3.2.4, 2026-12-15 | MIT | partly: one shared spawn file and a mob config |
| [Bosses of Mass Destruction](https://modrinth.com/mod/bosses-of-mass-destruction-forge) | Four bosses: the Lich, the Obsidilith (End), the Gauntlet (Nether), the Void Blossom | 1.3.3, 2026-07-17 | LGPL-3.0 | through their structures, not confirmed |
| [Aquamirae](https://modrinth.com/mod/aquamirae) | A frozen ship graveyard with deep-sea monsters and a captain boss | 7.2.13, 2026-10-17 | its own licence, not read | its page promises a setting for every feature |
| [Deeper and Darker](https://modrinth.com/mod/deeperdarker) | More Deep Dark, and a sculk dimension under it | 1.4.1, 2026-06-05 | AGPL-3.0 | not confirmed |
| [Fungal Infection: Spore](https://modrinth.com/mod/fungal-infectionspore) | An infection that spreads and turns mobs | 2.2.0j, 2026-06-29 | all rights reserved | not confirmed |
| [Cave Dweller ReEvolved](https://modrinth.com/mod/cave-dweller-reevolved) | One stalker in the caves | 1.4-rc2 beta, 2026-09-11 | MIT | it is only one mob |
| [Dangerous Mobs](https://modrinth.com/mod/dangerous-mobs) | Hostile, destructive mobs (Enemy Expansion) | 0.2.3 beta, 2026-07-02 | MIT | not confirmed |

**Also there, and not for us:** animals only ([Naturalist](https://modrinth.com/mod/naturalist), [Critters and Companions](https://modrinth.com/mod/critters-and-companions), [Ribbits](https://modrinth.com/mod/ribbits), [Upgrade Aquatic](https://modrinth.com/mod/upgrade-aquatic)); whole dimensions of their
own ([Undergarden](https://modrinth.com/mod/the-undergarden), [Eternal Starlight](https://modrinth.com/mod/eternal-starlight), [Aether](https://modrinth.com/mod/aether)); and [Iron's Spells](https://modrinth.com/mod/irons-spells-n-spellbooks), which is a separate decision for alpha.4.

**No NeoForge 1.21.1 file on Modrinth:** [Ice and Fire](https://modrinth.com/mod/ice-and-fire-dragons), [Sculk Horde](https://modrinth.com/mod/sculk-horde), [Stalwart Dungeons](https://modrinth.com/mod/stalwart-dungeons), [Savage & Ravage](https://modrinth.com/mod/savage-and-ravage), [Mutant More](https://modrinth.com/mod/mutant-more), [BetterEnd](https://modrinth.com/mod/betterend), [BetterNether](https://modrinth.com/mod/betternether), [The Outer End](https://modrinth.com/mod/the-outer-end), [Endergetic](https://modrinth.com/mod/endergetic), [Blue
Skies](https://modrinth.com/mod/blue-skies), [Meet Your Fight](https://modrinth.com/mod/meet-your-fight), [Unusual Prehistory](https://modrinth.com/mod/unusual-prehistory). The Twilight Forest and Marium's Soulslike Weaponry have no page there that I could find.

### Clashes with our stack

**I found one report, and I did not find enough to promise there are no others.** I searched four public trackers (Friends&Foes, The Graveyard, Deeper and Darker, Creeper Overhaul) for open reports naming Sodium, Iris or Create, and read the titles
only. The one that matters: Deeper and Darker has an open [startup crash with Create 6.0.8.1](https://github.com/KyaniteMods/DeeperAndDarker/issues/560), reported on an older version of it (1.3.3). The trackers for Mowzie's Mobs, Mutant Monsters and
Illager Invasion could not be searched. Nothing was installed or run. What is certain without running anything:

- **Every added mob skips our balance** until we give it a tier tag, the same fault as section 7. Every added boss and weapon needs a full pass against `balance.md`.
- **Several need libraries the pack would have to add,** such as Puzzles Lib (Illager Invasion, Mutant Monsters), Blueprint (Caverns & Chasms), Patchouli (Goety) and Fragmentum (Aquamirae).
- **Mobs on ships are Sable's weak spot, whoever makes them.** Open reports by title: mobs [fall through a construction](https://github.com/ryanhcode/sable/issues/41), [fall off when it unloads](https://github.com/ryanhcode/sable/issues/1462), [get left behind](https://github.com/ryanhcode/sable/issues/1669), and
  [hit from the wrong distance](https://github.com/ryanhcode/sable/issues/1257). So our own Gasper, Kite and Porter must be tested on and around a flying ship.

### Taking one mob from a mod

It can be done. NeoForge has a data rule, `neoforge:remove_spawns`, that takes a named mob out of any set of biomes, so a datapack can silence the ones we do not want (not tested here with these mods). What it cannot do is take away the rest of the mod: its items in JEI, its structures, its ores and its lore all stay, and each needs removing by hand.

### What the licences allow

- **All rights reserved, and CC BY-NC-ND:** use the mod as it is, where its author allows packs. Never copy a model, texture or sound, and never ship a changed version. Cataclysm's art and Enderman Overhaul are both in this group, so a "reskin" of their mobs means **our own drawings on top, with none of theirs in our jar**.
- **GPL, LGPL and AGPL:** using the mod is fine. Code copied into ours would put our module under the same licence, so we do not copy.
- **MIT:** code may be reused with credit. Our own rule still says every texture is ours.

### Why none

1. **None does our jobs.** The jobs in sections 1 to 5 come from things only this game has: the mark, the air tank, the gates, the storms, the Sealers' cages. No outside mob knows about them.
2. **They bring a second story.** The Graveyard has 36 pages of its own, and Aquamirae has a tragic captain. Our story explains even vanilla's mobs, and it could not explain these.
3. **We already carry two big mob mods we have not used up.** Section 7 lists five bosses and nine creatures of Cataclysm's that are already in the pack and switched off.

**If you want one anyway,** look at **Mowzie's Mobs**, for Earth: few mobs, each a real puzzle, and its library (GeckoLib) is already in the pack. Its licence allows it in a public pack with credit and a link (read on 2026-12-24, section 9).

---

## 9. Other people's mods for small mobs: the shortlist (2026-12-24)

Asked for by Sanchit on 2026-12-23, niche ones included. Modrinth lists 3,749 mods tagged as mobs for our version. I went through the 1,500 most downloaded by title and description, read the pages of 38, and looked
into the public code of the ones that lead. **Pages and code only: nothing was downloaded, installed or run, so no frame rate here is measured.**

### My pick of three

1. **[Mowzie's Mobs](https://www.curseforge.com/minecraft/mc-mods/mowzies-mobs), for Planet 5.** Keep its **Foliaath** (a plant that lies hidden until something comes near, then bites: my Trapjaw, already made) and its **Naga** (a winged serpent that swoops and spits acid,
   and drops out of the sky when an arrow hits it at the right moment: my Kite, near enough). The Lantern, a harmless drifting light, could come along. Every mob has its own spawn setting and biome list, and each boss can be set not to generate, so the rest stays off.
   Planet 5 does not exist yet. Until it does they would live on Earth, in jungles and on sea cliffs, so I would add this one together with the planet and not now.
   Its [licence](https://github.com/BobMowzie/MowziesMobs-Public/blob/main/License.txt) lets public modpacks use it with credit and a link, and even allows story changes for a pack.
2. **[Variants&Ventures](https://www.curseforge.com/minecraft/mc-mods/variants-and-ventures), for Earth.** Four undead that belong to a place: one that freezes you in the cold, two in the jungle, one under water. The safest of all: small, updated nine days ago, every feature has a switch, and its page welcomes any modpack.
3. **[End Watchers](https://www.curseforge.com/minecraft/mc-mods/end-watchers-horror), for the End.** One tall black figure that stands far off, watches you, and is gone when you walk up to it. In [our story](../lore/the-end.md) the endermen are the Observers showing through, and this could pass for one that has not finished arriving. One mob and nothing else, MIT licence.
   It stops endermen from spawning near it, which has a switch I would turn off. It also has a rare jumpscare: walk up to it and one time in a hundred it jumps at you. The switch for that covers only the ones that arrive by themselves, not this one, going by its public code. If you hate jumpscares, skip this mod.

**Nothing on the list is right for the Moon, which is why our own effort should go there.** The nearest is Dwarven Automatons, and it brings Skyrim's Dwemer with it. **The Nether has no clean answer either:** the mods for it add biomes or fortresses of their own.

### The ten, best first

| | Mod | Mobs, and which world | In a CurseForge pack? | Newest file for us | What else it brings, and can it go off? | Needs beside it | Cost, as reported |
|---|---|---|---|---|---|---|---|
| 1 | [Mowzie's Mobs](https://www.curseforge.com/minecraft/mc-mods/mowzies-mobs) | Foliaath, Naga, Lantern: **Planet 5**. Umvuthana, Grottol, Bluff, Elokosa: off | **Yes, its licence says so,** with credit and a link | 1.8.2, 2026-03-15 | Four bosses with their structures, their gear and powers. A setting for each boss's placement and each mob's spawns; the items stay in JEI | nothing new | [Elokosa slow a server](https://github.com/BobMowzie/MowziesMobs-Public/issues/59) (reported on 1.20.1) and [one shared behaviour does too](https://github.com/BobMowzie/MowziesMobs-Public/issues/70), both open. [Two animations break](https://github.com/BobMowzie/MowziesMobs-Public/issues/64) on GeckoLib 4.9.3, which is ours: the Elokosa's and a boss's, so not the ones we keep. 35 MB |
| 2 | [Variants&Ventures](https://www.curseforge.com/minecraft/mc-mods/variants-and-ventures) | Gelid, Thicket, Verdant, Murk: **Earth** | **Yes, its page says any pack** | 1.0.31, 2026-12-15 | Spawners in dungeons and trial chambers. Every feature has a switch | nothing new | nothing found. 1 MB |
| 3 | [End Watchers](https://www.curseforge.com/minecraft/mc-mods/end-watchers-horror) | One watcher: **the End** | Yes by CurseForge's rule; MIT | 1.3, 2026-09-21 | Nothing. Switches for sounds, darkness, and part of the jumpscares | nothing new | nothing found. Its code is simple but untidy; at most one within about 50 blocks. 1 MB |
| 4 | [Hominid](https://www.curseforge.com/minecraft/mc-mods/hominid) | Seven undead people: **Earth**, and one for **Planet 5**. The Vampire goes for whatever was just hurt near it, which is our blood sense; the Famished eats your animals | Yes by CurseForge's rule; page says nothing | 1.3.4, 2026-05-31; code changed this week | Food, blocks, tools. A switch per mob for its spawning | nothing new | [One open report of a slow server](https://github.com/Alganaut/Hominid/issues/9) in a 400-mod pack. The code fits it: the Vampire and the Famished keep searching 30 blocks around them. **Time it before it goes in** |
| 5 | [Friends&Foes](https://www.curseforge.com/minecraft/mc-mods/friends-and-foes-forge) | Illusioner, Iceologer: **Earth**. Wildfire: **the Nether** | **Yes, its page says any pack** | 5.0.9, 2026-12-19 | Friendly mobs that do not fit us (Moobloom, Copper Golem), shacks, a citadel. A switch for every mob, its spawning and each structure, and one that puts the Illusioner in raids | nothing new | The Glare was slow; [both](https://github.com/Faboslav/friends-and-foes/issues/439) [reports](https://github.com/Faboslav/friends-and-foes/issues/18) are closed. 5 MB |
| 6 | [Creeper Overhaul](https://www.curseforge.com/minecraft/mc-mods/creeper-overhaul) | A creeper for each landscape: **Earth** | Yes by CurseForge's rule; page says nothing | 4.0.6, 2025-01-04, the oldest here | Nothing. A switch per creeper | nothing new | nothing found. 1 MB |
| 7 | [Spider Overhaul](https://www.curseforge.com/minecraft/mc-mods/spider-overhaul) | Seven spiders: **Earth**. The Sculk Spider hangs from the ceiling and hunts the second sound it hears: **Planet 5** | Yes by CurseForge's rule; page likes packs | 0.1.1, 2026-12-15, very young | Nests, two effects. It replaces vanilla's spiders; one setting for all, none per spider that I found | nothing new | nothing found. [Its Sculk Spiders set off Wardens](https://github.com/Chybx/Spider-Overhaul/issues/10). 1 MB |
| 8 | [Hedge's Bestiary](https://www.curseforge.com/minecraft/mc-mods/hedges-bestiary) | About 18 made-up creatures, most of them tameable: **Planet 5** | Yes by CurseForge's rule; page says nothing | 1.1.4, 2026-11-07 | Taming, treats, a guide book. A switch per creature | Patchouli | nothing found. 10 MB |
| 9 | [Alex's Mobs Continued](https://www.curseforge.com/minecraft/mc-mods/alexs-mobs-continued) | About 116 animals: **Planet 5, Earth** | Not settled: it has a CurseForge page, but I could not confirm a file for 1.21.1 there. An unofficial port, GPL | 2.3.0, 2026-11-07, on Modrinth | Many items. A spawn weight per mob, so we would be switching off a hundred | CodxLib | nothing found on the port. 27 MB |
| 10 | [Dwarven Automatons](https://www.curseforge.com/minecraft/mc-mods/mebahels-creatures-dwarven-automatons) | Spider, Guardian, Sphere: machines in ruins, **the Moon** by shape | **Yes, its page says so** | 2.0.1, 2026-12-17 | Ruins in several worlds, a metal, armour, weapons. No switch for the ruins that I found | two libraries of its own | nothing found. Its names and look are Skyrim's, which is somebody else's story and property |

**Would like, cannot have:** [Creature Feature](https://modrinth.com/mod/creature-feature) has some of the oddest and best ideas (a thing that rushes you when it sees you, a jellyfish that turns your camera), but I found no CurseForge page for it, and one of its mobs
[multiplies without end](https://github.com/TerriblyBadCoder/creaturefeature/issues/22).

**Looked at and left out:** whole worlds or biomes (Jaden's Nether Expansion, Infernal Expansion Redux, Galosphere, Enderscape, The Beyond, End's Phantasm, Alex's Caves, Slayer's Beasts, Spawn); structures or bosses first (Eternal Nether, The Graveyard, Illager Invasion,
It Takes a Pillage, Legendary Monsters, Mutant Monsters, Born in Chaos, ArPhEx, Threateningly Mobs); new ores (Caverns & Chasms); [open reports of low frame rates](https://github.com/Peculiar-Room/Species/issues/75) (Species).

### What a yes would mean

- **Permission.** CurseForge's own [help page](https://support.curseforge.com/en/support/solutions/articles/9000197908) says a mod hosted there can be used in a pack on the player's side, through the pack's manifest. That covers all ten, once number 9's file is confirmed. Our **server files** carry the jars themselves, so for a mod whose page is silent, ask its author or have the server fetch it.
- **Balance.** Every one of these mobs starts without a tier tag and would skip our difficulty, Armor and Magic Resist (section 7). They are also weak by our numbers: the Foliaath has 10 health, the Naga 30, the Vampire 30. A few lines of tags in a compat jar, per mod.
- **Drops.** What they drop has to find a place in a build path (the last section), or be taken out.
- **Frame rate.** More kinds of monster do not mean more monsters: the game's limit per player is shared by all kinds. The cost is in how each one thinks and is drawn. You want more frames than plain Minecraft, so each mod gets one timed run in the world it
  is for, before and after, and goes out again if it costs more than it gives.
- **One at a time,** each with its own commit, so any of them can be taken out again.

### What they would replace in my list

| My idea | Could be | Still ours to make |
|---|---|---|
| Trapjaw (Planet 5) | Foliaath | |
| Kite (Planet 5) | Naga, though it does not carry you off | |
| Gaunt (Planet 5) | Hominid's Vampire, if its cost is all right | |
| Illusioner in raids (Earth) | Friends&Foes has exactly this, as a switch | Nothing, but mine is a small job without a new mod |
| A watcher for the End | End Watchers | Hollow, if you still want it |
| Wardhound, Stilt (Planet 5) | Nothing I found hunts in a pack by hearing, or by movement alone | Yes. They are the planet's idea |
| Tender (the Moon) | Nothing | Yes |

**Not checked:** the live CurseForge pages (read through a mirror, api.cfwidget.com), players' comments there and on Reddit, and anything that needs the game running. "Nothing found" means no report turned up, not that a mod is fast.

---

## Drops for the legendaries (Sanchit, 2026-12-23)

**What Sanchit wants:** the drops of our new mobs are used in the recipes of our legendary weapons and armour. Each new mob gets one drop with a clear place in a build path; the recipes stay costly and are not locked;
the six boss hearts stay the finishing piece; and a drop looks like it belongs to the item it makes, so that a player can guess it.

**What follows is my proposal (2026-12-24).** Nothing is built. No recipe file exists yet, because an item without a source or a use fails the build.

**In short:** every drop is a **second way** to something you can already make. No old recipe changes, so nothing gets harder. 22 of the 26 items gain a second way. Pip gives a seventh heart, and sparing him gives a lead that does exactly the same.

### The drops

| From | Drop | Makes, in place of |
|---|---|---|
| **Wardhound** | Hound Fang | Serrated Dirk (quartz); Phage (blaze powder) |
| **Stilt** | Stilt Sinew | Giant's Belt (helium) |
| **Gaunt** | Blood Gland | Vampiric Scepter and Tasted Blood (ghast tears) |
| **Kite** | Kite Skin | Noonquiver (helium) |
| **Tallow** | Tallow | Kindlegem (magma cream) |
| **Hearing hunter** | Listening Bone | Null-Magic Mantle (echo shard) |
| **Movement hunter** | Great Shinbone | B. F. Sword (netherite ingot) |
| **Blood hunter** | Old Skull | Executioner's Calling (wither skeleton skull) |
| **Sight hunter** | Long Wing Bone | Guardian's Wing (Spectre's Cowl); Spear of Shojin (Hearthbound Axe) |
| **Pip** | Pip's Heart, or **Pip's Lead** if you spare him | Protean Mask (Spectre's Cowl and Ruby Crystal) |

The planet's hide comes on top, as agreed in `planet-5.md`: it is for armour and the glove, not for these recipes.

### How each looks, and why you would guess it

- **Hound Fang:** a curved white tooth, as long as a finger. A row of teeth along a blade is a serrated dirk. Phage is what Ragefang is made from, so the fang ends up in the fang.
- **Stilt Sinew:** a pale cord as long as you are, that springs back when you let go. The giant gives the Giant's Belt.
- **Blood Gland:** dark red and warm, the only one of these with a colour. The animal that hunts blood gives the two items that drink it. It is also the lure from section 1, which was called scent gland there.
- **Kite Skin:** thin, grey, almost see-through. A quiver is a bag of skin. It also mends an Elytra, as section 1 says.
- **Tallow:** a lump of white fat. It burns, so it goes into the gem that is named after kindling. It also makes candles.
- **Listening Bone:** a small pale spiral from the inside of an ear, that hums when you hold it still. Echo shards come from the Warden's cities, and the hound is the Warden's cousin.
- **Great Shinbone:** the longest bone you have ever seen, heavy as iron. The biggest animal gives the biggest sword its core.
- **Old Skull:** long, narrow and yellow with age. A skull goes where a skull went.
- **Long Wing Bone:** hollow, straight and light, taller than you. It is a wing for Guardian's Wing, and a shaft for a spear.
- **Pip's Heart:** a dark heart with a dull metal shine, like the other six, with four notches.
- **Pip's Lead:** a worn leather lead, bitten nearly through at one end.
- **Why the Protean Mask:** it grows stronger with every second of a fight, as Pip does, and once it is full it can turn on its owner. That is Pip's story: the one guard that was given every sense, and it turned on the people who made him.

### What it costs, beside today's way

Averages without Looting. The chances of the new drops are my proposal, and today's are the game's own.

| To make | Today | With the drop |
|---|---|---|
| Serrated Dirk | 2 quartz, a minute in the Nether | 4 fangs: **4 hounds**, one pack |
| Phage | 4 blaze powder: 4 Blazes | 4 fangs: **4 hounds** |
| Giant's Belt | 3 raw helium: one vein on the Moon | 3 sinews: **2 Stilts** |
| Vampiric Scepter, Tasted Blood | 2 tears each: 4 Ghasts | 2 glands each: **4 Gaunts** |
| Noonquiver | 3 raw helium: one vein | 2 skins: **2 Kites** |
| Kindlegem | 2 magma cream: 8 medium or big Magma Cubes | 6 tallow: **4 Tallows**, one herd |
| Null-Magic Mantle | 1 echo shard: 3 or 4 chests in an ancient city | 1 bone: **half a fight** |
| Executioner's Calling | 1 skull: 40 Wither Skeletons (18 with Looting III) | **1 fight** |
| B. F. Sword | 1 netherite ingot: 4 ancient debris and 4 gold | **1 fight** |
| Guardian's Wing | a Spectre's Cowl. Its own heart is still needed | **1 fight** |
| Spear of Shojin | a Hearthbound Axe: 4 Blazes and 5 titanium | **1 fight** |
| Protean Mask | a Spectre's Cowl and a Ruby Crystal | **1 fight** |

- **What the animals drop:** a hound 0 to 2 fangs, a Stilt 1 or 2 sinews, a Gaunt a gland half the time, a Kite one skin, a Tallow 1 or 2 lumps.
- **"One fight" is the whole fight** against the four and Pip. It gives everything at once: 2 Listening Bones, a shinbone, a skull, a wing bone, and the heart or the lead. So a team has something to share.
- **For somebody who is already on the Moon or in the Nether, today's way is often faster.** The drops help the player who went to Planet 5 instead.
- **Three real shortcuts:** the skull, the netherite ingot and the echo shard. These are what players wait for longest today, and that is why only the hunters give them.

### Which items get a second way

Today every one of the 26 has a single recipe. Components also turn up in chests, by luck (`loot.md`).

| Gains through | Items |
|---|---|
| Fangs | Veigo's Blade, Wraithblade, Ragefang, Darius's Axe |
| Sinew | Endless Hunger, Sterak's Harness, Unending Despair, Rocketbelt |
| Gland | Endless Hunger, Sterak's Harness, Darken Blade, Tasted Blood |
| Skin | Galeforce, Heartwood of Pallas |
| Tallow | Galeforce, Rocketbelt, Zonia's Hourglass |
| Listening Bone | Edge of Night, Gargoyle Stoneplate, Mercury Treads, Heartwood of Pallas, Guardian's Wing, Unending Despair, Protean Mask |
| Shinbone | Divine Sunderer, Darken Blade, Endless Hunger |
| Skull | Mortal Reminder, Collector's Pants |
| Wing bone | Guardian's Wing, Spear of Shojin |
| Heart or lead | Protean Mask |

- **The four that gain nothing** are Ninja Tabi, Swifty and Berserker's Greaves, which need only Earth, and Wizard's Agony, which needs the Moon's helium.
- **What it does for "no world is required"** (ADR-0018): by their recipes, all 20 legendaries need both the Moon and the Nether today. With the drops, 14 of them no longer need the Nether, and two of those, Endless Hunger and Rocketbelt, do not need
  the Moon either. Unending Despair no longer needs the Moon.
- **The six boss hearts stay where they are.** No drop replaces one.

### Pip: a seventh heart, and why kindness is not the poorer choice

**Yes, a seventh heart.** You decided on 2026-10-12 that every boss has its own heart, later worlds' bosses included. It is different in one point: **the item it finishes can also be made without it.** So Planet 5 locks nothing.

| | You kill him | You spare him after the fight | You spare him at the door, without a fight |
|---|---|---|---|
| For the Protean Mask | Pip's Heart | **Pip's Lead** | **Pip's Lead** |
| The hunters' five pieces | yes | yes | **yes, they bring them** |
| The key and 3 skill points | yes | yes | yes |
| Later | | the pup | the pup |
| What it asks of you | the last 15% of his health | the horn called *Dream* | the horn, and to understand him first |

- **Heart and lead do exactly the same in the recipe.** So sparing him costs nothing on the day, even before the pup exists. When the pup is built, kindness is the richer choice.
- **The lead is also the beginning of the pup.** It is what you will walk it home on.
- **The hole I found:** if you spare him at the door without a fight, the four hunters never fall, and you would lose their five pieces. So when he lies down, the four come out of the trees and each lays down what it carries, as dogs do.
  That is why all of them are old bones, which a dog can find and carry. Nothing has to be cut out of an animal.
- **The pieces always lie on the step of the house at the end,** not where a hunter falls. Otherwise a team could down one hunter, leave, and do it again.
- **You can spare Pip once.** What takes over the hunting after him has no name and waits for no order, so later fights end with a heart. Whoever spared Pip can still win one there.
- **Still open:** on a server with several teams only the first one meets Pip himself, as `planet-5.md` has it. The others would get no lead and no pup.

**What I am not sure about:** the heart saves you a Spectre's Cowl and a Ruby Crystal, which is not much for our longest fight. The reward is the whole pile. The other way is to let Pip's heart stand in for **any** of the six boss hearts,
since he can do what all the others did. It would be the best drop in the game. I did not pick it, because you turned down one shared boss material on 2026-10-12: a weapon should mean hunting one particular boss.

**Where the directions differ:** the drops hold for 1 and 3. In direction 2 all hunters are dogs, so the shinbone and the wing bone would need another shape and a new reason. The wild animals' drops hold for all three.

### When it is built

- **An animal, its drop and the drop's recipe arrive together,** so the ledger never sees an item without a use. The first is the Wardhound with its fang.
- **The second recipes live beside the first ones** in `ascension-combat`, in a folder of their own, since the JEI page reads one recipe per item from the first. They ask for the drops by tag, as they do for helium, and switch themselves
  off when `ascension-creatures` is not installed. So neither module needs the other (ADR-0011).
- **The numbers follow the fight.** If the fight turns out shorter or easier than planned, the hunters give less.
