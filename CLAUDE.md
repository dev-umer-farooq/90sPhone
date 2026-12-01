# Guide for Claude

This repository is a kiosk launcher for small children ("90sPhone"). People open it with you
to (a) set it up on their phone and (b) customise it. This file tells you how to do both.

## Ground rules

- **Everything personal is optional.** Ask, never assume. A parent may give no name, no
  photos, no voices and no videos, and the app must still be set up happily.
- **Family material never enters git.** Names, photos, recordings and videos live in
  `my-family/` and `my-videos/` (both ignored) and on the phone. Do not put them in source,
  assets, tests, commit messages or examples. Examples use "Sam", "Mum", "Dad".
- **Ask before each step that changes the phone**: installing, switching on the lock,
  sending files. Say in a sentence what the step does and how to undo it.
- **The lock is powerful.** Before `install.sh --lock`, tell the parent how to get out
  (`scripts/unlock.sh`, or the PIN) and make sure they heard it.
- **Stay out of firmware.** No flashing, rooting, bootloader or partition tools. If the phone
  is broken at that level, say so and stop.
- **The parent types the PIN** on the phone. Never ask for it and never set it for them.
- Removing accounts from the phone, when needed for the lock, is done by the parent in
  Settings. Do not script it.

## Setting up a phone

1. `scripts/doctor.sh`. Fix what it reports (JDK 17, `ANDROID_HOME`, `adb`, USB debugging,
   one phone attached). It also shows how many accounts are signed in.
2. Ask the parent, in one go, and accept "skip" for any of them:
   - the child's first name;
   - who the child should be able to "call", and for each whether the fallback voice
     should sound like a man or a woman;
   - a photo of each person (a file on this computer);
   - recorded clips per person, as many as they like (files, or record them on the phone
     later in parent settings; calls and chat take turns through all of them);
   - a folder of videos;
   - time limits (defaults: videos 20 minutes, other apps 30);
   - whether they want the strong lock.
3. Write `my-family/family.json` and copy photos to `my-family/faces/<name>.<ext>` and
   recordings to `my-family/voices/<name>/<any name>.m4a`. Format: `my-family.example/README.md`.
4. `scripts/build.sh`. If the parent has no JDK or SDK and doesn't want to install them, use
   the APK from Releases instead: pass its path to `install.sh` in the next step.
5. `scripts/install.sh` or `scripts/install.sh --lock`. If setting the device owner fails
   with a message about accounts or users, the phone still has an account: ask the parent to
   remove it and run the script again.
6. `scripts/family.sh` if there is a `my-family` folder.
7. `scripts/videos.sh <folder> --shrink` if they gave videos. `--shrink` needs ffmpeg and is
   worth it on modest phones: 4K clips stutter there.
8. Ask the parent to choose their PIN on the phone, then walk them through: the padlock
   (press and hold), the back button in the bottom-left corner, and the way out.
9. Check with them that a call button, a video and one game work. You cannot hear the phone,
   so ask about sound.

## Things that differ between phones

- **Home button in kid mode.** On some phones the system Home button does nothing while the
  screen is pinned. The app covers this with its own back button and, over other apps, a
  floating one (`HomeBubbleService`), which needs the "display over other apps" permission
  that `install.sh` grants.
- **Speech.** Words are bundled clips (`assets/voice/`), so they sound the same on every
  phone. Only a word without a clip (after you add one to a game) falls back to the phone's
  text-to-speech (`Speaker`); run `scripts/voices/make_voices.py` to make clips for new words.
- **Keyboard.** The chat needs any on-screen keyboard to be installed and enabled.
- **A system prompt about overlays on the lock screen** may appear on some brands; it can be
  declined.

## Map of the code

Plain Java, no libraries, no XML layouts: every screen builds its views in code.
Package `com.ninetiesphone`, under `app/src/main/java/com/ninetiesphone/`.

| File | What it is |
|---|---|
| `MainActivity` | The home screen: call buttons, allowed apps, then the built-in tiles. Add a new game's tile in `buildTiles()`. |
| `ParentActivity`, `RecordActivity` | PIN-protected settings; recording any number of clips per person. |
| `Store` | Settings (PIN hash, child's name, people, allowed apps). |
| `Family` | Optional family material in private storage: photos, recordings, the imported `family.json`; `rotate()` makes calls and chat take turns through clips. |
| `Kiosk`, `AdminReceiver` | Device-owner lock: allowed packages, pinning, permissions. |
| `Limits`, `TimeUpReceiver` | The two screen-time budgets and the two-hour return of "My videos". |
| `Ui` | Colours, cards, icons, the shared back button. Change the look here first. |
| `Sound`, `Speaker` | Plays bundled sounds; `say()` plays the word's clip from `assets/voice`, else text-to-speech. |
| `LearnActivity` | Numbers, Letters and Animals (three modes of one screen). Word lists are at the top. |
| `ShapesActivity`, `BalloonActivity`, `DrawActivity`, `MusicActivity` | The games. `Shapes` holds the outline drawings. |
| `DriveActivity`, `Vehicles`, `Scenery`, `Rides` | The free-roam driving game: a vehicle picker, then an endless top-down world made of blocks between roads (each block is always the same town, park, farm, forest, desert, snow or beach, chosen by a hash of its coordinates). `Vehicles` and `Scenery` paint the vehicles, buildings, trees and animals into cached bitmaps once, so drawing a frame is only bitmap blits: keep it that way, because per-frame shaders and big paths are slow on budget phones. `Rides` holds the colour palette, the star and the confetti. Sound effects come from `scripts/sounds/make_sounds.py`. |
| `ChatActivity` | The pretend voice-note chat. |
| `FakeCallActivity` | The pretend call. |
| `VideoListActivity`, `PlayerActivity` | "My videos" (reads `Movies/90sPhone` on the phone). |
| `CameraActivity` | Front camera that saves nothing. |
| `HomeBubbleService` | Floating back button over other apps. |

Conventions: keep it dependency-free; one screen per file; comments say why, not what; every
game must be usable by a child who cannot read, with nothing that punishes a wrong tap; every
screen keeps the back button from `Ui.backButton` in the bottom-left corner (the chat is the
one exception: its message bar is there, so it has a back arrow in its header).

## Customising for a family

Typical requests and where they land:

- *Another language*: the word lists in `LearnActivity`, the prompts in `ShapesActivity` and
  `BalloonActivity`, then the same words in `scripts/voices/make_voices.py` with a Piper voice
  for that language (it regenerates `assets/voice`), and the locale in `Speaker` as a fallback.
- *Different animals*: `ANIMALS` in `LearnActivity` plus `assets/animals/<name>.jpg` and
  optionally `<name>.m4a`. Only add media whose licence allows it, and record it in `CREDITS.md`.
- *A new game*: a new `Activity`, a line in `AndroidManifest.xml`, a tile in `MainActivity`.
- *Different limits*: `scripts/family.sh` with `videoMinutes` / `appMinutes`, or the parent screen.

After any change: `scripts/build.sh`, then `scripts/install.sh` (no `--lock` needed again),
then try the changed screen on the phone.

## Contributing back

Changes that help every family are welcome upstream; changes that only fit one family should
stay in that family's own copy. Never include a real child's name, face or voice in a pull request.
