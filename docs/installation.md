# Installation and recovery

## SoulCycle access and APK sideloading

Bike Hub assumes your SoulCycle tablet is already **“jailbroken” or unlocked for
Android settings and APK sideloading**. This describes getting out of the restricted
SoulCycle interface; Bike Hub itself does not require root or a bootloader unlock.
A tablet that already boots directly into Android with Nova is a suitable starting
point. Keep that working launcher installed while testing Bike Hub.

### Community-reported SoulCycle settings access

Older community instructions describe this sequence from the SoulCycle interface:

1. Press and hold the area immediately below the camera for about **10 seconds**
   to bring up a code prompt.
2. Depending on the software version, community reports mention **`983845623`** or
   **`548278537`** as access codes.
3. Once Android settings are accessible, enable developer/USB debugging access as
   needed for ADB and authorize your computer on the tablet.

These are historical community reports, not a SoulCycle unlock procedure independently
verified by this project. The gesture, prompt and codes may differ or be unavailable
on your firmware. This project's device testing started with Android/ADB access
already enabled; it did not reproduce the initial unlock.

### APK tutorial and USB-C cable

[Watch the linked APK-sideloading tutorial](https://www.youtube.com/watch?v=O8Vq-JK1um8).
The community discussion identifies this as a **Peloton** video: use it for the general
APK/ADB workflow **after** reaching Android settings, not as a SoulCycle-specific
settings-unlock tutorial. The video itself has not been independently reviewed here.

Use a **data-capable USB-C cable** between the computer and tablet. A charge-only cable
will not provide the USB data connection needed to push/install APKs. Check
`adb devices -l` and accept the tablet's USB-debugging authorization prompt before
following the install commands below. An `unauthorized` entry needs authorization on
the tablet; no entry can indicate a cable, port or debugging-setup problem.

## Quick install without a cable (Chrome path)

This is the path an SH-1 owner reported in
[ride-home issue #4](https://github.com/arashvakil/ride-home/issues/4):

1. In Android Settings → About tablet, tap **Android security patch level**. Chrome opens.
2. In Chrome, go to **`guitarbedlam.github.io/bike-hub/get`** and tap Download Bike Hub.
   (The direct link is `github.com/guitarbedlam/bike-hub/releases/latest/download/BikeHub.apk`.)
   Tap Open → Install and allow installs from Chrome if asked.
3. Settings → Accessibility → **Bike Hub navigation** → On. This turns on the ride bar.
4. Open Bike Hub → Settings → Default home app → Bike Hub, then reboot to confirm the
   bike starts in Bike Hub.

5. In Chrome, tap ⋮ → Settings → Site settings → **Desktop site** → On. Streaming sites
   otherwise tend to send Android visitors to their app. Then sign in to each service once.

Netflix and Disney+ do not list Android browsers as supported, so playback of each service
has to be checked on the bike. Chrome 138 is the last version for Android 9.

After this, updates arrive by themselves: the start page updates when you return to it, and
new app versions show an "Update ready" button that needs one tap on Install.

## Before you change the default launcher

Download the APK from the [latest release](https://github.com/guitarbedlam/bike-hub/releases/latest),
or build a developer APK using the README. Retain another working launcher, record
which one is your current default, and ensure Android Settings remains accessible.
ADB debugging must already be enabled and authorized if you plan to use ADB recovery.
Bike Hub cannot unlock developer settings or repair inaccessible firmware.

Use `adb devices -l`, then supply `-s SERIAL` on every command. The placeholder is not
a command to run literally. Wireless ADB is optional; USB is sufficient.

```sh
adb -s SERIAL shell cmd package resolve-activity --brief \
  -a android.intent.action.MAIN -c android.intent.category.HOME
adb -s SERIAL install -r BikeHub-1.0.0.apk
adb -s SERIAL shell am start -n io.github.guitarbedlam.bikehub/.Home
```

Enable Bike Hub navigation through Android Accessibility settings. Do not overwrite
`enabled_accessibility_services`: other services may be important to the device.

After testing the ride bar inside another app, use Bike Hub → Settings → Default
home app to select it. On devices supporting the command, the ADB alternative is:

```sh
adb -s SERIAL shell cmd package set-home-activity io.github.guitarbedlam.bikehub/.Home
```

## Updates

Official release builds check for a newer release when returning to the home screen,
at most once every six hours. Use **Bike Hub → Settings → Updates → Check now** to
check immediately. Newer releases download in the background; choose Install when
convenient and confirm Android's package-installer prompt. Automatic checks can
be disabled in the same update settings. On Android 8+, Android may ask you
to allow Bike Hub to install unknown apps. You can revoke this in Android Settings
at any time. Updates are never installed silently.

The download must match the release's SHA-256 hash and have Bike Hub's package,
a newer version code and exactly the same signing certificate as your installed app.
A failed verification does not replace your app. Use the GitHub release page to
retry manually if needed. Updates preserve favorites and tab position.

Earlier prototype builds and local developer builds need their first official APK
installed manually, for example `adb -s SERIAL install -r BikeHub-1.0.0.apk`.
Independently built APKs may have a different key and cannot install over the
official app. Never
uninstall or clear data just to work around a signing mismatch; keep the original
key or return to your prior launcher while resolving it.

## Returning to another launcher

Open Bike Hub → Settings → Default home app, or open Android Home settings via ADB:

```sh
adb -s SERIAL shell am start -a android.settings.HOME_SETTINGS
```

Choose the launcher you recorded before installation. Then disable Bike Hub navigation
in Accessibility settings to remove its ride bar. Android settings menu paths vary by vendor.
If you know the earlier launcher's component, `cmd package set-home-activity` can select
it directly; use its actual installed component rather than copying a vendor example.

Uninstall only after selecting a replacement Home app, and only if you intend to delete
Bike Hub's local favorites and position settings. Never uninstall merely to get past
a signature mismatch. An update requires the same signing key as the installed APK.
The build script does not distribute a shared signing key.

## Known boundaries

- Physically tested: SoulCycle SH-1, Android 9, 1920 × 1080 landscape.
- Android 6+ is a compilation floor, not a claim that every version/device is supported.
- Sideloaded accessibility access can require an additional restricted-settings approval
  on newer Android versions. OEM policies or protected windows may suppress overlays.
- The small Home tab intentionally remains visible in other apps. Drag it if it covers
  an app's controls. The temporary tray blocks touches until dismissed.
- The launcher does not install streaming apps or change subscriptions. The only
  sensor it reads is a Bluetooth power meter that you pair.
- No OS replacement, root, bootloader modification, telemetry-blocking or debloating is
  performed. Android's original navigation bars are not modified.
