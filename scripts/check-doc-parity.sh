#!/usr/bin/env bash
# Checks that every *.en.md has a *.ja.md counterpart and that the IDs used
# in both versions match. Korean (*.ko.md) copies are local-only: they are
# checked only if present, and the script fails if any is tracked by git.
set -u
cd "$(dirname "$0")/.." || exit 1

ID_PATTERN='(REQ|NFR|DES(-(SCR|API|DB|FLW))?|TC|RISK|ISS)-[0-9]{3}|ADR-[0-9]{4}'
status=0

extract_ids() { grep -oE "$ID_PATTERN" "$1" 2>/dev/null | sort -u; }

while IFS= read -r en; do
  base="${en%.en.md}"
  for lang in ja ko; do
    other="$base.$lang.md"
    if [ ! -f "$other" ]; then
      if [ "$lang" = "ja" ]; then
        echo "MISSING: $other"
        status=1
      fi
      continue
    fi
    diff_out="$(diff <(extract_ids "$en") <(extract_ids "$other"))"
    if [ -n "$diff_out" ]; then
      echo "ID MISMATCH: $en <-> $other"
      echo "$diff_out" | sed 's/^/    /'
      status=1
    fi
  done
done < <(find . -name '*.en.md' -not -path './node_modules/*' -not -path './.git/*' | sort)

if command -v git >/dev/null 2>&1 && git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  tracked="$(git ls-files '*.ko.md')"
  if [ -n "$tracked" ]; then
    echo "TRACKED KOREAN FILES (must not be committed):"
    echo "$tracked" | sed 's/^/    /'
    status=1
  fi
fi

[ "$status" -eq 0 ] && echo "OK: language versions are consistent."
exit "$status"
