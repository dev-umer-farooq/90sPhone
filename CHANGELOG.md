# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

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

[Unreleased]: https://github.com/dev-umer-farooq/90sPhone/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/dev-umer-farooq/90sPhone/releases/tag/v0.1.0
