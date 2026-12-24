#!/usr/bin/env python3
"""Builds the server pack: the folder to put on a real dedicated server (PebbleHost or any other) as one zip.

  python tools/build-server-pack.py                   writes build/server/ProjectAscension-server-<version>.zip
  python tools/build-server-pack.py --with-neoforge   also writes the "full" zip (the same, with NeoForge already installed) and a
                                                      NeoForge-only "base" zip, for a host whose panel cannot install NeoForge itself

What goes in, and why it differs from the CurseForge pack (that one names mods by id; a server needs the files):

  mods/       every third-party jar of the test instance's mods folder that belongs on a server, plus our own from the build
              output (modules/*/build/libs, the same place the CurseForge pack takes them from; the instance's copies can be
              old, which is how the alpha.2 server got the runes the pack had already replaced). A jar, ours too, is left off
              when its neoforge.mods.toml declares only CLIENT-side dependencies (Sodium, Iris, Entity Culling ...) or its
              name is in `dev_mods_server_exclude` in gradle.properties, and so is a mod the client pack leaves out
              (`leave_out_mods` in pack/pack.json): a server with a mod its players lack can refuse them. The three mods whose third-party distribution is off
              (Create Aeronautics, Entity Culling, Keybind Atlas) ARE here, copied from the instance: this is for your own server.
              After writing, our jars are compared with the CurseForge pack of the same version in build/pack, and a
              difference fails the run (build that pack first: `python tools/build-curseforge-pack.py`).
  config/     pack/config (the pack's settings, the quest book) and serverpack/config (Chunky), without the first-launch client
              options (pack/config/defaultoptions) and the first window (pack/config/fml.toml).
  server.properties, user_jvm_args.txt, SERVER-README.md
              the settings with a reason behind them (serverpack/README.md), the garbage collector, and the steps.

**This zip carries other authors' jars, three of them from mods that forbid redistribution. Upload it to your own server only; never
publish it.** The EULA is not accepted for you: eula.txt is not in the zip. Standard library only; the zip is written in a fixed
order with fixed dates, so the same inputs make the same bytes.

With --with-neoforge (2026-10-25, PebbleHost could not install NeoForge itself): NeoForge's own installer for the version in pack/pack.json is
downloaded from maven.neoforged.net (and checked against the SHA-1 the maven publishes), run once with --installServer into build/neoforge/ (about
180 MB of libraries, fetched from Mojang's and NeoForge's servers; kept for the next run), and its result goes into two more zips:
  ProjectAscension-server-full-<version>.zip      the server pack above plus libraries/, run.sh, run.bat and a root unix_args.txt: upload,
                                                  accept the EULA, point the startup at the args file, start
  ProjectAscension-neoforge-<neoforge>-base.zip   only the NeoForge part, for a panel whose upload is too small for the full one
The ordinary zip is unchanged by the flag, byte for byte.

Both extra zips also carry forge.jar and server.jar: a tiny launcher (serverpack/launcher/Launcher.java, built with javac --release 8) for a panel that can
only run `java -jar forge.jar` (PebbleHost's looked for exactly that and closed). NeoForge 1.20.2 and later has no jar to run; the launcher finds the args
file the installer wrote and starts NeoForge with it, passing the panel's -Xmx/-Xms through and the console straight on. The two files are also written
alone to build/server/launcher-for-panels/ so a server that already has the big zip needs only these.
"""

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.request
import zipfile

import pack_jars

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'build', 'server')
FIXED_DATE = (2026, 10, 21, 0, 0, 0)
NEOFORGE_INSTALLER = 'https://maven.neoforged.net/releases/net/neoforged/neoforge/%s/neoforge-%s-installer.jar'
NEOFORGE_DIR = os.path.join(ROOT, 'build', 'neoforge')
LAUNCHER_SOURCE = os.path.join(ROOT, 'serverpack', 'launcher', 'Launcher.java')
LAUNCHER_NAMES = ('forge.jar', 'server.jar')
WINDOW_SERVICE = 'META-INF/services/net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider'


def gradle_property(name, default=None):
    with open(os.path.join(ROOT, 'gradle.properties'), encoding='utf-8') as handle:
        for line in handle:
            match = re.match(r'\s*%s\s*=\s*(.*?)\s*$' % re.escape(name), line)
            if match:
                return match.group(1)
    if default is None:
        sys.exit('%s not found in gradle.properties' % name)
    return default


def declares_client_only(path):
    """The same test as the build's `declaresClientOnly`: every dependency side in neoforge.mods.toml is CLIENT.

    A jar without that file is no mod. If it offers FML the first loading window (ascension_firstwindow), it is for a client: a server has none.
    """
    try:
        with zipfile.ZipFile(path) as jar:
            if 'META-INF/neoforge.mods.toml' not in jar.namelist():
                return WINDOW_SERVICE in jar.namelist()
            toml = jar.read('META-INF/neoforge.mods.toml').decode('utf-8', 'replace')
    except (zipfile.BadZipFile, OSError):
        return False
    sides = [s.upper() for s in re.findall(r'(?im)^\s*side\s*=\s*"([A-Za-z]+)"', toml)]
    return bool(sides) and all(s == 'CLIENT' for s in sides)


def read_pack():
    pack = json.load(open(os.path.join(ROOT, 'pack', 'pack.json'), encoding='utf-8'))
    return pack['name'], pack['version'], pack['neoforge']


def our_jars():
    """Our own jars as the build wrote them; the same list as tools/build-curseforge-pack.py."""
    found, missing = pack_jars.built(gradle_property('mod_version'))
    if missing:
        sys.exit('not built (run ./gradlew build): %s' % ', '.join(missing))
    return sorted(found.items(), key=lambda item: item[0].lower())


def left_out_of_the_pack(mods_dir):
    """{jar: why} for what pack/pack.json leaves out; the launcher's own record says which jar each name is."""
    with open(os.path.join(ROOT, 'pack', 'pack.json'), encoding='utf-8') as handle:
        names = json.load(handle).get('leave_out_mods', {})
    record = os.path.join(os.path.dirname(mods_dir), 'minecraftinstance.json')
    if not os.path.isfile(record):
        sys.exit('no launcher record at %s, so the mods the pack leaves out cannot be found' % record)
    with open(record, encoding='utf-8') as handle:
        addons = json.load(handle)['installedAddons']
    return {a.get('fileNameOnDisk') or (a.get('installedFile') or {}).get('fileName'): names[a['name']] for a in addons if a['name'] in names}


def collect_mods():
    mods_dir = gradle_property('dev_mods_dir').replace('/', os.sep)
    left_out = left_out_of_the_pack(mods_dir)
    excludes = [e.strip().lower() for e in gradle_property('dev_mods_server_exclude', '').split(',') if e.strip()]
    keep, skipped = [], []
    for name, path in our_jars():
        if declares_client_only(path):
            skipped.append((name, 'ours, and the jar itself says it is for the client only'))
        else:
            keep.append((name, path))
    for name in sorted(os.listdir(mods_dir), key=str.lower):
        path = os.path.join(mods_dir, name)
        if not name.endswith('.jar') or not os.path.isfile(path):
            continue
        if name.startswith('ascension_'):
            continue  # the instance's copy of ours is not trusted; see our_jars()
        if name in left_out:
            skipped.append((name, 'not in the pack: ' + left_out[name]))
        elif any(e in name.lower() for e in excludes):
            skipped.append((name, 'named in dev_mods_server_exclude'))
        elif declares_client_only(path):
            skipped.append((name, 'declares only client-side dependencies'))
        else:
            keep.append((name, path))
    return keep, skipped


def collect_config():
    # The first-launch options and the first loading window (fml.toml) are for players; the server's own fml.toml stays its owner's.
    files = []
    for base, skip_top in ((os.path.join(ROOT, 'pack', 'config'), ('defaultoptions', 'fml.toml')), (os.path.join(ROOT, 'serverpack', 'config'), ())):
        for folder, dirs, names in os.walk(base):
            rel_folder = os.path.relpath(folder, base)
            if rel_folder != '.' and rel_folder.split(os.sep)[0] in skip_top:
                continue
            if rel_folder == '.':
                dirs[:] = [d for d in dirs if d not in skip_top]
            for name in names:
                if rel_folder == '.' and name in skip_top:
                    continue
                files.append(('config/' + (name if rel_folder == '.' else rel_folder.replace(os.sep, '/') + '/' + name),
                              os.path.join(folder, name)))
    return sorted(set(files))


SERVER_PROPERTIES = """# Project Ascension server. Every line here has a reason (serverpack/README.md in the repository).
# eula.txt is NOT included: you accept Mojang's EULA yourself (https://aka.ms/MinecraftEULA).
online-mode=true
# No whitelist (Sanchit, 2026-10-25: friends could not join). online-mode=true still checks every name with Mojang, so nobody
# can join as someone else; the cost is that anyone who finds the address can join. `whitelist on` brings it back.
white-list=false
enforce-whitelist=false
enforce-secure-profile=true
# Ships: a player standing on a moving airship can look like "flying" to the server and be kicked for it.
allow-flight=true
view-distance=8
simulation-distance=6
difficulty=normal
max-players=10
pvp=true
spawn-protection=0
sync-chunk-writes=false
motd=Project Ascension @VERSION@
"""

JVM_ARGS = """# Generational ZGC, the collector the pack was tested with (both flags are needed on Java 21).
-XX:+UseZGC
-XX:+ZGenerational
# Memory: the panel usually sets this from the plan. Leave 1 GB of the plan free for the system; the game wants 6 GB or more.
# -Xms6G
# -Xmx6G
"""

README = """# Project Ascension: server pack {version}

For a dedicated server on NeoForge {neoforge}, Minecraft 1.21.1, **Java 21**. **Do not publish this zip**: it holds other authors'
jars (three of them from mods that forbid redistribution). It is for your own server.

## Put it on the server

1. {step_one}
2. Stop the server. Upload this zip's contents (`mods/`, `config/`, `server.properties`, `user_jvm_args.txt`) into the server's
   root folder. Use the panel's "unarchive"/extract if it has one, or SFTP. (Updating a server that already has a world? Use
   "Updating" below instead: it keeps your settings and clears the old jars.)
3. Accept the EULA yourself (the panel's EULA button, or `eula.txt` with `eula=true`).
4. Give the server **6 GB or more** (the plan's memory, leaving a little for the system) and the two flags in `user_jvm_args.txt`
   if the panel does not already use ZGC.
5. Start it. The first start generates the world and takes a few minutes; wait for "Done".
6. In the console: `op <your name>`. There is no whitelist: anyone with the address and a real Minecraft account can join. To close it,
   `whitelist on` and then `whitelist add <name>` for each player.

## Check it

- The console lists no `ERROR` mod-loading lines and ends with `Done`.
- Join with the CurseForge pack (the same version). A mismatch refuses the connection and names the missing mod.
- Do **not** start Chunky pre-generation (`/chunky ...`) with players online; see serverpack/README.md in the repository.

## Updating a server that already has a world

A world made on beta.1 or on alpha.3 loads on this beta (0.1.0-beta.2) as it is: **do not wipe it**. (From beta.1 nothing else changes: the same network protocol, one new quest, and Cloudstep's numbers; update the server and every player together all the same.) Nothing about the dimensions or the structures changed. What changes: Inventory Profiles
Next is gone (delete the leftover `inventoryprofilesnext` and `libipn` folders from `config/` if you like), and a rune page that had Clarity on it loses that rune (Cloudstep is its
replacement). A world from alpha.2 loads too, with what the alpha.3 notes said: Sophisticated Backpacks and Gliders are gone (backpacks in the world vanish with what is inside them,
so players should empty them first), Create Simulated's thrusters are replaced by Create Propulsion's, and a player who spent skill points that came from one of six places is given the
tree back to spend again. Quest progress is kept. **Alpha.2 and alpha.3 clients cannot join a beta server, and neither can alpha.3's** (the network protocol changed): every player
updates together.

**Coming from beta.2 or older, FTB Chunks is gone: claims stop protecting, and chunks kept loaded with it unload.** Tell players before you update. The log
then warns that it drops FTB Chunks' chunk loading; that is expected. For a machine that must run with nobody near it, an operator can use the game's own
`/forceload add <from> <to>`. The claims themselves stay unread in `world/ftbchunks/`; delete that folder once you are sure.

1. Tell players to leave, then stop the server.
2. **Back up the world** (the panel's backup, or download the `world/` folder). It takes a minute and undoes any surprise.
3. In `mods/`, **delete every jar** and upload this zip's `mods/` in their place. Old jars left behind next to the new ones are
   the usual cause of a server that will not start after an update.
4. Upload this zip's `config/` over the server's `config/` (it holds the quest book and the tuned mod settings).
5. **Leave alone:** `world/`, `whitelist.json`, `ops.json`, `banned-*.json`, `eula.txt`, and your own `server.properties` and
   `user_jvm_args.txt` (this zip's copies are for a first install only; take just the `motd` line if you want it).
6. Start it and watch the console end with `Done` and no `ERROR` mod-loading lines. Players must update their pack to the same version.

Every pack update means the same jars here: rebuild this zip with `python tools/build-server-pack.py`.
"""


STEP_ONE_PLAIN = """In the host's panel choose **Minecraft 1.21.1 with NeoForge {neoforge}** and **Java 21**. If the panel has no NeoForge picker,
   upload the installer ({installer}) and run `java -jar neoforge-{neoforge}-installer.jar --installServer` in the server's folder."""

STEP_ONE_FULL = """**NeoForge {neoforge} is already installed in this zip** (`libraries/`, `run.sh`, `run.bat`, `unix_args.txt`): there is nothing to pick or
   install. Set the panel's **Java to 21**. Then start it in whichever way the panel allows:
   - **A panel that only runs a jar** (it looks for `forge.jar` or `server.jar`): those two files here are **our launcher, not Forge**. It finds NeoForge in
     `libraries/`, starts it with the memory the panel gives it, and says so in the console; if Java is older than 21 it says that instead. Just start the server.
   - **A panel with a free startup command:** `java @user_jvm_args.txt @libraries/net/neoforged/neoforge/{neoforge}/unix_args.txt nogui`
     (or `java @user_jvm_args.txt @unix_args.txt nogui`, the copy in the root).
   - On your own machine, `run.bat` (Windows) or `run.sh` (Linux)."""

README_BASE = """# NeoForge {neoforge} for Minecraft 1.21.1: the server part of Project Ascension {version}

This zip is only NeoForge itself, installed by NeoForge's own installer (`--installServer`): `libraries/`, `run.sh`, `run.bat`, `user_jvm_args.txt` and a
copy of the arguments file in the root (`unix_args.txt`), plus `forge.jar` and `server.jar`, which are **our launcher, not Forge**: for a panel that can only
run `java -jar forge.jar` they find NeoForge in `libraries/` and start it with the panel's memory setting. It has no mods, no config and no world. Upload it to the server's root folder, extract it,
then upload and extract `ProjectAscension-server-{version}.zip` over it (its `mods/`, `config/`, `server.properties`; keep this zip's `libraries/`).

Set **Java to 21** and the startup command to
`java @user_jvm_args.txt @libraries/net/neoforged/neoforge/{neoforge}/unix_args.txt nogui`
(or `java @user_jvm_args.txt @unix_args.txt nogui`). Accept the EULA yourself on the host. Do not publish this zip with the other one: that one holds
jars that forbid redistribution.
"""


def download(url, path):
    request = urllib.request.Request(url, headers={'User-Agent': 'ProjectAscension-pack-builder'})
    with urllib.request.urlopen(request, timeout=120) as response, open(path, 'wb') as handle:
        shutil.copyfileobj(response, handle)


def java_executable():
    """The pinned JDK 21 (the PATH one may be Java 8, the trap named in CLAUDE.md)."""
    home = gradle_property('org.gradle.java.home', '').replace('/', os.sep)
    exe = os.path.join(home, 'bin', 'java.exe' if os.name == 'nt' else 'java')
    return exe if home and os.path.isfile(exe) else 'java'


def install_neoforge(neoforge):
    """The folder NeoForge's own installer writes for a server: downloaded and run once, then reused from build/neoforge/."""
    target = os.path.join(NEOFORGE_DIR, 'server-%s' % neoforge)
    marker = os.path.join(target, 'libraries', 'net', 'neoforged', 'neoforge', neoforge, 'unix_args.txt')
    if os.path.isfile(marker):
        return target
    os.makedirs(NEOFORGE_DIR, exist_ok=True)
    jar = os.path.join(NEOFORGE_DIR, 'neoforge-%s-installer.jar' % neoforge)
    url = NEOFORGE_INSTALLER % (neoforge, neoforge)
    if not os.path.isfile(jar):
        print('downloading %s' % url)
        download(url, jar)
    request = urllib.request.Request(url + '.sha1', headers={'User-Agent': 'ProjectAscension-pack-builder'})
    with urllib.request.urlopen(request, timeout=60) as response:
        wanted = response.read().decode('ascii').strip().split()[0]
    with open(jar, 'rb') as handle:
        got = hashlib.sha1(handle.read()).hexdigest()
    if got != wanted:
        os.remove(jar)
        sys.exit("the installer's SHA-1 is %s but the maven says %s: deleted it, run again" % (got, wanted))
    print('installer SHA-1 matches the maven (%s)' % got)
    shutil.rmtree(target, ignore_errors=True)
    os.makedirs(target)
    log = os.path.join(NEOFORGE_DIR, 'install-%s.log' % neoforge)
    print('running the installer (about 180 MB of libraries; log: %s)' % os.path.relpath(log, ROOT))
    with open(log, 'wb') as out:
        code = subprocess.call([java_executable(), '-jar', jar, '--installServer', target], cwd=target, stdout=out, stderr=subprocess.STDOUT)
    if code != 0 or not os.path.isfile(marker):
        sys.exit('the NeoForge installer failed (exit %d, no %s): see %s' % (code, os.path.relpath(marker, ROOT), log))
    return target


def build_launcher():
    """The launcher jar, compiled with the pinned JDK for Java 8 and zipped with fixed dates; written to build/neoforge/launcher and, alone, to build/server/launcher-for-panels."""
    out = os.path.join(NEOFORGE_DIR, 'launcher')
    shutil.rmtree(out, ignore_errors=True)
    os.makedirs(out)
    javac = os.path.join(os.path.dirname(java_executable()), 'javac.exe' if os.name == 'nt' else 'javac')
    if not os.path.isfile(javac):
        javac = 'javac'
    subprocess.check_call([javac, '--release', '8', '-Xlint:-options', '-d', out, LAUNCHER_SOURCE])
    classes = sorted(n for n in os.listdir(out) if n.endswith('.class'))
    built = os.path.join(out, 'launcher.jar')
    with zipfile.ZipFile(built, 'w', zipfile.ZIP_DEFLATED) as jar:
        manifest = zipfile.ZipInfo('META-INF/MANIFEST.MF', FIXED_DATE)
        manifest.compress_type = zipfile.ZIP_DEFLATED
        jar.writestr(manifest, 'Manifest-Version: 1.0\r\nMain-Class: Launcher\r\nCreated-By: Project Ascension (serverpack/launcher/Launcher.java)\r\n\r\n')
        for name in classes:
            info = zipfile.ZipInfo(name, FIXED_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            with open(os.path.join(out, name), 'rb') as handle:
                jar.writestr(info, handle.read())
    alone = os.path.join(OUT, 'launcher-for-panels')
    shutil.rmtree(alone, ignore_errors=True)
    os.makedirs(alone)
    paths = []
    for name in LAUNCHER_NAMES:
        shutil.copyfile(built, os.path.join(out, name))
        shutil.copyfile(built, os.path.join(alone, name))
        paths.append((name, os.path.join(out, name), 0o644))
    return paths


def neoforge_entries(neoforge, installed):
    """(archive name, path, unix mode) for what a server needs of the installed NeoForge: libraries/, the run scripts and a root args file."""
    entries = []
    for folder, _, names in os.walk(os.path.join(installed, 'libraries')):
        for name in names:
            path = os.path.join(folder, name)
            entries.append((os.path.relpath(path, installed).replace(os.sep, '/'), path, 0o644))
    for name, mode in (('run.sh', 0o755), ('run.bat', 0o644)):
        if os.path.isfile(os.path.join(installed, name)):
            entries.append((name, os.path.join(installed, name), mode))
    args = os.path.join(installed, 'libraries', 'net', 'neoforged', 'neoforge', neoforge, 'unix_args.txt')
    entries.append(('unix_args.txt', args, 0o644))
    entries.extend(build_launcher())
    return entries


def write_zip(target, text, entries):
    """Fixed order, fixed dates: the same inputs make the same bytes. `entries` are (archive name, path) or (archive name, path, unix mode)."""
    with zipfile.ZipFile(target, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for arc, content in sorted(text.items()):
            info = zipfile.ZipInfo(arc, FIXED_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, content.replace('\r\n', '\n').encode('utf-8'))
        for entry in sorted(entries):
            arc, path = entry[0], entry[1]
            info = zipfile.ZipInfo(arc, FIXED_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = (entry[2] if len(entry) > 2 else 0o644) << 16
            with open(path, 'rb') as handle:
                z.writestr(info, handle.read())


def client_pack_mismatch(version, mods):
    """Names of our jars that differ from the CurseForge pack of the same version, or None when that pack is not built."""
    pack_zip = os.path.join(ROOT, 'build', 'pack', 'ProjectAscension-%s.zip' % version)
    if not os.path.isfile(pack_zip):
        return None
    wrong = []
    with zipfile.ZipFile(pack_zip) as pack:
        for name, path in mods:
            if not name.startswith('ascension_'):
                continue
            with open(path, 'rb') as handle:
                if pack.read('overrides/mods/' + name) != handle.read():
                    wrong.append(name)
    return wrong


def build(with_neoforge=False):
    name, version, neoforge = read_pack()
    mods, skipped = collect_mods()
    wrong = client_pack_mismatch(version, mods)
    if wrong:
        sys.exit('our jars differ from build/pack/ProjectAscension-%s.zip, so clients and this server would run different code:\n  %s\n'
                 'rebuild that pack from the same ./gradlew build (python tools/build-curseforge-pack.py), then this one.'
                 % (version, '\n  '.join(wrong)))
    config = collect_config()
    entries = [('mods/' + n, p) for n, p in mods] + config
    text = {
        'server.properties': SERVER_PROPERTIES.replace('@VERSION@', version),
        'user_jvm_args.txt': JVM_ARGS,
        'SERVER-README.md': README.format(version=version, neoforge=neoforge, step_one=STEP_ONE_PLAIN.format(
            neoforge=neoforge, installer=NEOFORGE_INSTALLER % (neoforge, neoforge))),
    }
    os.makedirs(OUT, exist_ok=True)
    target = os.path.join(OUT, 'ProjectAscension-server-%s.zip' % version)
    write_zip(target, text, entries)
    ours = sum(1 for n, _ in mods if n.startswith('ascension_'))
    print('%s %s for NeoForge %s' % (name, version, neoforge))
    print('  mods:   %d (%d third-party, %d ours)' % (len(mods), len(mods) - ours, ours))
    print('  ours match the CurseForge pack: %s' % ('not checked (build/pack has no zip of this version)' if wrong is None else 'yes'))
    for n, why in skipped:
        print('  left off the server: %s (%s)' % (n, why))
    print('  config: %d files' % len(config))
    print('wrote %s (%.1f MB)' % (os.path.relpath(target, ROOT), os.path.getsize(target) / 1048576.0))
    if not with_neoforge:
        return
    installed = install_neoforge(neoforge)
    extra = neoforge_entries(neoforge, installed)
    full_text = dict(text)
    full_text['SERVER-README.md'] = README.format(version=version, neoforge=neoforge, step_one=STEP_ONE_FULL.format(neoforge=neoforge)).replace(
        "(`mods/`, `config/`, `server.properties`, `user_jvm_args.txt`)",
        "(all of it: `mods/`, `config/`, `libraries/`, `run.sh`, `run.bat`, `unix_args.txt`, `server.properties`, `user_jvm_args.txt`; the panel's own `server.properties` can stay if you prefer it)")
    full = os.path.join(OUT, 'ProjectAscension-server-full-%s.zip' % version)
    write_zip(full, full_text, entries + extra)
    base_text = {'README-NEOFORGE.md': README_BASE.format(version=version, neoforge=neoforge), 'user_jvm_args.txt': JVM_ARGS}
    base = os.path.join(OUT, 'ProjectAscension-neoforge-%s-base.zip' % neoforge)
    write_zip(base, base_text, extra)
    print('  NeoForge %s installed by its own installer: %d files (libraries/, run.sh, run.bat, unix_args.txt, forge.jar and server.jar: our launcher)' % (neoforge, len(extra)))
    print('  the launcher alone: %s' % os.path.relpath(os.path.join(OUT, 'launcher-for-panels'), ROOT))
    print('wrote %s (%.1f MB)' % (os.path.relpath(full, ROOT), os.path.getsize(full) / 1048576.0))
    print('wrote %s (%.1f MB)' % (os.path.relpath(base, ROOT), os.path.getsize(base) / 1048576.0))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--with-neoforge', action='store_true', help='also write the full zip (NeoForge installed) and the NeoForge-only base zip')
    build(parser.parse_args().with_neoforge)
