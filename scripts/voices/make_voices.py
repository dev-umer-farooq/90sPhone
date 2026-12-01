#!/usr/bin/env python3
"""
Regenerates the bundled voice clips in app/src/main/assets/voice/ with Piper
(https://github.com/OHF-Voice/piper1-gpl), a free offline speech engine.

You only need this to change the words, the language or the voice. The clips it
made are already in the repo, so the app works without running it.

    python3 -m venv .venv && .venv/bin/pip install piper-tts
    # voices: https://huggingface.co/rhasspy/piper-voices (download .onnx + .onnx.json)
    .venv/bin/python scripts/voices/make_voices.py \
        --voice models/en_US-ljspeech-high.onnx \
        --male models/en_US-joe-medium.onnx

Needs ffmpeg. A clip's file name is the words it says, in lower case with anything
else turned into "_" ("A for Apple." -> a_for_apple.m4a); the app looks clips up
the same way (Sound.say), and uses the phone's own speech voice for any it lacks.
"""
import argparse
import os
import re
import subprocess
import sys
import tempfile
import wave

LETTERS = [("A", "Apple"), ("B", "Ball"), ("C", "Cat"), ("D", "Dog"), ("E", "Elephant"),
           ("F", "Fish"), ("G", "Grapes"), ("H", "Hat"), ("I", "Ice cream"), ("J", "Juice"),
           ("K", "Kite"), ("L", "Lion"), ("M", "Moon"), ("N", "Nose"), ("O", "Orange"),
           ("P", "Parrot"), ("Q", "Queen"), ("R", "Rabbit"), ("S", "Sun"), ("T", "Tree"),
           ("U", "Umbrella"), ("V", "Van"), ("W", "Watch"), ("X", "Xylophone"), ("Y", "Yo-yo"),
           ("Z", "Zebra")]
# How a letter's name should sound when the plain letter would be misread.
LETTER_SOUNDS = {"A": "Ay", "Z": "Zee"}
NUMBERS = ["Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten"]
ANIMALS = ["Cow", "Dog", "Cat", "Duck", "Sheep", "Lion", "Horse", "Rooster", "Frog", "Monkey",
           "Elephant", "Peacock"]
COLOURS = ["red", "blue", "green", "yellow", "orange", "purple", "pink"]
SHAPES = ["circle", "square", "triangle", "star", "heart"]
CHEERS = ["Yay!", "Good job!", "Try again."]
# What a pretend caller says (and the chat's voice replies when the family recorded none).
CALL_LINES = ["Hello!", "How are you?", "What are you doing?", "I love you!", "Be good, okay?",
              "Did you eat your food?", "I miss you!", "Let's play later!", "You are so clever!",
              "Give me a big hug!", "See you soon!", "Bye bye!"]


def key(text):
    return re.sub(r"[^a-z0-9]+", "_", text.lower()).strip("_")


def learning_phrases():
    """(file name, words shown in the app, words actually spoken)"""
    out = []
    for letter, word in LETTERS:
        shown = f"{letter} for {word}."
        out.append((key(shown), shown, f"{LETTER_SOUNDS.get(letter, letter)}, for {word}."))
    for text in NUMBERS + ANIMALS + COLOURS:
        out.append((key(text), text + ".", text + "."))
    for shape in SHAPES:
        q = f"Where is the {shape}?"
        out.append((key(q), q, q))
    for text in CHEERS:
        out.append((key(text), text, text))
    return out


def synth(voice, text, path, syn):
    with wave.open(path, "wb") as w:
        voice.synthesize_wav(text, w, syn_config=syn)


def encode(src, dst):
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src,
                    "-af", "silenceremove=start_periods=1:start_threshold=-50dB,"
                           "areverse,silenceremove=start_periods=1:start_threshold=-50dB,areverse,"
                           "apad=pad_dur=0.15,loudnorm=I=-16:TP=-1.5",
                    "-ac", "1", "-ar", "44100", "-c:a", "aac", "-b:a", "64k", dst], check=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--voice", required=True, help="Piper .onnx voice for learning and the female caller")
    ap.add_argument("--male", help="Piper .onnx voice for the male caller (default: --voice)")
    ap.add_argument("--espeak-data", help="espeak-ng-data folder, if Piper cannot find its own")
    ap.add_argument("--out", default=os.path.join(os.path.dirname(__file__), "../../app/src/main/assets/voice"))
    a = ap.parse_args()

    from piper import PiperVoice, SynthesisConfig
    extra = {"espeak_data_dir": a.espeak_data} if a.espeak_data else {}
    main_voice = PiperVoice.load(a.voice, **extra)
    male_voice = PiperVoice.load(a.male, **extra) if a.male else main_voice
    calm = SynthesisConfig(length_scale=1.15)   # a little slower for small children
    os.makedirs(a.out, exist_ok=True)

    jobs = [(name, spoken, main_voice) for name, _, spoken in learning_phrases()]
    for i, line in enumerate(CALL_LINES, 1):
        jobs.append((f"call_female_{i}", line, main_voice))
        jobs.append((f"call_male_{i}", line, male_voice))

    with tempfile.TemporaryDirectory() as tmp:
        for name, spoken, voice in jobs:
            wav = os.path.join(tmp, name + ".wav")
            synth(voice, spoken, wav, calm)
            encode(wav, os.path.join(a.out, name + ".m4a"))
            print(name, "<-", spoken)
    print(len(jobs), "clips in", os.path.normpath(a.out))


if __name__ == "__main__":
    sys.exit(main())
