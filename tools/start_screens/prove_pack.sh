#!/bin/sh
# The screens again, then with the whole pack, then what they cost at the start. Leaves the pack's mods in run/client/mods.
cd "$(dirname "$0")/../.." || exit 1
W="${1:-0}"
python tools/start_screens/prove_screens.py title worlds pause --wait "$W"
python tools/start_screens/measure_start.py --rounds 4 --wait "$W"
./gradlew :modules:compat:chunky:prepareClientRun :modules:compat:chunky:createLaunchScripts :modules:compat:chunky:classes \
    :modules:compat:chunky:syncDevMods --console=plain -q 2>&1 | grep -E "error|FAILED|went wrong" | head
./gradlew :modules:firstwindow:installFirstWindow --console=plain -q 2>&1 | grep -E "error|FAILED|went wrong" | head
ls run/client/mods | wc -l
python tools/start_screens/prove_screens.py pack --host chunky --limit 400 --wait "$W"
python tools/start_screens/measure_start.py --rounds 2 --host chunky --wait "$W"
