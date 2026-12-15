#!/usr/bin/env python3
"""Starts and stops OBS Studio's recording from a script, through OBS's own WebSocket server (built into OBS 28+).

  python tools/trailer/obs_record.py status
  python tools/trailer/obs_record.py start
  python tools/trailer/obs_record.py stop                 # prints the file OBS wrote
  python tools/trailer/obs_record.py take 12 --label moon # records 12 s, then copies the file to build/trailer/footage/moon.mkv
  python tools/trailer/obs_record.py scene "Minecraft"    # switches the program scene

Set up once in OBS: Tools > WebSocket Server Settings > Enable, port 4455, a password. Put the password in
%APPDATA%\\obs-studio\\trailer-ws.txt (one line) or in the environment variable OBS_WS_PASSWORD. It is never printed and
never belongs in the repository. Needs `python -m pip install obsws-python`.
"""
import argparse
import os
import shutil
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import ensure_out  # noqa: E402


def password():
    env = os.environ.get('OBS_WS_PASSWORD')
    if env:
        return env
    f = os.path.join(os.environ.get('APPDATA', ''), 'obs-studio', 'trailer-ws.txt')
    if os.path.exists(f):
        with open(f, encoding='utf-8') as fh:
            return fh.read().strip()
    return ''


def client(port):
    try:
        import obsws_python as obs
    except ImportError:
        raise SystemExit('obsws-python is missing: python -m pip install obsws-python')
    try:
        return obs.ReqClient(host='localhost', port=port, password=password(), timeout=5)
    except Exception as e:  # connection refused, bad password
        raise SystemExit('cannot reach OBS on port %d (is OBS open with its WebSocket server on?): %s' % (port, e))


def stop(c):
    out = c.stop_record()
    path = getattr(out, 'output_path', None)
    print('stopped:', path)
    return path


def main():
    p = argparse.ArgumentParser()
    p.add_argument('action', choices=['status', 'start', 'stop', 'take', 'scene'])
    p.add_argument('arg', nargs='?')
    p.add_argument('--label', help='with take: copy the recording to build/trailer/footage/<label>.<ext>')
    p.add_argument('--port', type=int, default=4455)
    a = p.parse_args()
    c = client(a.port)

    if a.action == 'status':
        v = c.get_version()
        r = c.get_record_status()
        print('OBS %s, websocket %s, recording: %s' % (v.obs_version, v.obs_web_socket_version, r.output_active))
        print('scene:', c.get_current_program_scene().current_program_scene_name)
    elif a.action == 'start':
        c.start_record()
        print('recording')
    elif a.action == 'stop':
        stop(c)
    elif a.action == 'scene':
        c.set_current_program_scene(a.arg)
        print('scene:', a.arg)
    else:
        seconds = float(a.arg or 10)
        c.start_record()
        print('recording for %.1f s' % seconds)
        time.sleep(seconds)
        path = stop(c)
        if a.label and path:
            time.sleep(1.5)  # let OBS close the file
            dst = os.path.join(ensure_out('footage'), a.label + os.path.splitext(path)[1])
            shutil.copy2(path, dst)
            print('copied to', dst)


if __name__ == '__main__':
    main()
