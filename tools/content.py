"""Reads the lesson files, validates them and lists every sentence that needs audio."""
import json, pathlib, re, sys

CONTENT = pathlib.Path("app/src/main/assets/content")
# American English only. The learner asked for the male voice everywhere; "female" and "male"
# in the lesson files now only decide which side a chat bubble sits on.
VOICES = {"female": "am_michael", "male": "am_michael"}


def walk(node):
    if isinstance(node, dict):
        yield node
        for v in node.values():
            yield from walk(v)
    elif isinstance(node, list):
        for v in node:
            yield from walk(v)


def load():
    clips = {}
    for path in sorted(CONTENT.glob("*.json")):
        for node in walk(json.loads(path.read_text(encoding="utf-8"))):
            if "audio" in node:
                clip = (node["en"], VOICES[node["voice"]])
                assert clips.setdefault(node["audio"], clip) == clip, f"duplicate id {node['audio']}"
            if node.get("type") == "choice":
                assert 0 <= node["answer"] < len(node["options"]), node["prompt"]
            if node.get("type") == "order":
                words = node["answer"].split()
                # the app shows the words alphabetically, which must not give the answer away
                assert sorted(words, key=str.lower) != words, node["answer"]
            if node.get("type") == "story":
                for sentence in node["sentences"]:
                    for word in re.findall(r"[A-Za-z']+", sentence["en"]):
                        assert word.lower() in node["glossary"], f"no meaning for {word}"
    assert clips, "no audio clips found"
    return clips


if __name__ == "__main__":
    print(len(load()), "clips, content OK")
