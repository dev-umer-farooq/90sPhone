# Contributing to 90sPhone

Thanks for helping. This project is small on purpose, and a few rules keep it that way.

## Ground rules

- **No real family material, ever.** No real child's name, face or voice in code, assets,
  screenshots, issues or pull requests. Examples use "Sam", "Mum", "Dad", "Grandma".
- **No dependencies.** Plain Java and the Android SDK only. No AndroidX, no Kotlin, no XML
  layouts: each screen builds its views in code.
- **No network.** The app has no internet permission and must keep it that way.
- **Made for children who cannot read.** Every screen works by tapping pictures, keeps the
  shared back button (`Ui.backButton`) in the bottom-left corner, and never punishes a
  wrong tap.
- **Media must be freely licensed** (public domain, CC0, CC BY, CC BY-SA) and listed in
  [CREDITS.md](CREDITS.md) with author, source and licence.

## Getting started

You need JDK 17 and the Android SDK (`ANDROID_HOME` set).

```bash
scripts/doctor.sh     # checks the computer and any attached phone
scripts/build.sh      # builds app/build/outputs/apk/debug/app-debug.apk
scripts/install.sh    # installs without the lock, the easy way to try changes
```

No spare phone? An Android emulator works: create an AVD with a plain (non-Google) Android
image, start it, and the scripts use it like a phone. `scripts/unlock.sh` undoes the lock.

[CLAUDE.md](CLAUDE.md) has a map of the code and is a good read for humans too.

## Ideas that are welcome

- Reports of how it behaves on your phone brand and Android version (there is an issue form).
- Translations: word lists plus voice clips made with `scripts/voices/make_voices.py`.
- New gentle games, more freely licensed animals, accessibility fixes.

## Pull requests

1. Open an issue first for anything bigger than a fix, so we can agree on the shape.
2. Keep one change per pull request, and say how you tested it (phone or emulator, Android
   version).
3. `scripts/build.sh` must pass; CI builds every pull request.
4. Write commit messages in the imperative ("Add a counting game").

By contributing you agree that your work is released under the [MIT licence](LICENSE), and
that you follow the [Code of Conduct](CODE_OF_CONDUCT.md).
