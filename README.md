<div align="center">

# 90sPhone

**Turn a spare Android phone into a simple, locked phone for a small child.**

Huge buttons, gentle games, your own videos, pretend calls to the family, and nothing else.
No accounts, no ads, no internet, nothing sent anywhere.

[![Build](https://github.com/dev-umer-farooq/90sPhone/actions/workflows/build.yml/badge.svg)](https://github.com/dev-umer-farooq/90sPhone/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/dev-umer-farooq/90sPhone?include_prereleases)](https://github.com/dev-umer-farooq/90sPhone/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![No internet permission](https://img.shields.io/badge/internet-none-success)
[![Set up with Claude Code](https://img.shields.io/badge/set%20up%20with-Claude%20Code-D97757)](https://claude.com/claude-code)

<img src="docs/screenshots/home.png" width="200" alt="Home screen with call buttons and game tiles">
<img src="docs/screenshots/letters.png" width="200" alt="Letters: A for Apple">
<img src="docs/screenshots/animals.png" width="200" alt="Animals with real photos">
<img src="docs/screenshots/call.png" width="200" alt="A pretend call">

</div>

---

## Why

Small children love phones because the grown-ups use them. A real phone is full of things they
should not reach, and "kids modes" still lead to stores, ads and endless feeds. 90sPhone takes
an old Android phone and makes it do a few good things, like the simple phones of the 90s:
call the family (pretend), look at pictures, play, listen, and stop.

It is built to be set up **with [Claude Code](https://claude.com/claude-code)**: open this
folder, say *"set this up on my phone"*, and Claude asks you a few questions and does the rest
over USB. Every step is also a plain script you can run yourself.

> [!NOTE]
> **Early release.** Tested on a budget Android phone and on the Android 14 emulator.
> Please tell us how it works on your phone with a
> [phone report](https://github.com/dev-umer-farooq/90sPhone/issues/new?template=phone_report.yml).
> The way out is always `scripts/unlock.sh`.

## Contents

- [Features](#features)
- [Screenshots](#screenshots)
- [Quick start](#quick-start)
- [Everything personal is optional](#everything-personal-is-optional)
- [The strong lock, and the way out](#the-strong-lock-and-the-way-out)
- [Make it yours](#make-it-yours)
- [FAQ](#faq)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [Privacy](#privacy)
- [License and credits](#license-and-credits)

## Features

**For the child**

| | |
|---|---|
| 📞 **Pretend calls** | A button per person. It rings, "answers", and a voice says hello with pauses so the child can talk back. No real call is ever placed. |
| 🎬 **My videos** | Your own clips as big thumbnails. Swipe for the next one, one pause button, one slider. |
| 🚗 **Drive** | Pick a vehicle first (car, taxi, ambulance, fire truck, school bus, truck, tractor or digger, most in any colour), then roam a free, endless world with a big steering wheel and one big pedal. Towns, parks, farms, forests, deserts, snow and beaches; a few slow cars and animals that step aside; stars to scoop up. Each vehicle has its own button: sirens, a water spray, a digging arm. Bumping anything is a soft "boing" and nothing breaks. |
| 🔢 **Numbers, Letters** | Tap and hear: 0 to 10, and "A for Apple" with a bouncing picture. |
| 🐘 **Animals** | Real photos and real recordings of twelve animals. |
| ⭐ **Shapes** | "Where is the star?" with three big shapes. Nothing is ever "wrong". |
| 🎈 **Balloons** | Pop slow balloons and hear their colour. |
| 🖍️ **Draw** | Finger painting. Nothing is saved. |
| 🎵 **Music** | An eight-bar xylophone. |
| 💬 **Chat** | A pretend chat for children who love voice notes: hold to record, tap to hear, type if they like, and get a reply. It never leaves the phone. |
| 📷 **Camera** | Front camera that keeps no pictures. |

**For the parent**

- **A real lock.** Home, Recents, the notification shade and swipe-up are blocked. One back
  button sits in the same corner on every screen.
- **A PIN** (press and hold the padlock) for settings and for leaving kid mode.
- **Screen time.** "My videos" hides itself after 20 minutes and comes back two hours later.
  Any other app you allow shares a 30-minute budget that only you can refill.
- **Your voice, as often as you like.** Record any number of clips per person on the phone;
  calls and chat take turns through them so the child keeps hearing new ones.
- **The same voice on every phone.** All spoken words are bundled clips, so the games work even
  on phones without a speech engine.

## Screenshots

<p align="center">
<img src="docs/screenshots/picker.png" width="180" alt="Choosing a vehicle: an ambulance on the platform, eight vehicles to pick from">
<img src="docs/screenshots/drive.png" width="180" alt="Driving a car through a town with a farm, collecting stars">
<img src="docs/screenshots/shapes.png" width="180" alt="Shapes game">
<img src="docs/screenshots/balloons.png" width="180" alt="Balloons game">
<img src="docs/screenshots/chat.png" width="180" alt="Pretend voice-note chat">
<img src="docs/screenshots/parent.png" width="180" alt="Parent settings">
<img src="docs/screenshots/record.png" width="180" alt="Recording a person's voice">
</p>

## Quick start

**You need:** an Android 8+ phone with
[USB debugging](https://developer.android.com/studio/debug/dev-options) on, and a computer
with [`adb`](https://developer.android.com/tools/releases/platform-tools) (`brew install
android-platform-tools` on a Mac). To build the app yourself you also need JDK 17 and the
Android SDK; to use a downloaded release you don't.

### With Claude Code (recommended)

```bash
git clone https://github.com/dev-umer-farooq/90sPhone.git
cd 90sPhone
claude
```

Then say *"Set this up on my phone."* Claude follows [CLAUDE.md](CLAUDE.md): it checks your
setup, asks what you want to add (all optional), and asks before every step that changes the
phone.

### By hand

```bash
scripts/doctor.sh                          # checks the computer and the phone; changes nothing
scripts/build.sh                           # build the app (skip if you downloaded it)
scripts/install.sh --lock                  # install and switch on the strong lock
scripts/family.sh                          # optional: send ./my-family (names, photos, voices)
scripts/videos.sh ~/Videos/kid --shrink    # optional: your videos, made phone-sized
```

Then choose a parent PIN on the phone.

### Without building

Download `90sPhone-vX.Y.Z.apk` from [Releases](https://github.com/dev-umer-farooq/90sPhone/releases)
and give it to the install script:

```bash
scripts/install.sh --lock ~/Downloads/90sPhone-v0.2.0.apk
```

Releases and your own builds share one signing key, so you can update from either to the
other later without losing anything on the phone.

## Everything personal is optional

The app ships with no names, photos or voices. Add any of these, or none:

| You can give | If you don't |
|---|---|
| Your child's first name | The home screen says "Hi!" |
| People to "call" (Mum, Dad, Grandma …) | There are no call buttons |
| A photo for each person | The button shows the first letter of the name |
| Voice clips per person, as many as you like | A friendly built-in voice, a man's or a woman's, says the lines |
| Your videos | "My videos" is empty |

Names and photos come from a `my-family` folder on your computer, which git ignores. Voices can
be recorded right on the phone in parent settings, or sent from the computer. See
[`my-family.example`](my-family.example/README.md).

## The strong lock, and the way out

`--lock` makes the app the phone's
[device owner](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode), the
Android feature that lets one app pin the screen properly.

1. Android only allows it while **no accounts are signed in**. Remove them in
   Settings → Accounts first; you can sign in again afterwards.
2. It is **fully reversible**:
   - on the phone: hold the padlock, enter the PIN, "Exit kid mode" or "Remove the kiosk lock";
   - forgot the PIN: `scripts/unlock.sh` from the computer (`--remove` also uninstalls).

Without `--lock` everything works, but the Home button can leave the app.

## Make it yours

A small, plain-Java Android app with no libraries, so it is quick to change, by hand or by
asking Claude Code: add a game, change the colours, swap the animals, translate it.

- Code map and conventions: [CLAUDE.md](CLAUDE.md)
- New words or another language: `scripts/voices/make_voices.py` regenerates the voice clips
  with [Piper](https://github.com/OHF-Voice/piper1-gpl), a free offline speech engine.

## FAQ

<details>
<summary><b>Does it need a SIM card or internet?</b></summary>

No. The app has no internet permission at all. A phone without a SIM is ideal.
</details>

<details>
<summary><b>Can my child call someone for real?</b></summary>

No. Calls are pretend: the phone plays a ring, then the person's recorded voice.
</details>

<details>
<summary><b>Will it work on my phone?</b></summary>

Most Android 8+ phones should work. Some brands treat the Home button or overlays differently;
[CLAUDE.md](CLAUDE.md) lists what is known. A phone report helps everyone.
</details>

<details>
<summary><b>Can I allow other apps?</b></summary>

Yes: parent settings → "Choose apps" puts any installed app on the home screen, limited by the
shared screen-time budget.
</details>

<details>
<summary><b>I forgot the PIN.</b></summary>

Connect the phone and run `scripts/unlock.sh`. Nothing is lost.
</details>

<details>
<summary><b>Can I try it without a spare phone?</b></summary>

Yes, on the Android emulator: create an AVD with a plain (non-Google) image, start it, and run
the scripts as if it were a phone.
</details>

## Roadmap

- [ ] More languages (word lists and voice clips)
- [ ] More gentle games: counting, matching pairs, peekaboo
- [ ] Photo album of family pictures
- [ ] Bedtime mode that dims and quiets everything at a set hour
- [ ] Broader phone testing

Ideas welcome in [issues](https://github.com/dev-umer-farooq/90sPhone/issues/new/choose).

## Contributing

Contributions are welcome, from phone reports to new games. Please read
[CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). The one rule
above all: **never include a real child's name, face or voice.**

Security issues (ways around the lock) go through private reporting: see
[SECURITY.md](SECURITY.md).

## Privacy

There is no network code and no internet permission. Recordings, photos and settings stay in
the app's private storage on the phone. There are no analytics, ads or accounts.

## License and credits

Code is released under the [MIT License](LICENSE).

Animal photographs and recordings come from Wikimedia Commons contributors, and the voice clips
were generated with Piper from public-domain and CC0 voices. Every file is credited with its
licence in [CREDITS.md](CREDITS.md).

If 90sPhone helps your family, a ⭐ helps other parents find it.
