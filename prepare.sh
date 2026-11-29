#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
DEST="${1:-$HERE/lampa-source}"
git clone https://github.com/yumata/lampa-source.git "$DEST"
git -C "$DEST" checkout --detach 96be3c50c44ed4fb7dae677821d1a8814cc78bd1
python3 "$HERE/apply_patch.py" "$DEST" --check
python3 "$HERE/apply_patch.py" "$DEST"
git -C "$DEST" diff --check
git -C "$DEST" diff --stat
