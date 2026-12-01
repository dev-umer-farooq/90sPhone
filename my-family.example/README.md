# Your family's folder

Copy this folder to `my-family` (which git ignores, so it never leaves your computer), change
what you like, and send it to the phone with `scripts/family.sh`.

**Everything here is optional.** Delete any part you do not want.

| Part | What it does | If you leave it out |
|---|---|---|
| `family.json` → `child` | The home screen says "Hi Sam!" and pretend callers say the name | It says "Hi!" |
| `family.json` → `people` | One pretend-call button per person. `voice` is `male` or `female` | No call buttons |
| `family.json` → `videoMinutes`, `appMinutes` | Screen-time limits | 20 and 30 minutes |
| `faces/<person>.jpg` | Photo on that person's button, named like the person (`mum.jpg`) | The first letter of the name |
| `voices/<person>/*.m4a` (any names, any number) | That person's own voice: each pretend call plays a few and the chat replies with one, taking turns so all get heard | A built-in voice says friendly lines |

Tips:

- A square photo of the face works best. JPG, PNG and WebP are accepted.
- Voice clips can be M4A, MP3, OGG or WAV, a few seconds each: "Hello!", "How are you?",
  "I love you!", "Bye bye!". Any language.
- You can also record the voices on the phone itself: parent settings → "Record …'s voice".
