# Changelog

## 0.0.4-alpha

Set up like a phone with gesture navigation.

- **New defaults.** The left and right edge only go back. The whole bottom edge is one section: a quick swipe goes home,
  a long swipe or a hold opens the recent apps. It used to be split into Back, Home and Notifications. Sections you never
  changed follow the new defaults with this update, sections of your own stay as they are.
- **Slide along the bottom edge to switch apps**: to the right for the previous app, to the left for the next one. The
  gesture was there but had no action until you gave it one. The shape now comes out fully and shows its icon.
- Holding on a section without a hold action runs its swipe action. It did nothing before.
- Previous and next app remember their list when the service restarts. The Settings app and Riptide itself are now part
  of it, popups and bubbles of other apps no longer are. As long as no app is known, Previous app opens the recent apps.
- HyperOS can keep an app from opening others. Riptide then opens them through Shizuku if that is running, and tells you
  where the switch is if not: **Advanced → Running in the background → Open other apps**.
- A thumb that slides over the keys of an open keyboard does not switch apps.
- **Swipe twice in fullscreen** now holds for slides along an edge too.
- A swipe that starts just as a keyboard opens or closes is no longer given up if its own strip stays where it is.

## 0.0.3-alpha

Fixes for a phone on its side.

- Fixed: on the first swipe after the screen had turned, the animation came out of the middle of the picture instead
  of its edge, or did not show at all.
- **The side strips reach over the whole short edge in landscape.** They took 60 % of it, as in the original app, which
  left the middle, where the thumbs are, without a strip. A strip now keeps the length it has upright, as far as the
  edge goes.
- If an action turns the screen, such as Back out of a video, what is left of the animation is no longer drawn in the
  turned picture.
- Fixed on Android 10: with the navigation bar on the left, the strips and the animation were off by its width and the
  right strip lay outside the screen.

## 0.0.2-alpha

More ways to make it yours, after the first days on a phone.

- **Sizes that make sense.** The one size, which mostly made a shape longer, is now three: length along the edge,
  depth into the screen and icon size, set apart for the sides and the bottom. A size you had changed is carried
  over with less length and more depth; an untouched one takes the new defaults.
- **A fast flick shows the whole shape.** A quick swipe used to be over before the shape was out, which left a thin
  sliver. It now comes out fully before it leaves. **Look and feel → Animation** switches that off.
- **Six new animation styles**: Pill, Circle, Ring, Spike, Glow and Ripple, next to Fluid, Bubble, Teardrop and
  Icon only. The styles are chosen from pictures of themselves, and the preview stays in view while you set them.
- **Speed, bounce and opacity** of the animation can be set.
- **Icon sets**: Rounded, Outlined, Sharp, Filled, Two-tone and Classic buttons (triangle, circle, square).
- **Your own picture for any action**, from a PNG, WebP or JPEG file, in its own colours or in the icon colour.
  Pictures travel with the backup file. The icons can also be switched off.
- **Triggers turn with the screen by default.** In landscape, left is the left of the picture; the long upper edge
  of a video no longer answers with Back. **Triggers → Turn the triggers with the screen** sets it back.
- **No notification permission needed.** The app no longer asks for it; the keep-alive service runs without it.
- **Running in the background with Shizuku**: one tap switches battery optimisation off and sets Xiaomi's
  autostart and start-in-background switches (not yet confirmed on a phone).
- **A third app icon**, Beach: a Home carved into sand under a blue wave. The teal icon is now called Dark.
- **Look and feel** is split into Animation, Icons, Colours and App icon and theme.
- Fixed: the switch for colouring an own picture could only be hit on the switch itself.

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
