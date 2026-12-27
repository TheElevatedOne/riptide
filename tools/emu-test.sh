#!/usr/bin/env bash
# Swipes on a running emulator and checks in the log that Riptide ran the right action.
# Usage: tools/emu-test.sh [serial] [all|stress]
# Needs the debug build with the accessibility service and gestures switched on, and three-button navigation
# (cmd overlay enable com.android.internal.systemui.navbar.threebutton): with Android's own gesture navigation the
# system takes every swipe from the bottom edge for itself.
set -u
ADB="${ADB:-adb} -s ${1:-emulator-5584}"
PKG=red.elevated.riptide.debug
pass=0; fail=0

size() { $ADB shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+'; }
rot() { $ADB shell dumpsys window displays | grep -oE 'mCurrentRotation=ROTATION_[0-9]+' | head -1 | grep -oE '[0-9]+$'; }
# Width and height as they are now, turned with the display.
wh() { local s; s=$(size); local w=${s%x*} h=${s#*x}; case "$(rot)" in 90|270) echo "$h $w";; *) echo "$w $h";; esac; }
count() { $ADB logcat -d -s Riptide:I | grep -c "$1"; }
# expect <text in log> <name> <swipe args...>
expect() {
    local want=$1 name=$2; shift 2
    # Back or Home closes the screen under test, so it is opened again for every swipe.
    ${PREP:-true}
    local before; before=$(count "$want")
    $ADB shell input swipe "$@"
    sleep "${SETTLE:-0.9}"
    if [ "$(count "$want")" -gt "$before" ]; then pass=$((pass+1)); else fail=$((fail+1)); echo "FAIL $name"; fi
}
quiet() {
    local name=$1; shift
    local before; before=$(count ': action ')
    $ADB shell input swipe "$@"
    sleep "${SETTLE:-0.9}"
    if [ "$(count ': action ')" -eq "$before" ]; then pass=$((pass+1)); else fail=$((fail+1)); echo "FAIL $name (an action ran)"; fi
}
# One swipe per trigger. Triggers turn with the screen by default, so "left" is the left of the picture at every
# turn. With that setting off (run with PHYSICAL=1) each trigger stays on its piece of glass: "left" is then found
# at the bottom (90 degrees) or the top (270 degrees) of the picture, and "bottom" on its right or left.
edges() {
    local tag=$1 w h
    ${PREP:-true}
    read -r w h < <(wh)
    case "${PHYSICAL:+$(rot)}" in
    90)
        expect 'left: action 2' "$tag left back" $((w*2/3)) $((h-3)) $((w*2/3)) $((h-200)) 120
        expect 'right: action 2' "$tag right back" $((w*2/3)) 2 $((w*2/3)) 200 120
        expect 'bottom: action 1' "$tag bottom home" $((w-3)) $((h/2)) $((w-220)) $((h/2)) 120 ;;
    270)
        expect 'left: action 2' "$tag left back" $((w/3)) 2 $((w/3)) 200 120
        expect 'right: action 2' "$tag right back" $((w/3)) $((h-3)) $((w/3)) $((h-200)) 120
        expect 'bottom: action 1' "$tag bottom home" 2 $((h/2)) 220 $((h/2)) 120 ;;
    *)
        local y=$((h*2/3))
        expect 'left: action 2' "$tag left back" 2 $y 200 $y 120
        expect 'right: action 2' "$tag right back" $((w-3)) $y $((w-200)) $y 120
        expect 'bottom: action 1' "$tag bottom home" $((w/2)) $((h-3)) $((w/2)) $((h-220)) 120
        # On its side nothing may answer on the upper edge: that is a long edge of the phone, where no trigger is.
        # The Home before it closed the screen under test, so that is opened again first.
        ${PREP:-true}
        case "$(rot)" in 90|270) quiet "$tag top" $((w/2)) 2 $((w/2)) 220 120 ;; esac ;;
    esac
}
fullscreen() { $ADB shell am start --activity-clear-task -n $PKG/red.elevated.riptide.debug.ImmersiveActivity >/dev/null; sleep 2; }
landscape() { $ADB shell am start --activity-clear-task -n $PKG/red.elevated.riptide.debug.ImmersiveActivity --ez landscape true >/dev/null; sleep 3; }
home() { $ADB shell am start --activity-clear-task -n $PKG/red.elevated.riptide.MainActivity >/dev/null; sleep 1.2; }

case "${2:-all}" in
all)
    $ADB logcat -c
    home; edges portrait
    home
    read -r w h < <(wh)
    expect 'bottom: action 2' "bottom left back" $((w/6)) $((h-3)) $((w/6)) $((h-220)) 120
    home
    expect 'bottom: action 5' "bottom right notifications" $((w*5/6)) $((h-3)) $((w*5/6)) $((h-220)) 120
    $ADB shell cmd statusbar collapse; home
    expect 'bottom: action 3' "bottom hold recents" $((w/2)) $((h-3)) $((w/2)) $((h-420)) 900
    home
    quiet "short swipe" 2 $((h*2/3)) 40 $((h*2/3)) 120
    quiet "swipe outside the strip" 2 300 300 300 120

    echo "-- fullscreen"
    PREP=fullscreen edges fullscreen
    echo "-- fullscreen landscape"
    PREP=landscape edges landscape
    home; sleep 2
    edges "portrait again"

    echo "-- keyboard"
    $ADB shell am start --activity-clear-task -n $PKG/red.elevated.riptide.debug.ImmersiveActivity --ez keyboard true >/dev/null; sleep 3
    read -r w h < <(wh)
    quiet "side swipe on the keyboard" 2 $((h-250)) 200 $((h-250)) 120
    expect 'left: action 2' "side swipe above the keyboard" 2 $((h/2-150)) 200 $((h/2-150)) 120

    echo "-- screen off and on"
    home
    $ADB shell input keyevent SLEEP; sleep 2; $ADB shell input keyevent WAKEUP; sleep 1; $ADB shell wm dismiss-keyguard; sleep 2
    home; edges "after sleep"
    ;;
stress)
    # Many swipes with turns of the display in between: every one has to run.
    $ADB logcat -c; home
    # Hold the display at each turn, also over the home screen, which would turn it back upright.
    $ADB shell wm fixed-to-user-rotation enabled
    for i in $(seq 1 "${N:-40}"); do
        $ADB shell wm user-rotation lock $((i % 4)); sleep 2
        # Fullscreen, as in a game or a video: outside it Android takes a swipe from the top edge for its shade.
        PREP=fullscreen SETTLE=0.6 edges "turn $((i % 4)) round $i"
    done
    $ADB shell wm user-rotation lock 0
    $ADB shell wm fixed-to-user-rotation default
    ;;
esac
echo "passed $pass, failed $fail"
[ "$fail" -eq 0 ]
