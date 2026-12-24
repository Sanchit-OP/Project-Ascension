"""Draws frames of First Light with the game's own painter, but without the game (a second or two).

    python tools/start_screens/preview.py <folder> name:width:height:progress:rise ...

Build it first: gradlew :modules:firstwindow:testClasses
"""
import os
import subprocess
import sys

from launch import JAVA, ROOT

BUILD = os.path.join(ROOT, 'modules', 'firstwindow', 'build')


def main():
    with open(os.path.join(ROOT, 'modules/startscreens/build/moddev/clientLegacyClasspath.txt')) as f:
        libraries = [x.strip() for x in f if 'lwjgl' in x]
    mine = [os.path.join(BUILD, x) for x in ('classes/java/main', 'classes/java/test', 'resources/main')]
    os.makedirs(sys.argv[1], exist_ok=True)
    return subprocess.run([JAVA, '-cp', os.pathsep.join(mine + libraries), 'com.ascension.firstwindow.sky.PreviewSky',
                           *sys.argv[1:]]).returncode


if __name__ == '__main__':
    sys.exit(main())
