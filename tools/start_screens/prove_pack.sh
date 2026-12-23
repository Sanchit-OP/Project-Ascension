#!/bin/sh
# Our screens with the whole pack, then what they cost at the start. Leaves the pack's mods in run/client/mods.
#   sh tools/start_screens/prove_pack.sh [minutes to wait for the machine]
cd "$(dirname "$0")/../.." || exit 1
./gradlew :modules:atmosphere:classes :modules:combat:classes :modules:worlds:classes :modules:soundtrack:classes \
    :modules:compat:cataclysm:classes :modules:compat:create:classes :modules:compat:endermanoverhaul:classes \
    :modules:compat:ftbquests:classes :modules:compat:ftbteams:classes :modules:compat:sable:classes --console=plain -q >/dev/null 2>&1
./gradlew :modules:compat:chunky:prepareClientRun :modules:compat:chunky:createLaunchScripts :modules:compat:chunky:classes \
    :modules:startscreens:classes :modules:compat:chunky:syncDevMods --console=plain -q 2>&1 | grep -E "error|FAILED|went wrong" | head
./gradlew :modules:firstwindow:installFirstWindow --console=plain -q 2>&1 | grep -E "error|FAILED|went wrong" | head
ls run/client/mods | wc -l
python tools/start_screens/with_lock.py "start-screens (whole pack)" "${1:-0}" \
    "python tools/start_screens/prove_screens.py pack-title pack-pause fail --host chunky --limit 420" \
    "python tools/start_screens/measure_start.py --rounds 2 --host chunky"
