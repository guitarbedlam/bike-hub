# Privacy

Bike Hub processes information locally on the device:

- Installed launchable app names, package identifiers and icons, to show the app list.
- The favorite app order, the ride bar's position and the ride stopwatch, stored in
  private preferences.
- Current media volume, to display and adjust the volume slider.
- If you pair a power meter: its Bluetooth address and name, stored in private
  preferences, and its live watts and cadence, which are shown and not saved.

It has no accounts, ads, analytics or crash-reporting service. It does not send
favorites, installed-app details or accessibility information to the project
maintainer. The Android backup mechanism is disabled for this app.

## Start page

The home screen loads the start page from GitHub Pages
(`https://guitarbedlam.github.io/bike-hub/`), which discloses ordinary connection
information to GitHub. The page receives only the stopwatch time, whether an update
is ready, and live watts and cadence with the connection's status. It displays these on
the tablet and does not send them anywhere. It is not told the meter's name or address. It never receives the installed-app list; when it asks to open an app that
isn't installed, it is told only that this one app couldn't be opened.

## Updates

Official release builds check GitHub's latest-release metadata when you return Home,
at most once every six hours. You can also check from Settings. Developer builds
skip automatic checks. Update requests disclose ordinary connection information
(such as your IP address) to GitHub and its download infrastructure, subject to
[GitHub's privacy statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).
No device identifier, app inventory, favorites or ride information is uploaded.

When a newer release is available, its APK downloads into private app storage.
You can disable automatic checks in Bike Hub's update settings.
Bike Hub verifies its SHA-256 hash, package, newer version and installed signing
certificate before opening Android's installer. Installation always requires your
confirmation. Android may also ask you to allow Bike Hub to install unknown apps.
This permission is used only for the update you select; Bike Hub cannot silently
install updates.

## Bluetooth and location access

Bike Hub uses Bluetooth only to find and read a cycling power meter. Android 9 requires
location access, and Location turned on, before any app can look for Bluetooth devices, so
pairing a meter asks for it. Bike Hub never requests, reads or stores your location. If you
don't pair a meter, you never need to allow it.

## Accessibility access

The optional **Bike Hub navigation** service draws a movable accessibility overlay
and uses Android's global Back and Recent Apps actions. Home opens Bike Hub's own
activity. The service does not subscribe to accessibility events, read screen content,
retrieve windows, capture keystrokes or request gesture injection. Visibility of the
Home screen is determined by Bike Hub's own activity lifecycle.

Android requires explicit user activation of accessibility services. Its standard
permission warning may describe broader capabilities than this service configures.
You can disable the service at any time in Android Accessibility settings; the
launcher still works, but the ride bar and global actions are unavailable.

## Removal and other apps

Removing Bike Hub deletes its private preferences and service. Select a replacement
Home app before removal. Apps opened from Bike Hub follow their own privacy policies
and may communicate over the network independently.

Issue reports and contributions sent to GitHub are handled by GitHub. Do not include
private device data, credentials, ride history, installed-app inventories or unredacted
screenshots in public reports.
