# ebb

A personal Android launcher that makes the phone less addictive. The name is always lowercase.

ebb is a fork of [Minimo](https://github.com/VaibhavLakhera/minimo-launcher) 1.39.0 by Vaibhav Lakhera, under the MIT licence (see `LICENSE`). Minimo's code and history are in this repo unchanged so far.

Status: forked. What to change is still being chosen.

## Build

```sh
./gradlew assembleFossDebug
```

Use the `foss` flavour. `playStore` adds Google billing and reviews, which ebb doesn't need.

To bring in newer Minimo versions: `git fetch --no-tags upstream master && git merge upstream/master`.

## Ideas, not decided

- **Pause:** for marked apps, a few seconds, today's time in that app and a large "Not now". Then pick 5, 10 or 15 minutes. Also when opened from recent apps.
- **Notifications:** calls and chosen people come through. The rest wait in one quiet list.
- **Grayscale:** the screen goes grey in marked apps only.

Research with screenshots, pros, cons and sources: `docs/launcher-research.html`.
