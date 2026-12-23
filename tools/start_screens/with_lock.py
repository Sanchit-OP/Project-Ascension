"""Holds the machine's heavy-job lock while a batch of commands runs one after the other.

    python tools/start_screens/with_lock.py "<name>" <minutes to wait> "<command>" ["<command>" ...]

The lock goes away at the end, also when a command fails or this is interrupted.
"""
import os
import subprocess
import sys

from launch import HELD, leave_lock, take_lock

if __name__ == '__main__':
    name, wait, *commands = sys.argv[1:]
    take_lock(name, int(wait))
    try:
        for command in commands:
            print('>', command, flush=True)
            subprocess.run(command, shell=True, env={**os.environ, HELD: name})
    finally:
        leave_lock()
