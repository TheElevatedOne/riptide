#!/usr/bin/env bash
# Small helpers for driving the app on an emulator by what is written on the screen.
#   source tools/ui.sh emulator-5584
#   tap "Look and feel"; shot name.png
ADB="${ADB:-adb}"
A="$ADB -s ${1:-emulator-5584}"

# Note: uiautomator switches every accessibility service off while it reads the screen, Riptide's too. The home
# screen then shows its "not running" note for a moment and its rows sit lower than they are found a moment later:
# tap rows there by their place, and give the service a second or two after a tap before swiping an edge.
#
# The centre of the first node whose text is exactly $1 (or contains it with a second argument "part").
where() {
  $A exec-out uiautomator dump /dev/tty 2>/dev/null | python3 -I -c '
import re, sys
want, part = sys.argv[1], len(sys.argv) > 2
for m in re.finditer(r"text=\"([^\"]*)\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read()):
    t = m.group(1).replace("&amp;", "&")
    if t == want or (part and want in t):
        x1, y1, x2, y2 = map(int, m.groups()[1:])
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
' "$@"
}

# Taps it once it has stopped moving: a screen that is still sliding in or laying itself out reports places that
# are no longer true a moment later.
tap() {
  local at="" last="x" i
  for i in 1 2 3 4 5 6; do
    at="$(where "$@")"
    [[ -n "$at" && "$at" == "$last" ]] && break
    last="$at"; sleep 0.4
  done
  [[ -n "$at" ]] || { echo "not on screen: $1" >&2; return 1; }
  $A shell input tap $at
  sleep "${WAIT:-1}"
}

shot() { $A exec-out screencap -p > "$1"; }
