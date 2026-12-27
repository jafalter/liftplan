# LiftPlan

A personal, offline Android app that answers one question: **what is my next workout?**

> **Status: early development.** The home screen and exercise library work. The app starts with the
> [Sustain](examples/sustain.yaml) plan; you can import and export plans, but not edit them in the app yet. See [PLAN.md](PLAN.md).

## Planned features

- **Exercise library** with looping demonstrations and short, editable tips
- **Workout plans** with sets, reps and % of 1RM per exercise, across rotating weeks (A / B / C)
- **Next workout at a glance**, with buttons for finished, skipped, 80% comeback deload and deload week
- **Import and export** of plans as JSON or YAML, with a [documented format](docs/plan-format.md)

Detailed logging is deliberately left out. That happens on pen and paper.

## Building

You need:

- JDK 21, with `JAVA_HOME` pointing to it
- Android SDK with platform 37.1 and build tools 36.0.0, with `ANDROID_HOME` pointing to it

Gradle itself is downloaded by the wrapper. Library and plugin versions are in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml).

```bash
./gradlew build                # build, lint, formatting check and tests
./gradlew ktlintFormat         # fix formatting
./gradlew :app:installDebug    # install on a phone connected with USB debugging
```

The code is split into `app` (Android and UI) and `core` (plan logic in plain Kotlin,
without Android dependencies).

## Exercise media

The finished media is part of the repository, so you only need this to change it. The lists in
[`tools/media`](tools/media) say which video or drawing belongs to each exercise. With Python and
ffmpeg installed, `python tools/media/build_media.py` downloads the originals and writes the
media, the catalogue and the credits. `find_loop.py` suggests where to cut a new video.

## Installing on a phone

Requires Android 10 or newer. Open the latest successful run under
[Actions](https://github.com/jafalter/liftplan/actions), download `liftplan-apk`, unzip it and
open the APK on the phone.

New versions install over the old one and keep your data, because they are signed with a permanent
key. Versions called `liftplan-debug-apk` were not, so uninstall those once before switching.

The key is kept outside the repository. CI reads it from the secrets `SIGNING_KEYSTORE_BASE64` and
`SIGNING_KEY_PASSWORD`. Pull requests from forks cannot read them and get a debug APK.

## Licences

The code is released under the [MIT License](LICENSE).

The exercise videos and drawings keep their own licence,
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Every file is credited in
[MEDIA_LICENSES.md](MEDIA_LICENSES.md).

- Videos: [wger](https://wger.de) contributors
- Drawings: [Everkinetic](https://github.com/everkinetic/data)
