#!/usr/bin/env python3
"""Writes the spelling word list from the SCOWL-based en_US Hunspell dictionary.

Run it where the dictionary is installed (Debian/Ubuntu package hunspell-en-us); the result is committed.
words.txt holds one word a line, with its capitals. A word starting with "!" is accepted but never suggested.
"""
import re
from pathlib import Path

SOURCE = Path("/usr/share/hunspell")
OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/spell"


def affixes():
    rules = {}
    for line in (SOURCE / "en_US.aff").read_text(encoding="utf-8").splitlines():
        p = line.split()
        if len(p) == 4 and p[0] in ("PFX", "SFX") and p[2] in "YN":
            rules[p[1]] = {"kind": p[0], "cross": p[2] == "Y", "items": []}
        elif len(p) >= 5 and p[0] in ("PFX", "SFX") and p[1] in rules:
            strip = "" if p[2] == "0" else p[2]
            add = "" if p[3] == "0" else p[3].split("/")[0]
            condition = p[4]
            pattern = re.compile(condition + "$" if p[0] == "SFX" else "^" + condition)
            rules[p[1]]["items"].append((strip, add, pattern))
    return rules


def apply(word, rule):
    for strip, add, pattern in rule["items"]:
        if not pattern.search(word):
            continue
        if rule["kind"] == "SFX" and word.endswith(strip):
            yield word[:len(word) - len(strip)] + add
        elif rule["kind"] == "PFX" and word.startswith(strip):
            yield add + word[len(strip):]


def expand():
    rules, words = affixes(), {}
    for line in (SOURCE / "en_US.dic").read_text(encoding="utf-8").splitlines()[1:]:
        stem, _, flags = line.strip().partition("/")
        flags = flags.split()[0] if flags else ""
        if not stem or "c" in flags:
            continue
        suffixed = [(f, w) for f in flags if f in rules and rules[f]["kind"] == "SFX" for w in apply(stem, rules[f])]
        forms = {stem} | {w for _, w in suffixed}
        for f in flags:
            if f in rules and rules[f]["kind"] == "PFX":
                forms |= set(apply(stem, rules[f]))
                if rules[f]["cross"]:
                    forms |= {w for s, base in suffixed if rules[s]["cross"] for w in apply(base, rules[f])}
        for word in forms:
            if re.fullmatch(r"[A-Za-z][A-Za-z'.-]*", word):
                words[word] = words.get(word, True) and "!" in flags
    return words


if __name__ == "__main__":
    words = expand()
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "words.txt").write_text("".join(("!" if hidden else "") + w + "\n" for w, hidden in sorted(words.items())),
                                   encoding="utf-8")
    notice = Path("/usr/share/doc/hunspell-en-us/copyright").read_text(encoding="utf-8")
    (OUT / "LICENSE.txt").write_text(notice, encoding="utf-8")
    print(len(words), "words")
