# Controls: default keys, the keybind tools, and what we unbind

Minecraft's Controls screen is a long flat list, and a pack like ours adds to it fast: 145 bindings
at the last count, from vanilla and eleven mods. This page says which keys the pack's defaults use,
which collide, what we unbind so players have room for the keys they actually want, and which
tools give players a better screen for changing them.

**Status, 2026-10-18: the tools are installed and the defaults are applied** (Sanchit's go-ahead).
The key map itself is provisional: he will check it with player testing, and it is one text file to
change (`pack/config/defaultoptions/keybindings.txt`).

**Seen:** in a dev client with no saved keys, Default Options reports "applied 10 defaults (10 keys
were reconfigured)" and the audit shows all ten as the pack's defaults, **both as the current key and
as the Reset key**. Keybind Atlas, Controlling, Searchables and Balm load beside the rest of the pack.
**Not seen by eye:** the Atlas screen and Controlling's search bar.

**FTB Chunks added 2026-10-18** (the map that shows the team, `pack-extras.md`): Open Map on **M**, minimap
zoom on **=** and **-**, the other four of its keys unbound. M was free and the zoom keys only share a key with
FTB Quests' zoom, which acts inside a screen, so the defaults file was unchanged. Not in the audit TSV until it
is rerun with the jar installed.

**Changed 2026-10-25 (Sanchit: "only the new mod should open with the M key"):** Xaero's World Map (added the same
day, also on **M**) is the map, so **FTB Chunks' Open Map is unbound** in the defaults file and `tools/sync-pack-config.py`
moves a saved key off M if it still holds it. Its minimap is off too (its own setting, `minimap.enabled`, default
false). FTB Chunks stays for claims and protection; its claim screen has a key of its own (Claim Manager, unbound)
that a player binds in Controls.

**FTB Chunks removed 2026-12-24, for the version after beta.2** (Sanchit, 2026-12-22; `pack-extras.md`): its line is out of the
defaults file and out of `tools/sync-pack-config.py`. Its seven bindings go with it, so **=** and **-** are free in play. **M** is
Xaero's World Map. A line for it left in a player's `options.txt` does nothing. Not in the audit TSV until it is rerun.

**G is the ultimate from 2026-12-24, and Curios has none.** The defaults file only reaches a key a player has never had saved, so somebody
who played a beta keeps Curios on G as well, and both answer to it: they clear Curios' key in Controls, once. `tools/sync-pack-config.py`
does that for the test game. Finishers have no key: sneak and the use button, on a mob that shows its crack of light.

**Three keys given room on 2026-12-25.** An audit of the whole pack (194 bindings, a dev client with no saved keys and every mod of the pack) showed that two mods added after October share
keys with abilities, so a new player's dash also enlarged the minimap, and Cataclysm's chestplate ability also opened the minimap's settings. For a new player Xaero's *enlarge minimap* is now on **=**, its
*minimap settings* on **\\** (beside **]**, the world map's settings) and Traveler's Backpack's *cycle tool* on the key left of **1**. All three were free in play. Every key that sets off an ability is alone on it now,
but for V, which Cataclysm itself uses twice. **Somebody who has played before keeps the old keys**: they change those three once in Controls if it bothers them.

**B had four jobs and has one now** (2026-12-25, the main session's go-ahead): it opens Traveler's Backpack, which has it by its own default. Xaero's *new waypoint* is on **I** (beside U, its list), Tom's Simple
Storage's *open terminal* on **P**, and Keybind Atlas on **F6**. All for a new player only, as above; somebody who played a beta finds the Atlas on B still.

**Free in play** with these defaults: comma, period, semicolon, apostrophe, minus, Caps Lock, F4, F7 to F10, F12, right Alt, right Control. None of them is under the left hand, so the off-hand and held item
abilities stay on the mouse's side buttons.

**Without the pack** the ability keys have no default (a mod of its own must not claim a key that may mean something else). The ring of a worn item then says "no key", the item's tooltip says where to set one,
and once in every sitting a line over the hotbar does.

**What is left on a default key, on purpose:** Create's three Left Alt keys (modifier, tool belt,
tool menu), Cataclysm's own weapon-ability and boots-ability pair on V, Create's Ponder key on W (it
only acts over an item in a screen), and Tab, which is both the player list and Create Simulated's
rotate mode (not yet tried in play; unbind Simulated's if it fights).

## The audit

`client/dev/KeybindAudit` writes every binding the running pack has (name, category, default key,
current key, conflict context) to `run/client/keybind-audit-out.tsv`. Put an empty file named
`keybind-audit.txt` in `run/client/`, then `./gradlew runDevClient`; it writes the file and quits.
Rerun it whenever a mod is added. A conflict context matters: two bindings on one key only collide if
their contexts overlap (a `GUI` key and an `IN_GAME` key do not).

**145 bindings, 25 unbound by default.** The collisions that matter, all in-game (`UNIVERSAL` or
`IN_GAME` on both sides):

| Key | Taken by |
|---|---|
| **K** | our skill tree, and **Iris: toggle shaders** |
| **R** | our rune page, and **Iris: reload shaders** |
| **V** | our character sheet, and **two Cataclysm abilities** (weapon ability, boots ability) |
| **C** | **Ok Zoomer**'s zoom, **Cataclysm**'s helmet ability, and vanilla's **save hotbar** (creative) |
| **Tab** | vanilla's player list, and **Create Simulated: rotate mode** |
| Left Alt | Create's three keys, **on purpose** (modifier, tool belt, tool menu) |
| W | Create's Ponder hover key, which only acts over an item in a screen |

**Our ability keys** are four, one for each place an item with an active sits (2026-10-23; it was one key that fired every
worn active at once): legs, chest, off hand and relic slot, and the held item. See the table below.
**FTB Quests' quest book** had no default of its own until the table below gave it one.

Everything else that "collides" in the dump is a screen-only key (JEI, the FTB Quests editor) that
cannot fire in play.

## The defaults we ship

Principles: every in-game action on its own key; the whole left hand stays free for movement; keys
the average player never touches are unbound, and a player can bind them back in one click.

**Ours and the tools' keys**

| Action | Default | Why |
|---|---|---|
| Xaero's: enlarge minimap | **=** (was Z) | Z is the dash |
| Xaero's: minimap settings | **\\** (was Y) | Y is Cataclysm's chestplate ability |
| Traveler's Backpack: cycle tool | the key left of **1** (was Z) | Z is the dash; this one is under the left hand too |
| Traveler's Backpack: open | **B** | its own default; three others left it |
| Xaero's: new waypoint | **I** (was B) | beside U, the list of waypoints |
| Tom's Simple Storage: open terminal | **P** (was B) | free since the social interactions screen has no key |
| Rune page | **R** | unchanged |
| Skill tree | **K** | unchanged |
| Character sheet | **H** (was V) | V is Cataclysm's; H for "hero". The HUD overhaul may retire the sheet. |
| Legs ability (Rocketbelt) | **Z** (was unbound; it was the one ability key) | the dash is the reflex, and Z is under the left hand |
| Chest ability (Gargoyle Stoneplate) | **X** | X was freed on purpose for this (creative hotbar load) |
| Off-hand and relic ability (Zonia's Hourglass) | **mouse button 4** (side) | the panic button, on the thumb; the left hand has no key left |
| Held item ability (Galeforce) | **mouse button 5** (side) | the other thumb button; rebind it if the mouse has none |
| Ultimate (your rune path's move) | **G** (2026-12-24) | the free finger beside movement; it was Curios' key, and the inventory has a button for that |
| Quest book (FTB Quests) | **J** (was unbound) | the journal |
| Keybind Atlas | **F6** (its own default is K; B until 2026-12-25) | K is the skill tree, B the backpack; looked up rarely, so it may be out of reach |

**Unbound by default**

| Binding | Was | Why |
|---|---|---|
| Curios: open its slots | G | the ultimate needs a key under the left hand; the button in the inventory opens the same screen |
| Save hotbar, Load hotbar (creative) | C, X | creative-only; frees C for zoom and X for later |
| Social interactions | P | the player list on Tab covers co-op |
| Iris: reload shaders | R | clashes with runes; a developer's key |
| Iris: toggle shaders | K | clashes with the skill tree; shaders are chosen in Video Settings |
| Cataclysm helmet ability | C | clashes with zoom; it moves to **N** rather than being left unbound, because the armour needs it |

Already unbound and left that way: smooth camera, spectator outlines, Bettercombat's feint and
mine-with-weapons, Create's rotate menu, Simulated's scrolls, ModernFix's config, entity culling's
toggle, JEI's cheat and edit modes, the FTB team screen (settled with the team design).

**Left as they are,** because they are the keys a player expects: movement, jump, sneak, sprint,
inventory (E), drop (Q), swap hands (F), hotbar 1 to 9, chat (T), command (/), player list (Tab),
advancements (L), screenshot (F2), perspective (F5), fullscreen (F11), Jade's keypad keys
(a laptop has none).

## The tools

All checked for 1.21.1 on NeoForge on 2026-10-18.

| Mod | Build | Size | What it gives the player |
|---|---|---|---|
| **Keybind Atlas** | `1.4.0` | 416 KB | A map of the keyboard and mouse: every key colour-coded as bound, free or hidden; hover for the action and the mod it comes from; an edit mode to rebind from the map. |
| **Controlling** + **Searchables** | `19.0.5` + `1.0.2` | 78 KB + 77 KB | A search bar and a "show conflicts only" filter on the normal Controls list, and a view of which keys are still free. |
| **Default Options** + **Balm** | `21.1.8` + `21.0.66` | 106 KB + 784 KB | Ships our default keys and options: a **fresh install starts with them**, a player's own changes persist through updates. This is what makes "unbound by default, bind it back if you want" work. |

**How the defaults reach a player.** Default Options applies `keybindings.txt` to a **fresh install**
and to any binding **not yet in the player's `options.txt`** (a newly added mod's keys). A key already
saved there keeps the player's value, which is what makes it safe to update. So a test game that
already has an `options.txt` needs its saved keys moved too:
`python tools/sync-pack-config.py --options <options.txt>` does it, moving a key only if it still
holds the old default (a key the player changed is reported and kept). On 2026-10-18 it moved four keys
in the Ascension Dev instance (creative hotbar save and load, social interactions, Cataclysm's helmet
ability), left Sanchit's own choices alone (ability on C, runes on `[`, sheet on `,`), and kept a
backup beside `options.txt`. His old ability key on C will meet Ok Zoomer's zoom, also C by default; the
old key is gone (2026-10-23) and the four new ones start from the pack's defaults, so only a binding he gives them himself can clash.

Default Options keeps the pack's defaults in `config/defaultoptions/` (`keybindings.txt`,
`options.txt`). It is written by running `/defaultoptions saveAll` in a game set up the way we want, or
by hand: one `key_<name>:<key>` line per binding. Its licence is All Rights Reserved, so a distributed
pack references it by its Modrinth or CurseForge manifest, like the shader packs.
