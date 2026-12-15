"""Record one camera-only take: OBS on, drop the go plan as camera-next.txt, wait, OBS off, copy to camera-takes.

    python tools/trailer/take.py NAME GO_PLAN SECONDS
The OBS WebSocket password is read from %APPDATA%/obs-studio/trailer-ws.txt (never kept in the repo).
"""
import os, shutil, sys, time
import obsws_python as obs

name, plan, seconds = sys.argv[1], sys.argv[2], float(sys.argv[3])
root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
pw = open(os.path.expandvars(r"%APPDATA%\obs-studio\trailer-ws.txt")).read().strip()
c = obs.ReqClient(host="localhost", port=4455, password=pw, timeout=15)
c.start_record()
time.sleep(1.5)
shutil.copy(plan, os.path.join(root, "run", "client", "camera-next.txt"))
time.sleep(1.2 + seconds + 1.5)
path = c.stop_record().output_path
time.sleep(2)
out = os.path.join(root, "run", "client", "camera-takes", name + ".mkv")
shutil.copy(path, out)
print(out)
