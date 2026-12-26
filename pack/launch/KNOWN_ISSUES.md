# Known issues: Project Ascension 1.1

The rule is **no dead ends**: if something that should work does not, there is a way around it. Each line says what is wrong and what to do. "Not seen" means built and checked by machine and never watched by a person in a real game.

## If you get stuck

| Problem | What to do |
|---|---|
| **A ship will not reach space** | Rising on foot is closed while the ship mod is installed. In the world's `serverconfig/ascension_worlds-server.toml` (or `config/ascension_worlds-server.toml` on a server) set `vehicleOnly = false`: you can then rise past the build height on foot (a tower, fireworks) and the same trip works. |
| **You were sitting in a seat when the ship crossed and now you are standing** | Create's seats are handled: a pilot is stood up for the crossing and sat down again in the same seat when they arrive, so the controls stay in reach. If you find yourself on your feet anyway (a seat from another mod, a seat that was broken in flight), sit down again. |
| **A ship is hard to steer** | The book's **Wings** page builds the controls in order: a helm, a gyroscope that keeps the ship level, and a control stand that takes a lever, a joystick, a wheel and a throttle. |
| **A ship does not hold air** | Carry tanks. Your lungs and two tanks last 620 seconds; two helium tanks last 1,220. The Moon needs about 7 blocks a second to reach on that, the Nether 29 (15 with helium), the End 52 (26 with helium). Landing and refilling at each world cuts every leg. |
| **The ship spins and will not stop** | Nothing slows a ship in space, and lift thrusters go on pushing there. Turn the levers to 0, and build in a Gyroscope (Create Aeroworks): it turns the ship upright and holds it. A Gravity Sensor between throttle and lift thrusters shuts them off in space by itself. A heavy ship needs more than one Gyroscope. |
| **You cannot find oil** | Oil is in the ground of **deserts, swamps, jungles and deep oceans** only, and a pumpjack must stand in one of those biomes. Swamp and jungle oil is already desalted, so it skips the electrolyzer. The other worlds have none. |
| **The oil chain wants a Blaze Burner, quartz or tin** | The Brass page of the book (*Three burners*) gives you three Blaze Burners: one for the basin, two for the tower's base. A burner mined with a pickaxe comes back whole, so move it rather than lose it; there is no recipe for more on Earth, and in the Nether an empty burner used on a blaze makes one. Tin: two zinc nuggets and an iron nugget. Quartz for the electron tube: crush diorite, or wash crushed raw gold or soul sand in a fan's water. |
| **You cannot find the Ancient City** | A cartographer villager (apprentice level or above) may sell a map to the nearest one for 14 emeralds and a compass; not every cartographer has it, so try another or level one up. The city is in the deep dark, near the bottom of the world. |
| **You cannot give air to another player** | Each player carries their own tanks. |
| **The gate or its key will not work** | Gates are shortcuts, not requirements: a ship goes to any world and back. An operator can light one with `/ascension worlds gateway light <planet>`. |
| **A quest cannot be finished** | The book never blocks anything. Skip it. |
| **Bosses or monsters are too hard, or too easy** | An operator can change it while you play: `bossDamage` and `mobDamage` in `config/ascension_combat-mobs-server.toml` (1.0 is normal, 0.5 is half). |
| **Your arrows do nothing to a boss** | Two bosses turn arrows aside for one half of their fight, by their own rules: the Ender Guardian until its helmet breaks at half its health, and the Wither once it is below half. Use a blade or magic then. |
| **A legendary item cannot be made** | Items reward, they do not unlock. Vanilla and netherite gear, growth points and runes still carry you. |
| **You fall out of the bottom of the End** | You drift down slowly and are carried into space beside the planet. Fly back down. |

## Your world

A world from 1.0 goes on in 1.1. It was tried on a copy of a played one; keep a copy of yours all the same. Worlds from the alphas and betas were not tried and are not promised to work. The server and every player need 1.1 together.

## New in 1.1, and not played by people yet

- **The eighteen enchantments.** Eleven were filmed one by one in a running game. **Hidden Seams**, **Shared Burden**, **Forge Touch**, **Tunneler**, **Gilded**, **Spellwoven** and **Lessons of the Fallen** were checked on a server only. Their numbers are first guesses: tell us what
  feels too strong or too weak.
- **Colorwheel** (Create's machines under a shader pack). Seen with Ascension Shaders and with Complementary Reimagined, on one PC with an NVIDIA card. If a machine is missing or flickers with shaders on, take Colorwheel out of the profile and tell us. A shader
  pack you add yourself has to know Colorwheel, or moving machines are missing under it.
- **The library's copies.** How much experience a spare book gives is a first guess.
- **Light in the hand and from the backpack's lantern** has been seen on Earth at night, not on the Moon or in space.
- **The seven new item sounds** have been heard as sound files, not in a fight.

## New in 1.0, and hardly played by people

- **The bosses at their full strength.** In the betas they lost most of their health by a fault, and hit softer. Nobody has fought most of them as they are now. The two numbers above are there for that.
- **Ultimates and finishers.** Watched in a running game, by day and on flat ground. **Not seen:** a fight with several real players, a real boss, water, caves and slopes.
- **Magic, the World slot and the new runes.** Measured on a server with stand-in players. Some setups are very strong late in the game: that is known, and stays for now.
- **The new HUD.** Seen in both looks at GUI scales 2 to 4 on a 1080p screen. With GUI scale 4 there, unspent skill points and a long chat come close to the crosshair. An opened chat lies over the health bar.
- **A crew on one ship.** Everybody aboard crosses together and keeps their seat: seen with stand-ins and one real client. **Not seen:** several people over a real connection. Only Create has seats; an animal, a boat or a minecart on the
  deck stays behind when the ship changes worlds.
- **The starter ship** has flown to the Moon and home with a stand-in at the levers, and with a person from Earth into space. **Not seen:** a person landing it on the Moon, a Schematicannon printing it (load a Super Glue into the cannon), and
  the quest's reward claimed in the book. Lift lever 9 climbs gently, 15 climbs hard.
- **The server's journal.** Seen on a server with two stand-ins. It is switched off with `enabled = false` in `config/ascension_journal-common.toml`.

## Older things nobody has reported on yet

Tell us if you are the first.

- **The quest book's nine projects.** The blueprint pictures behind the pages, the lines and the quests drawn over them, the title blocks and the nine round icons have not been seen.
  If a page's quests float on a plain background, the picture did not load: tell us the page.
- **The new ship parts.** Create Aeroworks' gyroscope, joystick and control stand, and Create Propulsion's solid, liquid and ion thrusters, have never flown a ship.
  Nobody has flown a survival-built ship the whole way yet.
- **Oil.** The pumpjack, electrolyzer and distillation tower, the three given Blaze Burners heating a basin or the tower, and kerosene or gasoline running a thruster, have not been seen.
  How the five fuels compare is in the repository's `docs/progression/oil-and-fuels.md`; gasoline gives the most push from a barrel and kerosene the most per tank.
- **Skill points from projects.** Six projects each give your whole team a point when you hold their finale; whether the advancement fires on the right item is checked by machine only.
- **Paragliders, Traveler's Backpack and its sleeping bag, Xaero's maps and Farmer's Delight** have not been played in this pack.
- **Aviator's Goggles in the head Curios slot, closed doors, slabs and glass panes holding air, breaking the air machines, and the Heavy Core's rate**: checked on a server, not seen.

## Things that are known to be wrong or missing

- **Shaders.** All are **off** until you pick one in Video Settings > Shader Packs. The list has five: **Ascension Shaders**, ours, made for this pack and the fastest of them; and Complementary Reimagined and Unbound, each also as a **Euphoria
  Patches** version. Use ours if you want the Moon, space and the Nether to look as they were drawn. Under Complementary the Moon's sky is an amber haze. The two Euphoria ones appear after the game's first start, made from the Complementary zips in
  `shaderpacks/`, which must stay as they are. Any shader pack costs a good part of your frames at a busy base, less than it did in 1.0; if it stutters there, turn shaders off first.
- **Distant Horizons takes frames while it builds the far land** of a world you see for the first time: about half of them for some minutes, then it settles. **On a server your game also keeps the far land of every world you left**, about 20 MB for
  each trip: if the game gets slow after a long evening with many trips, start it again.
- **No clouds, on purpose.** The pack turns clouds off everywhere (the game's setting, held off, and Distant Horizons' own clouds). If you
  see one, tell us which mod drew it.
- **The map is on M and is Xaero's.** It shows players near you, not a whole party at any distance.
- **Nothing protects a base from other players.** The land claims went with FTB Chunks. Play with people you trust.
- **Ships and air (Air Dispenser aboard a ship): not seen.** It works on the ground and on a ship in a server check. Aboard a moving ship it rests on assumptions about Create Aeronautics that nobody has tested.
- **Two players at once: not seen.** Parties, sharing air, friendly fire and a late joiner claiming past rewards are all built and
  unproven. A player who joins a party that is ahead gets the worlds but not the gear to survive them. On a ship, everyone standing on the deck (and no one beside it) crosses with it:
  seen only with stand-in players on a server. On a **rotated ship**, someone standing clear of the hull, inside the box drawn round it, would be carried along.
- **The End.** Its sky is still vanilla's. Flying fast over the outer islands makes the game generate new land and can stutter. The
  Elytra on an End city ship has not been seen in a real city.
- **Slots.** The oxygen tank and Zonia's Hourglass or Sterak's Harness each have a **Curios slot** now (the tank still works from your
  inventory, and the two items still work in the off hand). The slots have been checked on a server and **not seen in a game**.
- **Storage.** Sophisticated Storage and Tom's Simple Storage are installed and have not been played with. Very many Sophisticated chests in one place can cost frames: use fewer, bigger ones.
- **Waystones.** They carry you within a world and are set to refuse any trip between worlds. The refusal has not been seen.
- **Balance.** The legendary weapons, the skill tree and the runes were all raised and **have not been fought against a real boss**: expect the numbers to move.
  Cataclysm's weapons and armour were rebalanced against netherite and are not played either.
- **Sounds.** Veigo's Blade, Ragefang and Mortal Reminder make no sound of their own yet.
- **The HUD's level ring and hunger badge** used to vanish at random. A mod that batches the HUD's drawing (ImmediatelyFast) was removed as the
  likeliest cause; if it still happens, press F3+T and tell us whether it is a single-player world or a server.
- **Other launchers.** A few mods (Create Aeronautics, Entity Culling and Keybind Atlas, at least) do not allow other programs to download them.
  The CurseForge app handles them; another launcher may ask you to fetch them by hand.

## How to report

See the page's "Reporting a bug". Attach `logs/latest.log` and the newest `crash-reports/` file.
