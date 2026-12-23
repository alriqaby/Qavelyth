"""Creates the American English recordings with Kokoro-82M (Apache 2.0). Runs on GitHub Actions."""
import pathlib, subprocess, sys, tempfile
import numpy as np
import soundfile as sf
from kokoro import KPipeline
from content import load

out = pathlib.Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
pipeline = KPipeline(lang_code="a", repo_id="hexgrad/Kokoro-82M")
pipeline.g2p.fallback = None  # do not use the GPL espeak fallback

for clip_id, (text, voice) in load().items():
    # Without the fallback an unknown word would be skipped silently, so fail instead.
    _, tokens = pipeline.g2p(text)
    missing = [t.text for t in tokens if any(c.isalnum() for c in t.text) and not t.phonemes]
    assert not missing, f"{clip_id}: no pronunciation for {missing}"
    audio = np.concatenate([r.audio.numpy() for r in pipeline(text, voice=voice, speed=0.95)])
    with tempfile.NamedTemporaryFile(suffix=".wav") as wav:
        sf.write(wav.name, audio, 24000)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", wav.name,
                        "-c:a", "libopus", "-b:a", "32k", str(out / f"{clip_id}.ogg")], check=True)
    print(clip_id, voice, text)
