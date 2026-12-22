# Planet 5, the predator world

**Status: three pitches, one recommended, and an outline of its story (2026-12-22). Only question 3 is decided; nothing is built.** Brief 4 of
`plans/next-wave.md`. The proposed decision is [ADR-0036](../decisions/0036-planet-5-hunts-you.md). Read with `what-the-warden-keeps.md`,
`the-end.md`, `the-mark.md` and `the-ending-and-names.md`. The animals are in `docs/progression/mobs.md` section 1.

**The recommendation in three sentences.** Our other worlds are places: they do the same thing whether you are careful or stupid. Planet 5
keeps track of you, follows your trail, and sends something after you. What it hunts is the mark on your hand, so every gate you have lit
makes it worse.

## Questions for Sanchit

Each one has the answer I would give. A plain "yes to all" is enough to start building.

1. **Which pitch?** *The Hunt* (the world tracks you), *The Walking Country* (the land is giant animals and you live on their backs), or *The
   Litter* (you raise one of the animals). Section 2 has all three. **I recommend The Hunt.**
2. **Is it right that the animals hunt the mark?** With no gates lit, they walk up, smell your hand and leave. With four lit, they come from far
   off. So the world is gentlest for someone who flies there first, and hardest for someone who did what the tablets said. **I recommend yes.**
   It is the strongest idea here, and it means going further makes one world harder.
3. **One breed, one sense: decided, yes** (Sanchit, 2026-12-22). One animal hears, one sees movement, one smells blood, one sees from above, and
   hiding from one exposes you to another. Only The Hunt leans on it; another pitch would have to be made to fit it.
4. **The boss was a child's pet, and it was told to stay.** The boss bar says *The Devourer*. The name on its collar is *Pip*. It has waited at a
   door for longer than there have been villagers, because nobody came back to tell it to stop. **I recommend yes.** It is sad as well as
   frightening, and it rests on something every player has done: told a dog to sit and never come back.
5. **Did Tacita grow up here?** She would be the child. It explains her name (*the silent one*), why the Warden is blind, and why silence keeps you
   alive in the Deep Dark. It is new history for her, so it needs your word. **I recommend yes.** The alternative is an unnamed child.
6. **Can you end it without killing Pip?** You could give it the order it is waiting for. Either way you get the key. **I recommend yes, built
   second:** the fight first, the other way after.
7. **Do you take a pup home?** It would warn you of danger on every world. At the end it would stand between you and the seal if you go to open
   it, because that is what it was bred to do. **I recommend yes, built last.**
8. **The name on the gate screen.** The tablets would call this world *The Garden*. **I recommend showing that name.** You read it, land in a black
   forest, and learn how much a kind word from the voice is worth.

---

## 1. What is missing from the worlds we have

| World | Its rule | What the world does about you |
|---|---|---|
| Earth | Survive the night | Nothing. Monsters see you or they do not |
| The Moon | Carry air | Nothing. The clock runs the same for everyone |
| The Nether | Wear gold | Nothing. Put it on once and forget it |
| The End | Mind the edge | Nothing. It even hands you back |

The three we built are solved by *bringing* something, or by watching your feet. None of them answers what you *do*. That is the gap a predator world can fill, and it is
the test I used on the pitches: not "is it a new place", but "is it a new kind of thing".

What is already fixed, and all three pitches keep: the Sealers bred the keepers here; the cages went out from the End's quay to it; the End's
carving shows it as a black disc with a ring of dark red teeth; it sits 50,000 blocks from Earth and 41,091 from the End; its glyph is the fifth
to light. The CurseForge page has also promised players that "something hunts you here" and that it has "new armour materials, deliberately short of
their full potential". Its air is breathable in every pitch: the danger is the animals, not the clock.

---

## 2. The three pitches

### Pitch 1: The Hunt. The world plays against you

- **Fantasy:** you are not exploring this forest. It is looking for you.
- **Threat:** animals bred to find people. Behind them, one very old one that nobody called off.
- **Constraint:** everything you do leaves a trail, and trails are followed.
- **Objective:** find the house the oldest one guards, and take the gate's key from its collar.
- **Prize:** hide armour, the handlers' horn, and later a pup.
- **Mastery loop:** first you hide. Then you learn to break a trail. Then you lay false ones. In the end you blow the horn on purpose, because
  you want it to come.
- **Survival rule:** *do not be followed.* Sneak, stop, get under cover, stay healthy, cross water. Nothing from another world is needed.
- **Movement:** rivers are the roads. Water holds no trail, so a boat is the safest thing you own, and walking is what you do when you must.
- **Unique resource:** keeper hide. It cannot be mined. You take it from the thing that is hunting you.
- **Main structure:** the Kennels, a walled station with pens, a horn tower and one ordinary house.
- **Boss:** Pip. It does not wait in a room. It comes to you, runs when it is hurt, and you follow its trail for once.
- **From space:** a black disc in a ring of rust-red spikes, with no lights on its night side except one. Somebody left a lamp on.
- **Cost:** medium to high. It needs our first animals and one new system. The land is mostly data.

### Pitch 2: The Walking Country. The world will not stay still

- **Fantasy:** the hills are alive, and they are going somewhere. You live on one.
- **Threat:** the ground between them. Packs follow the herd and eat whatever falls off.
- **Constraint:** nothing stays where you put it. Your bed, your chests and your ship travel with the giant you left them on, or are lost.
- **Objective:** cross from back to back to the oldest giant, and get it to kneel beside the gate.
- **Prize:** a young giant that walks where you tell it: a base with legs.
- **Mastery loop:** you cling on, then you ride, then you steer.
- **Survival rule:** *do not be on the ground after dark.*
- **Movement:** jumping, gliding and mooring between things that are moving.
- **Unique resource:** shed plate, dug out of a living back. Take too much and it rolls over.
- **Main structure:** the ruin on the oldest giant's back. You see it walk past days before you can reach it.
- **Boss:** the pack leader, which climbs aboard and fights you on a floor that sways.
- **From space:** a black disc with a rim of back-spines, and pale dots crossing it in lines. If you wait, they have moved.
- **Cost:** the highest by far. Every giant is a moving block structure, which means Sable, the same physics that runs our ships. None of our code
  makes one move by itself today, and carrying *one* ship between worlds safely took its own decision (ADR-0035). ADR-0003 also says the base
  game cannot depend on Sable, so without it the giants would have to be asleep.

### Pitch 3: The Litter. The world gives you something to look after

- **Fantasy:** you find one egg that did not rot, in a world where everything wants it.
- **Threat:** hunger, cold, and its own mother.
- **Constraint:** it cannot be left alone for long, and it cannot leave the planet until it is grown.
- **Objective:** raise it. Each of its four ages needs a food from somewhere worse.
- **Prize:** the animal. It comes with you to every world.
- **Mastery loop:** you protect it, then it warns you, then it protects you.
- **Survival rule:** *never be alone.* A person by themselves is prey. A person with a beast is a pack.
- **Movement:** carrying it, then walking beside it, then riding it.
- **Unique resource:** milk and shed teeth, given and not taken.
- **Main structure:** the nursery, where the lamps are still warm.
- **Boss:** its mother, who wants it back. You did steal it.
- **From space:** a black disc with a fence round it and one warm light. The light is the nursery.
- **Cost:** medium. It is one animal, but it must be the best one we ever make: a dull pet sinks the whole world. It also asks for hours of care,
  which suits a player alone better than six friends on a server.

### Side by side

| | The Hunt | The Walking Country | The Litter |
|---|---|---|---|
| The new kind of thing | an opponent | a place that moves | something you care for |
| You leave as | a hunter | a rider | a parent |
| Best moment | the forest goes quiet | the ruin walks past | it growls at something behind you |
| Early, under-equipped player | fine, and gentlest for them | hard: one fall ends it | fine |
| Biggest risk | hiding gets dull if it is slow | physics at a scale we have never run | the animal is not lovable |
| Playable without the animals finished | yes, with stand-ins | no | no |

---

## 3. My pick: The Hunt

**What is new in it for this game, plainly:**

1. **The world keeps track of you.** What happens next depends on what you did, and where you did it.
2. **The story sets the difficulty.** The mark on your hand has been decoration until now. Here it is what you smell of.
3. **The boss is not in a room.** Every other boss waits in its arena. This one leaves home every night to look for you.
4. **The voice's advice gets you killed.** On the other worlds the tablets lie about history but tell the truth about staying alive (*wear gold*,
   *break the lights*). Here they tell you to stand up and hold out your hand.
5. **The first boss you can choose not to kill.**

It borrows the pup from The Litter as a late reward, because that costs little once the animals exist. It takes nothing from The Walking Country.

### How the Hunt works

There are four steps. **The game never shows a meter. It tells you with sound**, and the last step is told by the sound stopping. Subtitles say the
same for players who cannot hear it, with an optional icon.

| Step | What you notice | What is happening | How you get out of it |
|---|---|---|---|
| **Quiet** | Insects. Herds grazing | Nothing knows you are here | |
| **Heard** | The insects stop near you | One animal has noticed something and is coming to look | Do what hides you from that animal |
| **Followed** | A call, and another answering it, closer | They have your trail: the way you walked in the last few minutes | Cross water, or stay ahead until it goes cold |
| **Hunted** | Everything goes silent. Then one low note, and no animal answers it | Pip has left the door and is walking your trail | Water slows it. Dawn sends it home (by day the steps stop at Followed). Or fight it |

- **What makes noise:** what makes noise anywhere in Minecraft. Running, breaking blocks, fighting, explosions. Metal armour is louder than
  leather. A ship coming down with its engines on is the loudest thing on the planet; one that cuts them and sinks on its balloon is not.
- **The mark** makes every step come sooner, once for each gate lit. With no mark the animals come, smell your hand and go, unless you hurt one.
- **Covering it:** a **handler's glove**, made from the planet's own hide, hides the mark until you next hurt something here. This is the Nether's
  pattern again: the world's reward is the better answer to the world's rule.
- **In a group,** each player has their own trail and the animals take the strongest. So one of you can ring a bell across the river while the
  others rob the house.
- **It must never be slow.** Sneaking everywhere is boring. Noise is allowed; it has a price, the price is small at first, and it can always be
  paid off by crossing water. That is the thing to test before anything else is built.

### The first night, in order

1. You cut the engine and sink into black trees. It is quiet. Far off, something enormous is humming the silly tune you played on five note blocks
   in your first week on Earth. The Warden heard it, and Wardens pass things on. *(From `docs/ideas/wild-ideas.md`, number 39.)*
2. You break a log. The insects stop.
3. You run, which is wrong, and it follows, which you learn from.
4. You fall in a river, and it loses you. That is the lesson, and nobody had to write it down.
5. You climb a rusted post taller than the trees, and see a light, a long way off, in the window of a house.
6. The humming stops.

---

## 4. The lore, in outline

An outline only. If it is agreed, the prose and the tablets come after, as they did for the End.

### What it explains that every player already knows

Each of these is true in Minecraft 1.21.1, checked in its code or data.

| What you have seen | Why |
|---|---|
| **Skeletons run away from wolves, and a bone tames a wolf** | Wolves were the first thing the handlers bred, to pull down the walking dead. The bone was their reward. You have been giving the old order without knowing it |
| **The Warden is blind. It listens, and it sniffs** | It is the last pup of the hearing line. Every hound here is its cousin, and you killed one of the family to build your first gate |
| **Ravagers come only with raiders and live nowhere in the wild. Outposts have cages. A horn sounds before every wave, and outpost chests hold goat horns** | Some handlers were on Earth when the road closed. The ones who listened to the voice became illagers, and they kept the trade: cages, horns, and one ruined animal |
| **A goat horn makes a loud sound and does almost nothing else. Its kinds are called Seek, Call, Sing, Dream** | They are not songs. They are orders. On this world they work |
| **A monster spawner is a cage with something small turning inside it** | It is a breeding cage. The Observers cannot make anything, so the rot uses ours: cages the ancients left running, growing the wrong thing |
| **Hand a cow, a sheep or a pig the right food and it does what you want** | Everything on Earth that answers to a handful of food was taught to, a very long time ago, by the same people |
| **You can dig up a sniffer's egg in a drowned ruin, and there are no sniffers** | The gentlest animal that ever lived, with the best nose. The handlers took the nose and put it in something with teeth |
| **A name tag cannot be made, only found, and a monster with a name does not vanish when you walk away** | A thing with a name is kept. The handlers knew it. That is why Pip is still here |
| **A dog told to sit will sit there for ever** | See Pip |

### What really happened

1. The first people came here to hunt, and stayed to breed. The ones who did it were called **handlers**. Wolves, horses, cattle: their work.
2. When the rot began to walk the road, the Sealers needed guards that could not be lied to. They asked the handlers.
3. The first one had **every sense**, and a cat's eyes, so that it could see the Observers coming. A handler's child raised it by hand and
   called it Pip.
4. It opened its eyes, and it saw them. And they looked back through it. It killed people it loved.
5. The child held up a mirror. The thing inside Pip saw itself, and for a moment it let go. The grown-ups did not understand what they had seen.
   They put out Pip's eyes. The child never spoke again, and after that they called her **Tacita**, the silent one.
6. So nothing was given every sense again. **One breed, one sense**, so that there was only one thing to lie to. Hearing worked best. Years later
   Tacita took the last blind pup of that line to the blue world herself, and it became the Warden. *(If question 3 is a no, this beat says only that
   everything bred after Pip was blind.)*
7. When the road closed, the caged ones came back from the belt. The forge world had stopped answering, and the handlers went to find out
   why. Before they left they opened every cage, so nothing would starve. They told Pip to stay. They said they would be back.

### What the cages became

**One big cage.** Nobody broke them: every door was opened by hand, out of kindness. What walked out has bred ever since with nobody to say stop, and
what keeps it here is the fence. The teeth on the End's carving are not a mouth. **They are fence posts,** iron, taller than the forest, rusted red, all
the way round the world.

### What the Sealers left

There are no true words on this world, because the people here did not write; they whistled. The truth comes in pictures, as always, and for the
first time in **sound**, which the voice cannot rewrite because it was never written.

- **The pens.** A carving over each one shows its animal with one thing marked: an ear, a running figure, a drop, the open sky. It is a warning, and it is
  also how you survive that animal.
- **The open hand.** Over the gate of the Kennels: a bare hand held out and an animal licking it. Beside it, a hand with an eye on the back, and teeth.
- **The doorpost.** A child's height, cut into the wood year by year, and beside it Pip's. Pip's marks pass hers in the second year and go up out of
  reach. Nobody has to explain it.
- **The drawing.** Inside the house, low on a wall: a small figure holding a mirror up to a very big eye. It is signed with **one glyph**, the way a
  child signs who has only learned the first letter of her name. The glyph is this world's.
- **The horn tower.** Wind still moves through it, and what it plays is the last order the handlers gave.
- **The collar.** An iron ring with a name tag. When you are close enough to read it, the name on the boss bar changes.

**Two of these are keys to the ending, and neither changes anything we have built.** Tacita's true signature is `4 1 6 3 0 5 2`, and glyph 4 is
Planet 5's, so the child's one letter tells a sharp player where her name really starts. And the drawing is the child's drawing that
`the-ending-and-names.md` already wants for the Mirror ending. Here it would be a picture of the one time the mirror worked.

### What the voice lies about here

Signed Tacita, as always. Working titles.

| Tablet | What it says | What is true |
|---|---|---|
| **The Garden** | We kept gentle beasts here for our children. The destroyer gave them teeth | The teeth were the point |
| **The Open Hand** | Do not hide from them. Stand up straight and show them your mark. They will know their Heir | The mark is what they were bred to hunt. This is the first tablet that kills you for believing it |
| **The Teeth** | The spikes round this world are the destroyer's jaw | A fence, and every post has a maker's mark |
| **The Sickness** | They are in pain. End it. Leave none | They are the last living things that would stop you at the seal |
| **The Horns** | Never sound the horns. They call the destroyer | The horns are orders, and the voice has no way to answer a sound |
| **The Devourer** | It ate our children on the step of our own house. Cut the key from its neck | It is on the step because it was told to wait there |
| **The House** | I never set foot on this world | Her height is on the doorpost |

**Why would the voice get you killed?** Because you come back, and it knows that. It does not want you hiding. A player who hides leaves the animals alive.
A player who stands and dies ten times gets angry and kills them all.

**The crack.** The last tablet is the voice's worst mistake so far. It took her name from things that were written down, and nobody writes down a
child. So the player can learn a rule here that works on every world: *the voice only knows what somebody wrote.*

### The end of it

Pip's collar holds the key. You can get it two ways.

- **Kill it.** You get its heart, the key and the skill points. Behind the door you find the drawing. Too late, as on the Moon.
- **Let it go.** Work out what it is waiting for, stand at the door at dawn, and sound the horn called *Dream*. It lies down. You get the key and the
  same skill points, and later on, a pup in place of the heart.

It is a small copy of the choice at the seal: do what the voice says, or find out what is really there. After either one something else in time takes over
the hunting, so the next player can still win a heart. The boss bar says *The Devourer*, and no name ever replaces it.

### What Planet 6 is set up to be

Planet 6 is the forge world. The Moon's tablet already promises "a forge the size of a mountain range". Planet 5 gives it four reasons to matter, and
none of them is a lock (ADR-0018):

1. **The stamp.** Every post, cage and collar carries the same maker's mark: a mountain with smoke.
2. **The ship.** The last carving is the handlers leaving for that mountain, carrying empty leads. They did not come back.
3. **What came after Pip.** The Sealers had learned what happens when a guard can love somebody. The next ones would be **made, not born.** The forge is
   where they tried it, and that leads on to Planet 7's war machines.
4. **The hide.** It makes good armour here. What it could be needs that forge, as the CurseForge page says.

So you leave with one question: *the forge stopped answering. Who was working it?*

### What it needs from the story we already have

- **The war against the rot must have lasted about twenty years**, for Tacita to be a child here and the designer of the seal later. Nothing written says how
  long it lasted. `what-the-warden-keeps.md` calls the rot "faster than anyone could run", so one line there would need softening.
- `the-nether.md` calls this "a green world full of teeth: Planet 4". The number is old, and the green is explained in section 5.
- `the-end.md` says the Dragon is the only keeper made on the belt and the rest were bred here. That stands. Hearts were still forged in the Nether.

---

## 5. How it looks and sounds

- **A world nobody looks at.** Almost nothing here has eyes, so nothing here has a colour meant to be seen. Leaves are so dark a green that they
  read as black until a torch is close. Flowers are white. Trunks and grass tips are pale, the mist is grey, the posts are rust red. The only colours are the ones you
  bring: your torch, your blood, and the teal on your hand.
- **The land** is broken black forest, white clearings where the herds graze, and shallow rivers everywhere, so that you are rarely far from a way to lose a
  trail. The Mobs session asks for the same mix: a closed forest or an open plain would each kill half its animals.
- **Sound is the main art of this world**, more than on any other. Insects, herds, calls, the wind in the horn tower. No speech at all. *(For the Voices
  session: nobody on Planet 5 talks. There is one child's whistle.)*
- **From space** it is a black disc in a ring of rust-red spikes, matching the End's carving, dark all over its night side except for one lamp.
- **It leans in.** One evening after your fourth gate, Planet 5, which was always a dot in Earth's sky, is suddenly large and close. By morning it is a dot again, a
  little bigger. It has noticed the mark. *(From `wild-ideas.md`, number 78.)*

**The places**

| Place | How often | What it is for |
|---|---|---|
| **The Kennels** | one, at a fixed spot | Pens, horn tower, the yard with the gate ring, and the house. Pip sleeps on the step by day and is out hunting by night, so the safest time to rob the house is while it is looking for you |
| **The fence posts** | rare, seen from far away | Landmarks and shelter: stairs inside, a platform over the trees, a door too small for most of what is out there |
| **The fords** | common | A crossing, a bell on a post, a broken pen. Where trails end, and where you can make a noise on purpose |
| **The feeding ground** | uncommon | A clearing, a herd, and a cage with its door open |

---

## 6. What it reuses, and what is new

Read from the code on 2026-12-22. Sizes are the Mobs session's: S small, M one new idea, L large.

**Reused as it is, data only**

| From | What |
|---|---|
| The Moon | A dimension of our own (dimension, type, noise, biomes), the fixed-spot structure placement the Citadel uses, ruins from Python scripts |
| The Nether | The gate ring that finds its own ground, tablets and plinths, the carving blocks, "wear the planet's reward" as the better ward, loot that grows with the planet |
| The End | The arrival point field, the space look, an advancement and skill points for a new gate |
| All of them | The mark's fifth glyph, which the mark already has room for; health and damage by difficulty; the resource ledger; ships and air |
| Minecraft | The forest itself, for a first version: its own trees with this biome's leaf and grass colours. Boats, bells, horns, leads, name tags |

**New code**

| What | Size | Note |
|---|---|---|
| The Hunt | M | NeoForge already reports every noise in the game as one event, so nothing has to scan. It keeps a step and a short list of positions per player, never a `Player` or a `Level` (ADR-0007). Which worlds hunt should be data |
| The animals | M to L each | Our first ones. Owned by the Mobs session's proposed `ascension-creatures` module |
| Pip | L | A saved position that moves along your trail with a little arithmetic, and becomes a real animal only when it is near a player. No chunks kept loaded |
| "How many gates are lit", shared through `core` | S | `ascension-worlds` knows it today, but no other module can ask |
| How loud a ship lands | S | In `ascension-compat-sable`. It never reads a ship's speed today |
| Horn orders, the glove, hide armour | S to M | Hide armour goes through the item stats we have |
| The ring of spikes from space | S | A planet can have a glow or a belt today, not spikes |
| The tune, and leaning in | S each | Five remembered notes. A sky body that can change size |
| The pup | L | Last, and only if the rest is good |

**Not reused:** the Nether's hazard. It can only ask what you are *wearing*, so the Hunt is a new thing beside it and not an extra field in it.

**The keeper hide's name** needs a thought: "keeper" is a word the quest book is not allowed to say. *Hound hide* would do.

### The design fields every planet must fill (`planets.md`)

| Field | Planet 5, The Hunt |
|---|---|
| Orbit purpose | Choose how you come down: fast and loud, or slow and unheard |
| Surface survival mechanic | Do not be followed |
| Movement | Rivers and boats: water holds no trail |
| Unique resource | Keeper hide, taken and never mined |
| Core structure | The Kennels |
| Boss or conquest condition | Pip: kill it, or let it go |
| Permanent travel improvement | The lit gate, 50,000 blocks saved. Later the pup, which warns you on every world |

---

## 7. What to build first, and what could go wrong

1. **Prove the Hunt is fun, before any art.** A flat dev world, one river, one animal standing in for all of them (a wolf will do), the four steps and the
   sounds. One evening of play answers the only question that matters: is being followed exciting, or annoying?
2. **The land,** with Minecraft's own trees recoloured, the posts, the Kennels, the gate, the ship's way in and out.
3. **The first two animals** (the hearing hound and the herd it hunts), then Pip.
4. **Tablets, carvings, the house,** once the story is agreed.
5. **Hide armour, the glove, the horns.** Then letting Pip go. Then the pup.

If Pip is late, Cataclysm's *Ancient Remnant* can stand in while we test. It is in the pack, and today it appears nowhere because we hold its pyramid back.

**What could go wrong**

- **Hiding is dull if it is slow.** The answer is that you can always outrun a mistake by reaching water. If the first test does not show that, change the
  pitch, not the numbers.
- **It is a long way out.** At 60 blocks a second Earth to Planet 5 is 14 minutes, and two tanks plus your lungs last a little over 10. A faster ship does
  it in under 7, a ship that holds air does it at any speed, and from the End it is shorter. That is distance as physics, which ADR-0018 allows, but **a
  ship holding air has still not been seen in a client**, and this world leans on it more than any before.
- **Strong players will not be frightened by health.** The Mobs session measured it: a legendary kills a medium animal in one to three seconds. So the fear has to come
  from being found, and from Pip.
- **Six people make a lot of noise.** A full party may live at the last step. That needs its own test on a server.

## 8. Not settled here

- Numbers: how far, how long, how many. They come from the first test.
- Where the boss sits on the balance ladder. Above the Dragon's 4,550 health, set with `tools/time-to-kill.py`.
- What finishes hide armour at Planet 6, and which build path wants Pip's heart.
- Whether the pup is one for the team or one for each player.
- What happens to a factory built here. Machines are loud, so it would be found, and that could be a very good night or a very bad one.
