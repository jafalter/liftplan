# LiftPlan

A personal, offline Android app that answers one question: **what is my next workout?**

## Features

- **Exercise library** with 318 looping demonstrations, short tips, and room for your own
- **Workout plans** with rotating weeks (A / B / C), % of 1RM shown in kg, timed work, groups and more
- **Next workout at a glance**, with buttons for finished, skipped, 80% comeback deload and deload week
- **Import and export** of plans as JSON or YAML, with a [documented format](docs/plan-format.md)

Two things are deliberately left out: detailed logging, which happens on pen and paper, and editing
plans, which is easier in a text editor.

## Installing on a phone

Requires Android 10 or newer. Download the APK from the
[latest release](https://github.com/jafalter/liftplan/releases/latest) and open it on the phone.
Android asks once whether your browser may install apps.

A new version installs over the old one and keeps your data. Uninstalling deletes your data, so
export your plan with your own data first.

The app starts with the example plan [Sustain](examples/sustain.yaml). To use your own, write it as
a YAML or JSON file in the [plan format](docs/plan-format.md) and import it from the menu.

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

## Releasing

1. Change `appVersion` in [`app/build.gradle.kts`](app/build.gradle.kts).
2. Describe the changes in [`CHANGELOG.md`](CHANGELOG.md) under a heading with the same version.
3. Merge to `main`. CI then publishes the signed APK on GitHub Releases, once per version.

APKs of pull requests are under [Actions](https://github.com/jafalter/liftplan/actions) as
`liftplan-apk`. They can be installed over a release.

The signing key is kept outside the repository. CI reads it from the secrets
`SIGNING_KEYSTORE_BASE64` and `SIGNING_KEY_PASSWORD`. Pull requests from forks cannot read them and
get a debug APK.

## Licences

The code is released under the [MIT License](LICENSE).

The exercise videos and drawings keep their own licence,
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Every file is credited in
[MEDIA_LICENSES.md](MEDIA_LICENSES.md).

- Videos: [wger](https://wger.de) contributors
- Drawings: [Everkinetic](https://github.com/everkinetic/data)

The app is built with AndroidX, Kotlin, kotlinx.serialization and SnakeYAML Engine, which are all
licensed under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).
