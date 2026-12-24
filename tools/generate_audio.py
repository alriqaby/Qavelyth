"""Creates the American English recordings with Kokoro-82M (Apache 2.0). Runs on GitHub Actions.

Only new or changed sentences are generated: manifest.json remembers what each file was made from.
"""
import json, pathlib, re, subprocess, sys, tempfile
import numpy as np
import soundfile as sf
from kokoro import KPipeline
from content import load

# Names that the pronunciation dictionary does not know (misaki inline phoneme syntax).
NAMES = {"Sara": "sˈɛɹə", "Omar": "ˈOmˌɑɹ", "Jeddah": "ʤˈɛdə", "Riyadh": "ɹijˈɑd",
         "Lina": "lˈinə", "Ali": "ˈɑli"}
SPEED = 0.95

out = pathlib.Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
manifest_path = out / "manifest.json"
manifest = json.loads(manifest_path.read_text()) if manifest_path.exists() else {}
pipeline = KPipeline(lang_code="a", repo_id="hexgrad/Kokoro-82M")
pipeline.g2p.fallback = None  # do not use the GPL espeak fallback


def spoken(text):
    # A single word without punctuation is read with a trailing glide ("you-a"), so end it like a sentence.
    if " " not in text and text[-1].isalnum():
        text += "."
    for name, phonemes in NAMES.items():
        text = re.sub(rf"\b{name}\b", f"[{name}](/{phonemes}/)", text)
    return text


def synthesize(text, voice):
    return np.concatenate([r.audio.numpy() for r in pipeline(text, voice=voice, speed=SPEED)])


def save(audio, path):
    with tempfile.NamedTemporaryFile(suffix=".wav") as wav:
        sf.write(wav.name, audio, 24000)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", wav.name,
                        "-c:a", "libopus", "-b:a", "32k", str(path)], check=True)


clips, problems, made = load(), [], 0
for clip_id, (text, voice) in clips.items():
    text = spoken(text)
    signature = f"{voice}|{SPEED}|{text}"
    target = out / f"{clip_id}.ogg"
    if target.exists() and manifest.get(clip_id) == signature:
        continue
    # Without the fallback an unknown word would be skipped silently, so fail instead.
    _, tokens = pipeline.g2p(text)
    missing = [t.text for t in tokens if any(c.isalnum() for c in t.text) and not t.phonemes]
    if missing:  # collect all of them so one run shows every unknown word
        problems.append(f"{clip_id}: {missing}")
        continue
    save(synthesize(text, voice), target)
    manifest[clip_id] = signature
    made += 1

for stale in out.glob("*.ogg"):
    if stale.stem not in clips:
        stale.unlink()
manifest_path.write_text(json.dumps({k: v for k, v in manifest.items() if k in clips}))
print(f"generated {made}, kept {len(clips) - made - len(problems)}")
assert not problems, f"no pronunciation for: {problems}"


def cut_from_carrier(word, voice):
    """The word cut out of a short sentence, using the model's own word timings."""
    for result in pipeline(f"Now say {word}.", voice=voice, speed=SPEED):
        for token in result.tokens:
            if token.text == word and token.start_ts is not None:
                audio = result.audio.numpy()
                return audio[int(token.start_ts * 24000): int(token.end_ts * 24000) + 2400]
    raise AssertionError(f"word not found: {word}")


# Alternatives for one word the learner reported, printed so that they can be listened to and compared.
samples = {"a": synthesize("you.", "af_heart"),
           "b": synthesize("[you](/ju/).", "af_heart"),
           "c": cut_from_carrier("you", "af_heart")}
with tempfile.TemporaryDirectory() as folder:
    for name, audio in samples.items():
        path = pathlib.Path(folder) / f"{name}.ogg"
        save(audio, path)
        import base64
        print(f"SAMPLE you_{name} {base64.b64encode(path.read_bytes()).decode()}")
