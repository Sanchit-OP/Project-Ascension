# The server's journal

`ascension-journal` (ADR-0045) writes one small compressed file for each session of play on a dedicated server: how fast it ran, what the slow
moments were busy with, each error once, how the players' connections held up, and what they did. It is made to be read afterwards.

## Reading one

```
python tools/read-journal.py path/to/2026-12-27_20-01-33.jsonl.gz -o page.md
python tools/read-journal.py path/to/ascension-journal          (the newest in a folder)
python tools/read-journal.py <file> --lines pause               (raw lines of one kind)
```

The files lie in `logs/ascension-journal/` in the server's folder. **To send one: that one file is enough.** It holds player names, places and what was done, and no address, uuid, token or chat.

The page says what to look at first, what the players marked, what was bad (sorted by the seconds players had to wait), what was good, the deaths and bosses, a line for each player, the speed in pieces of a few minutes,
where the server's time went by mod and by method, and the machine.

**Tick time, memory and players of an evening:** the first command above, then the page's table "How fast the server ran". One row for every few minutes: players on, the middle, 95 %, 99 % and worst tick in milliseconds (50 is what one may take), ticks over
50, chunks made, memory still in use after a collection ("live memory": if it only ever climbs, something is being kept), processor. "The players" has worlds, ping and deaths for each. Minute by minute: `--lines minute`, where `tick`, `gc.live_mb`, `mem` and
`online` are the same numbers. For a milestone, the rows go into [`performance-log.md`](performance-log.md) (ADR-0008).

A file from a killed server has no end mark. The reader reads it up to the last flush, at most fifteen seconds before the end.

## In the game

- `/journal note it lagged here` marks the moment, for anybody. It keeps the place and the last hundred ticks.
- `/journal` says whether one is kept, and to an operator also which file, how many lines, and what it costs.

## Settings

`config/ascension_journal-common.toml`, read when the server starts:

| Setting | Default | |
|---|---|---|
| `enabled` | true | The switch |
| `inSinglePlayer` | false | Also in a single-player world, or one opened to friends from the game |
| `keepFiles`, `keepMegabytes` | 60, 64 | How much is kept; the oldest go first |
| `fileMegabytes` | 8 | A longer one goes on in a second file |
| `pauseMillis` | 150 | From here on a tick is written down by itself |
| `lookEveryMillis` | 500 | How often to look at what the server is doing; 0 never |

## What is in a file

Gzip over lines of JSON. Every line has `t` (seconds on the journal's clock; the head has the time of day for its own `t`) and `k`, its kind:

| Kind | When | What |
|---|---|---|
| `head` | first | version, mods with versions, Java and its `-X` switches, memory, processor, `format` |
| `settings` | once started | view and simulation distance, difficulty, our modules' server and common configs, how long the start took |
| `minute` | each minute with somebody on, one in ten without | `tick` (middle, 95 %, 99 %, worst, ticks over the budget, milliseconds lost), each world's share and census (entities and ticking block entities by kind, chunks, ships), `where` (looks at the server's thread: part of the tick, mod, method, count), garbage collection, memory, processor, a line for each player, `own_ms` |
| `pause` | a tick, or the time between two, of `pauseMillis` or more | how long, chunks made and loaded, saving, garbage collection during it, what was seen how often, the commonest stack; after a long one a census |
| `stuck` | the server stands still for 10, 30 and 55 s | the stack, written at once |
| `error` | the first time | level, logger, the sentence, the whole stack with causes, a number |
| `again` | each minute | how often each number came again, and a few other fillings of the same sentence |
| `join`, `arrived`, `world`, `leave` | | seconds to log in; seconds until the ground and the whole view were there; how long in the world before; why they left |
| `death`, `boss`, `advancement` | | cause, killer, place, armor; time, damage by player, health left if it was not beaten |
| `event` | told by a module through `core.api.journal` | `mark` good, guard or play, and `what`: see below |
| `note` | `/journal note` | text, place, the last hundred ticks |
| `stopping`, `end` | | a file without `stopping` crashed, one without `end` was cut off |

| `what` | From | Mark |
|---|---|---|
| `gate_lit` | worlds | good |
| `ship_crossed`, `crew_followed` | compat-sable | good |
| `quest_done` | compat-ftbquests | good |
| `skill_points` | combat | good |
| `ultimate`, `finisher` | combat | play |
| `crossing_parked`, `crossing_not_ready`, `ship_not_seen_holding`, `ship_gone_at_login`, `back_on_the_ship_at_login`, `seated_again` | compat-sable | guard |
| `boss_health_mended` | combat | guard |

**The ping** is not the game's number. The game mixes each answer into a slow average, which hides jumps; `PingMeter` undoes the mixing. There are only four answers a minute.

## Telling it something from a module

```java
Journal.entry(Journal.Mark.GOOD, "gate_lit").who(player).put("planet", id).write();
```

Where it happens, on the server, never every tick. Facts to be asked for (a count, a state) go through `Journal.describeWorld` and `describePlayer`, registered once. Never put an address, a uuid or
chat into one. A new `what` wants a line in the table above and, if it is a guard or a good thing, its words in `tools/read-journal.py`.

## How it was tested

`journal-checks.run` in the server's folder starts `JournalChecks`: two stand-in players and a bad evening in two and a half minutes. With `kill` in that file the program ends as if the plug had been pulled; with `crash` the server
crashes; otherwise it stops.

**Seen on a dedicated server on 2026-12-25** (134 mods, four runs, and a fifth with main merged in): two busy ticks, land made while the server waited, a garbage collection asked for, 500 warnings of one kind, an error with an address, a uuid, a token and a home folder in
it, a Warden, a death, a journey to the Nether, a note, a timeout. All of it was in the file, the four secrets were not. After a pulled plug everything up to 30 seconds before could be read (the last minute's numbers had not been
written yet); after a crash the page begins with the crash. A file of two and a half minutes is 8 KB, most of it the list of mods and the first errors.

**Its cost:** 0.0095 ms a tick on the server's thread with two players (the rule is 0.05), the looks at the stack counted in full. Not counted: reading the clock twice for each world and each tick.

**Not seen yet:** real players on a real network, so the ping's numbers are only tested against the game's own sum; Sable's UDP coming up (stand-ins have no network, they are always `tcp`); a quest finished in FTB Quests; an evening of hours.
