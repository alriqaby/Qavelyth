import base64, pathlib, subprocess, tempfile
import soundfile as sf
from kokoro import KPipeline

pipeline = KPipeline(lang_code="a", repo_id="hexgrad/Kokoro-82M")
pipeline.g2p.fallback = None
voices = ["af_heart", "af_bella", "af_nicole", "af_sarah", "af_nova", "am_michael", "am_fenrir", "am_puck"]
texts = ["you.", "you!", "you?", "[you](/jˈu/).", "[you](/jˈuː/).", "[you](/juː/)"]
carriers = ["I see you.", "I love you.", "It is you.", "Thank you."]


def emit(name, audio):
    with tempfile.TemporaryDirectory() as folder:
        path = pathlib.Path(folder) / "x.ogg"
        sf.write(f"{folder}/x.wav", audio, 24000)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-i", f"{folder}/x.wav", "-c:a", "libopus",
                        "-b:a", "32k", str(path)], check=True)
        print(f"SAMPLE {name} {base64.b64encode(path.read_bytes()).decode()}")


for voice in voices:
    for i, text in enumerate(texts):
        for speed in (0.95, 0.8):
            audio = [r.audio.numpy() for r in pipeline(text, voice=voice, speed=speed)]
            emit(f"{voice}-t{i}-{int(speed*100)}", audio[0])
    for i, text in enumerate(carriers):
        for result in pipeline(text, voice=voice, speed=0.85):
            for token in result.tokens:
                if token.text == "you" and token.start_ts is not None:
                    audio = result.audio.numpy()
                    emit(f"{voice}-c{i}", audio[int(token.start_ts * 24000): int(token.end_ts * 24000) + 1200])
