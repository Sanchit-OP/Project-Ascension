# ADR-0046: Where another mod does the same work for every frame, a small client jar of ours has it do so less often

- **Status:** Accepted
- **Date:** 2026-12-26
- **Builds on:** [ADR-0003](0003-modular-architecture-and-compatibility-policy.md) (mixins only in Tier 2, each with an ADR), [ADR-0007](0007-performance-contract.md)

## Context

After the first evening with friends the game was slow near their base, a hall of Create machines with chests and animals beside it. Sanchit: "i want you to fuking double the fps with the
create ... gpu is still idel use it . use the cpu correctly".

It was not the simulation: the server's middle tick was 8 to 15 ms that evening. It was the drawing, and not the graphics card, which was a third busy. One processor thread tells the card what to draw, and it did not
keep up. A recording of that thread at the base, seven minutes long, with Colorwheel already in (it takes the biggest piece, Create's machines, by itself) showed two pieces of work that bring nothing to
the picture:

| Work on the drawing thread | Of its time | What is wrong with it |
|---|---|---|
| Distant Horizons unpacking the far land a server sends | 13% | It never stops while the land around is unknown, and has nothing to do with drawing |
| The shadow map: the whole world drawn again as the sun sees it, with every creature, chest and backpack | 15 to 18% | Done for every frame; at a hundred frames a second the last one is ten milliseconds old and looks the same |

Neither mod has a setting for it.

## Decision

**1. `ascension-compat-distanthorizons` has the far land unpacked on a thread of its own.** Distant Horizons answers a request as soon as the packet is in, wherever that happens to be, and in a game joined to a server
that is the drawing thread. In single-player its own workers do it. One redirect hands the unpacking to one quiet thread of ours (below normal priority, gone after ten idle seconds); what comes after is
Distant Horizons' own code, unchanged.

**2. `ascension-compat-iris`, new: the shadow map is drawn sixty times a second, not for every frame.** A frame that keeps the map neither clears nor draws it. The map is drawn anew before that when it would show: Iris hangs it on
a grid of two blocks around the camera, and it lies exactly right for as long as the camera's grid point is the same (`ShadowSight`, with a test against Iris's own arithmetic); and when the view has turned by five degrees, because
the map holds only what can throw a shadow into the view. A pack that fills images or runs programs of its own in the shadow pass (coloured light in some packs) is left alone.

**3. The same jar repairs a fault between Iris and Distant Horizons.** Now and then the far land lay over the near ground, with caves showing through it, until the shaders were loaded again: seen in test runs, and by
Sanchit. When the game builds its screen buffers anew at the same size, Iris hangs the new depth buffer on Distant Horizons' framebuffer too and does not take it off again (`FarLandDepthMixin` says how). It is one more
mixin, of one line. Proved in the test client: the same start, with the window's buffers rebuilt while the world loads, is broken without it and whole with it.

**4. All of it can fail without harm.** No mixin is required (`require = 0`), each mod is reached by name, and where a hook does not find its place the other mod does what it always did. One setting, `shadowsPerSecond`, in the
jar's client config file; 0 gives the old way back.

## Why not something else

- **Fewer shadows** (no creatures, no chests, a shorter distance): it can be seen, and it saves less.
- **Drawing the shadows on another thread:** OpenGL has one thread.
- **Turning far land or minimap off:** Sanchit keeps both.
- **Fewer animals or no AI for them:** the server was not what was slow, and the animals' own thinking on the client is about 5%.
- **Xaero's minimap sixty times a second as well** (3 to 5% in the recording): built and measured, 8.1 ms a frame with it and 8.2 without, no difference worth a jar. Taken out again.

## Consequences

- One more jar in the player pack, not on a server.
- A frame that draws the shadows takes a millisecond or two longer than one that does not. That is the spread there was before between any two frames.
- An update of Iris or Distant Horizons can switch one of these off without a word. Measuring the base again (`docs/technical/performance-log.md`, 2026-12-26) shows it.
