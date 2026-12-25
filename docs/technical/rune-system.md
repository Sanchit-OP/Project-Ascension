# The rune system

> **Design, 2026-10-15**, by the rune session. Built on the research in
> [`docs/progression/rune-research.md`](../progression/rune-research.md) and the keystone
> brainstorm in [`keystone-ideas.md`](../progression/keystone-ideas.md). The structural choices are
> in [ADR-0020](../decisions/0020-rune-pages.md). **Sanchit's answers of 2026-10-15 are in §13**;
> what is still open is marked there.
>
> Replaces `combat-api.md` §7. Every number is a placeholder (`combat-api.md` §3): Sanchit balances
> by playing, and every number lives in a data file.
>
> **Audited 2026-10-22:** every rune has a verdict and a proposed change in [`docs/progression/rune-audit.md`](../progression/rune-audit.md)
> (most numbers were sized for a 7-damage sword and had gone stale; the changes were made the same day, see the next box).
>
> **Reworked 2026-10-22 (Sanchit, after the audit, `docs/progression/rune-audit.md`).** The numbers were sized for a 7-damage sword and 20 health:
> flat figures became percentages (Conqueror's Resolve, Relentless Strikes, Clarity, Cadence, Second Wind, Plating) and the sizes went up (the tables below say
> what each is now). Reworked: **Ambush** (a primed strike with Lethality scaling), **Momentum** (heals from the damage before Armor), **Arc** (charged until
> the fight ends, four strikes a bolt), **Starfall** (150% of Attack Damage, and its cooldown can no longer empty itself against a fast magic weapon). **Replaced:**
> **Silent Step** by **Predator** (Lethality is damage) and **Cat's Eye** by **Overheal** (healing becomes a shield); a page saved with either keeps a keystone in
> that place (Predator, Overheal). Buffed: Vein Breaker, Scholar. **The growing runes cap at 20 kinds** (was 12). **Riposte's parry window is 1 s** (was 0.5).
> Proved on a dedicated server by `damage-checks.txt` (307 checks; 737 on 2026-12-24, with the World slot, Not Yet, Slow Burn, Heavy Sky and Magic Power); filmed in a client on 2026-12-24.
>
> **Second rework, 2026-12-24 (ADR-0044; the plan he said yes to is [`power-rework.md`](../progression/power-rework.md)).** Magic grows with a stat of its own, **Magic Power**. **Vein Breaker, Scholar and Cloudstep**
> have a **World slot** that everyone has and that costs no fighting rune. New: **Not Yet** (Vanguard), **Slow Burn** (Aetherwright) and **Heavy Sky** (small). Changed: Momentum, Starfall, Arc, Attunement, Unweave, Gathering Charge, Challenge.
> **A page from an earlier build** loads: a moved rune goes to the World slot if that is empty, and its old seat is left empty, which is free to fill. Proved on a dedicated server.

## 1. In short

- **Four paths:** Vanguard, Reaver, Aetherwright, Bulwark. Each has **three keystones**: two for
  combat above the hub and a third below it (Not Yet, Predator, Slow Burn, Overheal). Then **two rows of three minors**. 36 runes, and three **world runes** beside them; all built.
- **A page:** a primary path (one keystone, one minor from each row), a secondary path (one minor
  from each of its rows), three **stat shards** and one **world rune**.
- **Slots open as you grow**, through growth's milestones. Every rune can be tried from the start.
- **Changing costs something:** removing or replacing a rune uses a **Rune Chalk and some XP
  levels**, out of combat. Filling an empty slot is free.
- **Four runes grow** over the game, to a cap. Swapping one out loses its growth.
- **Runes are data.** Each rune's numbers are a JSON file the client also receives.
- **A real screen, the orrery:** each path a brass dial on a night sky, keystones round its hub
  and minors on its rim. Emblems, an icon per rune, hover cards, motion and sound (§10).

## 2. Where runes fit

| Layer | Its job | Owner |
|---|---|---|
| **Growth** | Permanent numbers: you get stronger over the game | Growth session (`growth.md`) |
| **Items** | What kind of fighter you are | Combat items, stats session (`item-stats.md`) |
| **Runes** | **How you play**: behaviours you commit to | This doc |

**The boundary with growth:** growth is numbers and permanent; runes are behaviours and swappable.
The skill tree never holds procs. Runes give plain stats in two places only, both lost when you
change them: stat shards, and the four growing runes (§4.5).

**World runes are behaviours, never growth's numbers.** Growth's Wayfarer arm gives exploring stats (speed, mining speed, safe falls, reach); Vein Breaker, Scholar and Cloudstep
do things. (Until 2026-12-24 they sat in seats meant for fighting: the first two as third keystones, Cloudstep as a small rune.)

**Stats** are given and read only through the stats session's API (`item-stats.md` §6): runes add
attribute modifiers under a prefix registered with `StatSources` (`ascension_combat:rune/`, shown
as "Runes" on the character sheet), and read every stat through `StatReader.value`. There is no
base/bonus split (Sanchit, 2026-10-15): a rune that scales off Attack Damage reads the total.

## 3. The page

| Part | Picks | Rules |
|---|---|---|
| **Primary path** | 1 keystone + 2 minors | One of the path's three keystones. One minor from each of its two rows. |
| **Secondary path** | 2 minors | Any other path. One minor from each of its two rows. No keystone. |
| **Stat shards** | 3 | One from each row: offence, flex, defence. |
| **World slot** | 1 | Vein Breaker, Scholar or Cloudstep. Open to everyone from the start; needs no path. |

That is **nine picks**, as many as League's. Two rows rather than League's
three, because Minecraft has fewer combat verbs and filler was League's worst lesson (research §2).

**What the server checks** before saving a page (the client is never trusted):
- the primary path is set; the secondary, if set, is a different path;
- the keystone belongs to the primary path;
- each minor belongs to its side's path, at most one per row;
- each shard belongs to its row;
- every slot used is open to this player (§6);
- the player is out of combat, and pays the cost if a rune was removed or replaced (§7).

A page may be left part-empty. An empty slot is simply nothing.

## 4. The four paths

Each path has a colour, an emblem and a one-line promise. Colours avoid teal (the gateway network's,
`art-guide.md`).

| Path | Promise | Colour | Plays like | Third keystone |
|---|---|---|---|---|
| **Vanguard** | *Keep hitting.* Damage that grows the longer you fight. | Forged gold | A duellist who wins long fights | Not Yet |
| **Reaver** | *Strike first, finish fast.* Burst, ambush, the long shot. | Crimson | A hunter who picks the moment | Predator |
| **Aetherwright** | *Make the magic do more.* Stars and lightning from your weapon. | Violet | A fighter whose weapon does the casting | Slow Burn |
| **Bulwark** | *Stand in front.* Defence, pets, the team. | Steel blue | The one the others stand behind | Overheal |

**World runes are meant to be hard to choose between** (Sanchit: make them good enough that choosing
hurts), but they no longer cost a fighting rune: three sockets at the right end of the keystone box, in a leaf green of their own.

| World rune | What it does | Numbers |
|---|---|---|
| **Vein Breaker** | Mine an ore or a log **while sneaking**, and the connected blocks of the same ore (stone and deepslate alike) or the same logs break with it. The drops fly to you, the tool keeps half the wear, and it costs no hunger. | Up to **64** blocks |
| **Scholar** | More experience from everything, and enchanting costs less. (The lore says the Observers are generous with those who enchant.) | **+75%** experience; **2 levels** less (never below 1) |
| **Cloudstep** | Jump higher, and once more in mid-air higher still; landing from it gives a burst of speed and a little extra damage. Not while gliding or wearing wings (section 4.3a). | Your jump clears **2 blocks** and falls hurt **3 blocks later**; one extra jump that clears **3 more**; after landing from it **+20% move speed fading over 2 s and +10% of all damage dealt**, then a **10 s** rest |

Status: **Built** (exists today), **New**. **Grows** marks the four growing runes (§4.5).

### 4.1 Vanguard: keep hitting

| Slot | Rune | What it does | Placeholder numbers | Status |
|---|---|---|---|---|
| Keystone | **Conqueror's Resolve** | Every second in combat you gain a stack. Each stack gives Attack Damage and omnivamp. Stacks clear when the fight ends. | 10 stacks; **+2% Attack Damage** and +1% omnivamp each (a percent since 2026-10-22; it was +0.5 flat) | Built |
| Keystone | **Cadence** | Land three **fully charged** hits (melee at full swing, or fully drawn arrows) on one enemy within 4 s. The third deals bonus damage and **Exposes** it: it takes more damage from everyone. | **+40%** on the third hit; Exposed: **+20%** damage taken for **6 s** (2026-10-22; it was +3 and 10% for 5 s) | Built; raised 2026-10-22 |
| Third keystone | **Not Yet** | Part of every blow you take waits and is paid bit by bit; every full hit you land strikes off some of what you still owe. What waits shows dark on the health bar, and fills again as you hit. | **33%** waits, paid over **4 s**; a full hit strikes off **15%** of the rest | **New 2026-12-24**; proved on a server |
| Row 1: *how do you stay in the fight?* | **Second Wind** | Regenerate while in combat and below half HP. | **2.5% of max health** a second (was 1 HP) | Built |
| | **Momentum** | Hits in quick succession make you faster; at full speed nothing can push you. | **+3% Move Speed** a hit, up to **5**; 2 s to land the next | Changed 2026-12-24 (it healed, as Blooded beside it does) |
| | **Blooded** *(grows)* | Omnivamp that grows with every new kind of enemy you defeat. | **+0.75%** per kind, up to **20** kinds (+15%) | Built |
| Row 2: *how does your damage grow?* | **Relentless Strikes** | Hits build a stack that fades if you stop. Each stack adds damage to every hit. | 4 stacks, **+4% damage** each (a percent; it was +0.75 flat), 3 s to fade | Built |
| | **Killing Surge** | A kill gives a burst of attack speed. | +25% for 4 s | Built |
| | **Giant Slayer** | More damage to enemies with more max HP than you. Bosses. | +5% at 10% more HP, up to **+20%** at double | Built |

### 4.2 Reaver: strike first, finish fast

**Two fixes after Sanchit's first test (2026-10-18).** *Vanish* did nothing he could see: it gave a
two-second invisibility with no sign of it, and vanilla invisibility barely stops a mob (it
still notices you within a few blocks, and a mob that has just dropped its target takes you again
on its next look). It now also opens a window in which `LivingChangeTargetEvent` is cancelled for
anything choosing the player, and it only fires for killing an enemy, not a cow. *Deadeye*'s
"near the head" was vague, and its ding was the very sound vanilla plays for every arrow hit. The
distance bonus now applies to every ranged hit; the headshot is a separate, plainly announced
bonus.

**Guns (a guns mod such as TACZ is planned).** Deadeye reads *any projectile* that damages an enemy
(`RuneHits.ranged`: the damage's direct entity is a `Projectile`), so a gun's bullets get the
distance bonus with no integration at all. Only the headshot needs the shooting mod: vanilla
arrows are judged by where they land (eye height, less `head_margin`), but a gun has its own head
hitbox. A guns compat jar (Tier 2, `ascension-compat-<guns>`) calls
`com.ascension.combat.api.rune.RangedHits.markHeadshot(shooter, victim)` from the gun mod's "about
to hurt" event, in the same tick; nothing else is needed. Checked in a client with a projectile
that skips the arrow's impact (`client/dev/RuneEffectChecks`), not yet with a real gun.

| Slot | Rune | What it does | Placeholder numbers | Status |
|---|---|---|---|---|
| Keystone | **Ambush** | A **primed** hit deals far more damage and **ignores part of the target's Armor**, and **Lethality makes both bigger**. A hit is primed after 6 s of landing nothing, after a dash, a blink or an ender pearl, or on an enemy that is not targeting you. Works against a boss: back off, come in again. | **+100%** and +2% a point of Lethality (25 Lethality is +150%); +20% more on a crit; ignores **25%** of Armor and +1% a point, up to 75% | Reworked 2026-10-22 (Sanchit); proved on a server |
| Keystone | **Deadeye** | **Every ranged hit** deals more damage the farther away the enemy is, and a hit to the **head** deals a lot more on top, with a chime, a flash and "Headshot!" on the action bar. Works with any mod's projectiles (see below). | Distance: +2% per block past 10, up to +50%. Head: +50% | Built; reworked 2026-10-18 after Sanchit's test |
| Third keystone | **Predator** | **Lethality is damage.** Every point of Lethality adds to the damage of your hits, and every kill gives Lethality for a while. | +0.4% damage a point; a kill gives **+4 Lethality for 10 s**, up to 5 stacks | **New 2026-10-22**, replacing Silent Step; proved on a server |
| Row 1: *how do you open?* | **Pounce** | Your critical (falling) hits hit harder. | Critical hits **x2** instead of x1.5 | Built |
| | **Drop In** | For a few seconds after a dash, blink, ender pearl or a fall of 4+ blocks, you cut through armour. | +10 Lethality, +10% penetration for **5 s** | Built |
| | **Vanish** | Killing an **enemy** gives you Minecraft's own **Invisibility** (the potion effect, with its icon) and mobs nearby lose track of you; **nothing can pick you out as a target** until it ends. | 2 s; 10 s cooldown | Built; reworked 2026-10-18 after Sanchit's test |
| Row 2: *how do you finish?* | **Finishing Blow** | More damage to enemies below 40% HP. | **+20%** | Built |
| | **Overkill** | Damage beyond what a kill needed splashes onto the nearest enemy. | Within **5** blocks, up to **25** damage | Built |
| | **Trophy Hunter** *(grows)* | Lethality that grows with every new kind of enemy you defeat. | +1 Lethality per kind, up to **20** kinds | Built |

### 4.3 Aetherwright: make the magic do more

ADR-0012 rules out spells. Magic damage comes from procs: a few combat items' (Ragefang, Darken
Blade, Heartwood of Pallas, Unending Despair), and this path's own. **All three keystones make
their own magic damage**, which grows with **Magic Power** (`item-stats.md` section 3), and Attunement makes that out of any weapon.

| Slot | Rune | What it does | Placeholder numbers | Status |
|---|---|---|---|---|
| Keystone | **Starfall** | A fully charged hit, or any magic damage you deal, calls a star down on the target. It lands a second later and hurts everything near it. Magic hits shorten its cooldown. | **10 + 160% of Magic Power** as magic, 3 blocks, lands after 1 s; **8 s** cooldown, a magic hit takes 1 s off it **at most once a second** | Changed 2026-12-24, with a new look (section 8) |
| Keystone | **Arc** | **Three hits charge your weapon, and it stays charged until the fight ends:** every hit then throws a bolt of four strikes, shared among up to four enemies near the one you hit. A lone enemy takes all four, each weaker than the last. Using an item's active charges it at once. | A strike is **0.8 + 5.5% of Magic Power** as magic; x0.7 each time round; a bolt at most every 0.3 s | Changed 2026-12-24, with a new look (section 8) |
| Third keystone | **Slow Burn** | An enemy you hit burns away: a share of its full health as magic damage, one burn on an enemy whoever set it. And your magic grows stronger for every second the fight goes on. (Sanchit's idea; the plan called it Wax and Wane, after a look that is gone.) | **1%** of its health over **3 s**, **2%** with 50 Magic Power; magic damage **+2%** a second up to **+10%** | **New 2026-12-24**; proved on a server; damage over time (`lingering-damage.md`) |
| Row 1: *what does your magic do to them?* | **Attunement** | Part of your Attack Damage also counts as Magic Power, so any weapon feeds your magic. | **40%** | Changed 2026-12-24 (it was +15% magic damage, which beat Unweave against everything) |
| | **Unweave** | Each magic hit takes some of the enemy's Magic Resist away for a while, for everyone who fights it. | **3** a hit, up to **30**, for **5 s** after the last | Changed 2026-12-24 (it ignored 15%) |
| | **Heavy Sky** | Enemies your magic hits are slowed for a moment. | **30%** for **1.5 s** | **New 2026-12-24**; proved on a server |
| Row 2: *what does your magic give back?* | **Siphon** | Heal for part of the magic damage you deal. | **25%** | Built |
| | **Quickening** | Items' active abilities recharge faster. | **25%** faster | Built |
| | **Gathering Charge** *(grows)* | Magic Power that grows with every new kind of enemy you defeat. | **+0.6** a kind, up to **20** kinds (+12) | Changed 2026-12-24 (it was a percent of magic damage) |

### 4.4 Bulwark: stand in front

**Allies** are other players and your tamed pets near you, found when something happens (an event),
never by scanning every tick. So the team runes still do something for a solo player with a wolf.

| Slot | Rune | What it does | Placeholder numbers | Status |
|---|---|---|---|---|
| Keystone | **Brace** | Block a hit with a shield, or take a big hit, and you brace: huge Armor and Magic Resist for a moment, then a shockwave that hurts and throws back everything near you. | Big hit: 25% of max HP. **+80 Armor and Magic Resist for 3 s**; shockwave **5 + 40% of Armor**, magic, 4 blocks; **8 s** cooldown | Built |
| Keystone | **Pack Leader** | Your tamed wolves, cats and parrots share your defences, hit harder, and heal when you heal. Once every few minutes, a pet that would die is saved at 1 HP and brought to you. | 50% of your Armor and Magic Resist; **+6** damage; 25% of your heals; save every 3 minutes | Built |
| Third keystone | **Overheal** | **Healing becomes a shield.** Healing that would go past full health becomes a shield, and 30% of all your other healing is added as a shield too. The shield does not fade; damage spends it. | Up to **40% of max health** (never above 100) | **New 2026-10-22**, replacing Cat's Eye; proved on a server |
| Row 1: *how do you take a hit?* | **Plating** | After a hard hit (**8% of your max health**), the next few hits are softened. | After 8% of max HP: next **4** hits within **4 s** take **40%** less; **8 s** cooldown | Built; raised 2026-10-22 |
| | **Unbowed** | Harmful effects on you wear off sooner, and knockback moves you less. | 30% shorter; 40% less knockback | Built |
| | **Deep Roots** *(grows)* | Max HP that grows with every new kind of enemy you defeat. League's Overgrowth, Sanchit's example. | **+1.5** HP per kind, up to **20** kinds (+30) | Built |
| Row 2: *what does your defence give back?* | **Riposte** | Raise your shield just as a hit lands (a parry): the attacker is stunned and your next hit is a critical. | Within **1 s** of raising it; stun **1.5 s**; crit within **3 s** | Built |
| | **Revitalize** | Heals and shields you give or receive are stronger, more so on someone low. | +15%; +30% below 40% HP | Built |
| | **Challenge** | Mobs you hit keep attacking you instead of your allies, pets or villagers, and hurt you less. | 4 s; **10%** less | Changed 2026-12-24 (alone it did nothing for you) |

**No oxygen keystone** (Sanchit, 2026-10-15: "I don't even know if we want an oxygen type
keystone"). The Bulwark oxygen tie-in in `combat-api.md` §7 is dropped, and its open question in §9
there is closed with it. The ideas that came out of it (Lifeline, Deep Lungs) are kept in
`keystone-ideas.md`.

### 4.5 Growing runes

Sanchit asked for runes that "grow as the game goes, till a cap", where changing one loses that
progress, so that changing is a choice with a price. **Four runes grow**, one per path: Blooded,
Trophy Hunter, Gathering Charge and Deep Roots.

- **They grow from new kinds of enemy:** each kind of hostile mob you defeat while the rune is on
  your page counts once. Bosses count. **A mob farm can't fill it**, because a zombie is one kind
  however many die; exploring new places does.
- **The cap is 12 kinds.** Earth's nights alone hold more than 12 kinds, so a player reaches the
  cap through play, not grinding.
- **Swap it out and it starts again.** The screen shows its growth as a ring filling round its
  socket, and asks before a swap throws it away: "Lose 9 of 12?"
- **Kept through death and logout.** Only changing the rune resets it.

## 5. Stat shards

Small plain stats, out of the paths' way (research §2, lesson 4). All three together are worth
about **one boss's growth** (`growth.md` §8), so a full page never outweighs progress.

| Row | Choices |
|---|---|
| **Offence** | +1 Attack Damage · +8% Attack Speed · +3% Move Speed |
| **Flex** | +1 Attack Damage · +5 Armor · +5 Magic Resist |
| **Defence** | +3 HP · +5 Armor · +5 Magic Resist |

## 6. Unlocks: slots open, runes don't

**Decided** (Sanchit, 2026-10-15): every rune can be chosen from the first minute. What opens with
growth is the page's **slots**:

| When | What opens |
|---|---|
| **From the start** | The primary path: any keystone, both minors |
| **1st milestone** | The secondary path |
| **2nd milestone** | The offence shard |
| **3rd milestone** | The flex shard |
| **4th milestone** | The defence shard |

- **A milestone is whatever growth counts** (`growth.md` §3: a boss's first kill, a lit gate). The
  rune side reads a number through growth's public API, `com.ascension.combat.api.growth`. That
  hook is agreed through Sanchit.
- **No world is ever needed** (ADR-0018): any milestone counts, in any order.
- **A locked slot is shown**, dark with a padlock, and its card says what opens it.
- **Built 2026-10-18 (R9).** Growth is merged, so the slots really open. The rune side reads one
  number through `com.ascension.combat.api.growth.GrowthProgress.milestonesReached`: the team's boss
  and gate milestones the player has, not the smaller discoveries, which give skill points but never
  open the page. Growth tells the client whenever that number changes. A server config switch
  (`runes.unlocks`: `all` or `progressive`) now defaults to `progressive`; **a world made before this
  keeps the value its config file already holds**, so an old test world stays open until its
  `serverconfig` is edited.

## 7. Changing runes

**Decided** (Sanchit, 2026-10-15): out of combat, and **removing or replacing a rune costs one Rune
Chalk and some XP levels**, so nobody swaps on the spot.

- **Filling an empty slot is free.** A new player's first page, and every slot growth opens, cost
  nothing.
- **The cost is paid once per save**, however many runes change in it: one Rune Chalk and 3 levels
  (placeholder). The Save button shows the cost before you press it.
- **Rune Chalk** is a new item, crafted from Earth materials: an amethyst shard and calcite make 2
  (placeholder recipe). Both come from geodes, so it asks a little exploring, never another world.
- **In combat**, the screen opens but saving is refused, with the reason on screen.
- **Nothing is saved until Save.** **Reset** returns to the saved page.
- A change takes effect at once. Stacks from the old page are cleared, and a removed growing rune
  loses its growth (§4.5).
- Saved pages (named loadouts) would undercut the cost, so they are not planned.

## 8. Effects: what a player sees

Research §2 lesson 5: a rune you can't feel might as well not exist.

- **Every keystone shows when it fires**: particles in its path's colour, and a vanilla sound.
  Cadence's third hit, Deadeye's ding, Brace's shockwave ring. Starfall and Arc are drawn, not made of particles (below).
- **Stacks you build** (Conqueror's) show as a small counter beside the hotbar, using the screen's
  art. One HUD element for every rune, not one each.
- **Exposed** is a timer on the target, not a vanilla mob effect: the Wither and Cataclysm's bosses
  refuse effects (Grievous Wounds found this first), and Cadence matters most against exactly
  them. So the rune draws its own particles on the target when it lands. Cadence's data sets how
  strong (`exposed_amplify`, 10%) and how long (`exposed_seconds`); a second Exposed never weakens
  a stronger one (`ExposedState`).
- **What waits under Not Yet** is the dark part of the health bar, between the health you have and the health you would have lost. Seen in a client on 2026-12-25: it is exactly as wide as what is owed, and
  shrinks as it is paid or struck off.

### Starfall and Arc (2026-12-24)

Sanchit called the comet's old look "trash" and likes the drawings in [`power-rework.md`](../progression/power-rework.md) section 5. Code: `client/magic/` (`MagicLooks`, `StarfallLook`, `ArcLook`,
`LightLines`); pictures: `tools/generate-magic-art.py`.

- **Starfall:** a ring on the ground as wide as the star reaches, and a second one that closes inside it, so the second you have can be read off it. A dark stone comes in from the side, away
  from your eyes, with light only in its cracks. The ground breaks upward out to the ring and is down again after a third of a second. A star chart stays on the ground for two seconds.
- **Arc:** three small lights circle the weapon while it is charged. A bolt leaves the weapon and is one jagged line from enemy to enemy for 0.3 seconds; whoever it strikes cracks with light, with more
  cracks where more strikes came round.
- **The server says it once:** `StarCallPayload` (who, where, how wide, in how many ticks) and `ArcPayload` (whom the bolt struck, in turn; or that a weapon is charged, or no longer). The rest runs on each client's
  own clock. A teammate's is fainter, by the setting `otherPlayersEffects`.
- **What they cost** (film word `runefilm`, shaders off, 1280 x 720): Starfall 0.05 ms of the processor and 0.002 ms of the graphics card a frame at its landing, four players' at once 0.11 ms and
  0.003 ms (0.27 ms in the first run of the evening; the most we allow is 1 ms); Arc 0.03 to 0.04 ms.
- **Sounds:** still the game's own. Their places are in `StarfallEffects.call` and its landing, and in `ArcEffects.throwBolt`.

## 9. How it's built

### Runes are data

Every rune is a JSON file in a datapack registry, `ascension_combat:rune`, synced to clients the
way planets are (`AscensionWorlds`' `DataPackRegistryEvent.NewRegistry`):

```json
// data/ascension_combat/ascension_combat/rune/cadence.json
{
  "path": "vanguard",
  "slot": "keystone",
  "position": 1,
  "icon": "ascension_combat:rune/cadence",
  "effect": "ascension_combat:cadence",
  "values": { "hits": 3, "window_seconds": 4, "bonus_damage": 3.0,
              "exposed_seconds": 5 }
}
```

- **`effect`** names the Java behaviour (one listener class per behaviour, as today). A datapack can
  make a variant with different numbers, or remove a rune, with no code.
- **`values`** are the numbers. The behaviour reads them from the rune; the hover card prints them.
  Retuning is a JSON edit.
- **Slots:** `"keystone"` (`"position"` 2 is the third, below the hub), `"minor"` with
  `"row": 0 | 1`, `"world"` (no path), or `"shard"` with `"row": 0 | 1 | 2` (offence, flex, defence). `"position"` 0 to
  2 is its place in the row.
- **Growing runes** add `"growth_cap": 12`; their values are per kind.
- **`icon`** is a GUI sprite: `ascension_combat:rune/cadence` is
  `textures/gui/sprites/rune/cadence.png`, with `_open` for the dimmed state; a shard's is
  `shard/<stat>`. A pack can override any sprite.
- **`numbers`** are the card's lines of numbers, each read from the rune's own `values`:
  `{ "text": "<lang key with %s>", "parts": [ { "value": "hits", "format": "plus", "stat": "attack_damage" } ] }`.
  Formats: `plain`, `plus`, `percent`, `plus_percent`, `over_percent`; `stat` colours the number.
  A line that names a value the rune lacks, or an unknown stat, fails the file (reported by name).
- **A shard's effect** names the stat it gives, `ascension_combat:shard/<stat>`, and its `amount`
  is written as a player says it (8 is +8% Attack Speed): a shard for any stat is a data file.
- **Text** is in the lang file: the name (`rune.<ns>.<id>`), one plain sentence (`.desc`, no
  numbers: the card's lines carry them), and for a keystone a one-line `.blurb` for the box.

### The page

`RunePageState` (an attachment, saved with the player, as today) gains the keystone, the shards and
each growing rune's kinds (a small set of entity-type ids, at most 12). Old saves load: a missing
keystone becomes the path's first, missing shards stay empty.

Payloads: `SetRunePagePayload` (client → server) carries the whole page. A new
`RunePageResultPayload` (server → client) says saved, or refused and why. `RunePageSyncPayload`
(server → client, on login and after a save) carries the page and growth.

### Performance (ADR-0007)

- **No collection outside an attachment** holds a player or an entity. Fight-local state (stacks,
  cooldowns) lives in player attachments and is cleared on logout and death.
- **No per-tick scans.** Listeners are per event. The few per-player tick checks (Conqueror's) leave
  at once unless the player has that rune.
- **Allies and pets** are found on the event that needs them, within a radius.
- **Vein Breaker** walks at most 64 connected blocks, once, on the break event.
- **Predator** keeps a stack and a modifier on the player and ends both on their own tick; **Overheal** keeps nothing between heals.
- **Starfall's delayed strike** is a game time stored on the player, resolved on their next tick.

### API (`com.ascension.combat.api.rune`)

- `RunePath` (today), plus a read-only `RunePages.get(Player)`: path, keystone, minors, shards.
- A `RunePageChangedEvent` on the NeoForge bus, for other mods.
- Rune behaviours stay internal in v1. Letting other mods add behaviours is a later API change.

## 10. The screen: the orrery

**Chosen by Sanchit, 2026-10-17.** The first mockups put the page in League's two columns, and he
turned them down on 2026-10-16: "its kinda exact copy of the layout for the runes". Four other
layouts followed (a rune pouch like Minecraft's inventory, a loadout round the player, an orrery,
a sky map of constellations; commit `3773f06`). He chose the orrery. The mockups are in
`design/runes/`, made by `tools/generate-rune-art.py`.

![The orrery](../../design/runes/orrery.png)

### The layout (400 × 224 GUI pixels)

- **The primary path is a brass dial** on the left.
  - Its **hub** is the path's emblem.
  - Its **three keystones** sit on an inner ring: two above the hub, and the
    third below it, in a socket with an orbit round it.
  - Its **six minors** sit on the outer ring: row 1 on the left half, row 2 on the right half,
    each half traced by a faint arc in the path's colour.
  - **Spokes** of light run from the hub to the chosen keystone and the two chosen minors.
  - The **four path tabs** sit in the dial's corners. Choosing one turns the dial to that path.
  - The path's name sits under the dial, and a faint cloud of its colour behind it.
- **The secondary path is a smaller dial** to the right: hub, six minors, two spokes. Its three
  tabs sit beside it, with its promise and "one from each half". Before the first milestone it is
  dark: an empty ring, a padlock in the hub, "Opens at your 1st milestone".
- **The shards** are three rows of three small moons below it: offence, flex, defence. A locked row
  shows padlocks.
- **The keystone box** at the bottom right says what the chosen keystone does, in one sentence. At its right end stand the three **world runes** (2026-12-24), under the word World,
  with the chosen one's name below them.
- **The title bar** holds Save and Reset, and the cost of this save: a Rune Chalk and 3 levels, or
  "free" when the save only fills empty slots.

### What it must do

- **Readable at GUI scales 2 to 4:** the panel is 400 × 224 GUI pixels, inside the 426 × 240 a
  720p screen gives at scale 3 (`design/runes/orrery-fit-gui-scales.png`). Pixel art at one texel
  per GUI pixel: sharp at every scale.
- **Four states**, told apart by brightness and the socket, not only colour:
  - **chosen:** a bright star in a halo;
  - **open:** a thin ring of starlight, the icon desaturated;
  - **not allowed:** a ring of dust;
  - **locked by growth:** a ring of dust with a padlock.
  Growing runes add a ring that fills as they grow.
- **Hover cards** (`design/runes/orrery-hover.png`): a nine-sliced panel beside the rune, kept on
  screen. Name, path and slot, one plain sentence, the numbers coloured by stat, the fine print
  (conditions, and what a swap would cost), and for a locked slot what opens it.
- **Motion**, in whole-pixel steps:
  - choosing a primary path turns the dial a quarter round to it (250 ms, eased);
  - the spokes draw out from the hub (150 ms);
  - a socket brightens on hover;
  - the chosen keystone's halo breathes slowly.
- **Sound** (vanilla sound events, played as UI sounds): a quiet tick on hover, a chime on choosing
  pitched per path, a heavier one for a keystone, a dull note when refused, a seal on Save.
- **Opened with R**, bound by default (growth's tree takes K).

### Drawn smooth (2026-12-24)

![The rune page](../../design/smooth-screens/in-game/runes.jpg)

Sanchit found the page "very pixelated" (2026-12-23). The layout, the words, the sounds and everything a player can do are the same; only
the drawing changed, and the skill page, the Enchantment Library and the stat sheet changed with it.

- **Art:** `tools/smooth_screens/` gives every icon, socket, dial and frame as geometry, lights it as brass, iron or glass, and makes it
  small last: 20 to 30 texels where the old icons had 14 to 30 in all. `build.py` writes two pictures with an index each,
  `textures/gui/smooth/pages` and `library`. Icons keep their meaning and their colours. The lettering is Barlow, as on the start screens.
- **Drawing:** `client/smooth/`. `SmoothSheet` reads a picture away from the render thread when a page is first opened, keeps smaller copies of it
  so that nothing flickers at any GUI scale, and gives the memory back a minute after the last page is closed. `SmoothBatch` draws all
  shapes of a page in one call; the words follow in a second pass. `SmoothRunePage` places them where `RuneScreen` says.
- **Behind the page** the game is darkened, no longer blurred: the blur cost more than the page.
- **If the smooth drawing fails** for any reason, the log says so and the old drawing takes over until the game is restarted. To compare them, start
  the game with `-Dascension.oldPages=runes,skills,library,sheet` or `all`.
- **Checking:** `python tools/smooth_screens/check.py runes skills sheet library block times` plays the pages in a dev client, photographs
  them at every size and times old and new. `server` does it on a dedicated server, `--pack` with the whole pack's mods, and `portraits` makes the
  pictures that `compare.py` puts beside each other.

**Letters, and why each height has its own picture.** Barlow's thin strokes only stay whole when a letter is shown at exactly the height it was
drawn at, on whole pixels; 5% off and a crossbar disappears. So `SmoothText` has one picture per height that the pages use at GUI scales 1 to 4, and
shows a word at the nearest of them if that is within 8.5% of what was asked; else it makes the next larger one smaller. `tools/make-letters.py` reads
the heights from `SmoothText` and First Light's `Letters` and writes the font files, with Barlow cut down to the 337 letters we need. After changing a height,
run it. A word with a letter Barlow lacks is drawn whole in Minecraft's own font.

**What a page costs** (milliseconds a frame spent on the page alone, 1920 x 1080 at GUI scale 4, 2026-12-24; old and new in one run of the game,
runes and skills measured twice and averaged):

| Page | Our thread, old | Our thread, new | Graphics card, old | Graphics card, new |
|---|---|---|---|---|
| Runes, all chosen | 4.56 | 0.31 | 3.05 | 0.12 |
| Runes with a card open | 9.51 | 0.57 | 8.03 | 0.14 |
| Skills | 6.55 | 0.34 | 5.32 | 0.12 |
| Stats | 0.94 | 0.40 | 0.66 | 0.08 |
| Enchantment Library, no items | 0.97 | 0.28 | 0.19 | 0.09 |
| Enchantment Library, 18 items | 1.70 | 1.13 | 0.44 | 0.19 |
| *With the whole pack:* runes | 7.04 | 0.58 | 3.49 | 0.10 |
| runes with a card open | 14.03 | 0.94 | 10.56 | 0.12 |
| skills | 12.62 | 0.61 | 8.76 | 0.09 |
| stats | 1.50 | 0.78 | 0.65 | 0.07 |
| Enchantment Library, no items | 2.57 | 1.53 | 0.32 | 0.13 |
| Enchantment Library, 18 items | 3.83 | 2.54 | 0.61 | 0.24 |

In frames a second with the whole pack: runes 72 to 167, with a card 44 to 147, skills 50 to 167, the library with 18 items 90 to 110. The library's
times with the pack include the item list and buttons that other mods draw on every page with slots, in old and new alike.

**Why the library page was no faster at first** (1.78 ms old, 1.86 new): not the picture. Its lines were broken and measured again every frame, each change
between thin and bold letters was a draw call of its own (about 45 a page), and each item costs 0.05 ms, which is Minecraft's own price on either
page. Now a line is worked out once and kept until the page closes or the language changes, and all words are sorted by their letters and drawn
together, a few calls a page. The items are what is left.

**Seen in a dev client (2026-12-24):** all of the above at GUI scales 1 to 4 and in windows down to 640 x 480, the cards, the four paths, taking skills,
taking a book, and the old drawing taking over on all four pages when the new one was made to fail (`check.py broken`), with the stat sheet's Close
button back in its old place. **With the whole pack's mods:** the same pages and sizes. The only error lines from our pages were the four made on
purpose. **On a dedicated server** (without the other mods, too little memory for both): runes picked by clicks, saved, opened again and one swapped for a
Rune Chalk; skills taken; the library fed, picked from and a book taken; the stat sheet. The server's own commands (`check.py server`) said the same as the pages.
**Not seen:** another graphics card, a language other than English, and a person playing with them.

**Chosen without Sanchit on the night of 2026-12-24, open to change:**

- The game behind a page is darkened instead of blurred: it costs less, and the page's edge reads more clearly.
- The library's page has a new layout, where runes and skills kept theirs: Sanchit had chosen those two, and the library's had only been a grey list.
- The stat sheet came along, since it opens beside these pages and looked like another game.
- The letters are Barlow, as in First Light, instead of Minecraft's own.
- What cannot be chosen yet is grey but readable. It was nearly black, and a player could not see what they were working towards.
- Cards are solid. They let 4% of the page through, and the words behind showed as ghosts.
- The planet's edge at the foot of a page is a soft glow. As a bright line it ran through the words.
- In a small window the library's title moves right, because FTB's buttons stand in that corner.

**Where it stands:** all on `claude/hd-screens`, not merged. It waits for Sanchit's look at the pages and the block.

### The art kit, shared with growth

The night sky in a brass frame, the dial rims, the star sockets, the cards, the buttons and the
sounds are one kit, made by one script. Growth's skill tree (`growth.md` §10) is to reuse it, so
the two screens are one game.

- **From `tools/generate-rune-art.py`:** 4 path emblems, 36 rune icons, 6 shard icons, the
  sockets in each state, the panel, the hover card, buttons, the padlock, the growth ring, and the
  Rune Chalk item.
- **Shape language per path:** Vanguard heavy and upright (a banner, a crown); Reaver sharp and
  leaning (claw marks, a dagger); Aetherwright round and orbiting (a comet, stars, a spiral);
  Bulwark broad and closed (a shield, a paw, an anvil).
- **No accidental symbols** (no crosses, letters or faces), and no teal or diamond eye: those are
  the network's. The review caught a pick that read as a hammer and sickle, a tally that read as a
  "Y", a boot that read as an "L", and an orb that came out as a diamond; all redrawn.

## 11. Requested stats

For the stats session, through Sanchit (`combat-api.md` §3, "Requested stats"):

| Stat | For | Until it exists |
|---|---|---|
| **Tenacity** | Unbowed: shorter harmful effects, less knockback | The rune does it itself |
| **Heal and Shield Power** | Revitalize | The rune does it itself |
| **Item Haste** | Quickening | The rune does it itself |

None blocks the runes. Each would also be worth an item later, which is why it belongs in the stat
model rather than inside a rune.

## 12. Increments

Each ends seen in Sanchit's client (ADR-0008); anything touching world state also on a dedicated
server; anything saved, across a world reload.

| # | What | Seen working when |
|---|---|---|
| **R1** | **The page:** the rune registry and its JSON, the new page shape (keystone choice, rows, shards), validation, the in-combat rule, the cost (Rune Chalk and XP), the result payload. Vanguard moved to data. The old screen made to drive it. | A page saved on a dedicated server survives a reload; a change in combat, or without chalk, is refused with a reason. |
| **R2** | **Vanguard:** Cadence, Vein Breaker, Blooded (and growth), Giant Slayer. *Built 2026-10-17 and tested in play by Sanchit the same day ("all working").* | Each fires, with its effect visible; Blooded's growth survives a reload and resets on a swap. |
| **R3** | **Refactor pass** (ADR-0008). *Done 2026-10-17.* | |
| **R4** | **Reaver** and **Aetherwright**. *Built 2026-10-17: all 18 runes load on a dedicated server, the arithmetic and bookkeeping are unit-tested; the effects themselves wait for Sanchit's play.* | Each rune fires. Silent Step walked past a shrieker. |
| **R5** | **Bulwark** and the stat shards. *Built 2026-10-17 (the shards earlier, with the screen): 45 runes in all load on a dedicated server; the effects wait for Sanchit's play.* | Pack Leader with a wolf; Cat's Eye with creepers. |
| **R6** | **Refactor pass.** *Done 2026-10-17: one helper for the four growing runes (`GrowingStat`), one re-entrancy guard (`Reentry`) in place of five hand-rolled flags, `Runes.active` accepts any entity, the shards go through `setStat`, and the hover card's painting left the screen for `RuneCardPainter` (growth's tree can reuse it). No behaviour changed except Blooded's data, now written as a percent like every other number.* | The screen looks the same; the same 45 runes load. |
| **R7** | **The screen: the orrery** (§10): dials, cards, motion, sound. *Built 2026-10-17 and photographed in a client at GUI scales 2, 3 and 4 (`design/runes/in-game/`); the HUD is its own session (`plans/session-prompts/6-hud-overhaul.md`, design in `docs/technical/hud.md`): **since 2026-10-18 the rune chips are built**: each equipped rune with running state (stacks, charge, cooldown, window) has a round chip right of the hotbar, delta-synced by `RuneHudSyncPayload` (`internal/rune/hud/`), with smooth glyphs from `tools/generate-hud-rune-glyphs.py`. To give a new rune a chip: one probe in `RuneHudProbes` and one glyph in that script.* | At GUI scales 2, 3, 4. |
| **R8** | **The art:** every icon, emblem and frame from the generator. *Built 2026-10-17: 181 GUI sprites, `design/runes/kit.png`.* | In the screen, at all three scales. |
| **R9** | **Unlocks**, once growth's API is merged. *Built 2026-10-18 and checked in a client by the scripted integration run: the secondary opens at the first milestone, the shard rows at the second to fourth, the client is told each time, and an admin revoking one closes it again.* | Slots opening as milestones land, on a dedicated server. |
| **R10** | **Refactor pass.** | |

**Re-sequenced 2026-10-17 (Sanchit):** he will not test until the full screen exists, so after R3 the
screen and art (R7–R8) came next, with Vanguard complete behind them; Reaver, Aetherwright and
Bulwark (R4–R6) follow, and each path's runes then appear in a screen that already exists.

#### 4.3a Cloudstep: the jump is the client's, the score is the server's

**Heights (2026-12-15, Sanchit: "our normal jump becomes 2 blocks, the second 3 blocks, that will make it a contender to take").** The values `jump_blocks` (2) and
`double_jump_blocks` (3) in `cloudstep.json` are the heights the rune's jumps *clear*, as a vanilla jump "clears one block": the game's jump tops out 0.25 above
one block (1.2522), so a jump that clears N blocks rises N + 0.25 (`JumpPhysics.CLEARANCE`). `JumpPhysics` turns a height into the push that reaches it
(each tick the player rises by its vertical speed, then the speed loses 0.08 and keeps 98%): clearing 2 needs a push of 0.583 (a vanilla jump is 0.42), clearing 3 needs 0.715.
The **ground jump** is the game's own `JUMP_STRENGTH` attribute, which the rune raises by 0.163 with a transient modifier (`CloudstepEffects.refresh`, called when the
page is saved, at login and on respawn like every rune's stat), so the server and the client both read the same stronger jump and nothing is guessed. The **mid-air jump** is
the client's own push (`CloudstepInput`), set from `double_jump_blocks` to `JumpPhysics.pushToClear(3)`, and it *replaces* the player's vertical speed, so it rises 3 blocks
from wherever the press happens, rising or falling. A jump from the ground followed by the extra one at the top reaches about 5.5 blocks. That height would cost health on
landing (a fall hurts from 3 blocks), so the rune also adds `safe_fall_bonus` (3) to the `SAFE_FALL_DISTANCE` attribute: falls hurt from 6, the rune's own jumps never do, and
a long fall still does. Take `safe_fall_bonus` out of the file and the rune's best jump costs 3 health.

A player's movement belongs to the client, so a jump the server tried to give would arrive a ping late and then land twice. `client/CloudstepInput`
watches the jump key on each client tick: a *fresh press* while airborne (`CloudstepPress`: **the press that leaves the ground is the ground jump and never counts**, because the client's end-of-tick hook runs after the player has already moved, so a ground jump looks like a fresh press in the air; the first build spent the extra jump on it, 2026-12-15), with Cloudstep on the page (`ClientRunePageCache`), the airtime's extra jump
unspent and no guard objecting, gives the player the same upward push a ground jump gives, at once, and sends one empty `DoubleJumpPayload` (at most one per
airtime, so it is never a per-tick packet). `CloudstepEffects.jump` on the server checks the rune, that the player is airborne and not in water, on a
ladder or riding, that the jump is unspent, and the guards, then spends it (`CloudstepState`) and puffs a cloud. Touching the ground (or water, a ladder,
a vehicle, flight) on either side gives the jump back. **The jump has no cooldown; the bonus does.** Landing on the ground from a spent jump opens a window
of `bonus_seconds` (2): a move-speed modifier that fades from `speed_bonus` (+20%) to nothing, rewritten in steps of two points (about ten times, not
every tick), and `damage_bonus` (+10%) on *all* damage the player deals (a `LivingIncomingDamageEvent` multiplier, so swords, arrows, magic and Arc's bolts alike);
then `cooldown_seconds` (10) counted from that landing, so jumping over and over earns the bonus once. The per-tick check does nothing at all for a player
who is neither mid-airtime nor mid-bonus.

**Guards** (`api.rune.DoubleJumpGuards`, ADR-0003 rule 3): a press in the air already means something to an Elytra, a pair of wings and a paraglider, so
Cloudstep does nothing while the player is fall-flying or flying, wears something that would glide (`ItemStack#canElytraFly` on the chest), or holds an item in the
tag `#ascension_combat:blocks_double_jump` in either hand. Other mods join by data and one registered `Guard`, never by Tier 1 knowing them:
`ascension-compat-paraglider` adds `#paraglider:paragliders` to the tag (Paragliders only ever deploys from the main hand), and `ascension-compat-curios` adds
`#icarus:wings` and registers `WingsGuard`, which looks in every Curios slot (Icarus' wings sit in `back`). The client asks the same guards as the server.

### How the paths were built (notes for whoever changes them)

- **Shared hooks, not copies.** Magic damage has boosters (Slow Burn's growth)
  and observers (Siphon, Starfall) in `MagicDamage`; shields have boosters (Revitalize) in `Shield`;
  every item's active asks `ItemAbilities.cooldown` for its cooldown, which is where Quickening's
  haste and Arc's "using an active charges it" live; `Dash` and `Blink` tell `Movements` (Drop In).
  Seven items changed by one call each.
- **Which swing was it?** `SwingMarks` notes, at the start of each melee swing, whether it was fully
  charged and whether it crit; `RuneHits` answers for a damage event, arrows included.
- **Who an area rune may hit:** `RuneTargets.isFoe`: hostile mobs and mobs fighting the player,
  never another player, a tame pet or a villager.
- **Things bosses refuse** are done without vanilla effects (Exposed is a timer; Riposte's stun is a
  slow, so bosses are not stunned, and the card says so).
- **Revitalize** only strengthens what you *receive*; "give" waits for something that heals or
  shields another player from a source it can tell apart.
- **Unbowed** shortens a harmful effect by taking it off and putting it back shorter, because
  vanilla can't change a duration in place; Tenacity (section 11) would replace it.

### Seeing the screen without clicking

`client/dev/RuneScreenshots` is dormant unless a file named `rune-screenshots.txt` sits in the game
directory (`run/client/`). With it, the dev client opens the singleplayer world `runes-test` (a copy
of the dedicated server's, in `run/client/saves/`), opens the screen at GUI scales 2, 3 and 4,
saves a page through the same code a player's Save uses, clicks through a swap, a refusal and a
real save, writes screenshots to `run/client/screenshots/`, logs what the server holds, and quits.
It never moves the mouse. Run it with `./gradlew :modules:compat:chunky:runClient`.

### Watching a rune work without fighting anything

`client/dev/RuneEffectChecks` is the same idea for behaviour: with a `rune-effects.txt` in
`run/client/` it opens the same world, builds a stone platform in the sky, and plays real fights on
the real server (zombies hunting the player, a kill through the real damage pipeline, arrows shot
from 22 and 5 blocks, a gun-like projectile that skips the arrow's impact), printing what happened
as `[rune-effects]` lines in the log with the game tick of each. Both it and `RuneScreenshots` share
`client/dev/DevScript`, which opens the world and runs the steps. This is how Vanish (Sanchit's
2026-10-18 report) was reproduced and then seen fixed: during the 40-tick window every zombie's
target is "nobody", a tick after it they hunt the player again, a cow's death does nothing, and
the cooldown ends. Deadeye was measured the same way against a baseline of the same hit without it:
a body shot at 22 blocks x1.24, a headshot at 23 blocks x1.77, a headshot at 5 blocks x1.50, a gun-like
projectile x1.24 and, with `RangedHits.markHeadshot`, x1.74. (Those ratios are against the base hit
with Ambush's +40% taken out; the baseline page carried Ambush.) Zombies can call reinforcements
when hit, which wander into the check, so the harness spawns them without that.

## 13. Decisions

**Answered by Sanchit, 2026-10-15:**

1. **Page shape:** three keystones per path, two rows of three minors.
2. **Unlocks:** slots open with growth; every rune available from the start.
3. **Changing runes:** free out of combat, but removing or replacing a rune costs a Rune Chalk
   **and** XP. Some runes grow to a cap and lose their growth when changed.
4. **Oxygen:** no oxygen keystone. Sanchit asked for a wider brainstorm instead
   (`keystone-ideas.md`).
5. **World keystones** (superseded on 2026-12-24 by the World slot, ADR-0044): kept apart from combat, strong enough that choosing hurts, with combat
   in every path. Read as `keystone-ideas.md` §8 shape B: two combat keystones and one world
   keystone per path.
6. **Keystones:** the shortlist: Conqueror's Resolve, Cadence, Vein Breaker; Ambush, Deadeye,
   Silent Step; Starfall, Arc, Scholar; Brace, Pack Leader, Cat's Eye. Riposte became a minor.
7. **Growing runes:** only a few. One per path, growing from new kinds of enemy (§4.5).

**Answered by Sanchit, 2026-10-17:**

8. **The look:** the orrery (§10). League's two columns were turned down on 2026-10-16.

**Still open:**

9. **Lore:** leave runes lore-neutral for now, with no teal or eye (recommended)? Or are they the
   Observers' gift, or the Sealers' discipline?
10. **Names:** "Second Wind" is League's exact name; rename it (say, "Grit")? Every other name is
    ours to change too.
11. **Keybind:** R (recommended)?
12. **Stat shards:** three rows, about one boss's worth in total (recommended)? Or none?
13. **The cost:** one Rune Chalk and 3 levels per save that removes or replaces runes; chalk from an
    amethyst shard and calcite. Right size?
