# Installing Project Ascension

The pack is a normal CurseForge modpack: the CurseForge app downloads every mod itself.

1. **Install the CurseForge app** (the desktop app, not another launcher: three of the mods only let the CurseForge app fetch them).
2. **Add the pack.**
   - When it is listed: search for *Project Ascension* in the app and install it.
   - Before that: in the app choose **Create Custom Profile**, then **Import**, and pick the `ProjectAscension-<version>.zip` you were sent.
   The app may warn that **about 60 files are not from CurseForge**. They are ours: 24 jars (`ascension_*.jar`, the mods we wrote), our
   shader pack, the quest book, the settings and four option files for the other shaders. Accept and continue.
3. **Give it memory.** In the profile's settings set the allocation to **6 GB or more** (8 GB if you can spare it). The first start takes a few seconds longer: it builds the two Euphoria
   Patches shader packs in the profile's `shaderpacks` folder.
4. **Play.** Start a new world: worlds from the alphas and betas were not tried with 1.0. Press **J** for the quest book.
5. **Play with friends.** On a server: add its address under **Multiplayer**. Without one: press **Host** on the title screen or the pause screen. That is the mod Essential, which
   first asks you to accept its own terms and to say that you are 18, or 13 with a parent's consent; your friends need the same pack and Essential too, and everyone needs a bought Minecraft account. Your world is open only while your game is.
6. **If it will not start,** send us `logs/latest.log` (and the newest file in `crash-reports/`) from the profile's folder
   (the app's *Open folder* button).

The keys, what the pack is, and what is known to be wrong are in the pack's description and in KNOWN_ISSUES.md.

## For whoever is hosting the server (us)

`python tools/build-server-pack.py` writes `build/server/ProjectAscension-server-<version>.zip` (add `--with-neoforge` for a full zip with NeoForge already installed, for a host whose panel cannot install it: `serverpack/README.md`) and its `SERVER-README.md` has the steps
(NeoForge 21.1.249, Java 21, 6 GB or more, EULA accepted by the owner, `online-mode=true`, no whitelist). That zip carries other authors' jars,
three of them from mods that forbid redistribution: **never share it or publish it**, only upload it to our own server. A friend joins with the
same pack version; there is no whitelist (`whitelist on` and `whitelist add <name>` bring one back). **A server that ran a beta
needs a new world for 1.0**: its `SERVER-README.md` has the steps (keep a copy of the old world, delete the old jars, upload the new `mods/` and `config/`,
keep your own `server.properties`).
