"""Creates the American English recordings with Kokoro-82M (Apache 2.0). Runs on GitHub Actions.

Only new or changed sentences are generated: manifest.json remembers what each file was made from.
"""
import base64, json, pathlib, re, subprocess, sys, tempfile
import numpy as np
import soundfile as sf
from kokoro import KPipeline
from content import load

# Names that the pronunciation dictionary does not know (misaki inline phoneme syntax).
NAMES = {"Sara": "sˈɛɹə", "Omar": "ˈOmˌɑɹ", "Jeddah": "ʤˈɛdə", "Riyadh": "ɹijˈɑd",
         "Lina": "lˈinə", "Ali": "ˈɑli",
         "Mia": "mˈiə", "Noor": "nˈʊɹ"}
SPEED = 0.95
# Names of the letters, so that a spelled word is never read as a word ("A" as the article).
LETTERS = dict(zip("ABCDEFGHIJKLMNOPQRSTUVWXYZ", (
    "ˈA bˈi sˈi dˈi ˈi ˈɛf ʤˈi ˈAʧ ˈI ʤˈA kˈA ˈɛl ˈɛm ˈɛn ˈO pˈi kjˈu ˈɑɹ ˈɛs tˈi jˈu vˈi "
    "dˈʌbᵊljˌu ˈɛks wˈI zˈi").split()))
# Single words whose vowel came out wrong with the usual voice. With af_heart "you" ended in an open
# "a" sound; these versions were chosen by measuring the formants of many candidates.
OVERRIDES = {"you": ("am_michael", "you!"), "two": ("am_michael", "two!")}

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
    text = re.sub(r"(?:\b[A-Z][,.] ?){2,}",
                  lambda run: re.sub("[A-Z]", lambda c: f"[{c[0]}](/{LETTERS[c[0]]}/)", run[0]), text)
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
    voice, text = OVERRIDES.get(text.lower(), (voice, spoken(text)))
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
# Print the overridden words so the shipped files can be measured again.
for clip_id, (text, _) in clips.items():
    if text.lower() in OVERRIDES:
        data = base64.b64encode((out / f"{clip_id}.ogg").read_bytes()).decode()
        print(f"SAMPLE {text.lower()}-{clip_id} {data}")
assert not problems, f"no pronunciation for: {problems}"

