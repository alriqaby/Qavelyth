import json, pathlib, subprocess, hashlib, re
from concurrent.futures import ThreadPoolExecutor
d = pathlib.Path("audio")
def probe(p):
    j = json.loads(subprocess.run(["ffprobe","-v","error","-show_entries","format=duration:stream=codec_name,sample_rate,channels","-of","json",str(p)],capture_output=True,text=True).stdout)
    v = subprocess.run(["ffmpeg","-i",str(p),"-af","volumedetect","-f","null","-"],capture_output=True,text=True).stderr
    mean = re.search(r"mean_volume: (-?[\d.]+)", v); peak = re.search(r"max_volume: (-?[\d.]+)", v)
    s = j["streams"][0]
    return "\t".join(map(str,[p.stem,p.stat().st_size,j["format"]["duration"],s["codec_name"],s["sample_rate"],s["channels"],mean[1],peak[1],hashlib.sha256(p.read_bytes()).hexdigest()[:16]]))
for line in ThreadPoolExecutor(4).map(probe, sorted(d.glob("*.ogg"))):
    print("AUDIO\t"+line)
for k, v in sorted(json.loads((d/"manifest.json").read_text()).items()):
    print(f"MANIFEST\t{k}\t{v}")
