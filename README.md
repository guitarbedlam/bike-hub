# Bike Hub

A home screen for the SoulCycle at-home bike's SH-1 tablet (Android 9, 1920 × 1080).
It boots straight into a start page of big tiles for Netflix, YouTube TV, Plex and the
rest, and keeps a clock and ride stopwatch on screen, even over full-screen video.

Bike Hub is built on [Ride Home](https://github.com/arashvakil/ride-home) by Arash Vakil
(MIT license). It is not affiliated with SoulCycle or Equinox and does not unlock paid
classes or subscriptions.

## How it fits together

| Piece | Where it lives | How changes reach the bike |
| --- | --- | --- |
| Start page (tiles, layout, top bar) | [`web/`](web), served by GitHub Pages at `https://guitarbedlam.github.io/bike-hub/` | Merge to `main`. The bike loads the new page within minutes, the next time you return to it. Nothing to install. |
| Tile list | [`web/tiles.json`](web/tiles.json) | Same as above. |
| Android app: web view, ride bar overlay, offline fallback | [`src/`](src), released as a signed APK | Merge to `main`. CI picks the next version, signs and publishes it; the app finds it within six hours and asks for one tap on Install. |

- **Start page.** `Home.java` shows the hosted page full screen in a WebView. If the page
  can't load and isn't cached, the app shows Ride Home's native favorites with a
  "Try again" button, so the bike is never stuck.
- **Ride bar.** Inside other apps, the accessibility overlay (`Navigation.java`) shows a
  floating bar: Home, clock, stopwatch, Start/Pause and Reset. Drag it by Home; it snaps to
  the nearer side. Tap Home to return, hold it for Back, recent apps, Settings and volume.
- **One stopwatch.** `RideClock.java` owns the time. The overlay, the start page and the
  fallback screen all show and control the same stopwatch, and it survives restarts.
- **Power meter.** `PowerMeter.java` reads one paired Bluetooth power meter (the standard
  Cycling Power service). Live watts and cadence show on the start page and the ride bar.
  Pair it with "Connect pedals" on the start page, or in Settings.
- **Page ↔ app bridge.** The app gives the start page a private `MessagePort`, offered
  only to the start page's own origin. The page uses it to open installed apps, open
  links in the browser, run the stopwatch and reach native screens.

## Shipping a feature

1. Open a pull request. CI tests it and builds the app.
2. Merge it. Whatever changed deploys itself: `web/` to the start page, app code as a new
   signed release. There is no version to bump and no tag to push.

The two halves arrive at different times, and the app half waits for a tap on Install. So
the start page must keep working with the app version already on the bike.

## Editing tiles

Streaming services use `web` tiles by default, so the bike needs no extra APKs. If a
service won't play in the browser, change its one entry to `app` with its package name.
Streaming sites expect a computer: turn on Chrome's Desktop site setting on the bike (see
[installation](docs/installation.md)).

Each entry in `web/tiles.json` has a `name`, a `color` (`#rrggbb`) and a `kind`:

| kind | Extra field | What a tap does |
| --- | --- | --- |
| `app` | `package`, the Android package name | Opens the installed app. Shows "isn't installed" otherwise. |
| `web` | `url` (https) | Opens the site in the browser without tabs or an address box, with the ride bar on top. Add `"tabs": true` for the full browser. |
| `embed` | `url` (https, an embeddable player URL) | Plays inside the start page under an 80 px ride bar. |
| `native` | `action`: `apps`, `controls`, `settings` or `updates` | Opens that Bike Hub screen. |
| `reload` | none | Reloads the start page. |

The Dock shows up to 8 tiles, then up to 4 `extras`. The cards above it are the three tiles
opened last on this tablet. A tile's icon comes from [`web/icons.js`](web/icons.js), matched by
name; without one, it shows its first letter on its `color`.

To change the background, replace `web/art/background.jpg` (1920 × 1080). `setBackground(url)` in
`web/app.js` switches it while the page is open and redraws the glass to match.

## Develop

```sh
./scripts/test.sh   # unit tests, permission contract and start-page checks
./build.sh          # debug APK in dist/ (needs the Android SDK, see build.sh)
```

Preview the start page in any browser with `python3 -m http.server -d web`. Without
the app, app tiles explain what they would do and the stopwatch runs locally.

- [Installation on the bike](docs/installation.md)
- [Releases and signing](docs/releases.md)
- [Testing checklist](docs/testing.md)
