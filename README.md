# ebb

A quiet, text-first Android launcher for using the phone less. The name is always lowercase.

ebb is a fork of [Minimo](https://github.com/VaibhavLakhera/minimo-launcher) 1.39.0 by Vaibhav Lakhera, under the MIT licence (see `LICENSE`).

## Install

1. In [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/kimdobinn/ebb`.
2. Install, open ebb and set it as the default launcher. Later updates come through Obtainium.

## What differs from Minimo

- No launch delay. Apps open straight away, and the drawer's keyboard opens without a wait.
- No supporter page, reviews, community links or "What's New" pop-up, and no Google billing code.
- No weather and no location permission. The internet is only used to sync the calendar, after signing in.
- Apps on Home open by pulling them to the right. A double tap anywhere on Home opens a small search in the middle, like Spotlight on a Mac.
- Holding an app on Home starts editing: drag to change the order, and choose several to remove, hide or put in a folder.
- Where Home's list scrolls, the app list opens with a second swipe up after its end, not with the swipe that reaches it.
- A swipe to the left opens a full-screen calendar that works like Glance and syncs with it (**Sync with Glance**): weeks laid out like Samsung's calendar with a box for each line, a week planner, a day list or Glance's own grid. Its code is in `dev.ebb.calendar`.
- Another swipe to the left opens [StandBy](https://github.com/kimdobinn/standby): clocks, widgets and photos, in 40 themes. It opens upright, and a double tap turns it until you leave (it never follows how the phone is held). Holding it opens its settings, and dragging up or down changes its brightness until you leave it. It is also a screen saver. Its code is in `dev.ebb.standby`.
- A large clock and a stopwatch at the top of Home, and a margin around every screen. Three layouts (`HomeLayout`): the apps in the middle, at the bottom, or below the hour stacked over the minutes.
- 19 themes with a picture behind them (`Backdrop`), 15 quiet pairs of a paper and an ink, and 35 fonts, seven of them Korean. Settings follow the theme, font and text size.
- Far fewer settings. The rest stay at Minimo's defaults, listed in `Prefs` in `PreferenceHelper.kt`. Text size, wallpaper and app icons are each one setting for both the home screen and the drawer.
- Its own name, icon and app ID (`dev.ebb.android`), so it installs next to Minimo.

## Build

```sh
./gradlew assembleDebug
```

Calendar sync needs `app/google-services.json` from the Firebase project (not in git): `firebase apps:sdkconfig ANDROID <app id> --out app/google-services.json`. Without it the calendar stays on the phone. `CalendarSyncTest` says how to run the sync test against the Firebase emulators.

`./release.sh "What changed"` builds the signed APK and publishes it as a GitHub release. It needs the signing key in `keystore/`, which is not in git.

To bring in a newer Minimo: `git fetch --no-tags upstream master && git merge upstream/master`. The code keeps Minimo's `com.minimo.launcher` package so that this stays easy.
