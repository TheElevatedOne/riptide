#!/usr/bin/env bash
# Swipes on a running emulator and checks in the log that Riptide ran the right action.
# Usage: tools/emu-test.sh [serial] [all|shape|stress]
#   all     every trigger upright, on its side, over a keyboard, after sleep
#   shape   where the animation is drawn on the first swipe after the display turned (needs python3 with PIL)
#   stress  many turns with every trigger swiped after each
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
# Turns the display and keeps it there; Android 10 has the older names of the two commands.
turn() { $ADB shell "wm user-rotation lock $1 >/dev/null 2>&1 || wm set-user-rotation lock $1" >/dev/null 2>&1; }
hold_turns() {
    local new=$1 old=$1
    [ "$new" = enabled ] || new=default
    $ADB shell "wm fixed-to-user-rotation $new >/dev/null 2>&1 || wm set-fix-to-user-rotation $old" >/dev/null 2>&1
}
# held <edge> <name>: swipes in, holds, and looks at the picture: the shape has to hang on that edge. The finger goes
# back to the edge before it lifts, so that no action runs and the screen under test stays.
held() {
    local edge=$1 name=$2 w h x y dx=0 dy=0 shot wrong
    read -r w h < <(wh)
    case $edge in
    left) x=2; y=$((h*2/3)); dx=1 ;;
    right) x=$((w-3)); y=$((h*2/3)); dx=-1 ;;
    bottom) x=$((w/2)); y=$((h-3)); dy=-1 ;;
    esac
    shot=$(mktemp)
    $ADB shell "input motionevent DOWN $x $y; input motionevent MOVE $((x+dx*70)) $((y+dy*70)); input motionevent MOVE $((x+dx*250)) $((y+dy*250)); sleep 0.6"
    $ADB exec-out screencap > "$shot"
    $ADB shell "input motionevent MOVE $x $y; input motionevent UP $x $y"
    if wrong=$(python3 -I "$(dirname "$0")/shape-check.py" "$shot" "$edge" "$x" "$y" 2>&1); then pass=$((pass+1)); else fail=$((fail+1)); echo "FAIL $name: $wrong"; fi
    [ -n "${KEEP:-}" ] && cp "$shot" "$KEEP/$(echo "$name" | tr ' ' '-').raw"
    rm -f "$shot"
}
# infront <package> <name>: that app has to come to the front. Android 10 and 11 themselves hold back what an app opens
# in the first 5 seconds after Home was pressed.
infront() {
    local top i tries=3
    [ "$($ADB shell getprop ro.build.version.sdk | tr -d '\r')" -le 30 ] && tries=8
    for i in $(seq $tries); do
        sleep 0.8
        top=$($ADB shell dumpsys activity activities | grep -m1 -E 'ResumedActivity' | grep -oE '[a-zA-Z0-9_.]+/' | head -1)
        [ "$top" = "$1/" ] && { pass=$((pass+1)); return; }
    done
    fail=$((fail+1)); echo "FAIL $2: in front is $top"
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
    expect 'bottom: action 1' "bottom left home" $((w/6)) $((h-3)) $((w/6)) $((h-220)) 120
    home
    expect 'bottom: action 1' "bottom right home" $((w*5/6)) $((h-3)) $((w*5/6)) $((h-220)) 120
    home
    # The sides have no hold action: a slow, long swipe still goes back.
    expect 'left: action 2' "left slow back" 2 $((h*2/3)) $((w/2)) $((h*2/3)) 900
    home
    # Along the bottom edge: to the right for the previous app, to the left for the next, and the app really changes.
    $ADB shell am start -a android.settings.SETTINGS >/dev/null; sleep 2; $ADB shell am start -n $PKG/red.elevated.riptide.MainActivity >/dev/null; sleep 2
    expect 'bottom: action 11' "bottom slide right" $((w*4/10)) $((h-20)) $((w*8/10)) $((h-40)) 220
    infront com.android.settings "previous app"
    expect 'bottom: action 26' "bottom slide left" $((w*8/10)) $((h-20)) $((w*4/10)) $((h-40)) 220
    infront $PKG "next app"
    $ADB shell input keyevent HOME; sleep 1.5
    expect 'bottom: action 11' "slide right on the home screen" $((w*4/10)) $((h-20)) $((w*8/10)) $((h-40)) 220
    infront $PKG "last app from the home screen"
    home
    expect 'bottom: action 3' "bottom hold recents" $((w/2)) $((h-3)) $((w/2)) $((h-420)) 900
    home
    quiet "short swipe" 2 $((h*2/3)) 40 $((h*2/3)) 120
    quiet "swipe outside the strip" 2 300 300 300 120

    echo "-- fullscreen"
    PREP=fullscreen edges fullscreen
    echo "-- fullscreen landscape"
    PREP=landscape edges landscape
    # The side strips reach over the whole short edge there, also where the thumbs are.
    landscape; read -r w h < <(wh)
    expect 'left: action 2' "landscape left, upper part" 2 $((h/3)) 200 $((h/3)) 120
    landscape
    expect 'right: action 2' "landscape right, middle" $((w-3)) $((h*42/100)) $((w-200)) $((h*42/100)) 120
    home; sleep 2
    edges "portrait again"

    echo "-- keyboard"
    $ADB shell am start --activity-clear-task -n $PKG/red.elevated.riptide.debug.ImmersiveActivity --ez keyboard true >/dev/null; sleep 3
    read -r w h < <(wh)
    quiet "side swipe on the keyboard" 2 $((h-250)) 200 $((h-250)) 120
    # Two rows above the edge lie keys: a slide there is a thumb on the space bar.
    quiet "slide over the keys" $((w*4/10)) $((h-150)) $((w*8/10)) $((h-150)) 220
    expect 'left: action 2' "side swipe above the keyboard" 2 $((h/2-150)) 200 $((h/2-150)) 120
    # A keyboard goes without a word. The first swipe after it, on a strip it never touched, has to count.
    $ADB shell am start --activity-clear-task -n $PKG/red.elevated.riptide.debug.ImmersiveActivity --ez keyboard true >/dev/null; sleep 3
    $ADB shell input keyevent BACK; sleep 0.4
    expect 'bottom: action 1' "bottom home right after the keyboard" $((w/2)) $((h-3)) $((w/2)) $((h-220)) 120

    echo "-- screen off and on"
    home
    $ADB shell input keyevent SLEEP; sleep 2; $ADB shell input keyevent WAKEUP; sleep 1; $ADB shell wm dismiss-keyguard; sleep 2
    home; edges "after sleep"
    ;;
shape)
    # The layer the shape is drawn on is hidden between swipes, so it only learns of a turn when the next swipe shows
    # it. Every check is therefore the first swipe after a turn.
    $ADB logcat -c; hold_turns enabled; turn 0; fullscreen
    for edge in ${EDGES:-right bottom left}; do
        for t in 1 0 3 2; do
            turn $t; sleep 1.8
            held "$edge" "$edge shape after turning to $t"
        done
        held "$edge" "$edge shape without a turn"
    done
    turn 0; hold_turns disabled
    ;;
stress)
    # Many swipes with turns of the display in between: every one has to run.
    $ADB logcat -c; home
    # Hold the display at each turn, also over the home screen, which would turn it back upright.
    hold_turns enabled
    for i in $(seq 1 "${N:-40}"); do
        turn $((i % 4)); sleep 2
        # Fullscreen, as in a game or a video: outside it Android takes a swipe from the top edge for its shade.
        PREP=fullscreen SETTLE=0.6 edges "turn $((i % 4)) round $i"
    done
    turn 0; hold_turns disabled
    ;;
esac
echo "passed $pass, failed $fail"
[ "$fail" -eq 0 ]
