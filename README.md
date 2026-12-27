# Riptide

![Static Badge](https://img.shields.io/badge/CLAUDE-VIBECODED?style=for-the-badge&logo=claude&label=VIBECODED&labelColor=%23333333&color=%23de7356)

<p align="center"><img src="docs/icon.png" alt="Riptide app icon" width="128"></p>

Navigation gestures for Android phones whose own gestures are missing or locked away: swipe in from the left, right
or bottom edge to go back, home, to the recent apps or to anything else you assign. It is a rewrite of the abandoned
**Fluid Navigation Gestures** for Android 10 to 17, with the same gestures and animations, and it keeps the
navigation bar hidden on Xiaomi phones (HyperOS, MIUI) that only offer gestures with their own launcher.

> [!IMPORTANT]
> This is an alpha. It passes its tests on Android 17 and Android 10 emulators. On a real phone, and on HyperOS in
> particular, it has not been tried yet. **Advanced → Diagnostics** in the app collects what a bug report needs.

![The home screen, a trigger with its position and its actions, the two app icons under Look and feel, and a swipe from the bottom edge, taken on the emulator](docs/screenshots/overview.webp)

## Sections

- **[Features](#features)**
- **[Requirements](#requirements)**
- **[Install](#install)**
- **[Setting it up](#setting-it-up)**
- **[Using it](#using-it)**
- **[Xiaomi, HyperOS and MIUI](#xiaomi-hyperos-and-miui)**
- **[Automation](#automation)**
- **[Permissions](#permissions)**
- **[What changed from the original](#what-changed-from-the-original)**
- **[Known limitations](#known-limitations)**
- **[Building](#building)**
- **[License and credits](#license-and-credits)**

## Features

- **Three edges** – left, right and bottom, each with its own position, length, width and visibility.
- **Up to 5 sections per edge** – the bottom edge starts as Back, Home and Notifications; each section has a swipe
  and a swipe-and-hold action.
- **Swipes along the edge** – two more actions per edge for sliding along it instead of away from it.
- **28 actions** – Back, Home, Recents, previous and next app, notifications, quick settings, split screen,
  assistant, Circle to Search, screenshot, lock, power menu, media keys, flashlight, open an app or a shortcut, and
  more. Closing the current app and pressing a key go through [Shizuku][shizuku] instead of root.
- **The original animations** – Fluid, Bubble, Teardrop, Icon only or none, on the original's spring maths, in your
  own colours or the system's.
- **Made for Android 17 and HyperOS** – the strips are never removed (HyperOS freezes an app without a window), come
  back by themselves after the system drops them, and move with the screen and the keyboard.
- **Material 3** – dynamic colours, light, dark and black themes, a quick settings tile, two app icons.
- **Private** – no internet permission, no ads, no tracking. Nothing on the screen is read.

## Requirements

- Android 10 (API 29) or newer.
- To hide the navigation bar on a Xiaomi phone: [Shizuku][shizuku] or one ADB command from a computer.

## Install

The app is in my own F-Droid repository, not on f-droid.org.

1. In the F-Droid app open **Settings → Repositories → +** and add the address shown at
   [droid.elevated.red](https://droid.elevated.red).
2. Install **Riptide**. Updates then arrive like those of any other app.

Or download the APK from the [latest release][releases] and open it on the phone. Both are the same file, so either one
updates the other.

Riptide installs next to the old Fluid Navigation Gestures (`com.fb.fluid`). Switch the old one off in the accessibility
settings before you switch Riptide on, or both react to the same swipe.

## Setting it up

1. Open Riptide and tap **Open settings**. Under **Downloaded apps** choose **Riptide** and switch it on.
2. If that switch is greyed out, Android is protecting sideloaded apps: open **App info** for Riptide, tap the three
   dots and choose **Allow restricted settings**, then try again.
3. Back in Riptide, turn **Gestures** on.
4. Allow the notification when asked. It is silent, it keeps the system from freezing Riptide, and you can hide it.

## Using it

| To do this | Do that |
| --- | --- |
| Run an action | Swipe in from an edge and lift the finger |
| Run the second action | Swipe further in and rest the finger until the icon changes, then lift |
| Cancel | Move the finger back to the edge before lifting |
| Change what a swipe does | **Triggers → an edge → a section** |
| Split an edge into sections | **Triggers → an edge → Sections** |
| See where the strips are | **Triggers → Show the trigger zones** |
| Change the animation | **Look and feel** |
| Change the app icon | **Look and feel → App icon**: light, teal, or by the system's theme |
| Stop gestures in a game | **Pause rules → In chosen apps**, or **In fullscreen landscape** |
| Tap things under a strip | **Advanced → Pass taps through** |
| Move your settings | **Backup** saves and loads one JSON file |

**Backup** also reads a backup zip of the original app. Its animation, sizes, colours, vibration and paused apps
are taken over. Its triggers are not: they live in a database of their own.

## Xiaomi, HyperOS and MIUI

HyperOS and MIUI offer their fullscreen gestures only with their own launcher. With any other launcher the three
buttons come back. Riptide can keep them hidden:

1. Open **Navigation bar** in Riptide.
2. Tap **Grant with Shizuku**, or run the ADB command shown there from a computer:

   ```sh
   adb shell pm grant red.elevated.riptide android.permission.WRITE_SECURE_SETTINGS
   ```

3. Turn on **Keep the navigation bar hidden**.

Riptide then holds the setting `force_fsg_nav_bar` at 1, writes it back when the system resets it (restart, launcher
change), shows the buttons again while gestures are paused in an app, and restores them when you switch Riptide off. A
MacroDroid or Tasker macro that did the same is no longer needed.

For the service to survive in the background, set **Battery saver** to **No restrictions** and allow **Autostart**
in Riptide's **App info**, and lock Riptide in the recent apps.

## Automation

With **Advanced → Let other apps switch the gestures** on, Riptide listens for three broadcasts:

```sh
adb shell am broadcast -n red.elevated.riptide/.automation.AutomationReceiver -a red.elevated.riptide.PAUSE
adb shell am broadcast -n red.elevated.riptide/.automation.AutomationReceiver -a red.elevated.riptide.RESUME
adb shell am broadcast -n red.elevated.riptide/.automation.AutomationReceiver -a red.elevated.riptide.TOGGLE
```

In MacroDroid or Tasker use **Send intent** with the same action and the package `red.elevated.riptide`.

## Permissions

| Permission | What for |
| --- | --- |
| Accessibility service | The touch strips over other apps, pressing Back, Home and Recents, and knowing which app is in front |
| Notifications, foreground service | The silent notification that keeps the service alive |
| Vibration | Feedback when a swipe picks an action |
| Change system settings | Only for the **Auto-rotate** action, asked for when you first use it |
| Change secure settings | Only for hiding the navigation bar; granted through Shizuku or ADB |

There is no internet permission.

## What changed from the original

- **Gone**: the Pro purchase and ads, the internet permission, the Tasker plugin, the notification listener, the
  hiding modes that stopped working years ago (overscan, `policy_control`), the intro, and the root requirement.
- **Replaced**: root actions run through Shizuku; Google search and voice search became **Assistant**; the Menu key
  became **Key press**.
- **New**: Circle to Search, next app, media keys, flashlight, the navigation bar keeper, tap pass-through,
  automation broadcasts, the diagnostics log, and a Material 3 interface.

## Known limitations

- With Android's own gesture navigation (Pixel and others) the system takes every swipe from the bottom edge for
  itself. Use three-button navigation there; Riptide's side strips keep the system's back gesture off themselves.
- Hiding the navigation bar works on Xiaomi phones only. Other makers have no setting an app can write.
- Previous and next app only know the apps opened since the service started.
- On Android 10 the side strips do not move away from the keyboard on every phone.
- The interface is English only.

## Building

You need a JDK 17 or newer and the Android SDK with platform 37.

```sh
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/, installs as red.elevated.riptide.debug
./gradlew assembleRelease     # app/build/outputs/apk/release/
```

The release APK is signed with your machine's debug key. To use your own, set `RIPTIDE_KEYSTORE`,
`RIPTIDE_KEYSTORE_PASSWORD`, `RIPTIDE_KEY_ALIAS` and `RIPTIDE_KEY_PASSWORD`, or put `storeFile`, `storePassword`, `keyAlias` and
`keyPassword` in `~/.android/riptide/release.properties`.

`tools/emu-test.sh` swipes on a running emulator with the debug build and checks that each action ran.
`tools/make-icons.py` draws both launcher icons and writes every icon file from that one description.

## License and credits

GPL-3.0-or-later, see [LICENSE](LICENSE).

- **Francisco Barroso** wrote the original Fluid Navigation Gestures. Riptide's gesture rules and animation maths follow
  version 2.0-beta11, studied from its decompiled code; none of its code, icons or sounds are in this repository.
- **[HyperGesture][hypergesture]** (GPL-3.0) showed what overlays, the keyboard and the navigation bar need on
  HyperOS, and how to open Circle to Search.
- **[Rebound][rebound]** (BSD) is where the spring model comes from.
- This repository began as a fork of [Coolboyrajat/Fluid-Navigation-Gesture][upstream], which held a decompiled
  copy of the original.

[releases]: https://github.com/TheElevatedOne/riptide/releases/latest
[shizuku]: https://github.com/RikkaApps/Shizuku
[hypergesture]: https://github.com/h3nc4/HyperGesture
[rebound]: https://github.com/facebookarchive/rebound
[upstream]: https://github.com/Coolboyrajat/Fluid-Navigation-Gesture
