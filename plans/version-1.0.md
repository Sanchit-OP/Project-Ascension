# Version 1.0

**Sanchit, 2026-12-24, about 12:25 pm:** "I want to release the next version not beta this wwill be version 1.0. I dont mind if we dont have planet in it 5. Its boss and full planet may take some time. As maybe this weekend me and my friends do
the play test. But rest things can go and we can make them better still right so lets part the mobs and the planet 5 for now for good and once we dont have work on anything else then we start on that." (ADR-0038)

## In it since beta.2, on `main`

Our own start screens, the redrawn rune, skill, library and stat pages, our own shaders (Film is the default), new Moon rocks, titanium, tablet and helium, worlds let go of when you leave them, faster space, our HUD at half its cost, FTB Chunks
gone. Combat (the yew bow, real dashes, the golden freeze) is merged and in its last check.

## Being worked on now

- [x] The two dash sounds: he picked Galeforce A (the gust) and Rocketbelt B (the turbine), 2026-12-24 1:20 pm. In the game since that day (`97e562c8`).
- [ ] **The runes, the character and magic, thought through again** (Sanchit, same message): some regrouping, Vein Breaker a small rune, the magic path better, Starfall's comet a new look ("trash"), magic damage itself. The combat session writes the
  proposal first (`docs/progression/power-rework.md`); nothing is built before he says yes.
  **His first answer (2026-12-24, 2:50 pm):** magic gets a stat of its own, yes. But which items carry it has to be thought through: one item pure magic, a few mixed, most stay physical. He likes the comet's drawing, but
  fears for the frame rate and for comets raining at a high attack speed, and would rather explore a **burn**, like Liandry's in League: your damage grows for every second in combat, 10% at most, and
  your damage burns the enemy for 2% of its max health as magic. No flames, only a sign on the enemy that something is eating it. "We can explore these type of ideas": a second proposal, no code yet.
  **The burn's rules (2:55 pm):** 2% of max health over three seconds, and a debuff of its own kind: only one burns an enemy at a time, so several players cannot stack it.
  **The burn's first drawing is rejected (5:15 pm):** "that look to much too extra ... Dot effect dont look like that". No shadow over the body. One shared piece for every damage over time, ours to call from anywhere ("we need a class or fuction which we
  can use as we need this effort everyehere"), with one quiet look, and nothing flashes or restarts when it is set again. The combat session builds that now.
  **The burn's look is picked (10:50 pm, from a film of the running game): Rising.** Two or three small sparks leave the body at each beat and the skin takes a breath of the colour, half as strong as in the film; smaller numbers; nothing between beats, nothing on a new hit.
  Open: it does not show on the Netherite Monstrosity yet, and five of 699 server checks failed (four stood too far from their boss, one beat wore armour out); changed, to be run again.
  **Yes to the plan (5:30 pm):** "I like the decisions you can build them as you metioned". The World slot (Vein Breaker, Scholar, Cloudstep), Not Yet for Vanguard, Magic Power (Ragefang pure; Darken Blade, Heartwood and Divine Sunderer mixed; Zonia's
  and Wizard's Agony carry the stat only), the burn as Aetherwright's third main rune with its two changes.
  **Built in the evening of 2026-12-24** on `claude/relaxed-hopper-69cf69` (ADR-0043, ADR-0044): the shared damage over time, the World slot, Not Yet, Magic Power, Slow Burn, Heavy Sky, the changed runes, the web's top, points back once, and the new look
  of Starfall and Arc. On `main` since `5bd60e49`. The burn "looks good" (2026-12-25). Open: his eyes on Starfall, Arc and the pages.
  **The runes looked through once more** (asked for on 2026-12-25, 0:06 am): a page with all 39 runes and a verdict for each, and twelve whole setups calculated and fought against real bosses (`tools/setups.py`, magic session). Four changes are proposed
  to him (Ambush only for the first hit on an enemy that looks away; a tenth of a boss's health counts as a kill; Cadence 20 to 12 percent; the World rune changes for free). First finding of the setups: late in the game healing outruns every boss.
  **His answer (0:45 am): the runes stay as they are for the play test.** "I don't mind it to be broken ... that makes it fun actually." None of the four changes is built.
- [x] **Bosses and mobs hit harder** (same message: "last time ... we just added the HP to be a lot more, not to damage"). Built and measured on a dedicated server, on `main` since `454970fe` (`docs/progression/balance.md` 2 and 5, `setups.md`). Clean hits a middle setup survives on Normal, before
  and now: Ender Golem 14 to 5, Ender Guardian 6 to 5, Ignis with full gear 12 to 7, Wither 38 to 8, Dragon 38 to 6; the Warden and the Monstrosity as before; one hit never takes more than 60%. Ordinary monsters +25% on the Moon, +50% in the Nether, +170% in the End, Earth unchanged.
  Two dials for the play test, `bossDamage` and `mobDamage` in `ascension_combat-mobs-server.toml`. 799 checks, none failed. Not tested: a real player, fights on Easy and Hard.
- [x] **Cataclysm's own limit on the damage its bosses take is off** (Sanchit, 2026-12-25, 10:36 am: "I want our max HP damage and all those things to matter ... we should not have the damage limit they have"). Ignis took 14 a second before Armor, the
  Ender Guardian 13, the Monstrosity 20, whatever one wore; six more bosses for later planets had it too. Four late setups dealt 4 to 13 a second to an Ignis that fights back with it, 19 to 58 without. `docs/progression/setups.md`.
- [x] **Ultimates and finishers, all set** (Sanchit, 2026-12-25, 10:36 am: "I love all the ultimates and all the finishes ... and all the sounds as well in that"; his yes to the design is from 2026-12-22, `docs/progression/combat-spectacle.md` 4 and 5; missing from this list until he asked). Built and filmed 2026-12-24 (section 13 there); a second player's view and a real boss are being looked at. **Both are in 1.0 for sure** (Sanchit, 2026-12-24, 3:25 pm), after the runes and magic.
  **His review (10 pm) is in [`combat-review-2026-12-24.md`](combat-review-2026-12-24.md):** the four ideas for ultimates stay, but the player's own body must act, in the third person, and grand; finishers are made new, by kind of weapon and with a
  pose; most item sounds are rejected (Wraithblade B is in, Unending Despair keeps the second half of A). Last Word is finished first and shown to him before the rest.
  **Last Word and the sword's finisher are set** (Sanchit, 2026-12-25, 0:33 am, after the films of window 8: "i really like the finisher and I love the ultimate as well"). On `main` since `c1819ee4`. Next, from 4 am on: the other three ultimates in the same way, and
  the finishers of the other weapons. Proposed from the ideas in `combat-spectacle.md` 14: axes Headsman, maces Nail, bows Without looking, spears Pinned, sickles Three more steps.
  **Built in the night of 2026-12-25, on `main` since `f8b326c8`:** Nobody Saw, Falling Sky and Hold Here made new in Last Word's way, and the five finishers by weapon with those picks; whoever falls sinks into the ground, without the game's white cloud. Films in the
  notes folder `combat-window-9`; he loves them all. 826 server checks, none failed; also tried on a sailing ship, left-handed (Last Word) and without the two animation mods. Not seen: two real clients, shaders, night, a slope.
- [x] **What ultimates and finishers do is made new** (Sanchit, 2026-12-25, 10:45 am; looks and sounds stay as they are). One number per ultimate, from the player's own stats and the same against
  everything: no share of a boss's health any more, because all four did the same to a boss and better gear changed nothing. **Bosses take it as true damage** (no Armor, no Magic Resist), everything else as
  magic damage. Last Word 12 x Attack Damage; Nobody Saw 8 x Attack Damage + 3 x Lethality to each of up to five; Falling Sky 50 + 9 x Magic Power; Hold Here 1.5 x own Health + Armor, less because it protects.
  A finisher heals 10% and fills 10% (5% each before). The rune screen says what each ultimate does. By calculation 8 to 23% of a late boss; before, 2 to 4%.
  Built and measured on a dedicated server: each of the four takes exactly its number off the Warden, Ignis, the Guardian, the Monstrosity, the Wither and the Dragon, also from 24 blocks off; 958 checks, none failed (`combat-spectacle.md` 6). The cards
  were seen in a client. Not seen: a real fight with the new numbers.
- [x] **A player's arrows always count in full on bosses** (Sanchit, 2026-12-25, 11:20 am). The game ignores a hit within half a second after another one, so an archer beside a friend with a fast sword did almost
  no damage. Only for bosses and only for players' arrows and tridents; the bosses' own rules (helmet, shield, distance) stay. The world-leak session builds it and proves it on a server.
- [x] **Darken Blade, made new: A, the Prisoner** (Sanchit, 11 pm: "the prisonor buddy ... omg i love it too much"). The blade is split and he is in the gap, veins run from a heart above the grip to a burning point; quiet at rest, bright right after a hit.
  Picked from pictures of the running game; built into the mod with its waking after a hit, on `main` since `837c2ea6`. **Set** (2026-12-25: "I love the darken as well"). The other design, the Ribcage, is dropped.
- [x] **The HUD, made new, before the release** (Sanchit, 10:35 pm): health, level, hunger, stats and what stands round them look like "a 1900s game ... not very modern friendly", while "we almost made all of our assets like AAA game level". Same standard as
  the pages and the smooth legendaries, no "kids game". Two directions from the running game to choose from: one of forged metal, one clean and quiet. The start-screens session, after the Gravity Sensor and Darken Blade.
  **Built in both looks, on `main` since `f8b326c8`** (2026-12-25): Forged steel by default, Clean by one switch in the mod's settings, with places for a horse, the name of a world in space, worn actives and what Not Yet still owes; 0.27 ms a frame, before 0.58. Seen in the merged game with a
  boss bar and in space. **His pick for everybody's first start: Forged** (2026-12-25, 10:20 am: "you pick the A forged"); Clean stays in the settings. The chat stands clear of it since `dd552426`.
- [x] **The Gravity Sensor's look** is rejected: "the block design is ass and low res" (5:15 pm). Redrawn in high resolution by the start-screens session. **His pick, 10:20 pm: B, the weight on a spring**, on `main` since `837c2ea6`. What it does stays.
- [ ] **Nobody stays seated when a ship changes worlds** (Sanchit, 3:25 pm: "everone gets off there seats"). Since `14432d48` (15 December, in beta.2) the server sits a rider down again, proved with one stand-in in a Create seat.
  **Checked with a real client the same day** (`SeatChecks`, ADR-0035): beta.1 has no such repair, beta.2 does and keeps everyone in ordinary seats through all four crossings, client and stand-ins alike. Mended now: seats on a turning Create part, and the
  seat at login. 44 checks, none failed, with a slow client on a slow line. Only Create has seats; a boat, minecart or animal on the deck stays behind. Open: seen by people, several real players in one ship.
- [ ] **A ship spins out of control where there is no gravity** (same message): the thrusters that carry it on Earth keep pushing in space, and nothing slows the turning. Ideas sent to him: ships steady themselves in space; lift that follows
  the gravity, by itself or through a sensor block. Also seen: on the Moon a ship falls with great weight (233 blocks in five seconds in `LoginChecks`), because only space has its own gravity data for ships.
  **He likes the gravity sensor block** (3:33 pm): a signal as strong as the gravity. Shape proposed to him: it stands between the pilot's lever and the lift thrusters and passes the lever's signal on, scaled by the gravity (Earth all of it, Moon a
  sixth, space none or a small floor one can set); with nothing coming in it gives the gravity itself, 15, 3, 0. It reads Sable's `dimension_physics`, so a new world needs no code; the Moon needs its own file there first (default is -11 for all).
  **Steadying** (he asked for a full explanation, no yes yet): a weak brake on turning, in space only. Sable gives `RigidBodyHandle.getAngularVelocity` and `applyAngularImpulse`, and a `universal_drag` for each world. Aeroworks, already in the pack, has a
  **Gyroscope** block that levels a ship when Create turns it; to try in space before we build our own. He has not played beta.2, so whether seats hold with real players is still unknown.
  **Built and measured (4:10 pm, `gravity-checks.txt` on a dedicated server):** the Gravity Sensor (`ascension_compat_sable:gravity_sensor`: showing, or passing on; a floor of 0 to 3) aboard one ship gave 10 on Earth, 0 in space and 2 on the Moon for a
  lever at 10, by itself after each crossing. The Moon pulls ships with 2.2 now, a fifth of Earth's 11. A bare ship in space, kicked to 75 degrees a second, still turned with 34 ten seconds later and rolled over; pushed off its balance point it went
  up to 113. The same ship with one Aeroworks Gyroscope at 256 rpm stood upright and still after four seconds and did not notice the push. So we build no brake of our own.
  **Both blocks are in the starter ship** and in the quest book (*One lever for every sky*, optional, on Wings), and the ship flew to the Moon and home by itself (`starter-spaceship.md`): a minute hands off in space tilts it 1.7 degrees at most.
  Left: a look in a client, a heavy ship (bigger ones need more Gyroscopes).
- [ ] Space: calmer stars, new planets, no red belt on Earth, and planets with shaders off: "I like the space now we can commit it" (Sanchit, 2:50 pm), so it stays as it is in those pictures, stars too. The ship's jitter had two causes, both mended on 2026-12-24 (ADR-0039 the smoke, ADR-0041 the ship's own clock), on `main`; he has not seen it since.
- Worlds from the beta do **not** have to work in 1.0 (Sanchit, 2:50 pm). No check of old worlds, no conversion; the release page says to start a new world.
- [ ] Distant Horizons 2.4.5: what it costs, and the freezes.

## To repair or settle before 1.0 (the main session's proposal)

- [x] **Bosses lost most of their health** whenever their area unloaded or the server restarted (the Ender Dragon 200 of 4,550), and a boss its own structure was built with never had its full health at all (Ignis 450 of 3,380). Mended 2026-12-24,
  proved on a dedicated server (628 checks, 0 failures; 24 failed before). **So nobody has yet fought most bosses at their real strength:** the play test decides whether that is too much.
- [x] **A player who logged out in space was found on Earth** at the next login. Understood and mended (ADR-0040): whoever logs out aboard a ship logs in aboard it, also after a restart, after the ship was put away and after the others took it to
  another world; if the ship is gone they wake at their bed. 24 checks on a dedicated server with stand-ins, seat and deck, none failed (3:01 pm). Not yet seen with a person.
- [ ] **The server at home, and its journal** (Sanchit, 11:50 pm: no paid hosting, Sanchit or a friend hosts): the ways compared and what to do in which order in [`hosting-at-home.md`](hosting-at-home.md). The journal is being built. Decided after midnight: IPv6 first and made safe; Essential as the stand-in for the first play test (four players, all with official accounts).
- [x] **MixAuth**, for friends without an official account: tested with stand-ins in the morning, and with Sanchit's official account on 2026-12-24 at 10:21 pm, on the whole beta.2 server (`run/evening-server`): in at once without a password
  (`mode=ONLINE`, the id is the official one), made a party, left, came back, still in it. Address for a test on the same machine: `127.0.0.1`, not `localhost`, which Windows turns into the other kind of address. Left, with the server part: a try on a copy of the real world, then into the server pack.
- [x] **The legendaries' new sounds go into the update after 1.0** (Sanchit, 2026-12-25, 12 pm). The rejected ones are switched off in 1.0 (`docs/progression/legendary-sounds.md`); the seventeen recordings are ready for the combat session.
- [x] **Essential is in the player pack of 1.0.0, and out again since 1.1.0** (Sanchit, 2026-12-26: played over IPv6 instead) (Sanchit, 2026-12-25, 12:20 pm: "start the build with essential as well. We releasing my friends are also gonna be downloading the latest version from curse forge only"): Essential 1.5.3 for NeoForge 1.21.1, client
  only, by its ids in `pack/curseforge-extras.json`; its jar is never bundled and the server pack leaves it out. Its buttons were grey boxes on our screens, because it draws them at the end of `Screen.render`, which ours replaced:
  `startscreens` now calls it while Essential is loaded, keeps **Host**, **Social** and **Settings** and hides the rest (`Essential.java`). Seen in a client on the title and pause screens; Host opens its welcome window. Not tried:
  accepting its terms (each player's own to do) and a friend joining through it.
- [ ] **The release.** Version 1.0.0; both packs are built (`build/pack/ProjectAscension-1.0.0.zip`, `build/server/ProjectAscension-server-1.0.0.zip`) and the server zip started once from a new folder. Left, all Sanchit's: the upload to CurseForge
  with the page text and the sixteen pictures (`build/gallery-1.0/`, captions in `pack/launch/GALLERY.md`), and their own Ascension Dev instance (FTB Chunks out, our new jars and the shader pack in). The tag `v1.0.0` goes on the uploaded state.
- [x] **Far arrows on Cataclysm's bosses** (Sanchit, 2026-12-25: "Yes, from anywhere"): `range_cap` is off for all ten in the pack's `cataclysm-common.toml`, guarded by `tools/check-balance.py`, proved on a server from 24, 40 and 60 blocks.
  The Ender Guardian's helmet (no arrow until half its health) and the Wither below half are stages of their fights and stay.
- [x] **Our own shaders were in no pack.** Found while writing the changelog (2026-12-25): `tools/build-curseforge-pack.py` took only the option files of other people's shader packs. Now it zips ours in as *Ascension Shaders*, off until a player picks it.

## For the play test with friends

Nobody has seen these working with people, and a script cannot judge them:

1. Two and more players at once: a party, a shared quest, sharing air, no harm between teammates, somebody who joins late.
2. The starter ship with a person at the helm all the way to the Moon, landing, and back; air inside a ship under way.
3. The strong weapons, runes and skill points against the real bosses: too easy, too hard, too slow?
4. Mobs on Normal at the very start of the game.
5. The oil chain (pumpjack, tower, kerosene in a thruster).
6. How it runs on a friend's weaker computer, and with a graphics card that is not from NVIDIA.

## Parked, until nothing else is left

Planet 5, Pip and the hunters, every new mob, and the research for them. The voices for the world and the phone line rest as before.
