# Bike Hub contributor guidance

Bike Hub is a fork of Ride Home (MIT) for the SoulCycle SH-1 bike tablet.

Bike Hub is a touch-first Android launcher. Preserve its package identity
`io.github.guitarbedlam.bikehub` so signed updates can retain user data.

- The home screen is the hosted start page in `web/`, shown in a WebView. Only URLs
  under `StartPage.URL` load inside it; everything else opens in the browser. The
  native favorites must keep working as the fallback when the page cannot load.
- The page talks to the app only through the MessagePort offered to the start page's
  origin. Never use `addJavascriptInterface`, and never let embedded frames reach it.
- The ride bar (Home tab, clock, stopwatch) must remain visible inside other apps and
  hidden on Bike Hub's own home screen.
  Preserve drag, long-press controls, dismissal and saved-position behavior.
- Accessibility is for overlays and Back/Recent Apps only. Never enable screen-content
  retrieval, key capture or gesture interception. Network access is limited to the start
  page, GitHub release checks and APK downloads; never add telemetry or send
  installed-app data anywhere, including to the start page.
  Developer builds must not perform automatic update checks. Always verify update
  hashes, package identity, version and the installed signing certificate before
  offering Android's user-confirmed installer.
- Keep signing keys, private device data, user screenshots and machine-specific
  paths out of Git. Never uninstall or clear app data to make an update succeed.
- Run `./scripts/test.sh` and `./build.sh` for source changes. Physically verify
  navigation/lifecycle changes on the supported Android 9 device when available;
  document limits rather than claiming unperformed tests.
- CI must remain credential-free and eligible on every pull request. Merging to `main`
  deploys the start page and publishes the app, so only the maintainer merges. A build is
  not authorization to merge, install on a device or change repo visibility.
- The start page deploys before the rider installs a matching app. Keep `web/` working
  with the last released app: add bridge fields, and never repurpose existing ones.
- Streaming tiles default to `web`. Use `app` only for a service shown not to play there.
- Use a short-lived task branch from the freshly fetched default branch, a focused
  pull request and passing proven checks. Preserve stronger branch protections.
