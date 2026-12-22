# Planets

> **Updated 2026-09-05.** Per [ADR-0005](../decisions/0005-v1-scope-vertical-slice.md), **v1
> builds Earth + Moon + Planet 3 only**. The seven-step critical path below remains the design
> target; only the *build* order is cut. Planet 3 is in the slice specifically because it
> proves the framework generalises rather than being Moon-shaped.
>
> Per [ADR-0004](../decisions/0004-fully-custom-dimensions.md), planets are **data-driven
> JSON**, so worlds 4-7 are authoring work rather than engineering work.
>
> **Numbering checked 2026-12-22.** The End took slot 4 on 2026-10-20 (ADR-0028) and every later world moved up by
> one. This page had only half followed, and described two different Planet 5s. The table below is now the one list.
> Anything written before that date may still use the old numbers.

## Purpose

Defines the role of each planet in the progression route.

## Current Scope Assumptions

- Version-one critical path contains seven mandatory off-world progression steps.
- The Moon is a mid-campaign progression world, not a tutorial.
- The Moon contains its own meaningful content, boss, and connected portal progression element.
- Optional space stations or meteor events may exist as small side destinations with curated rewards.

## The Worlds, One List

"Critical path" is the old name for this list. No world is required (ADR-0018); the order is only distance from Earth.

| World | What it is | Number before 2026-10-20 | State |
|---|---|---|---|
| Earth | Controlled starting world: primitive survival, basic engineering, first ship | Earth | Built |
| Moon | Vacuum: the oxygen step, two keepers, the first repaired return gate | Moon | Built |
| Planet 3 | The real Nether, opened to the sky: wear gold against the rot, netherite (ADR-0017) | Planet 3 | Built |
| Planet 4 | The End as an asteroid belt: no floor, the Ender Dragon, the Elytra (ADR-0028) | new | Built |
| Planet 5 | The predator world: it hunts you; new armor material, short of its full potential | Planet 4 | Designed, not built ([ADR-0036](../decisions/0036-planet-5-hunts-you.md), [`planet-5.md`](../lore/planet-5.md)) |
| Planet 6 | The forge world: an ancient megastructure whose dormant forge brings that armor to its full potential | Planet 5 | An idea |
| Planet 7 | The war-machine world: industrial machines are the threat, firearms the prize | Planet 6 | An idea |
| Planet 8+ | Not defined | Planet 7+ | Nothing |

## Earth Rules

- Earth is intentionally constrained rather than feature-complete vanilla.
- Many standard ores or progression shortcuts can be removed or relocated.
- Nether portal access is not available through normal vanilla progression.
- Earth should teach long-term preparation, engineering, and resource discipline before real off-world expansion.

## Locked World Notes

- Team members can piggyback on the team's current unlocked planet immediately.
- Optional side destinations should stay limited and curated rather than sprawling.
- Some off-world environments can borrow End-like or Nether-like visual and biome logic without using vanilla dimension progression directly.
- **Planet 3 is the Nether world** (Sanchit, 2026-10-06; replaces "radiated power world"). Mostly
  Nether in feel, not an exact copy. **No roof**: open sky up to the shared space dimension, so it
  is reached like every other planet. **Netherite** is its unique resource, which also pays back
  the recipe debt ADR-0014 created. A boss is wanted. Full spec, and the questions still open, in
  `plans/m3-vertical-slice.md` under M3.3.
- **Planet 4 is the End** (ADR-0028, 2026-10-20), breathable, with its gate in the Dragon's exit portal.
- **Planet 5 is the predator world.** The Sealers bred the keepers there (`docs/lore/the-end.md`). It gives an armor material that is
  taken from what hunts you. Sanchit chose *The Hunt* (2026-12-22): the rule is "do not be followed". The design fields are in ADR-0036.
- **Planet 6 is the forge world:** an ancient megastructure with a dormant forge that must be powered on. Waking it brings Planet 5's armor to its
  full potential. That is a reward for having been to both, not a lock on either (ADR-0018).
- **Planet 7 is the war-machine world:** the industrialization and firearms step, with industrial war machines as the primary threat.
- Some mandatory progression beats can be structure clears, repairs, and siege survival sequences rather than boss kills.

## Planet Template

- Fantasy
- Threat
- Constraint
- Objective
- Prize
- Mastery loop

## Required Fields Per Planet

- Orbit gameplay purpose
- Surface survival mechanic
- New movement mechanic
- Unique resource gate
- Core structure or dungeon
- Boss or conquest condition
- Permanent post-clear travel improvement

## Planet Classification

- Starting world: primitive foundation and first long-term engineering goals
- Mandatory worlds: critical-path progression steps that unlock future capability
- Optional worlds or side locations: support mastery, upgrades, lore, or rare materials
- Orbital side destinations: stations, wrecks, meteors, or ruins that provide focused optional rewards

## Critical-Path Rules

> **Superseded 2026-10-12 by [ADR-0018](../decisions/0018-no-world-is-required.md):** no world
> is required, so there is no critical path. Kept for the per-world design rules, which still hold.

- No mandatory world can exist only to provide a resource.
- Every mandatory world must introduce one primary survival rule.
- Every mandatory world must introduce one movement or traversal wrinkle.
- Every mandatory world must contain at least one permanent unlock that changes future play.
- Orbit must have gameplay purpose beyond being a loading layer.

## Open Questions

- What are the final names and identities of the remaining mandatory worlds?
- Which mandatory steps are full planets versus smaller moons, ruins, or orbital layers?
- Which late-game worlds introduce systems beyond armor and guns?
- **The ice world has no number.** The Moon already promises one in the game: the tablet *Many Worlds* says "Seas under ice" and a mural, *Ring on
  Ice*, shows a gate on a frozen sea. Its other two promises are kept (the burning world is Planet 3, the great forge is Planet 6). Is the
  ice world Planet 7, Planet 8, or a side of one of them?
