# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.2.0] - 2026-12-02

### Added
- **Drive**: a free, endless world to roam. First choose a vehicle (car, taxi, ambulance, fire
  truck, school bus, truck, tractor, digger) and, for most, its colour. Then drive with a big
  steering wheel and one big pedal through towns, parks, farms, forests, deserts, snowfields and
  beaches. A few slow cars and animals that step aside, stars to scoop up, and a button per
  vehicle (horn, siren, water spray, digging arm). Bumping anything is a soft "boing"; nothing
  can break or be lost.
- `scripts/sounds/make_sounds.py` makes the game's sound effects from nothing but maths.

## [0.1.1] - 2026-12-01

### Added
- `scripts/install.sh` takes a downloaded APK (`scripts/install.sh --lock 90sPhone-v0.1.1.apk`),
  so a phone can be set up with only `adb`, without Java or the Android SDK. `doctor.sh` says
  so when those are missing.

### Changed
- Every build is now signed with one shared key kept in the repository
  (`app/signing/90sphone.jks`), so a phone can update from a downloaded release to your own
  build and to later releases without uninstalling. The v0.1.0 download was signed with a
  one-off key: if you installed it, run `scripts/unlock.sh --remove` once, then install this.

### Fixed
- `scripts/doctor.sh` said "Ready." on a Mac without a working Java (macOS has a placeholder
  `java` command); it now runs Java to check.
- The scripts find JDK 17 and the Android SDK in their usual places (Homebrew, Android
  Studio, Linux packages) when `JAVA_HOME` or `ANDROID_HOME` is not set.

## [0.1.0] - 2026-12-01

First public release.

### Added
- Kiosk launcher for small children using Android's device-owner lock: Home, Recents, the
  notification shade and swipe-up are blocked; one back button in the same corner everywhere.
- Parent PIN (press and hold the padlock), parent settings, and two screen-time budgets:
  "My videos" (hides after 20 minutes, returns two hours later) and allowed apps (30 minutes).
- Pretend calls with a ring tone, pick-up and pauses for the child to answer.
- Pretend voice-note chat: hold to record, play back, type, get a reply.
- Games: Numbers, Letters, Animals (real photos and recordings), Shapes, Balloons, Draw,
  Music (xylophone) and a camera that saves nothing.
- "My videos" with swipe between clips, one pause button and a slider.
- 88 bundled voice clips (Piper, public-domain and CC0 voices), so every phone sounds the same.
- Optional family material: child's name, people to call, photos, and any number of recorded
  voice clips per person, recorded on the phone or sent from the computer. Calls and chat
  take turns through the clips.
- Setup scripts (`doctor`, `build`, `install`, `family`, `videos`, `unlock`) and a guide that
  lets Claude Code set a phone up end to end.

[Unreleased]: https://github.com/dev-umer-farooq/90sPhone/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/dev-umer-farooq/90sPhone/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/dev-umer-farooq/90sPhone/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/dev-umer-farooq/90sPhone/releases/tag/v0.1.0
