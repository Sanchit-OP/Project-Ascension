# The next wave (after 0.1.0-beta.2)

Sanchit's list of 2026-12-22, split into seven sessions run from one main session. **Status: all seven started together, 2026-12-22** (Sanchit's call).
Each session below has its own brief; the main session starts them, reads what comes back, and keeps this file current.

## Where it stands (2026-12-22)

| Session | State | Result so far | Waiting on |
|---|---|---|---|
| Wild ideas | Done | `docs/ideas/wild-ideas.md` | Sanchit reading it |
| Mobs | Done | `docs/progression/mobs.md` | His pick of the first mob (the Tender is proposed) and of the rest |
| Planet 5 | **Parked** (Sanchit, 2026-12-22): design agreed, nothing built | `docs/lore/planet-5.md`, ADR-0036 (Accepted) | His word to pick it up again. The first step would be a rough test of the chase: a flat world, a river, wolves as stand-ins |
| Combat | Weapons, icons and swings approved. Running since the evening of 2026-12-23 on his new list (below) | `docs/progression/combat-spectacle.md` (section 11) and the code on `claude/combat-spectacle-0370c0` | Pictures and sounds of the new list |
| Shaders | Proof done; he likes the direction. Running since the evening of 2026-12-23: four or five themes of our pack to choose from | `docs/technical/shaders.md` on `claude/own-shaders-dd12f9`. The planet and glow fixes (`e6daad1`, `910d467` and `98eea64`, only together) help Complementary players too | The sheet of themes, then his pick |
| Start screens | First Light picked. Running since the evening of 2026-12-23: the first window with its fallback, then title, world list and pause menu | `design/start-screens/` and `docs/technical/start-screens.md` on `claude/start-screens-f9eaf6` | A game that still starts when our window is broken on purpose, then pictures |
| Voices | Paused to save usage | `tools/voices/finish.py` | A go to continue, then a yes to a model download |

### The night run (Sanchit, 2026-12-23)

The laptop works through the night. Each session works until the 5-hour meter shows 90% (95% at the very most), commits, closes its game, frees the lock and stops.
The main session starts them again one minute after each reset: 12:41 am, then about every five hours. It can only do that while the laptop and the Claude app
stay on: Windows Update restarted the laptop three times that morning (10:34 to 10:37), which wiped the timer. Merges, pushes, downloads and installs wait for Sanchit.

**Decided by Sanchit, 2026-12-23**

- Start screens: **First Light** (dictated as "the first slide"), with a fallback to NeoForge's window.
- The new weapons, the 26 icons and Better Combat's swings are approved, the leap of Darius's Axe included.
- Dropped legendaries: the beam seen across the map goes. The item itself glows and radiates light. He wants to see versions first.
- Zonia's Hourglass: the effect is "very lame" today. It becomes a shining golden statue, close to how stasis feels in League, with a sound to match.
  The sound is our own in that spirit, never Riot's recording.
- Sterak's Harness is worn on one hand as a great fighting gauntlet, glorious and not blocky.
- Worn legendaries: photograph them all on the player first, then bring the weak ones up to the weapons' level.
- Shaders: Complementary and ours stay two separate packs. He wants to compare several themes of ours before choosing.
- He wants to talk to the main session by phone, both ways, but never through someone else's server, so the /call-me plugin is out (he removed it). Our own version,
  with the laptop as the server and speech done on the laptop, waits for his yes.

### Added to the queue (Sanchit, 2026-12-23, evening)

| Work | What he said | Why it looks as it does | Who |
|---|---|---|---|
| **Rune page and skill page** | "Very pixelated": bring them to better graphics | Icons of 14 to 30 pixels, drawn one texel to a screen pixel (`RuneKit`, `GrowthSprites`) | The **start-screens** session, right after First Light, on its own branch `claude/hd-screens` (brief sent 2026-12-23) |
| **Enchantment Library** | The page and the block look "very bad"; the block should be 3D | `LibraryScreen` is flat grey fills with no texture; the block is a plain cube with two 16x16 pictures | The same session, after the two pages |
| **Helium, then every placeholder** | "That does not look like helium" | `raw_helium.png` is orange crystals on a dark stone; the ore and the helium tank follow its colour | The **shaders** session, right after the five themes, on its own branch `claude/materials` (brief sent 2026-12-23) |
| **Drops of the new mobs in legendary recipes** | A note for when the mobs are built | No new mob is built yet; `mobs.md` already gives most of them a drop | The mobs session, with the first mob he picks |

Rules for all four: old and new behind a switch, pictures old beside new, our own art only. For Materials: two or three versions of helium for him to choose from first,
because blocks stand beside vanilla's 16x16 blocks and must not look foreign there.

**Picked by Sanchit, 2026-12-23, 22:06 (first jobs after the 12:41 am restart)**

- **Shaders:** Film is the default theme, with Adventure's water in it. Old water beside new in pictures, on Earth at noon, dusk and night.
- **Combat, stasis:** sound A, the bell.
- **Combat, Heartwood of Pallas:** "I don't like the audio at all, so we need to redo it fully." What he said of it: it did not sound like a bow, and charging it up was the
  most fake part. The corruption part was fine (read as the thorn and the burst: keep their character). So the draw must be wood and string under real strain, and the release a
  heavy bow. Two or three clearly different directions for him to hear before any goes into the game.
- **Combat, a real dash for Galeforce and Rocketbelt** (item names read from a dictated message; they are the only two items that say "dash"). Today both call `Blink.forward`, a
  teleport. He wants the player to be seen travelling, as in League. The note in `GaleforceEffects.java` says why it is a teleport: the first version pushed the player from the
  server with knockback, and nothing moved. Find out why first (likely: the player's own client was never told, compare `hurtMarked` in `Stasis.java`), and look at how
  Cloudstep moves the player from their own client.
  - Fast and smooth over about a quarter of a second, stops at walls and ledges as walking does, no fall damage trick, no way through blocks, other players see it.
  - The server decides whether it may happen and how far, and holds the cooldown. The trail and the burst follow the real way travelled.
  - Runes that count a dash (Ambush, Drop In) still fire. Test on a dedicated server with some delay added, and beside an elytra, a ship's deck and a paraglider.
  - Wraithblade stays a blink (his line of 2026-09-08: blink is instant, dash is real movement). Correct the "Not a fault" note in `combat-spectacle.md`.
- **Combat, dropped legendaries:** the halo. It is already the default; take the rays and the ground light out, so that no unused look stays in the code.
- **Combat, frozen in gold** (Zonia's Hourglass and Guardian's Wing): the player can do nothing at all. Moving is locked today; attacking, drawing a bow, using or
  eating, breaking and placing blocks, abilities and dropping items are to be stopped too, on the server.
- **Combat, relics:** they stay without effect in the off hand beside a two-handed weapon; the relic slot is their place. Sterak's in the relic slot shows the gauntlet on the
  off-hand arm as a look only, and he likes it. Today, in first person, a shield or torch in the real off hand hides it; from outside it always shows. Try the gauntlet holding that
  item in first person, and photograph it with a shield, a torch and a bow.
- **World-leak session, first the fix** (Sanchit, 2026-12-23: yes): the small teardown in `ascension-compat-sable`, no mixin and no mod update. The leak is Create Aeronautics', it keeps
  every ship it has drawn: about 80 MB for each trip out of a world with a ship in sight, in both betas. Findings in `a8c7605` on `claude/relaxed-hopper-69cf69`. It must not harm
  travel: prove that a ship left behind is still there and flies after leaving and coming back, on a dedicated server too, and that `ClientLevel` no longer climbs.
- **World-leak session, then the frame rate.** Sanchit's goal: **more FPS than plain Minecraft gives the same player.** This has never been measured against plain Minecraft (the
  M0.5 reading of 118 was capped), so measure before changing anything:
  - Same PC, window size, render distance and scenes, cap and VSync off, shaders off: plain 1.21.1 (NeoForge with no other mod is a fair stand-in, say so), then the whole pack.
    Average and the slowest 1% of frames; also start-up time and memory. Scenes: a forest on Earth, a village, a Create workshop, a ship in flight, the Moon, the Nether, the End, a fight.
  - Then take the pack apart in halves to find what costs most, ours first. Fix ours. For another mod: its settings first; removing, updating or adding one is his choice.
  - Report shaders apart: no shader pack beats plain Minecraft, so there the aim is to stay ahead of Complementary.
  - Every session that draws something says what it costs per frame (twelve dropped legendaries with the halo: 2.6 ms, too much, bring it under the old beam's 1.8).
- **Main session, players without an official account on our server** (wanted by Sanchit, 2026-12-23; nothing downloaded or changed). His friend's pack, Indestructibles, does it with one
  mod, **TeamsOffliner** (CurseForge `teamsoffliner`, by DefaultDF, NeoForge 1.21.1, one file of 3.1 KB, last update 2026-02-05). FTB Teams switches some of itself off for offline players on purpose;
  the mod switches it on again, and its page says every offline player needs it in their own client. To settle before our server changes:
  - **Impostors.** With `online-mode=false` nobody checks names, so anybody can join under an admin's name. A login mod is needed: look for one that still checks official
    accounts with Mojang and asks only the others for a password (Modrinth has "Offline Login" and "mixauth"; neither has been looked at closely).
  - **Lost progress.** Offline mode gives official players a new id, and inventory, growth, runes, team and quests are kept under the old one. The login mod should keep official ids;
    otherwise back the world up and move the ids over. Try it on a copy of the world first.
  - **Version.** Not known whether it works with our FTB Teams 2101.1.11. Our own modules already run with `online-mode=false` on the dev server.
  - **Approved by Sanchit, 2026-12-23, about 22:30, for after the 12:41 am restart:** download TeamsOffliner (that one 3.1 KB file, from its CurseForge page) and test it on the
    local test server. Only that: no login mod is downloaded yet, his real server and the Ascension Dev instance are not touched, and it goes into no release.
    Look inside the jar first (what it changes, whether it does anything else). Then two clients with different offline names, FTB Teams 2101.1.11, first without the mod and
    then with it: create a party, invite, join, leave, a shared quest, team growth, no harm between teammates, and all of it again after a restart of the server.
    Then compare the login mods from their pages, and bring him one to choose.
  - Minecraft's own terms expect every player to own the game: his server, his decision. The public pack need not carry the mod, only the friends who need it.
- **Sanchit, 2026-12-24, about 1:10 am:** Heartwood's sound is **A, the yew**. The Ringwright is picked for the Moon and parked; our first own boss is **the hunters**, Pip and four with him, for Planet 5
  (`mobs.md`, "Our first own boss"). The mobs session rests until 5:41 am, then draws the pack. The free reset is his to use **this evening** (2026-12-24), in a session together, once that
  window is used up; never at night.
- **Mobs session:** see "How we make mobs" in `docs/progression/mobs.md`: rough designs of the Tender first, then a list of other people's mob mods.
- **Helium (shaders session, `claude/materials`):** Frost, for the item, the ore and the tank. Raw helium gets no look of its own in the hand: it is held like every other raw ore,
  so its glow layer in the hand goes (`raw_helium_glow.png`).
- **The other 39 redrawn textures** (components, hearts, air machines): approved as they are.
- **Redraw next, same session:** the Moon's rocks (`moon_regolith`, `moon_basalt`, `polished_moon_basalt`), titanium (`titanium_ore`, `raw_titanium`, `titanium_ingot`), the tablet
  (`archive_tablet`, the item) and above all the Warden's tendril (`warden_tendril`). "Moon rocks" and "stone" are read from a dictated message. The ground covers a whole world, so
  show it as a wide view on the Moon, old beside new, by day and in shadow, and look for repeating patterns.
- **Leave as they are:** the gate, its keystone and gatestones, and all bricks and pillars.
- **Start screens:** First Light approved from the pictures ("looks very good").

**Split over the two windows of the night (Sanchit, 2026-12-23: use both, 12:41 am to about 5:40, then to about 10:40)**

| Session | First window, from 12:41 am | Second window, from about 5:41 am |
|---|---|---|
| Combat | Heartwood's sounds in new directions; the full freeze in gold and the gold running off at the end; the halo alone and cheaper | The real dash for Galeforce and Rocketbelt; the gauntlet holding a shield or torch |
| Shaders | Film as the default with Adventure's water; Frost helium without its glow in the hand | The Moon's rocks, titanium, tablet and tendril; Film in motion, in rain and with bosses |
| Start screens | First Light with the whole pack; the rune page | The skill page, the library's page and block |
| World leak | The teardown and its proof with ships | The frame rate against plain Minecraft, then the costs of our own parts |
| Mobs | Done: three Tender designs, and the shortlist of mob mods | Three rough directions for Pip and his four hunters |
| Main | The TeamsOffliner test | The login mods compared; everything gathered for him by the morning |

A job that ends early takes the next one in its row at once. What is not reached stays in this order.

**Night rules (Sanchit, 2026-12-24, about 1:30 am: "dont let any session stop for the decisions. you take the decision till i am back, and watch the usage regularly")**

- No session waits for an answer: it takes what it would recommend, notes it with the reason, and goes on. What it cannot choose goes to the main session, which decides.
- Every choice made this way can be changed in the morning; the main session lists them below.
- Not decided for him: merging, pushing, downloads, installs, new mods, deleting what others made, the real server, the free reset. Those wait on the morning list, and the session works on something else.
- **Turns at the game:** who has just had the lock lets the longest-waiting session go first, and waits at least 60 seconds before asking again (asked for by the world leak session: the fastest poller won every time).
- 86% of the 5-hour limit: commit and end. 90%: stopped. 95% is the hard end. Restart at 5:41 am, one minute after the reset.

**Decided for Sanchit in the night** (each can be changed; the reasons are in the session's own document)

- *World leak:* the shipped Distant Horizons settings stay as they are for now. A half fix raises the average and keeps the freezes.
- *Start screens:* behind a page the game is darkened, not blurred; the library page has a new layout; the stat sheet was redrawn with the other pages; the pages use First Light's letters
  (`rune-system.md` section 10, `claude/hd-screens`).
- *Hunters* (`docs/progression/hunters-fight.md`, on paper only): a team may also spare Pip at the end of the fight; if everybody dies the fight starts from the beginning; it happens where Pip finds
  you, not in a fixed arena. The mobs session and the main session both recommend these three.
- *Drops of the hunters* (end of `mobs.md`, on paper only): every drop is a second way to something that can be made today, nothing gets dearer; Pip's heart finishes one item, the Protean Mask, and does
  not stand in for other bosses' hearts; sparing him gives his lead, which does the same.
- *Shaders:* rain is clear and takes the light round it, snow is white (`shader-themes.md`).

**Morning list: only he can say yes**

- **Distant Horizons is why the pack is slower than plain Minecraft.** Measured by the world leak session: forest 211 fps plain, 84 to 129 as shipped, 349 to 374 without it. Allow one download of
  version 3.0.3 to measure, or take the mod out now. The session would measure 3.0.3 and take the mod out if it still freezes.
- **The login mod for friends without an official account:** may MixAuth 1.4.0 (3.1 MB, Modrinth) be downloaded and tested on the local server? The comparison is below.
- **Which hunters:** `design/mobs/hunter-directions.png`, three directions, and the walk of one hound beside it. The mobs session and the main session both recommend the third, "the empty leads". It adds three things to
  the story: Pip was left holding the leads, the four come from his line, and each wears a bell, ribbons, a red rag or a glass.
- **A possible fault in today's bosses** (read in the code by the mobs session, not tried in a game): a boss may come back with too little health after its chunk unloads or the server restarts. The
  session put up a card to check and fix it; he starts it, or says to do it here.
- **New at 6:55 am, about the freezes:** the shaders session had them without Distant Horizons too, with shaders on, and never in its own lab. The mod may only set them off. The world leak session looks for the
  cause now; until then the averages stand, and what to do with the mod waits.
- **FTB Chunks is out, on `claude/no-ftb-chunks`** (`f9b8404a`, built, not seen in a game). To see first: a server on a copy of a beta.2 world with a party and a claim; the claims stop protecting anything, and
  chunks kept loaded no longer are. At the release he takes the jar out of Ascension Dev.
- The Mojang Studios logo while the game loads (start screens would show it briefly, read from the player's own game files, never shipped by us).
- Colorwheel's download (shaders), and merging or pushing any of the branches.

**Answered by Sanchit, 2026-12-24, about 7:30 am: "yes to all downloads let mojang come. I want to still see hunter part myself i will comment on that"**

- **Downloaded for testing** into `run/approved-downloads/` (ignored by git), from Modrinth, checksums compared: Distant Horizons `3.0.3-b-1.21.1` (a beta by its own label), MixAuth `1.4.0`, Colorwheel `1.3.3+mc1.21.1`
  (fits our Iris, Create and Sable by its own list). The yes is for downloading and testing. Whether one goes into the pack or onto the real server is asked again with the result.
- **The Mojang Studios logo is shown** while the game loads: briefly, read from the player's own game files, never shipped by us. Start screens builds it.
- **The hunters wait:** he looks at the drawings himself and will comment. Nobody goes ahead with a direction before that.
- **One session at a time since the restart** (the laptop hung at 7:13; memory, heat and the graphics driver looked normal in the last measurement, so the cause is unknown). Order: combat; start screens (pack builders, then the logo);
  shaders (full builds, then Colorwheel); MixAuth on the local server (main session); world leak last, when he has left the PC (Distant Horizons 3.0.3, then the cause of the freezes).

**Combat, done 2026-12-24, about 7:40 am** (`claude/combat-spectacle-0370c0`, `f4fc0f2`, not merged or pushed): the yew bow in the game (20 of 20 sound checks), the real dash, the freeze in full gold, twelve brighter drops from
0.60 down to 0.06 ms a frame. Films and sounds sent to Sanchit; he has not answered yet. Left: from the side the gauntlet's claws poke through a shield, and the body jumps out of its pose when the freeze ends.

**Start screens, done 2026-12-24, 7:42 am** (`claude/start-screens-f9eaf6`, `f874101`, not merged or pushed): the Mojang Studios logo stands for about two seconds in First Light, seen in a client at 1280 x 720; both pack builders
count our jars from the build, and the server pack leaves out the seven that are only for the client. Merge order: start screens, `claude/hd-screens`, `claude/no-ftb-chunks` (`start-screens.md` section 10). Not seen: other window
sizes, and the start without the logo's file. Euphoria Patches put a link on the clipboard in a test run at 7:38.

**Shaders, builds done 2026-12-24, about 7:45 am:** the full builds of `claude/own-shaders-dd12f9` (`5feaf35`, 624 unit tests) and `claude/materials` (`d4ce5ff`, 616 unit tests) pass in their final state; not merged or pushed.
Everything rests from here until the limit resets at 10:40 am.

**Sanchit's feedback, 2026-12-24, about 7:46 am, on everything sent in the morning**

- **Liked, the look is settled:** titanium, the tablet, the library, the rune page and the other redrawn pages; Film ("completely love the shaders"); the dash from outside. Merging was not said, so it is still asked.
- **Left as they are:** the gauntlet's claws through a shield, and the body that snaps out of its pose after the freeze. No more time on either.
- **The hunters' look is rejected, all three drawings** ("those are not monsters... those are like dogs and random stick figures"). They must be real monsters: predators that look dangerous. He is open to a mod for them.
  Nothing more is drawn from `hunter-directions.png` and the Wardhound is not built. The fight itself (Pip leads four hunters, a sense each, Pip last with all their attacks) was his own idea and stands until he says otherwise.
- **The dash through your own eyes:** films in first person of a normal dash, a dash out of a jump, and a dash that is blocked (a wall, a mob, a ledge), with what the player sees and hears.
- **Distant Horizons:** he asks whether it was still loading when we measured. It may well have been: it asks the save for every chunk in 256 chunks around, and no reading waited for that to end. If the rate is good once it has
  loaded, slower minutes while loading are fine for him. Also to measure: what a render distance above 12 costs with it. He remembers a rendering fault as the reason for the old version; written down is only the damaged land
  of 2026-09-06, which came from a setting (`distantGeneratorMode`), not from the version.
- **The ship in the film jitters,** and the thrusters' smoke goes up and down. Two suspects: the lab's camera follows a rider's place once a tick (`ShaderLab.chase`) while the ship is drawn between ticks; and the smoke, which stands
  above the tail of a ship that should be climbing away from it. If the ship itself does it, it is to be made smooth.

- **Space is too bright, and the planets get lost in it** (7:50 am): "stars are not interactive. Our planets are going to be interactive, so they should be visible", and the planets' pictures should be better.
  What is there now: `SpaceStarField` keeps about 3,100 of 6,000 tries (vanilla about 780 of 1,500), all pure white at full brightness (vanilla at most half), each about 4 pixels wide at 1080p. From Earth, Planet 3 is 2.0 degrees
  wide (about 30 pixels) and Planet 4 is 1.1 (about 18). The planets' pictures are 64 x 64. To build:
  1. a calm star field: far fewer, most of them faint and small, a handful bright, and none right around a planet;
  2. planets that can always be found: a smallest size in the sky, a soft rim of light in the planet's own colour, and perhaps its name when looked at. Growing while you fly closer must stay, because it is how players find
     their way (`worlds-api.md` section 3, ADR-0010);
  3. planets in high quality: at least 512 pixels, original, by our own scripts, with Earth in the manner of First Light's, which he likes; a smaller copy far away, so that it costs nothing;
  4. pictures of the same places old and new, with and without Film, and what it costs a frame. Two branches already change this code (`LitSphere` in the world leak branch; `LitTextures`, `SkyBodyRenderer` and `SpaceSkyRenderer` in
     the shaders branch), so build on both together.

**Merged and pushed, 2026-12-24, about 8:05 am, on Sanchit's word:** start screens, the redrawn pages, our own shaders and the materials are in `main`. Together: the full build passes with 640 unit tests, and one scripted start of
the merged game drew Earth, space and the Moon under Film with no error from our mods. In that picture of space Earth is darker than the stars around it, which belongs to the space job. Not in yet: combat (his first-person films first),
world leak (measuring), FTB Chunks (one server start on a beta.2 world and one look in a client).

**Standing rule from Sanchit, 2026-12-24:** work that is finished and tested is merged into `main` **and pushed to GitHub**, without asking each time. Unfinished or untested work stays on its branch. The repository is public.

**Deleted on his word, 2026-12-24, about 8:15 am:** the 45 raw trailer recordings (`run/client/camera-takes`), every trailer film in `build/trailer` (the released ones are on YouTube), and the five alpha server packs; about 7 GB.
Kept: the trailer's music, cards and thumbnails, and the server pack of beta.2 (beta.1's is deleted too, on his word).

**Standing rule, cleaning up:** a session deletes its own test pictures, films, copied worlds and unpacked mod files when a job is done, and keeps only what the documents show or what Sanchit has still to judge.

**The order, changed by Sanchit at 8:20 am as he left for the office** (the numbers are those of the list below): "4 5 are quick wins so faster merge into main and 3 is a better qol fix before to be done", the mobs at the very end.

1. MixAuth on the local server (4). What a script can test comes first; an official account's login needs him at the keyboard, in the evening, and only then does it go into the server pack on `main`.
2. World leak (5): Distant Horizons 2.4.5 loading and loaded, then the freezes. Its finished fixes (the world leak, faster space) are merged and pushed once they are tested on the new `main`; they need not wait for the freezes.
3. Combat (1): the first-person films of the dash. Short, and the branch can be merged after them.
4. Shaders (2): the ship's jitter, then space, then Colorwheel. On top of the new `main`.
5. Hunters (3), last, research only. He is open to **both**: a mod that exists, or a boss of our own that learns from what makes good monsters good (how they move, hunt and look; never copying a model or a texture).
   Bring both ways with pictures. Building starts when he is back.

**MixAuth, tested 2026-12-24, 10:43 to 11:02 am (main session; the local test server, two real game windows, players without an official account; architectury and the three FTB mods, not yet the whole pack): 43 of 44 checks, and
the one miss is a safety rule of the mod.** The server runs with `online-mode=false`, the mod checks the official names itself. Setting: `config/mixauth-server.toml`, shortest password 8 (the mod's own default is 1).

- **Before the password** a player is blind, cannot walk, chat, or use a command other than `/register` and `/login`, and sees an empty inventory. Too short, common and mistyped passwords are refused. After it: everything back, items,
  party and login survive a restart, and a party with a quest done together works **without TeamsOffliner**.
- **A wrong password three times** throws the player out and keeps the name out for five minutes. **An official name without its account** ("Notch", tried here) stays out.
- **Within 24 hours no password** from the same address, but only while one player without an account uses that address: with two behind it, the mod asks (that was the miss).
- **Weak sides, all only for friends without an account:** somebody who joins under such a friend's name throws the friend out of the game before giving a password, and can keep them out by typing three wrong ones; Minecraft writes the
  password readably into `command_history.txt` on the player's own computer (it is not in the server's log); menus of other mods open before the password, and nothing in the mod stops what they send (read in its code, not tried).
- **TeamsOffliner is still of use for one case:** a friend whose launcher makes up its own id (not the usual one from the name) has the broken party screen. Official players should not need it; that shows in the evening.
- **Still to do:** an official account's login, with Sanchit at the keyboard; the whole beta.2 server with it is prepared in `run/evening-server` (address `localhost:25571`). Then a copy of the real world, then the server pack.
- **The whole beta.2 server starts with it** (11:18 am, 25 seconds, the same 17 errors as without it, all from other mods' own test recipes). Started once more **without FTB Chunks on a world that has its data**: it starts, the parties are
  there, the world saves, and the only word about FTB Chunks is that it is missing. So `claude/no-ftb-chunks` now needs only its look in a client.

**Merged and pushed, 2026-12-24, 11:40 am: the world leak branch and FTB Chunks' removal** (`65825b66`). Full build with 640 unit tests, one scripted start with no error from our mods and no word of FTB Chunks. Our HUD looks the same before
and after (seen side by side in the measuring runs; `runDevClient` does not load the HUD module, so a start through it never shows our HUD) and costs half. Without Distant Horizons, average frames a second, one 12-second reading each:

| Scene | Plain, distance 8 | Pack, 8 | Plain, 12 | Pack, 12 (what we ship) |
|---|---|---|---|---|
| Forest | 397 | 515 | 200 | 471 |
| Village | 326 | 412 | 182 | 346 |
| Nether | 501 | 488 | 241 | 438 |

Still with that session: distance 16, Distant Horizons 2.4.5 loading and loaded, the far land with its drawing on and off, the freezes.

**Sanchit on the first-person films of the dash, 2026-12-24, about 12:10 pm:**

- **A dash goes through mobs**, as now. Into a wall it stops half a body in front of it (checked: 3.20 blocks run where the wall stands at 3.50), so nobody is stuck in it.
- **Both dash sounds are rejected:** Galeforce plays the game's own firework launch, Rocketbelt its firework blast. "Take help from league if you can or we need to think better for the persona of these weapons." So: first who the item is,
  then its sound; learn from how League stages them, copy nothing. Three versions each, under the real film, for him to pick.
- **Endless Hunger** exists in the new look (pictures sent); he likes them, and wants **no film** of it (12:25 pm). A table of all legendaries that still play an ordinary Minecraft sound follows, for him to decide.

**Sanchit on the first pictures of the new space, 12:25 pm:** the planets are "clean and high res so thats good". The red belt between day and night on Earth "doesnt look that good": it goes, a soft edge instead. Still to repair before the
merge: with shaders off, space is black.

**The next release is 1.0, without Planet 5 (Sanchit, 2026-12-24, about 12:25 pm; ADR-0038).** Planet 5, the hunters and all new mobs are parked until nothing else is left: job 3 below does not run. The list is
[`version-1.0.md`](version-1.0.md).

**Planet 5's boss picked up again, on paper only (Sanchit, 2026-12-26, evening):** "how about we continue on the research on the planet 5 boss... good design and all. Also maybe lore joining and designing". Done the same evening:
five new monsters as real predators with pictures and a short film, the fight for the new bodies, and how the four join the story. All of it is a **proposal** until Sanchit says yes: [`the-pack.md`](../docs/progression/the-pack.md) and, for the
story, [`the-pack.md`](../docs/lore/the-pack.md) under lore. Nothing is built, and building was not asked for.

**The jobs:**

1. Combat: the first-person films of the dash.
2. Shaders: the ship's jitter (is it the camera, the ship or the smoke), then space (stars and planets, above), then Colorwheel.
3. Mobs, on the web only, so it may run beside a game: mods for 1.21.1 NeoForge with real predators, with pictures, licence and what each brings. No download before he has seen them.
4. MixAuth on the local server (main session).
5. World leak, when he has left the PC: **only Distant Horizons 2.4.5, the version we have** (Sanchit, 2026-12-24, about 8:15 am: "let's just keep the old version", because land looked broken far away with the newer one). No newer
   version is downloaded or measured; the 3.0.3 file is deleted. Measure 2.4.5 while it loads and again after it has finished, how long that takes, and at render distances 8, 12 and 16. Then the freezes.
   He also saw land broken in the far distance in our own pictures. Those were made with 2.4.5 installed, and the lab's settings have its drawing switched off, so look where the land ends with it on and off, and show him both.

**Paused 2026-12-24, 07:15 am, by Sanchit: the laptop hung and is restarted.** All timers die with it; nothing restarts by itself. When he writes "continue": see that the lock is free, start world leak (the cause of the
freezes; window hidden, then ZGC), combat (its game run: yew, dash, grip), shaders (what it still owes) and start screens (the pack builders and First Light's two jars) **one after the other, not all at once**, and
set the limit checks again. Mobs waits for the pick of the hunters. The pictures and the film for him are in the shared notes folder.

**TeamsOffliner, tested 2026-12-24 (main session; a local test server without account checks, two real game windows, one "official" player whose id does not come from the name, one without an
account; with architectury, ftb-library, ftb-teams 2101.1.11 and ftb-quests, not the whole pack)**

- **Works with or without the mod:** both join, one makes a party, invites the other, the other joins by the command, and a quest one of them finishes counts for both. The party is still there after a restart.
- **Broken without the mod, right with it:** the *official* player's own party screen. FTB Teams does not find them in its list ("Local player id ... was not found"), so the owner of a party has no button to invite or
  to manage members, and sees a red cross instead. The player without an account has no fault either way. So it is the official players who need the mod.
- The mod is one small client class: no network, no files. The error line in the log stays, because the mod acts after it.
- Not tested: the Accept button by mouse, friendly fire between the two, the whole pack. The names are not safe without a login mod: on such a server anybody can take anybody's name. That comes next.

**Login mods compared, 2026-12-24 (main session; from their public pages and problem reports only, nothing downloaded; all for NeoForge 1.21.1)**

| Mod | Official player | Player without an account | Who installs it | Against it |
|---|---|---|---|---|
| **MixAuth** 1.4.0 (3.1 MB, LGPL, updated 2026-12-10) | checked with Mojang while joining, no password, **keeps the real id** | `/register`, `/login`; frozen, blind and with a hidden inventory until then; no password for 24 hours from the same address | server only | young (since 2026-07-06, 3,182 downloads); no problem reports, which can also mean few users |
| DirectAuth 1.3.3 (13.8 MB, MIT, updated 2026-12-14) | password first, then `/online` once; plays under an offline id unless an admin changes it | the same commands; holds back what other mods do before the login, tested with many mods | server only | our players' progress would have to be moved; an open report of an official player who lost their inventory |
| PAuth 1.0 (41 KB, CC-BY) | checked with Mojang, keeps the real id | `/register`, `/login` | server only | one version from July 2026, 334 downloads, nowhere to report a fault |
| TrueUUID 1.3.0 (260 KB) | checked with Mojang, keeps the real id | **no password at all**, only names already verified are protected | server and every player | does not solve the impostors |

- **Recommended: MixAuth.** It is the only one of the three with passwords that keeps the real ids by itself and is still looked after, so progress on the server should stay where it is.
- **It may make TeamsOffliner unnecessary.** The fault comes from the server giving an official player another id than their own game has; MixAuth gives them the same one. This is reasoned, not tested.
- If he says yes: download that one file, set the shortest password from 1 to 8 letters, test the password side on the local server, then the official side **with Sanchit at the keyboard**, since only his own
  account can prove it; after that on a copy of the real world, and only then on the real server, with a backup. A friend must not pick a name that belongs to an official account.

**Where each session stopped, 2026-12-24 03:38, at 89% of the limit (all committed, nothing merged or pushed)**

- Combat, `407e7dc`: the glow made cheaper, the dash and the shield grip built. The yew is **not in the game yet** and comes first at 5:41; the last change to the grip has never been compiled.
- Shaders, `57aef8e` and `claude/materials` `5fe278b`: owed are the frame rates after the last fixes and a full build of the shader branch.
- Start screens, `4ffaed5` and `claude/hd-screens` `27548f7`: the four pages have not been seen with the whole pack nor on a server; why the library is no faster is open.
- World leak, `61529b1`: next are the cause of Distant Horizons' freezes from its settings, the End's extra millisecond, the other mods in halves, a planet seen close after the drawing change.

**Waiting for his pick (sent 2026-12-23, about 21:50)**

Nothing at the moment.

**Where each session stopped, 2026-12-23 22:04, at 90% of the limit (all committed, nothing merged or pushed)**

- Combat, `5326989`: all six wishes built. Left: the gold should run off at the end of stasis; new wing pose seen with shaders off only; the ultimates have no key and no look.
- Start screens, `e7ef0a7`: First Light runs in the game. Left: a run with the whole pack, a screen of ours failing while open, then the rune, skill and library pages.
- Shaders, `claude/materials` at `f7a9f19`: helium in three looks, 42 textures redrawn. Left: the themes in motion, with bosses and effects, and in rain.

**Decided by Sanchit, 2026-12-22**

- Planet 5's predators each hunt by one sense ("one breed, one sense").
- Planet 5 is **The Hunt**, and all eight questions of its design are yes, Tacita's childhood there included. The Mirror ending is not approved by that.
  Two story pages need a small edit to match: `what-the-warden-keeps.md` (the war with the rot has to last about twenty years) and
  `the-ending-and-names.md` (the pup at the seal).
- Legendary items less pixelated, "kinda hd" (his idea): Heartwood of Pallas first, then all the others: held weapons,
  icons, and worn armour last, once he has seen the rest. Each item keeps a dev switch between old and new.
  **The smooth Heartwood bow is the approved look for all of them** (seen in pictures, old beside new, not yet in his own game).
  The purple enchanted shimmer comes off all of them (Sanchit, 2026-12-23), because it hides the new colours.
- Combat, all six picks of the design: ultimates come from the rune path and are drawn with the held weapon; 80 seconds of fighting fills one, then 5 minutes'
  rest; finishers start with sneak and right-click, never on bosses or players; a finisher gives a 5% heal and 5% charge at most every 20 seconds;
  Heartwood's Hunt pierces; Vanguard's ultimate is a giant falling weapon.

## The list

| # | Idea | In one line | First result |
|---|---|---|---|
| 1 | Our own shaders | Ours from zero, made for our worlds, since the packs we ship break them | A proof, then go or no-go |
| 2 | Wild ideas | An agent told to invent without limits, and a second one that sorts | 100 raw ideas and a top ten |
| 3 | New mobs and monsters | What to add for Planet 5, and to freshen the worlds we have | A shortlist per world |
| 4 | Planet 5 | Lore, design, and the one thing no other world of ours has | Three pitches, one recommended |
| 5 | Combat spectacle | Abilities that look as good as they work, ultimates, grabs and finishers | A design, then one item finished |
| 6 | Our start screens | From the first loading window to the pause menu, in our design | Mock-ups to choose from |
| 7 | Voices | Text turned into speech for the tablets, NPCs, mobs and bosses | Samples of three voices |

"The next part" is read as Planet 5, the predator world (ADR-0028), because the mob idea says a new planet will use it.

## What we know already (checked 2026-12-22)

- **Shaders.** The faults on record are toothed planet edges and an amber haze for the Moon's sky (`pack/launch/KNOWN_ISSUES.md`);
  ships have never been looked at. The Iris in the pack does read `dimension.properties`, the file that lets a shader pack give a
  modded world its own look. The Complementary licences forbid changing those packs, so ours starts from nothing. Some faults may
  sit in our own renderers (`modules/worlds/.../client/`), and fixing those helps every shader pack.
- **Voices.** The machine has an RTX 4060 Laptop with 8 GB, 24 GB of RAM, Python 3.12 and ffmpeg. The lore already has a speaker:
  "the voice", the Observers lying in Tacita's name on the tablets of the Moon, the Nether and the End.
- **Start screens.** The first window is NeoForge's, set by `earlyWindowProvider` in `fml.toml`; other mods for 1.21.1 replace it, so
  it can be done. The title theme exists. There is no title screen, loading screen or menu of ours.
- **Combat.** The abilities are server logic. The only effects drawn by our own code are the beam on a dropped legendary and the
  magic-hit tint; about twenty abilities and runes send the game's own particles, and the combat module has no particle of its own. The pack already carries player-animation-lib (for Better Combat).
- **Mobs.** We have no mob of our own. The pack has Cataclysm (its Earth bosses are held for later planets), Enderman Overhaul and
  GeckoLib.
- **Planet 5.** Decided: it is the predator world, the Sealers bred the keepers there and shipped the cages from the End's quay to it
  (`docs/lore/the-end.md`), and its position is 50,000 blocks out (`docs/technical/worlds-api.md`). Everything else is open.

## Running together

Sanchit's call (2026-12-22): all seven at once, to use the doubled limits and the free reset before the 25th, then slow down.
What that changes:

- **Planet 5 and Combat** wanted the wild ideas and the mob shortlist first. They start without them, and read `docs/ideas/wild-ideas.md` and
  `docs/progression/mobs.md` before finishing if those exist by then. The main session passes on anything that lands late.
- **Voices** starts from the tablets, bosses and mobs that exist. Planet 5's lines come after its story is agreed.
- **Shaders, Combat and Start screens** each have a worktree and may build one proof on their own branch before the first stop.
- **If the usage limit stops a session**, the main session continues it after the reset. So keep your document current as you go, not only at the end.

**Two stops for Sanchit in every session.** First, research ends in one document with its questions, and he picks. Second, what gets
built stays on its own branch until he has seen it in the game and says merge.

## Who does what

| Model | Used for |
|---|---|
| Opus 5.6, Extra effort | The seven sessions: design, lore, shader code, hard faults. The main session's reviews |
| Sonnet 5.6 | Helpers inside a session: run builds and tests and report, sweep the code for a pattern, compare mods and licences, judge the wild ideas |
| Haiku 5.5 | Small checks: find files, read logs, collect lists, check that links and ids exist |

The main session builds nothing itself. It writes briefs, checks results against the code, brings Sanchit the decisions, and merges on his word.

## Rules for every session

1. Read `CLAUDE.md`, the ADRs it needs and this file first. The architecture, performance and cadence rules there are hard.
2. **Touch only your own files** (table below). Stage explicit paths. Never push.
3. Wild ideas, Mobs, Planet 5 and Voices share the main checkout: write only your own files, commit nothing, switch no branch (the main session
   commits). Shaders, Combat and Start screens commit to their own branch in their own worktree.
4. **One heavy job at a time on this machine**: a Minecraft client, a dedicated server, or voice generation. Take the lock first with
   `mkdir E:/code/Project-Ascension/run/heavy-job.lock` (it fails if someone holds it) and write your session's name in a file `owner` inside it.
   Remove it when the job ends, also when it failed. If it is taken, do other work and try again later. Never remove another session's lock while
   that session is working. Batch changes into one run. Build only the module you changed, and never run `gradlew --stop`, which stops the others too.
5. Ask Sanchit before downloading anything, and before adding a mod to the pack.
6. All art, sound and writing is original. No copied textures, no game's or person's voice.
7. No co-author or "generated with" line in a commit.
8. Say what was seen in a client, what was seen on a server, and what was only compiled.

| Session | Owns |
|---|---|
| Shaders | a new `shaders/` folder, `pack/shaderpacks/`, `modules/worlds/.../client/` renderers, `docs/technical/shaders.md` |
| Wild ideas | `docs/ideas/wild-ideas.md` |
| Mobs | `docs/progression/mobs.md`; later its own new module |
| Planet 5 | `docs/lore/planet-5.md`, a new ADR, `docs/progression/planets.md`; later the planet's data |
| Combat | `modules/combat/`, `modules/compat/bettercombat/`, `docs/progression/combat-spectacle.md` |
| Start screens | its own new module, `design/start-screens/`, `docs/technical/start-screens.md` |
| Voices | its own new module, `tools/voices/`, `docs/lore/voices.md` |

---

## Brief 1: our own shaders

**Goal.** Find out whether we can make a shader pack that is ours and that our worlds look right in. If yes, build it.

**Do first (the proof).**
1. Reproduce the known faults under Complementary with the existing screenshot scripts, and find the cause of each: our renderer or the shader pack.
   Look at Earth, space, the Moon, the Nether, the End's belt, and a Create ship.
2. Write the smallest pack of our own that loads in Iris with no errors and draws those same scenes correctly: sun and shadow, sky, water, fog.
   Use `dimension.properties` for the worlds. Write every line; read other packs for how the format works, never for code.
3. Take the same screenshots with shaders off, with Complementary and with ours, and measure frame rate for each on this machine.
4. Check what Create's renderer (Flywheel) and Distant Horizons do while the pack is on. Flywheel falls back to "off" today.

**Stop and report.** The pictures side by side, the frame rates, the cause of each fault, and a go or no-go. Go means our scenes are correct,
no shader errors, and it is no slower than Complementary. If it is a no-go, the fixes to our own renderers are still worth keeping.

**Then, on a go.** One look per world, agreed with Sanchit from pictures: hard black shadows on the airless Moon, rot haze in the Nether, the belt's
bright core in the End.

## Brief 2: wild ideas

**Goal.** Ideas nobody here would have had. Quantity and strangeness first, sense later.

**Do.**
1. One Opus agent at Extra effort is the dreamer. It gets one page on what the game is and nothing about what is hard. It writes 100 ideas in at
   least ten areas (worlds, weather, bosses, ships, death, friends, sound, the voice, things that break the fourth wall, things that happen once
   per server). It changes point of view every ten ideas: a six-year-old, a speedrunner, a horror director, a Warden, a bored streamer, a physicist.
   It never says an idea is impossible. At least twenty must be ones it thinks are too much.
2. One Sonnet agent is the judge. It deletes nothing. It sorts every idea into *do it*, *needs a twist* (and writes the twist), or
   *glorious nonsense*, with a guess at the work involved.
3. Mark which ideas fit Planet 5, mobs or combat, so those sessions can pick them up.

**Done.** `docs/ideas/wild-ideas.md`: a top ten in a paragraph each, then all 100 with the judge's sort. No code.

## Brief 3: new mobs and monsters

**Goal.** A shortlist Sanchit can choose from: what hunts you on Planet 5, and what freshens Earth, the Moon, the Nether and the End.

**Do.**
1. Have Haiku list every mob the pack already contains and where each one spawns today, Cataclysm and Enderman Overhaul included. Say which are unused.
2. Have Sonnet survey mob mods for NeoForge 1.21.1: what they add, licence, last update, whether mobs can be taken one by one, known clashes with our stack.
3. For each world propose three to six mobs. Give each a job no other mob there has, how it behaves, how you beat it, what it drops and why that matters,
   and what it is in the story (`docs/lore/what-the-warden-keeps.md`).
4. For each, say reuse, reskin through a compat jar, or build our own, with the cost. ADR-0003 applies: a Tier 1 module cannot need GeckoLib.
5. Name one mob to build first as the test of our own model, animation and AI pipeline.

**Done.** `docs/progression/mobs.md` with the table and the questions for Sanchit. No code and no new mods.

## Brief 4: Planet 5, the predator world

**Goal.** A world with its own story, its own rule for staying alive, and one thing none of our other four worlds has.

**Read.** `docs/lore/` (start at `what-the-warden-keeps.md`, then `the-end.md`), `docs/technical/new-planet-checklist.md` section 1, ADR-0018, ADR-0028,
`docs/progression/planets.md` (its notes still describe two different Planet 5s; fix that), and the results of briefs 2 and 3 once they exist.

**Do.**
1. Write three pitches that differ in kind, not in colour. Each gives fantasy, threat, constraint, objective, prize, mastery loop, survival rule,
   movement, unique resource, main structure, boss, and what you see from space.
2. Recommend one, and say plainly what in it is new for this game.
3. For that one, outline the lore: what the cages became, what the Sealers left, what the voice lies about here, and what Planet 6 is set up to be.
4. Say what it reuses from the Moon, the Nether and the End, and what needs new code.

**Done.** `docs/lore/planet-5.md` and a proposed ADR, both awaiting Sanchit. No world is required to finish the game (ADR-0018), and that stays true.

## Brief 5: combat spectacle

**Goal.** The abilities already work. Make them worth watching, then add rare moments: ultimates, and grabbing a mob to finish it.

**Do first (the design).**
1. List every ability and rune effect with what the player sees and hears today. Mark the ones that show nothing.
2. Set one visual language: what each rune path and damage kind looks like, how long an effect lasts, how much of the screen it may cover, and what
   other players see. It must read with shaders off and on.
3. Design ultimates: how they charge, how rare they are, which key, and whether they come from the item, the rune page or both. Compare at least three systems.
4. Design finishers: grab a weakened normal mob and end it, with a magic version. Say what happens with bosses (never), other players, teammates, lag,
   and being hit during it. The server decides; the animation follows. Animation goes in a Tier 2 jar, since the library is a third-party mod.
5. Show the balance cost with `tools/time-to-kill.py`. `tools/check-balance.py` must still pass.

**Stop and report** with `docs/progression/combat-spectacle.md`.

**The proof.** On your own branch, finish one legendary completely: effect, sound, camera and all. Sanchit sees it in the game before the other 25 are touched.
Ultimates and finishers are not built until he has picked a system.

## Brief 6: our start screens

**Goal.** From double-click to standing in the world, everything looks like Project Ascension.

**Scope, in the order a player meets it.** The first loading window (NeoForge's), the loading screen with the progress bar, the title screen, world select
and create, world loading, the pause menu, death, disconnect. Settings screens keep their layout, since other mods add to them.

**Do first (the design).** Two or three directions as mock-ups in `design/start-screens/`, made from our own art: the gate, the mark, our planets, the
beta logo work. The title theme is already written, so the title screen should be cut to it. Check Mojang's rules on the logo and on brand use.

**Technical.** A new Tier 1 module, with no mixins and no dependency on FancyMenu or the like (ADR-0003). A piece that needs a mixin goes in a Tier 2 jar with an ADR.
Prove the first window early: it loads before normal mods do, and it is the likeliest piece to fail. If it does, the pack must still start.
Mod buttons other mods add must stay reachable. Check at 1280x720, 1920x1080 and GUI scales 2 to 4.

**Done.** Sanchit picks a direction from pictures, then it is built and seen from launch to world.

## Brief 7: voices

**Goal.** The world speaks, starting where the story already has a speaker.

**Do first (samples).**
1. Compare text-to-speech models that run on this machine and whose licence lets us ship the sound: Chatterbox and Kokoro first. Read each licence at its source.
   XTTS v2 and Fish Audio look non-commercial, so leave them out unless the source says otherwise. Check CurseForge's rules on AI-made content.
2. Ask Sanchit before downloading a model.
3. Make three short samples: **the voice** reading a Moon tablet (kind, a little too kind), the one true tablet in the End (the Sealers' record, human and tired), and a
   boss's line. Finish them with ffmpeg: room, distance, wrongness.

**Rules.** Sound files are made ahead of time and shipped; the game never generates speech. No real person's or character's voice is copied. Every line has a
subtitle and its own volume slider, and a player can turn voices off. Mobs speak rarely, with cooldowns.

**Then.** Write `docs/lore/voices.md`: who speaks, when, how often, and the script. Tablets first, then bosses, then villagers and Planet 5.

**Done.** Sanchit hears the samples and picks before anything goes in the game.
