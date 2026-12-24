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

## To do, in this order

1. The server's journal (shaders session, branch `claude/server-journal`): tick times, long pauses and their reason, each player's ping and jitter, whether Sable's UDP came up, errors once
   with a count, deaths, bosses, crossings; one compressed file per session, nothing sent anywhere; `tools/read-journal.py` makes a page of it.
2. Sanchit's yes to Tailscale, then a try with one friend: `tailscale ping` must say "direct"; fly a ship together for ten minutes; read the journal.
3. Server pack: a start script with the right memory and Java, restart after a crash, a backup of the world at every stop and every hour, MixAuth in it, a one-page guide for the host and
   one for the friends (install the pack, install Tailscale, the address).
4. A world can change hosts: how to hand the folder over, written down and tried once.
