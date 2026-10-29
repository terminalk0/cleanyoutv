#!/usr/bin/env bash
# Full rollback for the MiTV-MSSP1 session: re-enable the debloated packages, enable the stock
# launcher and make it Home again. The new launcher stays installed; remove it with
#   TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm uninstall --user 0 com.gathin.tvhome'
# Usage: TV_HOST=192.168.89.22 personal/restore.sh
set -euo pipefail
cd "$(dirname "$0")/.."
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.89.22 $0}"
PY=tools/venv/bin/python
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }

tools/restore.sh personal/lists/debloat-nino.txt

"$PY" -I tools/tv.py 'pm enable --user 0 com.google.android.tvlauncher'
"$PY" -I tools/tv.py 'cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity'
"$PY" -I tools/tv.py 'am start -a android.intent.action.MAIN -c android.intent.category.HOME' >/dev/null 2>&1 || true

echo
echo "Stock launcher is back as Home. Reboot the TV to finish."
echo "The new launcher is still installed: remove it in Settings > Apps, or with"
echo "  TV_HOST=$TV_HOST $PY -I tools/tv.py 'pm uninstall --user 0 com.gathin.tvhome'"
