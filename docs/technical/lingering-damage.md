# Damage over time: one shared piece

Sanchit, 2026-12-24, on the first drawing of a burn: it "look to much too extra", and "we need a class or fuction which we can use as we need this
effort everyehere right". So there is one piece for every damage over time, and one quiet look for all of it.

**Where this stands (2026-12-24, late evening):** built (ADR-0043). Its rules are proved on a dedicated server and its look, picked by Sanchit from two films, is filmed in the running game.

## What deals damage over time today

| Whose | What | Moves onto this? |
|---|---|---|
| Ours, combat | Nothing. Unending Despair is a pulse round its wearer, Heartwood's Corruption is stacks without damage, Protean Mask's backfire is one cost | No |
| Ours, atmosphere | `OxygenTracker` hurts a player without air | No: a Tier 1 module never depends on another (ADR-0011) |
| Vanilla | Poison, wither, fire and lava, freezing, drowning, starving, cactus, magma | No |
| Cataclysm | Abyssal Burn, Abyssal Curse and Wetness, 1 damage at a time | No |

So no effect that existed before moved over. The first users are **Slow Burn** (Aetherwright's third keystone, kind `slow_burn`) and the debt of **Not Yet** (Vanguard's third, kind `not_yet`).

## The kinds are data

`data/<namespace>/ascension_combat/lingering/<name>.json`, read into `api.lingering.LingeringKind`:

| Field | Meaning |
|---|---|
| `damage_type` | what it is dealt as. Its tags decide whether Armor or Magic Resist meets it. Ours: `ascension_combat:lingering`, `ascension_combat:lingering_magic` |
| `color` | `#RRGGBB`: the motes, the tint and the numbers |
| `duration`, `interval` | ticks. The duration must be a whole number of intervals |
| `amount` | over the whole length, before defence: `flat` and `max_health` (a share) |
| `per_stat` | what each point of an attacker's stat adds, the same two fields |
| `at_most` | what the two together never go over |
| `again` | what a second hit does: `one`, `each`, `stack` (with `stacks`), `add` |

`one`: one on the target; a stronger one takes over, a weaker one from somebody else changes nothing. `each`: one for each attacker. `stack`: grows with
each hit up to `stacks`. `add`: a debt, each hit adds to what is still owed. **In every case the beats go on as they were; it only lasts longer.**

## Using it

`LingeringDamage.set(target, by, kind)` and its neighbours in `com.ascension.combat.api.lingering`. Whatever answers a hit asks
`LingeringDamage.isBeat()` first: a beat is no hit, so it sets off no weapon effect, rune, shield or ultimate, and wears no armour out. Siphon does heal from it.
`setAmount` sets a fixed amount instead of the kind's own, `left` says what is still owed, `ease` strikes a share of it off, `end` stops it.
`/ascension lingering set <targets> <kind> [times]` tries a kind out; in dev runs `/ascension lingering onhit <kind>` gives it to every hit.

## How it works

- One ledger of ids and numbers hangs on each server level (`LingeringLedger`), never saved, gone with the level, the target or its death (ADR-0007).
- A beat is dealt inside the half second in which the game takes health and shows nothing: no red flash, cry or push (`QuietDamage`). That needs
  `LivingEntity.lastHurt`, opened by an access transformer, the project's first.
- The dragon takes a quarter of whatever does not strike its head, so what strikes no part of it is dealt to the head. This also changes Starfall and
  the ultimates against it (`MagicDamage.hurtSettled`).
- Cataclysm's bosses take no more than so much in a second, whatever strikes them. Beats are left out of that count (`#cataclysm:bypasses_hurt_time`, in
  the Cataclysm compat jar), or a burn would use up the room of real hits. The other rule of theirs stands: a boss takes less from whoever is beyond its range and
  nothing from half as far again (the Ender Golem from beyond nine blocks), beats included, measured to whoever set them.
- A client hears only that a beat has landed (`LingeringBeatPayload`), never that it was set, so setting it again cannot be seen.
- **The look** (`LingeringLook`, `LingeringTint`; Sanchit picked the rising motes on 2026-12-24): two or three small motes rise from the body at a beat, one pool of 48 for everything, nothing beyond 32
  blocks; and a faint breath of the colour comes over the body and goes again within 0.3 seconds, without an edge at either end. Light added to a skin is as strong as the skin is light, so how much is added
  follows from the middle one of the skin's greys, looked at once: 0.17 on a zombie, 0.35 on the Netherite Monstrosity, 0.6 on a Warden. On a big body the motes start in front of it.
- **The number** (`QuietNumber` in `ascension-compat-immersivedamageindicators`, from `LingeringBeatEvent`): in the kind's colour, half as big as a hit's, close over the head under the hits' numbers. It does
  not pop and does not climb; it comes and goes softly and is gone when the next beat brings the next one. Where it would lie on another enemy's it stands a row higher, three rows at most.
- A mob taller than 2.8 blocks shows its numbers in front of its chest; they used to be drawn inside it, for ordinary hits as well.

## What was measured

- **Server** (`damage-checks.txt`, the part "damage over time"): one hit gives six beats ten ticks apart and 1% of the target's health in all; a weapon that
  sets it every fourth tick never moves a beat; each of the four rules for a second hit; a kill counts as the player's; Magic Resist and Armor meet it; the Warden, the
  Wither, the Ender Dragon and Cataclysm's bosses each lose their 1%; 27 weapons and pieces and 36 runes set nothing off.
- **Client** (`worn-shots.txt` with the word `lingerfilm`, or `lingerboss` for the boss alone; films `film-linger-*`), 2026-12-24 at midnight: 0.02 ms of the processor and
  0.001 ms of the graphics card a frame, the same for ten burning zombies as for one. A zombie and the Netherite Monstrosity both get about 8% brighter at the height of a breath, and are back
  within 0.3 seconds.
- **Weak spot:** on the Monstrosity's chest, dark stone and bright lava, the small number is hard to read. Its motes and the breath are seen.
