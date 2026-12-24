# Known issues: Project Ascension 0.1.0-beta.2

The rule, through the alpha and the beta, is **no dead ends**: if something that should work does not, there is a way around it. Each line says what is wrong
and what to do. Anything that says "not seen" has been built and checked by machine and never watched in a game. The beta is not finished: more worlds, spells and music are planned
for the next version (see the pack's description, "What is coming").

## If you get stuck

| Problem | What to do |
|---|---|
| **A ship will not reach space** | Rising on foot is closed while the ship mod is installed. In the world's `serverconfig/ascension_worlds-server.toml` (or `config/ascension_worlds-server.toml` on a server) set `vehicleOnly = false`: you can then rise past the build height on foot (a tower, fireworks) and the same trip works. |
| **You were sitting in a seat when the ship crossed and now you are standing** | Create's seats are handled: a pilot is stood up for the crossing and sat down again in the same seat when they arrive, so the controls stay in reach. If you find yourself on your feet anyway (a seat from another mod, a seat that was broken in flight), sit down again. |
| **A ship is hard to steer** | The book's **Wings** page builds the controls in order: a helm, a gyroscope that keeps the ship level, and a control stand that takes a lever, a joystick, a wheel and a throttle. |
| **A ship does not hold air** | Carry tanks. Your lungs and two tanks last 620 seconds; two helium tanks last 1,220. The Moon needs about 7 blocks a second to reach on that, the Nether 29 (15 with helium), the End 52 (26 with helium). Landing and refilling at each world cuts every leg. |
| **You cannot find oil** | Oil is in the ground of **deserts, swamps, jungles and deep oceans** only, and a pumpjack must stand in one of those biomes. Swamp and jungle oil is already desalted, so it skips the electrolyzer. The other worlds have none. |
| **The oil chain wants a Blaze Burner, quartz or tin** | The Brass page of the book (*Three burners*) gives you three Blaze Burners: one for the basin, two for the tower's base. A burner mined with a pickaxe comes back whole, so move it rather than lose it; there is no recipe for more on Earth, and in the Nether an empty burner used on a blaze makes one. Tin: two zinc nuggets and an iron nugget. Quartz for the electron tube: crush diorite, or wash crushed raw gold or soul sand in a fan's water. |
| **You cannot find the Ancient City** | A cartographer villager (apprentice level or above) may sell a map to the nearest one for 14 emeralds and a compass; not every cartographer has it, so try another or level one up. The city is in the deep dark, near the bottom of the world. |
| **You cannot give air to another player** | Each player carries their own tanks. |
| **The gate or its key will not work** | Gates are shortcuts, not requirements: a ship goes to any world and back. An operator can light one with `/ascension worlds gateway light <planet>`. |
| **A quest cannot be finished** | The book never blocks anything. Skip it. |
| **A legendary item cannot be made** | Items reward, they do not unlock. Vanilla and netherite gear, growth points and runes still carry you. |
| **You fall out of the bottom of the End** | You drift down slowly and are carried into space beside the planet. Fly back down. |

## What changed since beta.2, and has not been played

- **FTB Chunks is gone** (there were two minimaps; Xaero's stays). Base claims no longer protect anything, chunks kept loaded with it unload when nobody is near, and waypoints set in its map are not
  carried over. Parties and quest progress are separate and should be untouched: **not seen yet with a beta.2 world**, so back yours up. Left behind, and safe to delete: `ftbchunks` in the
  world's folder and in `local/`, and `ftbchunks-client.snbt` and `ftbchunks-world.snbt` in `config/`.

## What changed since beta.1, and has barely been played

- **The starter ship** (the Wings page's optional quest, or `/ascension starter_ship` for an operator). Flown on a server with a stand-in pilot, and once by a person from Earth into space with the seat and
  the crossing working. **Not seen:** coming down onto the Moon, steering with the two nose-jet levers, a Schematicannon printing it (load a Super Glue into the cannon), the hologram when you hold the blueprint,
  and the quest reward claimed in the real book. Lift lever 9 climbs gently and 15 climbs hard; **once in space nothing slows the ship, so turn the levers to 0**.
- **The chart in the corner** (only in space; hide it with `hiddenElements` in `ascension_hud-client.toml`, id `ascension_worlds:space_chart`): built and photographed once; not looked at on a real flight.
- **Sitting in a seat through a crossing:** a Create seat's rider is sat down again on the far side. Seen going from Earth into space with a person; the Moon leg is only checked with a stand-in.
- **Cloudstep:** beta.1's extra jump was spent by the jump from the ground (a cloud and a sound on the first jump, nothing in the air). Fixed, and the rune now makes your jump clear two blocks, the extra jump
  three more, and falls hurt from three blocks further up. Checked by machine and on a server; **the feel is not yet seen in a game**. If the jumps are too strong or too weak, tell us.
- **A player who logged out in space was found on Earth** at their next login. Not understood yet; if you log out in a ship in space, expect to be sent home and to fly back up.

## What changed since alpha.3, and has not been played

- **The crossing between a planet and space** now waits for the far side, sends the ship first and the crew half a second after, and slows a ship to 32 blocks a second as it goes over.
  Checked on a dedicated server with stand-in players, three of them on one deck and a fourth standing beside the ship (they crossed together; the one beside it stayed): **not seen with real
  people, over a real connection, in a game.**
- **Mobs on Normal** have more health and hit harder (a zombie 25% more health, 10% more damage). The numbers are first guesses. Tell us if it is too easy, or too much.
- **Cloudstep** (the Aetherwright rune that replaced Clarity): see "What changed since beta.1"; the HUD chip, and its refusal to work with an Elytra, Icarus wings or a glider, are **not seen in a game**.
- **Music:** 27 of 31 checks seen in a client; space and the Moon are not (see the changelog).
- **Inventory Profiles Next is gone**, so there is no inventory or chest sorting and no hotbar refill. Nothing replaces it yet.

## What alpha.3 added, and nobody has reported on

The alpha.3 test played the ships, the mobs and the sorting mod, and what it found is fixed above. Nothing has come back about the rest of what alpha.3 added, so expect to be the first.

- **The quest book's nine projects.** The blueprint pictures behind the pages, the lines and the quests drawn over them, the title blocks and the nine round icons have not been seen.
  If a page's quests float on a plain background, the picture did not load: tell us the page.
- **The new ship parts.** Create Aeroworks' gyroscope, joystick and control stand, and Create Propulsion's solid, liquid and ion thrusters, have never flown a ship.
  Nobody has flown a survival-built ship the whole way yet.
- **Oil.** The pumpjack, electrolyzer and distillation tower, the three given Blaze Burners heating a basin or the tower, and kerosene or gasoline running a thruster, have not been seen.
  How the five fuels compare is in the repository's `docs/progression/oil-and-fuels.md`; gasoline gives the most push from a barrel and kerosene the most per tank.
- **Skill points from projects.** Six projects each give your whole team a point when you hold their finale; whether the advancement fires on the right item is checked by machine only.
- **Paragliders, Traveler's Backpack and its sleeping bag, Xaero's maps and Farmer's Delight** have not been played in this pack.
- **Aviator's Goggles in the head Curios slot, closed doors, slabs and glass panes holding air, breaking the air machines, and the Heavy Core's rate**: fixed from your alpha.2 reports, checked on a server, not seen.

## Things that are known to be wrong or missing

- **Shaders.** Complementary Shaders (Reimagined and Unbound) come with the pack, each also as an **Euphoria Patches** version: Video Settings > Shader Packs lists four. All are **off** until you
  pick one, and their clouds are off. The two Euphoria ones appear after the game's first start (the Euphoria Patcher mod builds them from the Complementary zips in `shaderpacks/`, which must stay as
  they are; if a Euphoria pack shows an error message instead of a picture, a Complementary zip was changed or is missing, so reinstall it from the app). Looked at once, in a test world: Earth by day,
  the Moon and the asteroid belt under Euphoria Reimagined and Unbound, with no shader errors; nothing else. With one on, planets may be drawn with toothed edges, the Moon's sky is an amber haze (the
  same under plain Reimagined), and ships under shaders have not been looked at. If anything looks wrong, turn shaders off. Euphoria Patches' own problems go to its authors (euphoriapatches.com), not to Complementary's.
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
  Cataclysm's weapons and armour were rebalanced against netherite in alpha.3 and are not played either.
- **The HUD's level ring and hunger badge** used to vanish at random. A mod that batches the HUD's drawing (ImmediatelyFast) was removed as the
  likeliest cause; if it still happens, press F3+T and tell us whether it is a single-player world or a server.
- **Other launchers.** A few mods (Create Aeronautics, Entity Culling and Keybind Atlas, at least) do not allow other programs to download them.
  The CurseForge app handles them; another launcher may ask you to fetch them by hand.

## Updating from beta.1

- **A beta.1 world loads. Back it up first.** Nothing about the dimensions, the structures or the saved data changed. The quest book gains one quest (the starter ship); quests you finished stay finished.
- **Update the server and every player together.** The network protocol is the same as beta.1's, but Cloudstep's fix is in each player's game and its heights are on the server.
- **A rune page with Cloudstep on it keeps it.** Its numbers changed (a higher jump); a world's page is not touched.

## Updating from alpha.3

- **An alpha.3 world loads. Back it up first.** Inventory Profiles Next is gone: if you like, delete `inventoryprofilesnext` and `libipn` from the `config` folder (they are harmless but unused).
  A rune page that had **Clarity** on it loses it and keeps the rest; pick **Cloudstep** from the Aetherwright runes if you want it.
- **Alpha.3 and the beta cannot share a server** (the network protocol changed): update the server and every player together.

## Updating from alpha.2

- **An alpha.2 world loads. Back it up first.** Three things in it change:
  - **Sophisticated Backpacks and Gliders are gone** (Traveler's Backpack and Paragliders replace them). Backpacks and gliders in the world disappear, and **what is inside a backpack is lost**:
    empty your backpacks into chests before you update.
  - **Create Simulated's thrusters are gone** (Create Propulsion's replace them): a ship built on them loses those blocks.
  - **The quest book was recut.** Quests you finished stay finished. If you had spent skill points that came from an Ancient City, Trial Chambers, a Woodland Mansion, an Ocean Monument,
    a Nether Fortress or a Bastion (those no longer give a point; the project finales do), your skill tree is given back to spend again and you are told.
- **Alpha.2 and alpha.3 cannot share a server, and neither can alpha.3 and the beta** (the network protocol changed each time): update the server and every player together.
- **Keys changed.** Z, X, mouse 4 and mouse 5 are the four ability keys; an old install picks them up for any key it had not changed.

## How to report

See the page's "Reporting a bug". Attach `logs/latest.log` and the newest `crash-reports/` file.
