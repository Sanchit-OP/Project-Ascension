#!/usr/bin/env python
"""Turns a server's journal into one page: what to look at first, what was bad and how much it hurt, what was good, and the numbers.

    python tools/read-journal.py                          the newest journal in logs/ascension-journal
    python tools/read-journal.py 2026-12-27_20-01-33.jsonl.gz
    python tools/read-journal.py <file or folder> -o page.md
    python tools/read-journal.py <file> --lines pause     the raw lines of one kind, for looking closer

The journal is written by the ascension-journal module (docs/technical/server-journal.md says what is in it). Needs nothing but
Python. A file whose server was killed has no end mark; everything up to the last write is read all the same.
"""

import argparse
import datetime
import json
import math
import os
import sys
import zlib
from collections import Counter, OrderedDict, defaultdict

HERE = os.path.join('logs', 'ascension-journal')
ENDING = '.jsonl.gz'
CRASH = 'Encountered an unexpected exception'
WANTED_TO_LEAVE = ('disconnected', 'multiplayer.disconnect.generic', 'server closed', 'multiplayer.disconnect.server_shutdown')


# --- the file ---------------------------------------------------------------------------------------------------------

def unpack(data):
    """The text of a gzip file, and whether it was properly ended."""
    reader = zlib.decompressobj(31)
    out = bytearray()
    try:
        # In pieces, so that a broken place costs what comes after it and nothing before.
        for at in range(0, len(data), 4096):
            out += reader.decompress(data[at:at + 4096])
    except zlib.error:
        return bytes(out), False
    return bytes(out), reader.eof


def read(path):
    with open(path, 'rb') as handle:
        text, whole = unpack(handle.read())
    lines = []
    for each in text.decode('utf-8', 'replace').split('\n'):
        try:
            line = json.loads(each) if each.strip() else None
        except ValueError:
            line = None   # the last one of a killed server, cut in the middle
        if isinstance(line, dict):
            lines.append(line)
    return lines, whole


def find(what):
    """A file, or the newest one in a folder."""
    if os.path.isdir(what):
        names = sorted(name for name in os.listdir(what) if name.endswith(ENDING))
        if not names:
            sys.exit('No journal in %s' % what)
        return os.path.join(what, names[-1])
    if not os.path.exists(what) and os.path.exists(os.path.join(HERE, what)):
        return os.path.join(HERE, what)
    if not os.path.exists(what):
        sys.exit('There is no %s' % what)
    return what


# --- small words ------------------------------------------------------------------------------------------------------

def span(seconds):
    seconds = int(round(seconds))
    if seconds < 90:
        return '%d s' % seconds
    minutes = seconds // 60
    return '%d min' % minutes if minutes < 60 else '%d h %02d min' % (minutes // 60, minutes % 60)


def short(name):
    """minecraft:the_nether is the_nether; other mods keep their name."""
    return str(name).replace('minecraft:', '')


def table(head, rows):
    if not rows:
        return []
    out = ['| ' + ' | '.join(head) + ' |', '|' + '---|' * len(head)]
    for row in rows:
        out.append('| ' + ' | '.join(str(cell).replace('|', '/').replace('\n', ' ') for cell in row) + ' |')
    return out + ['']


def some(items, most=6):
    items = list(items)
    return ', '.join(items[:most]) + (' and %d more' % (len(items) - most) if len(items) > most else '')


class Journal:

    def __init__(self, lines, whole):
        self.lines = lines
        self.whole = whole
        self.of = defaultdict(list)
        for line in lines:
            self.of[line.get('k')].append(line)
        self.head = self.of['head'][0] if self.of['head'] else {}
        self.settings = self.of['settings'][0] if self.of['settings'] else {}
        self.minutes = self.of['minute']
        try:
            self.clock = datetime.datetime.fromisoformat(self.head['clock'])
        except (KeyError, ValueError):
            self.clock = None
        self.zero = self.head.get('t', 0)
        self.last = max((line.get('t', 0) for line in lines), default=0)
        self.seen = Counter()
        self.also = defaultdict(list)
        for line in self.of['error']:
            self.seen[line['id']] += 1
        for line in self.of['again']:
            for number, count in line.get('n', {}).items():
                self.seen[int(number)] += count
            for number, others in line.get('also', {}).items():
                self.also[int(number)] += others
        self.crash = next((line for line in self.of['error'] if CRASH in line.get('says', '')), None)

    def when(self, t):
        if self.clock is None:
            return '%d s' % t
        return (self.clock + datetime.timedelta(seconds=t - self.zero)).strftime('%H:%M:%S')

    def place(self, line):
        return '%s at %s' % (short(line.get('world', '?')), ' '.join(str(line.get(axis)) for axis in 'xyz' if line.get(axis) is not None))

    def near(self, t):
        """The minute that ends after t."""
        return next((minute for minute in self.minutes if minute['t'] >= t), self.minutes[-1] if self.minutes else None)

    def ending(self):
        if self.crash:
            return 'The server **crashed**: %s' % self.why(self.crash)
        if self.of['end']:
            return 'It ended properly: %s.' % self.of['end'][-1].get('why', '?')
        stuck = self.of['stuck'][-1] if self.of['stuck'] else None
        if stuck and stuck['t'] > self.last - 60:
            return '**The server stood still and did not come back.** The last thing it said is from %s.' % self.when(self.last)
        return '**The server was cut off** (killed, or the machine went down), or it is still running. The last thing it said is from %s.' % self.when(self.last)

    @staticmethod
    def why(error):
        stack = error.get('stack') or []
        causes = [line for line in stack if not line.startswith(' ')]
        return causes[-1].replace('caused by ', '') if causes else error.get('says', '?').strip().split('\n')[0]


# --- what was bad -----------------------------------------------------------------------------------------------------

class Bad:
    """One trouble. `hurt` is in seconds a player had to wait, added up over players; `guess` says that it is only a guess of the like."""

    def __init__(self, hurt, title, facts, advice, guess=False, stack=None):
        self.hurt, self.title, self.facts, self.advice, self.guess, self.stack = hurt, title, facts, advice, guess, stack


ADVICE = {
    'waiting for a chunk': 'Something asked for a chunk that was not there and the whole server waited for it. Whoever asked should ask for loaded chunks only, or have it loaded beforehand.',
    'machines and other block entities': 'A machine is expensive to tick. See how many there are in the census of that minute, and whether they can rest.',
    'entities': 'Entities are expensive here. See the kinds and the most crowded chunk in the census of that minute.',
    'saving': 'Writing the world to disk held up the tick. A slow disk or an antivirus looking into the world folder does this.',
    'putting a chunk into the world': 'New land being put into the world. Generating ahead (Chunky) spares players this.',
    'chunks': 'The chunks\' own work: tracking, random ticks, spawning. A smaller simulation distance makes all of it cheaper.',
    'a mod\'s own work around the tick': 'A mod does this by itself every so often, outside the worlds\' own tick. The method says which.',
    'a command': 'A command did this. Not a fault of the server, unless a command block does it again and again.',
}


def cause(pause):
    """What a pause is filed under."""
    if pause.get('gc_ms', 0) > 0.6 * pause['ms']:
        return ('Java collecting garbage', '', '')
    if pause.get('at'):
        return tuple(pause['at'][0][:3])
    return ('not seen', '', '')


def pauses(journal):
    groups = OrderedDict()
    for pause in journal.of['pause']:
        groups.setdefault(cause(pause), []).append(pause)
    for (area, mod, where), all_of_it in groups.items():
        hurt = sum((pause['ms'] - 50) / 1000 * max(1, pause.get('online', 0)) for pause in all_of_it)
        worst = max(all_of_it, key=lambda pause: pause['ms'])
        facts = ['%d time%s, the longest %.2f s at %s' % (len(all_of_it), '' if len(all_of_it) == 1 else 's', worst['ms'] / 1000, journal.when(worst['t']))]
        made, loaded, saved = Counter(), Counter(), 0
        for pause in all_of_it:
            for world, share in pause.get('worlds', {}).items():
                made[world] += share.get('made', 0)
                loaded[world] += share.get('loaded', 0)
                saved += bool(share.get('saved'))
        if sum(made.values()):
            facts.append('%d chunks made meanwhile (%s)' % (sum(made.values()), some(short(w) for w, n in made.most_common() if n)))
        if sum(loaded.values()):
            facts.append('%d chunks loaded from disk' % sum(loaded.values()))
        if saved:
            facts.append('the world was being saved')
        slowest = max(worst.get('worlds', {}).items(), key=lambda each: each[1].get('ms', 0), default=None)
        if slowest and slowest[1].get('ms', 0) > 0.4 * worst['ms']:
            facts.append('most of the longest in %s (%d ms)' % (short(slowest[0]), slowest[1]['ms']))
        if worst.get('gc_ms') and area != 'Java collecting garbage':
            facts.append('%d ms of the longest were garbage collection' % worst['gc_ms'])
        for world, census in worst.get('there', {}).items():
            facts.append('there: ' + describe_world(world, census))
        if area == 'Java collecting garbage':
            title, advice = 'Pauses while Java collected garbage', 'More memory helps only if the live memory (see below) is close to the limit. Otherwise try -XX:+UseZGC -XX:+ZGenerational.'
        elif area == 'not seen':
            title, advice = 'Pauses whose cause was not seen', 'They were over before anybody looked, or the whole machine was busy. See the processor\'s load below.'
        else:
            title = 'Pauses, %s: %s%s' % (area, '' if mod == 'minecraft' else mod + ', ', where)
            advice = ADVICE.get(area, 'The stack below shows the place.')
        yield Bad(hurt, title, facts, advice, stack=worst.get('stack'))


def steady(journal):
    """Being a little too slow all the time, which no single pause shows."""
    hurt, minutes, where = 0, 0, Counter()
    pause_lost = defaultdict(float)
    for pause in journal.of['pause']:
        minute = journal.near(pause['t'])
        if minute and pause.get('in') == 'tick':
            pause_lost[minute['t']] += pause['ms'] - 50
    for minute in journal.minutes:
        lost = minute.get('tick', {}).get('lost_ms', 0) - pause_lost[minute['t']]
        if lost > 1000:
            hurt += lost / 1000 * max(1, minute.get('online', 0))
            minutes += 1
            for area, mod, method, count in minute.get('where', {}).get('at', []):
                where[(area, mod)] += count
    if minutes:
        total = sum(where.values()) or 1
        yield Bad(hurt, 'Ticks a little too long, all the time, in %d minute%s' % (minutes, '' if minutes == 1 else 's'),
                  ['busy with ' + some('%s (%s) %d %%' % (area, mod, 100 * n / total) for (area, mod), n in where.most_common(5))],
                  'No single pause: the sum of everything is too much for this processor. Begin with the first of the list.')


def connections(journal):
    for line in journal.of['leave']:
        why = line.get('why', '?')
        if why.lower() not in WANTED_TO_LEAVE and not why.lower().startswith(('disconnected', 'server closed')):
            yield Bad(60, '%s lost the connection: %s' % (line['who'], why), ['at %s in %s, after %s' % (journal.when(line['t']), journal.place(line), span(line.get('s', 0)))],
                      '"Timed out" is the network or a server that stood still; look whether a long pause was at the same time. Anything else is an error with a name.', guess=True)
    jumps, by_tcp, on = defaultdict(list), Counter(), Counter()
    for minute in journal.minutes:
        for player in minute.get('players', []):
            on[player['who']] += 1
            ping = player.get('ping', {})
            if ping.get('jump', 0) > 60 or ping.get('max', 0) > 400:
                jumps[player['who']].append((minute['t'], ping))
            if player.get('ships_by') == 'tcp':
                by_tcp[player['who']] += 1
    for who, bad in jumps.items():
        worst = max(bad, key=lambda each: each[1].get('max', 0))
        yield Bad(5 * len(bad), '%s had an uneven connection in %d of %d minutes' % (who, len(bad), on[who]),
                  ['worst around %s: ping up to %d ms, jumping by %d ms from one to the next' % (journal.when(worst[0]), worst[1].get('max', 0), worst[1].get('jump', 0))],
                  'If only one player has this, it is their line. If all have it at the same time, it is the host\'s.', guess=True)
    for who, minutes in by_tcp.items():
        if minutes > 1:
            yield Bad(minutes, '%s\'s ships came over TCP in %d of %d minutes' % (who, minutes, on[who]), ['the UDP way was not there'],
                      'Ships look jerky that way. The host has to let UDP through on the server\'s port, in the firewall and the router as for TCP.', guess=True)
    for line in journal.of['join']:
        if line.get('login_s', 0) > 20:
            yield Bad(line['login_s'], '%s waited %s to get in' % (line['who'], span(line['login_s'])), ['at %s' % journal.when(line['t'])], 'Seconds between the first knock and the world.')
    for line in journal.of['arrived']:
        if line.get('ground_s', 0) > 8 or line.get('ground_s', 0) < 0:
            waited = line['ground_s'] if line['ground_s'] >= 0 else 120
            yield Bad(waited, '%s stood over nothing for %s in %s' % (line['who'], span(waited), short(line['world'])), ['at %s; %d chunks were sent in %.0f s' % (
                journal.when(line['t']), line.get('chunks', 0), line.get('view_s', 0))], 'The chunk under the player came late: the land there was still being made, or the line is slow.')


def errors(journal):
    for line in journal.of['error']:
        count = journal.seen[line['id']]
        says = next((part.strip() for part in line.get('says', '').split('\n') if part.strip()), journal.why(line))
        if journal.crash and line is not journal.crash and abs(line['t'] - journal.crash['t']) < 2:
            continue   # the crash again, in the words of whoever passed it on
        if line is journal.crash:
            yield Bad(100000, 'The server crashed: %s' % journal.why(line), ['at %s' % journal.when(line['t'])], 'Nothing else matters before this one.', guess=True, stack=line.get('stack'))
            continue
        error = line.get('level') != 'WARN'
        in_play = line['t'] > journal.settings.get('t', 0)
        # An error weighs what a freeze of a few seconds weighs, a warning less than one of half a second, and less if nobody was on yet.
        hurt = min(30, 3 * math.log2(1 + count)) if error else min(2, 0.2 * math.log2(1 + count))
        hurt *= 1 if in_play else 0.2
        facts = ['%s from `%s`, first at %s%s' % ('error' if error else 'warning', line.get('by', '?'), journal.when(line['t']), '' if in_play else ', while starting')]
        if journal.also[line['id']]:
            facts.append('also: ' + some(journal.also[line['id']], 4))
        yield Bad(hurt, '%s%s' % (says[:160], ' (%d times)' % count if count > 1 else ''), facts, None, guess=True, stack=line.get('stack'))


GUARDS = {
    'crossing_parked': 'A ship was refused its crossing and stayed where it was',
    'crossing_not_ready': 'A ship crossed before the far side was ready',
    'ship_not_seen_holding': 'A crew followed a ship that had not been seen standing yet',
    'ship_gone_at_login': 'A player logged in and their ship was gone',
    'back_on_the_ship_at_login': 'A player had to be put back on their ship after logging in',
    'seated_again': 'A rider was sat down again',
    'boss_health_mended': 'A boss had the wrong health and was mended',
}
HARMLESS = {'back_on_the_ship_at_login', 'seated_again', 'boss_health_mended'}


def guards(journal):
    groups = OrderedDict()
    for line in journal.of['event']:
        if line.get('mark') == 'guard':
            groups.setdefault(line['what'], []).append(line)
    for what, all_of_it in groups.items():
        facts = []
        for line in all_of_it[:4]:
            rest = {key: value for key, value in line.items() if key not in ('t', 'k', 'mark', 'what', 'x', 'y', 'z')}
            facts.append('%s: %s' % (journal.when(line['t']), ', '.join('%s %s' % (key, short(value)) for key, value in rest.items())))
        yield Bad((1 if what in HARMLESS else 20) * len(all_of_it), '%s (%d)' % (GUARDS.get(what, what), len(all_of_it)), facts,
                  'Our own safety net acted. It did its work; the question is why it had to.', guess=True)


# --- what was good, and the numbers -----------------------------------------------------------------------------------

def describe_world(world, census):
    parts = ['%s: %d chunks, %d entities' % (short(world), census.get('chunks', 0), census.get('entities', 0))]
    if census.get('kinds'):
        parts[0] += ' (%s)' % some('%d %s' % (n, short(kind)) for kind, n in list(census['kinds'].items())[:4])
    if census.get('machines'):
        parts.append('%d ticking block entities (%s)' % (census['machines'], some('%d %s' % (n, short(kind)) for kind, n in list(census.get('machine_kinds', {}).items())[:4])))
    if census.get('crowd'):
        parts.append('%d entities in one chunk around %d %d' % tuple(census['crowd']))
    if census.get('ships'):
        parts.append('%d ship parts, the largest %s' % (census['ships'], some(census.get('largest', []), 2)))
    return '; '.join(parts)


def good(journal):
    """The evening as a line of moments."""
    moments = []
    for line in journal.of['event']:
        if line.get('mark') != 'good':
            continue
        what = line['what']
        if what == 'gate_lit':
            text = '**The gate of %s was lit** (gate number %s)' % (short(line.get('world')), line.get('gates'))
        elif what == 'ship_crossed':
            text = '**A ship crossed from %s to %s** with %s aboard, after waiting %.1f s for %s chunks' % (
                short(line.get('from')), short(line.get('world')), line.get('crew'), line.get('waited_s', 0), line.get('chunks'))
        elif what == 'crew_followed':
            continue
        elif what == 'quest_done':
            text = 'Quest done: %s (%s)' % (line.get('title') or line.get('quest'), some(line.get('team', [])))
        elif what == 'skill_points':
            text = '%s earned %s skill point%s for %s' % (line.get('who'), line.get('points'), '' if line.get('points') == 1 else 's', short(line.get('for')))
        else:
            text = what + ': ' + ', '.join('%s %s' % each for each in line.items() if each[0] not in ('t', 'k', 'mark', 'what'))
        moments.append((line['t'], text))
    for line in journal.of['boss']:
        who = some('%s %d' % each for each in sorted(line.get('by', {}).items(), key=lambda each: -each[1]))
        fell = ', %d player death%s meanwhile' % (line['deaths'], '' if line['deaths'] == 1 else 's') if line.get('deaths') else ''
        if line.get('won'):
            moments.append((line['t'], '**%s was beaten** in %s (%d health; damage: %s)%s' % (short(line['boss']), span(line['s']), line['health'], who, fell)))
        else:
            moments.append((line['t'], '%s was left alone after %s with %d %% of its %d health (damage: %s)%s' % (
                short(line['boss']), span(line['s']), 100 * line.get('left', 0), line['health'], who, fell)))
    for line in journal.of['advancement']:
        moments.append((line['t'], '%s: "%s"' % (line['who'], line.get('title', line['id']))))
    for line in journal.of['world']:
        moments.append((line['t'], '%s went from %s to %s after %s there' % (line['who'], short(line['from']), short(line['world']), span(line['stayed_s']))))
    for line in journal.of['join']:
        moments.append((line['t'], '%s came' % line['who'] + (', %.0f s after knocking' % line['login_s'] if line.get('login_s') else '')))
    for line in journal.of['leave']:
        moments.append((line['t'], '%s left after %s (%s)' % (line['who'], span(line.get('s', 0)), line.get('why'))))
    return sorted(moments, key=lambda each: each[0])


def players(journal):
    minutes, worlds, pings, jumps, udp = Counter(), defaultdict(Counter), defaultdict(list), defaultdict(list), defaultdict(Counter)
    for minute in journal.minutes:
        for player in minute.get('players', []):
            who = player['who']
            minutes[who] += 1
            worlds[who][short(player['world'])] += minute.get('s', 60)
            if player.get('ping'):
                pings[who].append(player['ping'].get('avg', 0))
                if 'jump' in player['ping']:
                    jumps[who].append(player['ping']['jump'])
            if 'ships_by' in player:
                udp[who][player['ships_by']] += 1
    deaths = Counter(line['who'] for line in journal.of['death'])
    used = defaultdict(Counter)
    for line in journal.of['event']:
        if line.get('mark') == 'play' and 'who' in line:
            used[line['who']][line['what'] + (' ' + line['move'] if 'move' in line else '')] += 1
    names = sorted(set(minutes) | {line['who'] for line in journal.of['join']})
    rows = []
    for who in names:
        ping = '%d ms' % (sum(pings[who]) / len(pings[who])) if pings[who] else '?'
        if jumps[who]:
            ping += ', jumps %d ms' % (sum(jumps[who]) / len(jumps[who]))
        rows.append((who, some('%s %s' % (world, span(seconds)) for world, seconds in worlds[who].most_common()), ping,
                     some('%s %d' % each for each in udp[who].most_common()), deaths[who], some('%s %d' % each for each in used[who].most_common())))
    return rows


def speed(journal):
    """In pieces of ten minutes, or fewer for a short evening."""
    minutes = [minute for minute in journal.minutes if minute.get('tick', {}).get('n')]
    step = 1 if len(minutes) <= 12 else 5 if len(minutes) <= 60 else 10
    rows = []
    for at in range(0, len(minutes), step):
        piece = minutes[at:at + step]
        ticks = [minute['tick'] for minute in piece]
        rows.append(('%s' % journal.when(piece[0]['t'] - piece[0].get('s', 60))[:5], max(minute.get('online', 0) for minute in piece),
                     '%.1f' % (sum(tick['mid'] for tick in ticks) / len(ticks)), '%.1f' % max(tick['p95'] for tick in ticks), '%.0f' % max(tick['p99'] for tick in ticks),
                     '%.0f' % max(tick['max'] for tick in ticks), sum(tick['slow'] for tick in ticks), sum(minute.get('worlds', {}).get(world, {}).get('made', 0) for minute in piece for world in minute.get('worlds', {})),
                     '%s MB' % max(minute.get('gc', {}).get('live_mb', 0) for minute in piece), '%d %%' % (100 * max(minute.get('mem', {}).get('cpu_all', 0) for minute in piece))))
    return rows


def where(journal):
    seen, busy, idle = Counter(), 0, 0
    for minute in journal.minutes:
        looked = minute.get('where', {})
        busy += looked.get('busy', 0)
        idle += looked.get('idle', 0)
        for area, mod, method, count in looked.get('at', []):
            seen[(area, mod, method)] += count
    return seen, busy, idle


def page(journal, name):
    out = ['# The server\'s journal: %s' % name, '']
    head, settings = journal.head, journal.settings
    names = sorted({line['who'] for line in journal.of['join']})
    out.append('%s, %s long, %s. Version %s. %s' % (
        journal.clock.strftime('%d %B %Y from %H:%M') if journal.clock else 'Some day', span(journal.last - journal.zero),
        '%d player%s (%s)' % (len(names), '' if len(names) == 1 else 's', some(names, 12)) if names else 'nobody joined', head.get('version', '?'), journal.ending()))
    out.append('')

    bad = sorted(list(pauses(journal)) + list(steady(journal)) + list(connections(journal)) + list(errors(journal)) + list(guards(journal)), key=lambda each: -each.hurt)
    out += ['## Look at this first', '']
    first = [each for each in bad if each.hurt >= 1][:5]
    if not first:
        out.append('Nothing. The server kept up, nothing failed that anybody could have felt, and nobody lost the connection.')
    for number, each in enumerate(first, 1):
        out.append('%d. **%s**: %s.%s' % (number, each.title, each.facts[0], ' ' + each.advice if each.advice else ''))
    out.append('')

    notes = journal.of['note']
    if notes:
        out += ['## What the players marked', '']
        for line in notes:
            tick = line.get('tick', {})
            near = [pause for pause in journal.of['pause'] if -45 <= pause['t'] - line['t'] <= 5]
            text = '- **%s, %s** (%s): "%s". The five seconds before: a tick took %s ms in the middle and %s at worst' % (
                journal.when(line['t']), line['who'], journal.place(line) if 'world' in line else 'console', line['text'], tick.get('mid', '?'), tick.get('max', '?'))
            if near:
                text += '; %d pause%s in the last three quarters of a minute, the longest %d ms (%s)' % (len(near), '' if len(near) == 1 else 's', max(pause['ms'] for pause in near),
                                                                                                        some(sorted({'%s: %s' % (cause(pause)[0], cause(pause)[1]) if cause(pause)[1] else cause(pause)[0] for pause in near}), 3))
            elif line.get('ping', 0) > 150:
                text += '; no pause of the server, but this player\'s ping was %d ms' % line['ping']
            else:
                text += '; the server had no pause then, so look at the player\'s own computer or line'
            out.append(text + '.')
        out.append('')

    out += ['## What was bad', '', 'Sorted by how much it hurt, in seconds a player had to wait, added up over the players. A `~` is a guess, to put things that cost no seconds in their place.', '']
    if not bad:
        out += ['Nothing.', '']
    for each in bad[:25]:
        out.append('### %s%s s: %s' % ('~' if each.guess else '', 'no end of' if each.hurt >= 100000 else '%.0f' % each.hurt if each.hurt >= 10 else '%.1f' % each.hurt, each.title))
        out.append('')
        out += ['- ' + fact for fact in each.facts]
        if each.stack:
            out += ['', '```'] + each.stack[:16] + (['  ...'] if len(each.stack) > 16 else []) + ['```']
        out.append('')
    if len(bad) > 25:
        out += ['And %d smaller things: %s.' % (len(bad) - 25, some((each.title[:70] for each in bad[25:]), 8)), '']

    out += ['## What was good, and how the evening went', '']
    moments = good(journal)
    if len(moments) > 80:
        out += ['The %d moments that count, of %d.' % (min(80, sum('**' in text for _, text in moments)), len(moments)), '']
        moments = [each for each in moments if '**' in each[1]][:80]
    out += ['- %s %s' % (journal.when(t)[:5], text) for t, text in moments] or ['Nothing was written down.']
    out.append('')
    if journal.of['death']:
        out += ['### Deaths', '']
        out += table(('when', 'who', 'of what', 'where', 'health', 'armor', 'level'), [
            (journal.when(line['t'])[:5], line['who'], line['cause'] + (' by ' + short(line['by']) if 'by' in line else ''), journal.place(line), line['max_health'], line['armor'], line['level'])
            for line in journal.of['death'][:60]])
    rows = players(journal)
    if rows:
        out += ['## The players', ''] + table(('who', 'worlds', 'ping', 'ships by', 'deaths', 'used'), rows)

    out += ['## How fast the server ran', '', 'Milliseconds for a tick; 50 is what one may take.', '']
    out += table(('from', 'players', 'middle', '95 %', '99 %', 'worst', 'ticks over 50', 'chunks made', 'live memory', 'processor'), speed(journal)) or ['No full minute was written.', '']
    seen, busy, idle = where(journal)
    if busy:
        out += ['The server was seen working in %d of %d looks (%d %%). What it was doing, of the looks that found it working:' % (busy, busy + idle, 100 * busy / (busy + idle)), '']
        by_part = Counter()
        for (area, mod, _), count in seen.items():
            by_part[(area, mod)] += count
        out += table(('share', 'part of the tick', 'whose'), [('%d %%' % round(100 * count / busy), area, mod) for (area, mod), count in by_part.most_common(12)])
        by_method = Counter()
        for (_, mod, method), count in seen.items():
            by_method[(mod, method)] += count
        out += table(('share', 'method', 'whose'), [('%.1f %%' % (100 * count / busy), method, mod) for (mod, method), count in by_method.most_common(12)])
    if journal.minutes:
        full = max(journal.minutes, key=lambda minute: sum(world.get('entities', 0) + world.get('machines', 0) for world in minute.get('worlds', {}).values()))
        out += ['The fullest minute, at %s:' % journal.when(full['t'])[:5], '']
        out += ['- ' + describe_world(world, census) for world, census in full.get('worlds', {}).items() if census.get('chunks')] + ['']

    out += ['## The machine and the settings', '']
    out.append('- %s, %s threads, %s MB of memory in the machine, %s MB for the server' % (head.get('processor', '?'), head.get('threads', '?'), head.get('machine_mb', '?'), head.get('memory_mb', '?')))
    out.append('- %s; %s; %s' % (head.get('system', '?'), head.get('java', '?'), ' '.join(head.get('java_flags', [])) or 'no switches'))
    if settings:
        out.append('- view distance %s, simulation distance %s, difficulty %s, started in %s' % (settings.get('view'), settings.get('simulation'), settings.get('difficulty'), span(settings.get('start_s', 0))))
    mods = head.get('mods', {})
    out.append('- %d mods, %d of them ours' % (len(mods), sum(mod.startswith('ascension') for mod in mods)))
    cost = [minute['own_ms'] for minute in journal.minutes if 'own_ms' in minute]
    if cost:
        out.append('- this journal cost %.4f ms a tick on the server\'s thread, and let %d lines go' % (sum(cost) / len(cost), max([minute.get('dropped', 0) for minute in journal.minutes] + [line.get('dropped', 0) for line in journal.of['end']])))
    out.append('')
    return '\n'.join(out)


def main():
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('journal', nargs='?', default=HERE, help='a file, or a folder whose newest is read')
    parser.add_argument('-o', '--out', help='write the page here instead of printing it')
    parser.add_argument('--lines', metavar='KIND', help='print the raw lines of one kind instead (pause, minute, error, event, ...)')
    asked = parser.parse_args()
    path = find(asked.journal)
    lines, whole = read(path)
    if not lines:
        sys.exit('%s holds nothing that can be read' % path)
    if asked.lines:
        text = '\n'.join(json.dumps(line, ensure_ascii=False) for line in lines if line.get('k') == asked.lines)
    else:
        text = page(Journal(lines, whole), os.path.basename(path))
    if asked.out:
        with open(asked.out, 'w', encoding='utf-8', newline='\n') as handle:
            handle.write(text)
        print('%s: %d lines read, page in %s' % (os.path.basename(path), len(lines), asked.out))
    else:
        sys.stdout.reconfigure(encoding='utf-8')
        print(text)


if __name__ == '__main__':
    main()
