# ADR-0042: A player's body in our moves is posed by combat and moved by an optional jar

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

Sanchit's review of the ultimates and finishers (`plans/combat-review-2026-12-24.md`): the character has to act. "You drive your own weapon into the
ground, and that calls the great one down." Until now a copy of the weapon did everything beside somebody who stood still, and he found that odd.

Minecraft has no way for a mod to turn a player's arms: the model sets them itself every frame. It takes a mixin into the player's model, and Tier 1 has none
(ADR-0003). The pack already carries a library that does exactly this, **Player Animator** 2.0.4 (KosmX, MIT), because Better Combat needs it.

## Decision

**Combat says how a body stands, a bridge moves it.**

- `ascension-combat` keeps the motions as files (`assets/ascension_combat/body_motion/*.json`): at which tick the hands, feet, hips and head are where, and where
  the blade points. It works out the turns of the six boxes of a player's model and of the weapon in the hand. All of it is arithmetic of ours, with unit tests
  and an offline preview (`tools/body-preview/preview.sh`), and none of it knows Player Animator.
- `com.ascension.combat.api.client.BodyMotions` answers, for one player and one moment, how that body is. Client only.
- **`ascension-compat-playeranimator`** (Tier 2, client only) gives each player one more layer in Player Animator, above Better Combat's, that asks this. That is
  all it does. It requires Player Animator `[2.0.1,3.0)`; the jar we compile against is kept in its `libs`, unchanged, with its licence named, and never shipped.

The weapon in the hand is the real one, whatever it is: the length from the grip to the point is measured on what the game draws in a hand, and the pose follows
it. Left-handed players are mirrored.

Everybody near sees it, because every client already hears of an ultimate or a finisher (`SpectaclePayload`) and works the pose out for itself. Nothing new is
sent.

## Consequences

- Without the jar or without the library, everything else about these moves is the same and the body stands still. Light that belongs on a swung blade is then
  not drawn, because no blade is there.
- No bending elbows or knees: that needs a second library (bendy-lib), which the pack does not have. The arms and legs of our motions may leave their joints by up
  to three and a half sixteenths of a block to reach what they reach for.
- Another animation library could be supported by another such jar without touching combat.
- Player Animator 3 is another library under the same name; the version range keeps it out until somebody looks.

## Rejected

- **Better Combat's own animation files** (`player_animation`): they play from an attack, on Better Combat's terms, and combat would depend on it.
- **Animation files in Player Animator's format, played by its own player**: written as turns of boxes, they cannot say "the point stands in the ground" for a
  weapon of any length.
- **Our own mixin into the player's model**: a second one beside Player Animator's, in the same methods.
