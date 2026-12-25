# Project Ascension: the text for the CurseForge page

Paste the summary into the project's summary box (it takes about 200 characters) and everything under "Description" into the
description. The page's editor is rich text, so paste `curseforge-description.html` rather than this file: open it in a browser,
select all, copy, paste into the editor. Upload the logo (a picture under 100 KB, kept outside this repository) as the project's logo. Keep this file as the source: change it here,
then regenerate the HTML (`python tools/pack-description-to-html.py`) and paste again.

## Summary

Build an ancient gate, fly a Create airship to the Moon, the Nether and the End, and beat the Ender Dragon. A handmade survival campaign on mods we wrote ourselves.

## Description

# Project Ascension

**Space is not fast travel. It is something you build your way into.**

You start on a primitive Earth with a stripped-down Overworld, no Nether portal and no End portal. You end up flying a ship of your own
building past the sky, breathing from tanks you filled yourself, landing on worlds that want you gone, and waking an ancient network of
gates that someone built long before you. Project Ascension is a handcrafted campaign, built on mods we wrote ourselves and a carefully
chosen set of other people's, for solo play or a small team.

> **This is version 1.0.** The road from a bare Earth to the Ender Dragon is complete. Much of it has been checked by machine more than by people, so read "Known issues" before you start, and please tell us what you find.

## The idea

- **Space is progression, not a menu.** You never click a portal to leave Earth. You build a ship, and the ship takes you.
- **Every world is its own problem.** One has no air, one rots you slowly, one is a field of floating stone with a dragon in it.
- **Nothing is required.** Go where you like and in any order. Worlds reward you; they never lock the next one.
- **Bosses open doors.** Beat a world's boss and you can light its gate, for good.
- **Co-op first, solo works.** A team shares its progress and its fast travel, and cannot hurt each other.

## The road (what you can play today)

- **Earth.** Survive, build, and learn the book (press **J**). A cartographer villager can sell you a map to the nearest Ancient City. Vanilla's Nether and End portals are dead: those worlds are planets now.
- **Ships.** A Create Aeronautics airship that climbs past the top of the sky is carried into space with its crew. A ship that reaches
  a planet in space comes down onto it. Rockets are ships too: Create Propulsion's thrusters, burning helium or refined oil. Crude oil is in the ground of Earth's deserts,
  swamps, jungles and deep oceans (Create: Petrochem), and the Create: Aeroworks gyroscope and control stand keep a ship level and steerable. A ship that crosses between a planet and
  space waits for the far side to load, then crosses with its whole deck: the ship first, and everyone aboard half a second after, and a pilot sitting in a Create seat is sat down in it again on the far side.
  An optional quest on the Wings page, **The starter ship**, hands you a Create blueprint of a ship drawn for the pack (17 real kerosene thrusters, nothing creative): fill the thrusters and the engine, pull the Physics Assembler's lever, and fly it.
  Our own **Gravity Sensor** passes a lever's signal on in the measure of each world's gravity, so one lever lifts you under every sky.
  While you are in space a small **chart** in the corner shows each world as a dot and how far you are from the line where your ship comes down to it.
- **The Moon.** A pale world with no air and its own dust storms. A buried archive of tablets, and a boss at the end of a citadel.
- **The Nether.** The real Nether with its roof taken off, open to the sky and reached by ship. Something in the air harms you: wear
  gold. Fortresses, blaze spawners and netherite are all where you left them.
- **The End.** An asteroid belt: a flat ring of tumbling rock you can see from space, ruins on its islands, the Ender Dragon, and the
  Elytra waiting on the outer islands. Fall out of the bottom and you drift back into space.
- **Gates.** Build the Earth gate by hand and wake it with a key made from the Deep Dark's materials. Beat a world's boss and you can
  light its gate: instant travel between lit gates, for good.

## Breathing in the void

Air is a resource you make, carry and spend.

- **Lungs and tanks.** You hold your breath for 20 seconds; oxygen tanks come after. Open a tank's valve (a short pressurise delay),
  and only an open tank feeds you.
- **Helium tanks** hold twice as much. Your lungs and two tanks last about 620 seconds; two helium tanks last about 1,220.
- **Make your own.** An **Air Compressor**, powered by Create, turns power into liquid air and fills your tanks. An **Air Dispenser**
  takes air from pipes and keeps a sealed room breathable. Build a base, a ship cabin or an airlock and live in it.
- **Water counts too.** Under water you are on the same clock: your lungs, then your tanks.

## Fighting

- **Twenty-six legendary items**, each with a build path across worlds: components from many places, and for the strongest, a boss's
  heart. They have tooltips, abilities, sound and a light beam when dropped. Four keys use them, one for each place an active sits: **Z** the legs, **X** the chest,
  **mouse 4** the off hand and relic slot, **mouse 5** the item in your hand.
- **Ultimates.** One great move for each of the four rune paths (**G**), drawn with the weapon in your hand: it falls from the sky ten blocks long, or cuts five times while you are gone, or the sky itself comes down in pieces, or a wall of
  shields stands up round your friends. It fills while you fight, and you have it about once in a boss fight.
- **Finishers.** When your next blow would kill a monster, a crack of light shows on it: sneak and right-click it for an ending of its own, a different one for swords, axes, the mace, bows, spears and more.
- **Runes.** Thirty-nine runes in four paths, and nine small stat shards, on pages in an orrery screen (**R**), opening as your team clears bosses and lights gates; one more slot is for the world: mine a whole vein, learn faster, or jump twice. Ambush
  hits harder the more Lethality you have, Predator turns Lethality into damage, Arc throws lightning at four enemies at once, Overheal
  turns healing past full into a shield, and Not Yet lets a third of every blow wait, so that you can fight it off.
- **Growth.** A web of fifty-six nodes fed by skill points (**K**). Points come only from bosses, lit gates, finishing the quest book's projects and the notable places you
  find first, so every one is earned, and each node is worth having: a small one is +1 Attack Damage, +3 Health, +5 Armor or +3 Lethality.
- **Enchantments that count.** Sharpness and Power add real Attack Damage, three magic enchantments (Arcane Edge, Aether Tip and
  Spellpiercing) feed the magic side, the legendary items can be enchanted, and an Enchantment Library block stores your books.
- **Magic.** Magic Power is a stat of its own: call stars down, throw lightning, or let whatever you hit burn away slowly.
- **Two kinds of damage.** Every hit is physical (cut by Armor) or magic (cut by Magic Resist), decided by the attack, not the mob. A
  Warden's fist is physical and its sonic boom is magic.
- **Six bosses** with their own Armor, Magic Resist, health and damage on each world difficulty, and mobs that scale with it and with the world you are in (Normal is tougher than vanilla's).
  Cataclysm's bosses (such as the Ender Golem and the Ender Guardian) are rebalanced to fit.
- **Better Combat** with dual wielding for the items that suit it, and enchantments rebuilt to feed the same stat system.

## Loot worth the trip

Chests on the Moon, the Nether and the End pay out in proportion to the journey. The junk is gone (no more wheat in a boss arena), and each
world adds its own treasure: raw titanium and helium, diamonds, experience, netherite, enchanted gear and books, our own enchantment books
and, as rare finds, the components of the legendary items' build paths. The further out you go, the richer the chest. It covers every
chest from every mod, and Lootr gives each player their own.

## Together

- **Teams.** Party up with FTB Teams. Bosses and quest progress belong to the party; a solo player is a party of one. Friendly fire is off.
- **With or without a server.** Join a server, or let friends into your own world with Essential's **Host** button (it asks for its own terms first, and everyone needs a bought Minecraft account).
- **Everyone gets loot.** Lootr gives each player their own chest contents.
- **Storage that scales.** Sophisticated Storage and Tom's Simple Storage, and Traveler's Backpack (with a sleeping bag in it).
- **Waystones.** Fast travel inside a world. Travel between worlds is refused: that is what ships and gates are for.
- **A map.** Xaero's Minimap and World Map draw the land you have walked and the players near you, and **M** opens it.

## Music

Ten original pieces, quiet and sparse like the game's own: a title theme, two for Earth (day and night, with the game's own music between them and underground), two for space, two for the Moon, one for the
Nether, and one each for the Warden when it starts hunting you and for the Ender Dragon's fight. The game's own music still plays where we have none (the End, the Deep Dark). Turn the Music slider to zero
to silence it.

## A quest book that teaches

Press **J**. Sixteen pages and 187 quests teach the whole road, drawn like roadmaps: nine **projects**, each a blueprint with a goal at the bottom (First Light, Spin, Brass,
Current, Crude, Wings, Breath, Skyline and the Moon), then the rot, the End, gear and growth, and a page for playing together. Finishing six of the projects gives your whole
team a skill point. A star chart of the worlds shows where you are, even in space. A page of its own, **Runes and Skill Points**, explains the two character screens. It says what and
where. It never blocks you.

## A game you can read

Vanilla's hearts, armour, food and XP bars are replaced by a HUD of our own, drawn sharp for your screen in two looks to choose from, forged steel or thin and clean: one health bar with level and hunger badges, your air, your
ultimate and your worn abilities at a glance. The game's first window, its title, its list of worlds and its pause menu are ours too: a sunrise over the planet you left off on. Press **F6** to see every key on screen. Jade, Immersive Damage Indicators, JEI and Just Enough Resources are in; Ok Zoomer, Mouse Tweaks, Controlling and Keybind
Atlas are in to make the controls bearable.

## What is in the pack

- **Our own mods:** atmosphere (air, tanks, sealed rooms), worlds (planets, gates, space), combat (items, stats, runes, growth,
  enchantments), HUD, start screens, soundtrack (the music), a server's journal, and compatibility jars that tie the rest together.
- **Our own shaders (off until you pick them):** Ascension Shaders, made for these worlds, with five looks to choose from.
- **Ships and tech:** Create, Create Aeronautics, Create: Aeroworks, Create Propulsion, Create Crafts & Additions (with its Sable addon), Create: Petrochem, Sable.
- **Combat and bosses:** L_Ender's Cataclysm, Better Combat, Enderman Overhaul, Caelus API and Icarus for the Elytra.
- **Quests and teams:** FTB Quests, FTB Teams, FTB Library, Essential (to play together without a server).
- **Storage and travel:** Sophisticated Storage and Core, Tom's Simple Storage, Traveler's Backpack, Lootr, Waystones, Curios API.
- **Small comforts:** FallingTree (a tree comes down in one go), Paragliders, Farmer's Delight, Double Doors (with Collective) and GraveStone Mod.
- **Maps:** Xaero's Minimap and World Map.
- **Information and interface:** JEI, Just Enough Resources, Jade, Immersive Damage Indicators, Controlling, Keybind Atlas,
  Mouse Tweaks, Ok Zoomer, Default Options, Iris.
- **Other shaders (off until you pick one):** Complementary Shaders - Reimagined and Complementary Shaders - Unbound, each also with Euphoria Patches (four packs in the list; the two Euphoria ones are built on your computer the first time the game starts).
- **Performance:** Sodium, Lithium, FerriteCore, ModernFix, Alternate Current, BadOptimizations, Entity Culling,
  MoreCulling, Distant Horizons, Chunky, spark.
- **Libraries:** Architectury, Balm, Cloth Config, Common Network, Forgified Fabric API, GeckoLib, Immersive Messages API, Lionfish
  API, playerAnimator, Resourceful Config and Lib, Searchables, Sparkweave Engine, TxniLib.

## What is coming

Everything here is **planned, not promised**: the order and the details can change as we learn from you.

- **New monsters,** each at home in its own world.
- **Planet 5: a world of predators.** Something hunts you here.
- **Planet 6: an ancient megastructure,** where a dormant forge waits to be powered on.
- **Planet 7: a war machine world.** Industrial machines are the threat, and firearms are the prize.
- **Music and a sky of its own for the End.**

## Keys

- **J**: quest book
- **H**: character sheet
- **K**: skill tree
- **R**: rune page
- **Z**, **X**, **mouse 4**, **mouse 5**: use an item's ability (legs, chest, off hand and relic slot, the item in your hand)
- **G**: your ultimate
- **Sneak and right-click** a marked monster: finish it
- **M**: Xaero's world map
- **B**: the backpack you wear
- **F6**: every key, on screen
- **N**: Cataclysm helmet ability

## Requirements

Minecraft 1.21.1, NeoForge 21.1.249, Java 21 (the CurseForge app supplies it). Give the game **6 GB or more**, 8 GB if you can; we
have not measured the least that works. **Start a new world for 1.0**: worlds from the alphas and betas were not tried with it. The server and every player need the same version.

## Known issues, in short

Much has been watched in a running game or proved on a server with stand-in players, and not yet played by a group of real people: several players in one ship, the bosses at their full strength, ultimates and finishers in a real fight, a person
landing the starter ship on the Moon, air aboard a moving ship. Shaders are off until you pick them, and slow down large Create factories. The full list, and what to do about each, is in KNOWN_ISSUES.md.

## Reporting a bug

Say what you did, what you expected and what happened. Attach `logs/latest.log` and, if the game crashed, the newest file in
`crash-reports/`. Post it in the comments on this page; a proper issue tracker will follow.

## Credits

Every mod in the pack belongs to its authors; the list is the pack's file list. Thank you to all of them. Shader packs: Complementary Shaders - Reimagined and Complementary Shaders - Unbound,
by Complementary Development, used under their licences and left unmodified; Euphoria Patches, an add-on to them by SpacEagle17 ([euphoriapatches.com](https://www.euphoriapatches.com)), which builds the
Euphoria versions on your computer from the unmodified files. They are off until you choose one. The art in our own mods and our own shaders are
original and was generated by our own scripts. The music was made with Suno, from our own written descriptions of each piece.

## Licence

Our own mods and the pack's configuration are MIT licensed. Every other mod keeps its own licence.
