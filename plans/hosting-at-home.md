# Hosting the server at home

Sanchit, 2026-12-24, 11:50 pm: "I do not want to go with the hosting ... I will be hosting the server, maybe myself or somebody from my friends", friends must be able to connect without
jitter, and the server should write down what went well and what went badly, compressed, so that Claude can read it afterwards. This page is what was found out that night and what follows.

## What is needed

- **Friends without an official account** play too (MixAuth on the server, tested 2026-12-24).
- **Two kinds of traffic.** The game uses TCP. Sable sends the ships' movement over **UDP to the same address and port** and falls back to TCP when that does not get through, which its own
  config calls "worse performance and latency". So whatever carries the connection has to carry both, or ships are the first thing to jitter.
- The host's provider may share one IPv4 address between many homes (CGNAT). Then a port opened in the router leads nowhere. This is so on the line looked at; it does have public IPv6.

## The ways, compared

| Way | Friends without an official account | Ships' UDP | Behind CGNAT | What speaks against it |
|---|---|---|---|---|
| **Private network between the PCs (Tailscale)** | yes | yes | yes | everybody installs a small program and signs in once; the company behind it arranges the meeting, and carries the (encrypted) traffic when two PCs cannot reach each other directly |
| **IPv6, straight to the host** | yes | yes | yes | every friend needs IPv6 too, the router must let the port in, the address may change, and the server stands open to strangers |
| **Public IPv4 from the provider, port forwarding (TCP and UDP)** | yes | yes | only once it is bought | a monthly fee, and the server stands open to strangers |
| **Essential** | **no**, it wants an official account | not found out | yes | the world runs inside the host's own game and ends with it; not our server, so no MixAuth |
| **Tunnel (playit.gg and the like)** | yes | yes | yes | everything takes a detour over somebody else's computer, for players in India reported over Singapore |

**Recommended: our own dedicated server as its own program on the host's PC, friends over Tailscale.** It is the only one that works for all friends today, needs nothing from the provider,
keeps the server out of the open internet (a server that lets unofficial accounts in should not stand there), and normally sends the traffic straight from PC to PC. Free for up to six
people as of this search; more can be let in by sharing the one PC. If Sanchit wants no outside company in it at all: IPv6 first, a public IPv4 address second.

## The host's PC

Host and play on one PC: the server took 3.6 GB and the game about 5 GB with one player, so 24 GB is enough when nothing else large runs; 6 to 8 GB for the server with friends. A second
PC, or a friend who hosts and does not play heavy shaders, is steadier. Cable, not Wi-Fi.

## Decided (Sanchit, 2026-12-25, after midnight)

**IPv6 first**, straight to the host, "but still need a secure way, i dont wnat lose full access to my pc". For the first play test the four players all have official accounts, so **Essential**
may stand in if IPv6 does not work for somebody. Friends without an official account come in a later session. Tailscale stays the third way.

### How IPv6 is made safe

An open port leads to one program, not to the PC: whoever comes in reaches the server and nothing else. What is left is a hole in the server or a mod, so the server gets as little as it can:

1. **Official accounts and a whitelist** for the first play test (`online-mode=true`, `enforce-whitelist=true`, four names). Mojang checks who somebody is, and nobody else gets in. Nobody
   is an operator except the host; no RCON, no query.
2. **One port, TCP and UDP, for one Java, for this PC only**, in the router and in the Windows firewall; if the friends' addresses are steady enough, only from their networks.
3. **Open only while playing:** the rule names one Java in the server's own folder. While that Java is not running nothing answers on the port, so a stopped server is a closed door, also after a
   crash, and no script needs administrator rights to open or close anything.
4. **The server runs as a Windows user of its own** with no rights: its own folder and nothing else, no administrator, no documents, no browser, no keys.
5. **A backup before every session**, in a folder that user cannot reach.
6. **Old doors closed:** "Allow" clicks of the past leave Windows firewall rules that let a whole program in on every port. The host looks through them first and switches off what is not needed.

Never: the router's "DMZ" or "firewall off", UPnP opening ports by itself, the server started as administrator, an address posted in public.

### The ten minutes with Sanchit at the PC

No Minecraft server yet: `tools/home-server/ReachCheck.java` listens on the server's port with the server's Java and hands out one page. Opened on a phone it says whether the game's traffic (TCP)
and the ships' traffic (UDP) come through, and how even the line is. It reads no file and stops by itself after 15 minutes. Tried on this PC alone (2026-12-25, with `local`): both kinds arrive.
Each step that changes something is asked for first.

1. **Close the old doors.** Rules in the Windows firewall that let Java or Node in on every port are switched off, not deleted, and the list of them is kept, so it can be taken back. If
   Windows asks about one of them again: Cancel.
2. **The server's own Java:** a copy in `run/home-server/`, so that the new rule fits this one program and nothing else that runs on Java.
3. **One rule** in the Windows firewall: that Java, port 25565, TCP and UDP.
4. **One rule in the router**, for IPv6: this PC, port 25565, TCP and UDP. Only this one needs Sanchit's router password, which nobody else types or sees.
5. Start the check, open the printed address on the phone **with Wi-Fi off**. The same address goes to each friend, who opens it in a browser: that tells at once who has IPv6 and who does not.
6. Stop the check. If the page did not open on the phone, the router's rule comes out again.

The address changes from time to time (the provider gives it out for a while only). If IPv6 works for all, a name that follows the address comes next.

### What came of it (2026-12-25, 1:55 pm): IPv6 works

Sanchit's phone on mobile data opened the check's page. What to know the next time:

- **The provider gives a new network address whenever the router reconnects**, and Windows then changes the end of the PC's address too. The router's entry (its *virtual server* page for IPv6: internal address, port 25565, "TCP or UDP") names
  one address, so after a reconnect it lets nobody in. The first tries timed out for that reason alone: the entry held an old address. Restarting the router makes a new one again.
- **The check lists every address of the PC**, also those Windows only uses for a day. Only the steady one works, the one in the router's entry: `4 MY ADDRESS` shows it.
- The two firewall rules (TCP and UDP, port 25565) belong to the server's own copy of Java and were made **before** its first start. Pressing Cancel in Windows' own question would make a rule that blocks.
- Not known yet: whether the ships' UDP came through, and whether every friend has IPv6. Who has none: Tailscale with this one PC shared, or Essential (no journal, another world).
- **Since 1.1.0 Essential is out of the pack** (Sanchit, 2026-12-26: "we are not gonna use it because we are using our IPv6"). Who has no IPv6 uses Tailscale, or adds Essential to their own profile.
- **The home server runs 1.1.0 since 2026-12-26, 12:20 pm** (Sanchit's yes). Before it, the whole folder was copied to its `backups/before-1.1.0_2026-12-26` and every file compared. The world, players, teams and whitelist are the same; only `mods/`, `config/` and the greeting changed. The finished player pack joined a copy of it; no real player has joined yet.
- Worth doing next: a name that follows the address, and an ending of the address that stays the same, so that friends keep one line and the router's entry needs less care.

**The server's folder** is made from the server zip and the NeoForge base zip of `tools/build-server-pack.py`, a copy of the Java 21 (`java/`), `ReachCheck.java`, and the four files of `tools/home-server/windows/`: start (saves a copy of the world to `backups/` first),
read the last journal, reach check, my address. The whitelist is on, and there is no Windows user of its own yet.

## To do, in this order

1. The server's journal (shaders session, branch `claude/server-journal`): tick times, long pauses and their reason, each player's ping and jitter, whether Sable's UDP came up, errors once
   with a count, deaths, bosses, crossings; one compressed file per session, nothing sent anywhere; `tools/read-journal.py` makes a page of it.
2. IPv6, about ten minutes with Sanchit at the PC (router and firewall are changed only with a yes to each step): is the PC reached from a phone on mobile data; does every friend have
   IPv6; then a try with one friend: fly a ship together for ten minutes; read the journal. If it fails for somebody: Essential, tried with the whole pack before the play test, ships first,
   because it is not known whether it carries their UDP.
3. Server pack: a start script with the right memory and Java, restart after a crash, a backup of the world at every stop and every hour, MixAuth in it, a one-page guide for the host and
   one for the friends (install the pack, install Tailscale, the address).
4. A world can change hosts: how to hand the folder over, written down and tried once.
