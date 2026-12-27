# Changelog

## 0.0.1-alpha

The first version: a rewrite of Fluid Navigation Gestures 2.0-beta11 in Kotlin, for Android 10 to 17. Run on Android 17 and Android 10
emulators only; no phone has seen it yet.

- **Same gestures.** Swipe, swipe and hold, swipes along the edge and sections per edge follow the original's
  distances and timing. The Fluid, Bubble, Teardrop and Icon animations use its spring maths.
- **Works on Android 17.** The touch strips stay attached for as long as the service runs, are put back when the
  system drops them, follow the screen when it turns and stop above the keyboard. A touch the system never ends is
  let go after 15 seconds.
- **Made for HyperOS.** A silent notification and strips that are never removed keep the system from freezing the
  service. The navigation bar is held hidden through `force_fsg_nav_bar`, shown again while gestures are paused in
  an app, and restored when Riptide is switched off.
- **Shizuku instead of root** for closing the current app, key presses and granting the secure settings
  permission.
- **New actions**: Circle to Search, next app, play/pause, next and previous track, flashlight.
- **New**: tap pass-through, pause rules per app, automation broadcasts, a diagnostics log, a quick settings tile,
  settings as a JSON file, import of the look and feel from an old Fluid Navigation Gestures backup.
- **Material 3** interface with dynamic colours, and two app icons to choose from (light, teal, or by the system's theme).
- **Removed**: the Pro purchase, ads, the internet permission, the Tasker plugin, the notification listener, the
  overscan and `policy_control` hiding modes, the intro.
