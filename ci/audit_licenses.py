import pathlib, re, sys
cache = pathlib.Path.home()/".gradle/caches/modules-2/files-2.1"
coords = set()
for line in open(sys.argv[1]):
    m = re.search(r"[+\\]--- ([\w.\-]+):([\w.\-]+)(?::([\w.\-]+))?(?: -> ([\w.\-]+))?", line)
    if m and (m[4] or m[3]):
        coords.add((m[1], m[2], m[4] or m[3]))
for g, a, v in sorted(coords):
    names = []
    for pom in (cache/g/a/v).glob(f"*/{a}-{v}.pom"):
        block = re.search(r"<licenses>(.*?)</licenses>", pom.read_text(errors="replace"), re.S)
        names = re.findall(r"<name>(.*?)</name>", block[1], re.S) if block else []
    print(f"LICENSE\t{g}:{a}:{v}\t{'; '.join(n.strip() for n in names) or 'NOT IN POM'}")
