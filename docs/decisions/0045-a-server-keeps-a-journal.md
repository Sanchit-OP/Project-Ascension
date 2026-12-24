# ADR-0045: A server keeps a journal, in its own module, and tells nobody else

- **Status:** Accepted
- **Date:** 2026-12-25
- **Builds on:** [ADR-0003](0003-modular-architecture-and-compatibility-policy.md), [ADR-0007](0007-performance-contract.md),
  [ADR-0011](0011-tier-1-modules-share-contracts-through-core.md)

## Context

Sanchit, before the friends' play test: "add some code which logs good things in the session and like bad things in the session, errors and all
those things, and maybe have it like compressed ... so maybe later you can go through the logs and check for the errors and check for the things
which can be better optimized."

The server's own log does not do that. It says "Can't keep up! Running 2034ms behind" and not what the server was doing; it repeats one warning
ten thousand times; it holds every player's IP address and chat; and what matters for the balance (how long a boss took, where people died) is
not in it at all.

## Decision

**1. A new Tier 1 module, `ascension-journal`.** It needs only `core`, works in any NeoForge server, and is left out by leaving the jar out. It is not
in `core`, because `core` does nothing by itself (ADR-0011).

**2. The other modules tell it things through a contract in `core`, `com.ascension.core.api.journal`.** `Journal.entry(mark, what)...write()` where
something happens, and two kinds of probe for facts that are asked for (a world's ships, how a player gets their positions). Nobody knows whether a
journal is kept; without one the calls do nothing. What belongs to a third-party mod is told by its compat jar: Sable's UDP and ships by `ascension-compat-sable`, FTB
Quests' finished quests by `ascension-compat-ftbquests`.

**3. No mixin.** Everything is read from NeoForge's events and from what the game offers. The one thing that is not offered, the list of ticking block entities, is read by
reflection, and without it only that count is missing. Where the time goes is found by **looking at the server thread's stack** from another thread: twice a second always, and forty times a
second once a tick is late. NeoForge gives every mod its own Java module, so a frame says whose it is.

**4. The server's thread never waits for it.** It puts lines into a queue of 2,048; a thread of its own sorts, counts, compresses and writes. A full queue drops the
line and counts it. The one exception is the end of the server, which waits three seconds at most for the file to be closed.

**5. One compressed file for each session of play, flushed every fifteen seconds**, so that a crash, a kill or a power cut costs a quarter minute. A session ends when the
server stops, or when somebody joins after everybody had been gone for ten minutes. At most 60 files and 64 MB, the oldest go first.

**6. Privacy.** Names and places are written, because they are what makes the file useful and it stays on the disk of the friend who hosts. **Never written:** IP addresses, uuids, tokens, chat, a
command's words, the name of the computer's user. Other mods' log lines pass through `Scrub` before they are kept. **Nothing is ever sent anywhere**; there is no code in the
module that opens a connection. On by default on a dedicated server, off by default in single-player, and one setting (`enabled`) turns it off.

## Why not something else

- **spark** is a better profiler, and it only knows about what it was started for: somebody has to be there, start it during the lag, and its report is uploaded to a website. This one is there when it happens, and stays at home. They get along.
- **Java Flight Recorder** knows more than both and writes hundreds of megabytes an evening that only a specialist reads. For a hunt on our own machine it stays the tool (`-Pjfr`).
- **Reading `latest.log` afterwards**: see above; and it would have to be scrubbed by hand before anybody sends it.

## Consequences

- Every module that has something to tell calls `Journal` at that place, one line each. It must not be called every tick.
- `tools/read-journal.py` turns a file into a page. The format is documented in [`server-journal.md`](../technical/server-journal.md), and `format` in the head is raised when it changes.
- Its own cost is in every journal (`own_ms`), and has to stay below 0.05 ms a tick.
- Whoever gives a journal away gives away names, places and what the players did. The players of a server should know that one is kept.
