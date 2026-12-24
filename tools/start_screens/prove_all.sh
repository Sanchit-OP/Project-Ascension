#!/bin/sh
# Every check of the start screens, one after the other. Stops early when even an unbroken launch fails.
cd "$(dirname "$0")/../.." || exit 1
python tools/start_screens/prove_first_window.py works --wait "${1:-0}" || exit 1
python tools/start_screens/prove_screens.py make-world title --wait "${1:-0}"
python tools/start_screens/prove_screens.py worlds pause keyboard switch --wait "${1:-0}"
python tools/start_screens/prove_first_window.py --wait "${1:-0}"
