# Damage over time: one shared piece

Sanchit, 2026-12-24, on the first drawing of a burn: it "look to much too extra", and "we need a class or fuction which we can use as we need this
effort everyehere right". So there is one piece for every damage over time, and one quiet look for all of it.

**Where this stands:** written, not finished, and **not yet compiled** (2026-12-24, 18:20). See "What is left" at the end. Nothing of it has run on a server or been seen in a client.

## What deals damage over time today

| Whose | What | Moves onto this? |
|---|---|---|
| Ours, combat | Nothing. Unending Despair is a pulse round its wearer, Heartwood's Corruption is stacks without damage, Protean Mask's backfire is one cost | No |
| Ours, atmosphere | `OxygenTracker` hurts a player without air | No: a Tier 1 module never depends on another (ADR-0011) |
| Vanilla | Poison, wither, fire and lava, freezing, drowning, starving, cactus, magma | No |
| Cataclysm | Abyssal Burn, Abyssal Curse and Wetness, 1 damage at a time | No |

So no effect we have today truly moves over. The first users are the burn (Aetherwright's third keystone) and the debt of Not Yet (Vanguard's third).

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
`LingeringDamage.isBeat()` first: a beat is no hit, so it sets off no weapon effect, rune, shield or ultimate. Siphon does heal from it.
`/ascension lingering set <targets> <kind> [times]` tries a kind out; in dev runs `/ascension lingering onhit <kind>` gives it to every hit.

## How it works

- One ledger of ids and numbers hangs on each server level (`LingeringLedger`), never saved, gone with the level, the target or its death (ADR-0007).
- A beat is dealt inside the half second in which the game takes health and shows nothing: no red flash, cry or push (`QuietDamage`). That needs
  `LivingEntity.lastHurt`, opened by an access transformer, the project's first.
- The dragon takes a quarter of whatever does not strike its head, so what strikes no part of it is dealt to the head. This also changes Starfall and
  the ultimates against it (`MagicDamage.hurtSettled`).
- A client hears only that a beat has landed (`LingeringBeatPayload`), never that it was set, so setting it again cannot be seen.
- The look (`LingeringLook`): a few motes at a beat, a faint tint for a fifth of a second, one pool of 48 motes, nothing beyond 32 blocks.
  Two versions stand ready to be filmed: `RISING` (motes and tint) and `FALLING` (drops, no tint).

## What is left

0. The first compile.
1. Unit tests for the ledger's rules, and server checks: each rule, the beat kept, the end, a death, the dragon, a boss, nothing else set off.
2. The number in the kind's colour, in `ascension-compat-immersivedamageindicators`, from `LingeringBeatEvent`.
3. The film: a zombie, a boss, a fast weapon for five seconds, ten at once, in both looks, with `Meter`'s numbers.
4. An ADR. The kind `afterglow` is a stand-in for the burn until Magic Power exists.
