"""Run server commands on the dev server over RCON, for setting up trailer shots (positions, mobs, items, time).

    python tools/trailer/rcon.py "time set 1500" "data get entity Devil0701 Pos"

The host, port and password come from run/server/server.properties (enable-rcon, rcon.port, rcon.password). Prints
each command's reply. Plain sockets, no third-party package.
"""
import os
import socket
import struct
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def settings():
    props = {}
    with open(os.path.join(ROOT, "run", "server", "server.properties"), encoding="utf-8") as f:
        for line in f:
            if "=" in line and not line.startswith("#"):
                k, v = line.rstrip("\n").split("=", 1)
                props[k] = v
    return int(props.get("rcon.port", "25575")), props.get("rcon.password", "")


class Rcon:
    def __init__(self, host="localhost"):
        port, password = settings()
        self.sock = socket.create_connection((host, port), timeout=10)
        self.next_id = 1
        if self._send(3, password)[0] == -1:
            raise RuntimeError("RCON login refused")

    def _send(self, kind, body):
        rid = self.next_id
        self.next_id += 1
        data = struct.pack("<ii", rid, kind) + body.encode("utf-8") + b"\x00\x00"
        self.sock.sendall(struct.pack("<i", len(data)) + data)
        size = struct.unpack("<i", self._read(4))[0]
        packet = self._read(size)
        reply_id, _ = struct.unpack("<ii", packet[:8])
        return reply_id, packet[8:-2].decode("utf-8", "replace")

    def _read(self, n):
        buf = b""
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                raise ConnectionError("RCON closed")
            buf += chunk
        return buf

    def run(self, command):
        return self._send(2, command)[1]

    def close(self):
        self.sock.close()


def main(commands):
    r = Rcon()
    try:
        for c in commands:
            print(f"> {c}\n{r.run(c)}")
    finally:
        r.close()


if __name__ == "__main__":
    main(sys.argv[1:])
