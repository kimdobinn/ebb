# ebb

A quiet, text-first Android launcher for using the phone less. The name is always lowercase.

ebb is a fork of [Minimo](https://github.com/VaibhavLakhera/minimo-launcher) 1.39.0 by Vaibhav Lakhera, under the MIT licence (see `LICENSE`).

## Install

1. In [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/kimdobinn/ebb`.
2. Install, open ebb and set it as the default launcher. Later updates come through Obtainium.

## What differs from Minimo

- No launch delay. Apps open straight away, and the drawer's keyboard opens without a wait.
- No supporter page, reviews, community links or "What's New" pop-up, and no Google billing code.
- No weather, and so no internet or location permission: ebb can't go online.
- Far fewer settings. The rest stay at Minimo's defaults, listed in `Prefs` in `PreferenceHelper.kt`. Text size, wallpaper and app icons are each one setting for both the home screen and the drawer.
- Its own name, icon and app ID (`dev.ebb.android`), so it installs next to Minimo.

## Build

```sh
./gradlew assembleDebug
```

`./release.sh "What changed"` builds the signed APK and publishes it as a GitHub release. It needs the signing key in `keystore/`, which is not in git.

To bring in a newer Minimo: `git fetch --no-tags upstream master && git merge upstream/master`. The code keeps Minimo's `com.minimo.launcher` package so that this stays easy.
