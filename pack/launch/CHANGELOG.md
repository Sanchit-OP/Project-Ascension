# Changelog

## 1.1.0

What the first evening of play asked for. **Your 1.0 world goes on**: make a backup, then update the server and every player together.

### Enchantments: eighteen new ones

All come from the enchanting table (the two for shields only as books), from villagers and in chests.
- **Weapons:** **Frostbite** freezes what you hit, and the next blow shatters it. **Blood Price** hits harder and takes some of your own health. **Spellburst**, also for bows, lets every third hit burst into magic.
- **Bows and crossbows:** **Ricochet** arrows jump to the next monster. **Gravity Shot** drags monsters to where the arrow lands.
- **Shields:** **Mirror** sends arrows back where you look. **Shield Rush** carries you forward, through them.
- **Armour:** **Spellwoven** gives Magic Power in place of Vitality's health. **Gilded** counts as gold for piglins and against the Nether's rot. **Shared Burden** takes part of what hits your friends.
- **Helmet, leggings, boots:** **Hunter's Sight** shows monsters through walls while you sneak and stand still. **Hidden Seams** sews up to 27 more slots into your leggings (**,** opens them). **Meteor Boots** turn a fall into a blow. **Ember Walk**
  lets you cross lava.
- **Tools:** **Forge Touch** smelts what you mine. **Tunneler** digs 3 by 3. **Grapple** turns a fishing rod into a hook that pulls you to where it bites, up to 32 blocks away: throw, wait for the click, reel in.
- And **Lessons of the Fallen**, for weapons: monsters' ordinary drops become experience. Gear, rare things and what bosses drop still fall.

### Magic starts on Earth

Until now nothing gave Magic Power before your first legendary, so Arcane Edge and Aether Tip never grew. **Spellwoven** on four pieces of armour gives 24 of it, and Arcane Edge, Aether Tip, Spellburst and Frostbite all grow with it. The price is
Vitality's 60 health.

### Repaired and better

- **More frames at a busy base with shaders on:** about 60% more where we measured (from 74 to 118 a second), with the same picture. Create's machines draw fast again under a shader pack (the mod **Colorwheel** is in the pack for it), the far land
  loads beside the drawing and not in its way, and shadows are drawn sixty times a second, which is enough.
- **The backpack's Lantern Upgrade gives light.** It needed a mod that was missing, **LambDynamicLights**, which is in the pack now. A torch in your hand lights your way too.
- **No enchanted book is wasted in the Enchantment Library.** Every copy counts: two of one level make the next one up, and so do four of the level below. A thin line under the name shows how far it is. Once an enchantment is at its
  highest level, further books of it become experience in the library, and you get the blank book back. (A book the library itself wrote does not count as a copy.)
- **The Enchantment Library keeps experience, for everybody who uses it.** Type how many levels at the top of its page (empty is all), then **Put in** or **Take out**; the buttons say first where you will stand. It is kept as experience and not as
  levels, so ten levels put in at level 40 are worth far more than ten levels at 5. It goes with the block when you move it.
- **Far land no longer lies over the ground in front of you.** With shaders on, brown shapes and caves could show through the ground until the shaders were loaded again. It happened when the window changed while a world was loading.
- **Fortune works on titanium and lunar helium** as it does on iron.
- **The storage pumps that could not be made** no longer show in the recipe list. They need a mod we do not have.
- **Seven legendary items have new sounds.**
- **Essential is out of the pack**, and its buttons are gone from the title and pause screens. You play on a server: put its address under **Multiplayer**.
- For operators: `/ascension ultimate fill` fills your ultimate.

## 1.0.0

The first version that is no beta: Earth, the Moon, the Nether and the End, from the first night to the Ender Dragon. Minecraft 1.21.1, NeoForge 21.1.249. **Start a new world for it.** Worlds from the betas were
not tried and are not promised to work. Update the server and every player together.

### Fighting

**Ultimates.** One great move for each rune path, drawn with the weapon in your hand. It opens at your team's fifth milestone; a ring beside the hotbar fills while you fight, and **G** lets it go.
- **Last Word** (Vanguard): your weapon, ten blocks long and still glowing from the forge, falls on the target.
- **Nobody Saw** (Reaver): you are gone, five cuts nobody feels, and then all five open at once.
- **Falling Sky** (Aetherwright): the sky over them cracks like glass, and you pull the pieces down.
- **Hold Here** (Bulwark): a wall of shields stands up round you and your friends, and then falls outward.

Each does one number that grows with what you wear; the card of each path on the rune page says how much it is right now. A boss takes it as true damage: neither Armor nor Magic Resist counts. It rests for five minutes, and it never hurts your team.

**Finishers.** A crack of light on a monster says that your next blow would kill it. **Sneak and right-click it** for an ending of its own: one for swords, one each for axes, the mace, bows and crossbows, spears and the trident, and
Endless Hunger, and one from afar for magic. It heals you a little and helps your ultimate. Bosses and players are never finished this way. Your character really moves in all of it, and others see it.

**Magic is a way to play.** A new stat, **Magic Power**, feeds every magic effect. Ragefang, Darken Blade, Heartwood of Pallas, Zonia's Hourglass and Wizard's Agony carry it, and Ragefang's own blow is magic now. The skill tree's north arm gives it
too.

**Runes.** A page has a new slot, the **World slot**, open from the start: Vein Breaker, Scholar or Cloudstep, without giving up a fighting rune. Three runes are new:
- **Not Yet** (Vanguard): a third of every blow waits and is taken bit by bit; every full hit you land strikes off part of it.
- **Slow Burn** (Aetherwright): what you hit burns away slowly, and your magic grows the longer you fight. One burn on an enemy at a time, whoever set it.
- **Heavy Sky** (a small one): enemies your magic hits are slowed.

Starfall and Arc have a new look, and several other runes changed; the page in the game has the numbers.

**Bosses hit harder, and so do the later worlds.** Until now a full set of gear could stand still in front of the Wither or the Dragon and take almost forty hits. Now it is about eight of the Wither's, six of the
Dragon's, seven of Ignis's. The Warden and the Netherite Monstrosity hit as before. One hit of any later boss takes at most 60% of your health on Normal (40% on Easy, 80% on Hard). Ordinary monsters hit 25% harder on the Moon,
50% in the Nether and 170% in the End; Earth is as it was, and the Piglin Brute too. **Too much or too little? Two numbers on the server change it at once**, without a restart: `bossDamage` and `mobDamage` in
`config/ascension_combat-mobs-server.toml`. **Tried on a server with stand-in players, not yet with real ones.**

**Bosses keep the health they should have.** In the betas a boss lost most of it when its area unloaded or the server restarted (the Ender Dragon had 200 of 4,550 left), and one that stood in its own structure from the
start never had it (Ignis had 450 of 3,380). **So most bosses are far tougher than any beta showed.** Proved on a server.

**Better weapons count against every boss.** Cataclysm's bosses could only be dealt a fixed amount of damage each second, whatever you held; Ignis, the Ender Guardian and the Netherite Monstrosity were the ones you met. That limit is off.

**Arrows always count on a boss.** An arrow that struck within half a second of anybody's hit did next to nothing, so an archer beside a friend with a fast sword was wasted. Now a player's arrow, bolt or thrown trident does its whole damage to a boss. **And from any distance:** Cataclysm's bosses took less from anybody further away than 8 to 38 blocks, and nothing from half as far again; that is off, for magic and everything else too. Only the Ender Guardian's helmet and the Wither below half its health still turn arrows aside.

**A real dash.** Galeforce and Rocketbelt move you through the air instead of putting you somewhere else.

**Two repairs.** Whoever died while Guardian's Wing or Zonia's Hourglass held them (in the void, say) could not move after coming back until they joined again. And the time left on a bow's ability no longer stays on the screen after a death or in
another world.

### What you see and hear

- **Play together without a server.** The mod Essential is in the pack: **Host** on the title screen lets friends into your own world, as long as your game is open. It asks for its terms first, runs over its makers' servers and needs official accounts. Joining a server works as before.
- **A new HUD**, drawn sharp for the size of your screen, in two looks: forged steel, or thin and clean (Mods, Ascension HUD, Config). New on it: your horse's health, the rest of your worn items' abilities, the ring of your ultimate,
  and the name of the world you look at in space. It costs half the time of the old one.
- **The dash and Cataclysm's chestplate ability no longer open the minimap.** On a fresh install Xaero's *enlarge minimap* is on **=** now (it shared **Z**), its settings on **\\** (they shared **Y**), and the backpack's
  *cycle tool* on the key left of **1**. Keys you have saved are left as they are: change those three yourself in Options, Controls, Key Binds. An ability without a key says "no key" on its ring, instead of a question mark.
- **B opens your backpack and nothing else.** On a fresh install a new waypoint is on **I**, Tom's storage terminal on **P**, and the picture of every key on **F6**. They all shared **B** before, and still do for you if you have played a beta.
- **F1 hides the hotbar too.** The new HUD had left it on the screen.
- **The skill tree writes out the name of every boss** in its list of where your points came from.
- **Our own shaders**, *Ascension Shaders* in Video Settings > Shader Packs. They know the Moon, space and the Nether, and in our eight test places they were 1.1 to 3.3 times as fast as Complementary. Five looks in their settings; *Film* is the one you
  get. **Off until you pick them**, like the others.
- **Our own start:** the first window, the loading screen, the title, the list of worlds and the pause menu are ours now: a sunrise over the planet you left off on. Every button the game had is still there.
- **The rune, skill and stat pages and the Enchantment Library** are drawn anew, with letters one can read.
- **The legendary weapons are drawn anew**, smooth and with real light on them. Darken Blade is a new sword altogether. Some have sounds of their own; more follow in the next update. A dropped legendary glows softly where it lies instead of sending a beam into the sky.
- **Space** is calmer: fewer stars, sharper worlds, each with its name. It also costs less.
- **New rocks and metals:** the Moon's stone, titanium, helium, the tablets.

### Ships

- **The Gravity Sensor**, a new block: it passes a redstone signal on in the measure of the world's gravity, all of it on Earth, a little on the Moon, none in space. One lever for your lift thrusters then works under every sky. Right-click changes
  how it works. An optional quest on the Wings page explains it.
- **The Moon pulls ships gently now**, with a fifth of Earth's pull. Before, a ship fell there as hard as at home.
- **The starter ship** has two Gravity Sensors in it. It flew to the Moon and home on a server, with a stand-in at the levers.
- **You stay seated** when a ship changes worlds, also in a seat on a turning part, and also when you log out in the seat and come back.
- **Whoever logs out aboard a ship in space logs in aboard it**, wherever the others have flown it meanwhile. If the ship is gone, you wake at your bed. In the betas you woke on Earth.
- **Ships fly smoother on your screen**, and the thrusters' flames stay on the thrusters.

### Underneath

- **Changing worlds with a ship near you no longer fills the memory.** The game kept every world you had left past a ship. (With Distant Horizons on a server it still keeps them: see the known issues.)
- **One map instead of two.** FTB Chunks is gone; Xaero's maps stay, on **M**. Two things went with it: nothing protects a base from other players any more, and only an operator can keep a machine running with nobody near
  (the game's own `/forceload`). The map shows the players near you, not your whole party at any distance.

**A server keeps a journal.** A dedicated server writes one small compressed file for each session of play into `logs/ascension-journal`: how fast it ran and what the slow moments were busy with, each error once, how everybody's
connection held up, bosses, deaths and crossings. It is there so that what went wrong can be found afterwards. **Anybody can mark a moment with `/journal note it lagged here`.** The files hold player names and places, and never an IP address, a
password or chat; they stay on the host's disk and nothing is sent anywhere. `enabled = false` in `config/ascension_journal-common.toml` turns it off. **Seen on a server with two stand-in players, not yet with real ones.**

## 0.1.0-beta.2 (2026-12-15)

The second beta, the same day's work after beta.1 went out: the starter ship and the pilot's chart that were held back, a pilot who stays in their seat across a crossing, and the Cloudstep jump fixed
and made higher. Minecraft 1.21.1, NeoForge 21.1.249. **A beta.1 world loads as it is** (back it up first). Beta.1 and beta.2 speak the same network protocol, but update the server and every player together
anyway: Cloudstep's fix is on each player's own game and its heights are on the server, so a mixed pair gives odd jumps.

**A starter ship.** The Wings page has a new optional quest, **The starter ship** (after a thruster, a gyroscope and a portable engine). Claim it and a Create schematic of a ship drawn for the pack goes in your
inventory: hold it to see the ship drawn in the world, or load it into a Schematicannon (with a Super Glue, which holds the ship as one). It is built from parts the book teaches (17 real kerosene thrusters, no creative blocks).
Fill the thrusters with kerosene and the portable engine with coal, pull the Physics Assembler's lever, and it lifts on its first lever. **Flown on a server with a stand-in pilot** (level, into space, 39 blocks a second in the air
on its main engines), and then **flown by a person in a game from Earth into space, sitting in a seat, with the controls and the crossing working.** Not yet seen: setting it down on the Moon, the two nose-jet levers for steering, a Schematicannon printing it,
the quest reward claimed in the real book, and the hologram.

**A chart in the corner while you are in space.** Top right, a small radar: you at the centre, the way you are looking at the top, a dot for each world in its colour, the nearest world's name and how many blocks
you have left to reach the line where your ship comes down to it, and an N for north. It zooms in as you near a world. It shows only in space; hide it with `hiddenElements` in `ascension_hud-client.toml`
(the id is `ascension_worlds:space_chart`).

**A pilot stays in their seat across a crossing.** A ship that crosses between a planet and space used to stand a seated player up (the seat went with the ship, the player arrived on their feet).
Now a player sitting in a Create seat is sat down in the same seat again when they arrive, so the controls stay in reach. Checked on a server with a stand-in pilot (to space and on to the Moon), and
**seen with a person in a game going from Earth into space** (the Moon leg has not been flown by a person).

**Cloudstep's extra jump works, and the rune jumps higher.** In beta.1 the extra jump was spent by the jump from the ground (the cloud and the sound came with the first jump, and the press in the air did nothing).
Now it comes in the air. And with the rune on your page your jump clears **two blocks** (a plain jump clears one), the extra jump in the air rises **three blocks more**, and falls hurt from three blocks further up, so the jumps themselves never cost health.
**Checked on a server and in unit tests; the fixed jump and its new heights have not been felt in a game yet.**

## 0.1.0-beta.1 (2026-12-15)

The first beta. It is alpha.3 with what the alpha.3 test found fixed (ships lost at the edge of space, mobs too easy, an inventory-sorting mod that was in the way), a new Aetherwright rune, and
the first music. Minecraft 1.21.1, NeoForge 21.1.249. **An alpha.3 world loads as it is** (back it up first). **Alpha.3 and the beta cannot share a server**: the network protocol changed
(Cloudstep sends one new packet), so update the server and every player together.

**Music.** Ten original pieces, quiet and sparse like the game's own, made with Suno from our own prompts (the soundtrack is its own mod, `ascension-soundtrack`, and never touches the server).
The title screen has a theme of its own. Earth has *First Light* by day and *Lantern* at night, with the game's own music still playing between them and underground; space has *Between Worlds* and
*Range and Air*; the Moon has *Mare* and *Highlands*; the Nether has *Under the Rot*, beside its own music. A Warden starting to hunt you brings *Vibration*, and the Ender Dragon's fight brings
*Wings Over the Belt*. Each stops when the thing it was for does. **Checked in a client: 27 of 31 checks** (the title, Earth by day and night, the Nether, the Warden and the Dragon, vanilla's own
music kept where it should be); **space and the Moon were not seen in a game**. The End has no track of its own yet. To turn it off, set the game's
Music slider to zero, or hide the mod.

**Mobs are tougher on Normal** (the alpha.3 test: "mobs feel too easy"). Normal used to leave every mob as vanilla made it. Now a zombie, skeleton or creeper has 25% more health and hits
10% harder, a swarm mob (silverfish, endermite, vex) 15% more health, blazes, endermen, vindicators and the like 30% more health and 10% harder, and ravagers and iron golems 35% more health and 10% harder.
Hard was raised to stay above it, Easy is as it was, and the bosses did not change. These are first numbers; tell us if it is still too easy, or too much.

**A new Aetherwright rune, Cloudstep, takes Clarity's place.** Press jump once more in the air for one extra jump each time you leave the ground. Land from it and you get +20% move speed fading
over two seconds and +10% on all the damage you deal for those two seconds, then ten seconds before the next burst (jumping over and over earns it once). It does nothing while you wear an Elytra or
Icarus wings or hold a glider. A page that had Clarity on it loses it and keeps the rest.

**Taken out**
- **Inventory Profiles Next is gone**, with libIPN and Kotlin for Forge, which only it used: the inventory and chest sorting, the auto refill of the hotbar and its purple arrows. Nothing replaces it.
  If you are updating a world on alpha.3, delete `inventoryprofilesnext` and `libipn` from the `config` folder; they are harmless but unused.

**Ships**
- **A ship that crosses between a planet and space is no longer lost when it is big or fast.** Sable (the physics under Create Aeronautics) keeps a ship in the world only while every chunk under
  it is loaded and ticking, and alpha.3 carried a ship across with one chunk ready on the far side: a ship longer than a chunk, or quick enough to leave that chunk, was put away by Sable
  at once and its crew was left standing on nothing. A ship over the line now waits, for a few seconds at most (the action bar says "Preparing the crossing"), while the chunks it will
  need on the other side are made ready, then crosses, and those chunks stay loaded for thirty seconds after it arrives.
- **Every crossing leaves a copy of the ship on disk**, for an operator: `/ascension sable ledger` lists the ships kept and `/ascension sable restore <ship id>` puts one back where it left.
- **A ship is slowed to 32 blocks a second as it crosses** (the crew's own chunks cannot keep up with more over ground never generated); its engines take it back up to speed on the far side.
- **The ship crosses first and you follow it half a second later**, onto its deck. You hang in the old sky for that moment (slow falling holds you up), and the action bar says "The ship is across. You follow in a moment." It looks slower and it fails less.

## 0.1.0-alpha.3 (2026-10-25)

What changed after friends tested alpha.2: the ships were too hard to fly, so this alpha adds the parts that make a ship steerable and a rocket fuel to burn, recuts the quest book into
projects, and fixes what the test found. Minecraft 1.21.1, NeoForge 21.1.249. **An alpha.2 world still loads, but read "Updating from alpha.2" in the known issues first**: backpacks and gliders
from alpha.2 are gone from the pack, and what is inside a backpack is lost.

**Fixes from the alpha.2 test**
- **The server pack has no whitelist** any more (it blocked friends from joining). Names are still checked with Mojang.
- **Distant Horizons no longer asks for an update on the main menu.** The pack is updated as a whole.
- **Brass can be crafted by hand**: 3 copper ingots and 3 zinc ingots make 2 brass, no Nether needed. Create's heated mixer is still far cheaper.
- **Air machines can be broken and picked up.** The Air Dispenser, Air Compressor, Oxygen Emitter and Refill Station needed a tool but no tool
  could mine them, so they broke almost never and dropped nothing. A pickaxe now works and they drop themselves; Create's wrench lifts the
  Air Dispenser (sneak and use).
- **Aeronautics' Aviator's Goggles go in the Curios head slot** and count as goggles there (they are not drawn on your head while in the slot).
- **The Heavy Core (the mace's head) drops more often** from the Trial Chambers' ominous vaults: about 12% a vault instead of 7.5%.
- **A shut door or trapdoor seals a room** (wooden, iron, copper, Create's glass and sliding doors). Opening one lets the air out and shutting it
  holds the air again, at once. **Slabs and glass panes hold air too**, and so does the hot air balloon's adjustable burner; stairs, iron bars and fences do not.
  A datapack can add blocks to `ascension_atmosphere:airtight`.

**Ships and flight** (the alpha.2 test: nobody reached the Moon, "the controls were too hard")
- **Create: Aeroworks** is in: a **gyroscope** that keeps a ship level, a **joystick**, and a **control stand** that takes lever, joystick, wheel, yoke and
  throttle modules. **Create Propulsion** replaces Create Simulated Thrusters: a solid fuel thruster that burns coal, wood or raw helium, a liquid
  thruster, an ion thruster that runs on power. **Create: Petrochem** puts crude oil in the ground of Earth (desert, swamp, jungle, deep ocean) with a pumpjack, an electrolyzer and a distillation tower; its kerosene, diesel, gasoline, LPG and fuel oil are the liquid Thruster's fuels (gasoline gives the most push from a barrel, kerosene the most per tank). **Create Crafts & Additions** (with its Sable addon, so wires work on a ship) gives a ship stored electricity.
  The flight quest page teaches them in that order.
- **Brass can be crafted by hand**, which the new thruster needs.
- **Oil and the first ship no longer need the Nether.** Petrochem's refinery needs heat and tin, and each used to come from the Nether. The book's **Brass page gives you three Blaze Burners**
  (one for the basin, two under the tower's base; a burner mined with a pickaxe comes back whole, so move it rather than lose it) and an Earth recipe makes a **tin nugget** (two zinc nuggets and an iron nugget).
  No burner is made on Earth, and the Nether still makes more. (Quartz for the electron tube needs no recipe: Create makes it by crushing diorite or washing crushed raw gold or soul sand.)

**The quest book is nine projects.** Like a roadmap, each is a page with a blueprint behind it and a finale: First Light, Spin, Brass, Current, Crude, Wings, Breath, Skyline and The Moon. Crude (oil) comes before Wings (the first ship).
The old Create and Aeronautics teaching pages are folded into them (16 pages, 185 quests); anything you had finished stays finished. **Finishing a project pays a skill point to your whole team** (Spin, Brass, Crude, Wings, Breath
and Skyline), and six places stopped paying a point so the total is still 41: an Ancient City, Trial Chambers, a Woodland Mansion, an Ocean Monument, a Nether Fortress and a Bastion (they still tick in your advancements).

**Finding things**
- **A cartographer sells a map to the nearest Ancient City** (Earth's Overworld; 14 emeralds and a compass, six uses). A cartographer offers it from apprentice level up and never twice; the first time the game
  works out where the city is it may pause for a few seconds, as it does for vanilla's explorer maps. The Earth gate's key needs sculk from the city, and the city is under the deep dark, which is hard to find without this.
- **The Planets chart shows a world once you have landed there**, even if you skipped steps of the book before it. Before, a world stayed a bare ring until the step that pointed the way had been completed.

**Quality of life**
- **Paragliders** replaces Gliders: a glider you hold, not wear, with no durability. Its Spirit Orbs, Heart Containers, Stamina Vessels and statues are off.
- **Complementary Shaders (Reimagined and Unbound), each also as an Euphoria Patches version**, come with the pack and are **off** until you pick one in Video Settings > Shader Packs: four packs in the
  list. The two Euphoria ones are built on your computer the first time the game starts, by the Euphoria Patcher mod (a few seconds). Clouds are turned off in all four, so there are none in space.
  Seen once in a test world (Earth, the Moon and the asteroid belt); planets' edges and ships under shaders have not been looked at yet: if one looks wrong, turn shaders off.
- **Traveler's Backpack** replaces Sophisticated Backpacks, and has a sleeping bag in it. **Inventory Profiles Next** sorts your inventory and chests.
  **Xaero's Minimap and World Map** are in. **Farmer's Delight** adds food.

**Combat**
- **Cataclysm's gear was rebalanced.** Ignitium, Cursium and the Monstrous Helm are smithed from a netherite piece, and several came out worse than the
  piece they used up: each is now at least that netherite piece in Armor, Magic Resist and Health (a full Ignitium set is 84 / 60 / 40, Cursium 76 / 53 / 42,
  netherite 69 / 49 / 40). Its boss weapons hit harder, about as hard as a rare trident, and still well under any legendary. Three more of their
  abilities (Ceraunus' waves, Tidal Claws' tentacle, the Ancient Spear's sandstorm) now deal magic damage.
- **Bows and crossbows add damage:** the bow +5 Attack Damage and the crossbow +4, so an arrow is the size of a sword hit. Hitting with a bow in your hand is slow
  now, which closes a way round the swords.
- **One key for each ability.** The single "activate armor ability" key fired every worn active at once. There are four, one for each place: **Z** the legs
  (Rocketbelt), **X** the chest (Gargoyle Stoneplate), **mouse button 4** the off hand and relic slot (Zonia's Hourglass), **mouse button 5** the item in
  your hand (Galeforce). Rebind them in Controls; an item's tooltip says which it uses. The old key is gone, and an old install picks up the four new ones
  with these defaults.

**Maps and keys**
- **M opens Xaero's World Map and nothing else.** FTB Chunks' own map key is unbound and its minimap is off (it stays for claims; bind **Claim Manager** in Controls to claim a chunk).
- A small purple arrow on each hotbar slot is Inventory Profiles Next's Auto Refill marker; switch it off in its config if you do not want it (known issues).

**Notes for the release**
- The network protocol changed (the ability keys), so an alpha.2 client cannot join an alpha.3 server, and the reverse. Update both together.
- Nothing in this alpha has been played in a client beyond a minute's start-up. Known issues says what is unseen.

## 0.1.0-alpha.2

The player was far too weak against the bosses, so this alpha is mostly about power, and about the gear and screens that make a character.
Minecraft 1.21.1, NeoForge 21.1.249. **A world made on alpha.1 still loads** (a saved rune page that held Silent Step or Cat's Eye is moved to the
keystone that replaced it), but the numbers below apply to it at once.

**Combat and power**
- **The 11 legendary weapons are stronger**, in base damage and in what their abilities scale with: a weapon kills the standard boss in about
  two thirds of the old time and the Wither in about half. The flat-damage weapons (Darius's Axe, Wraithblade, Mortal Reminder, Endless Hunger)
  rose furthest. Both dual-wield weapons (Ragefang, Endless Hunger) were checked as a pair.
- **The skill tree gives a lot more.** A small node is now +1 Attack Damage (it was +0.25), +3 Health (was +1), +5 Armor (was +4) and +3 Lethality (was +2), and the notables and capstones were raised too.
- **Enchantments are bigger, and the legendary items can be enchanted** (they could not). Sharpness and Power +1.5 Attack Damage a level, Smite and
  Bane +1 Attack Damage a level on top of their bonus, Sweeping Edge adds magic damage to every extra target, Collector's Pants add a real Looting level.
- **Three magic enchantments:** Arcane Edge (melee), Aether Tip (bows) and Spellpiercing, so magic damage has sources beyond a few items. Keen Edge goes with
  Sharpness; an item takes at most 6 enchantments (7 on a legendary); the enchanting table can add more; a new **Enchantment Library** block stores books.
- **The runes were audited and reworked.** Flat numbers became percentages of your stats. Ambush is a primed strike that grows with Lethality; Momentum
  heals from damage before Armor; Arc stays charged until the fight ends and throws four strikes a hit; Starfall is far bigger; Vein Breaker takes whole
  veins; **Predator** (Lethality is damage) replaced Silent Step and **Overheal** (healing becomes a shield) replaced Cat's Eye. Growing runes cap at 20.
- A fix: strikes that landed just after a sword hit (stars, lightning, shockwaves) were mostly swallowed by the game's invulnerability frames.

**Loot**
- **Every chest on the Moon, the Nether and the End now pays out.** Wheat, seeds, bones and rotten flesh are taken out of them, and each gets a
  bonus that grows with the planet: raw titanium and helium, diamonds, experience bottles, netherite, enchanted gear and books, our five
  enchantment books, and the build paths' components (the epics are rare finds). The Ender Golem's arena on the Moon is the example.
  It works for every chest from every mod, and with Lootr each player gets their own. Earth's chests only lose their seeds and rotten flesh; mob drops and boss drops are as they were.

**Slots and quality of life**
- **Curios slots:** one for an oxygen tank (a worn tank is an open source, no valve) and one for Zonia's Hourglass or Sterak's Harness, which no
  longer need the off hand. Cataclysm's six accessory slots were removed.
- **Also in the pack:** FallingTree (a tree comes down in one go), Gliders, Double Doors (with Collective) and GraveStone Mod.
- **No clouds, anywhere.** The Moon, space and the End were getting Distant Horizons' clouds; the pack now turns clouds off in every world,
  the game's own and Distant Horizons'.
- **The Moon's dust storms obey the `doWeatherCycle` game rule:** `/gamerule doWeatherCycle false` ends a storm and stops new ones.
- **ImmediatelyFast was removed:** it is the likeliest cause of the level ring and hunger badge vanishing from the HUD. If they still vanish, tell us.

**The quest book** has a new page, **Runes and Skill Points**, a guide to the two screens (K and R): where the 41 points come from and what everything does.
Fourteen pages in all. The Create fan quest now also hands you a block of soul sand, so you can light soul fire and try haunting.

**Updating:** a world made on alpha.1 needs no wipe. Back it up, then update the pack (or, on a server, delete the old `mods` folder contents and
upload the new ones; `SERVER-README.md` in the server zip has the steps).

## 0.1.0-alpha.1

The first alpha. Minecraft 1.21.1, NeoForge 21.1.249.

- Earth, the Moon, the Nether (Planet 3, opened to the sky) and the End (Planet 4, an asteroid belt with the Ender Dragon and the
  Elytra), reached by Create Aeronautics ship, lit by gates.
- The atmosphere: air as a fluid, the Air Compressor and Air Dispenser, tanks (helium tanks hold twice), sealed rooms.
- 26 legendary items with stats, build paths and boss hearts; 45 runes; a 56-node growth web; physical and magic damage; six
  rebalanced bosses and the Dragon.
- The quest book: thirteen pages, including the Planets chart with a "you are here" marker.
- Teams, a map that shows your team, per-player loot, storage and backpacks, and waystones inside a world.
- Not in this alpha: shader packs (see KNOWN_ISSUES.md), Curios slots, planets past the End.
