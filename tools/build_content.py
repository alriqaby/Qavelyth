"""Builds units 2-12 and the A1 exam bank into a1.json from the text files in content_src/a1.

Unit 1 is edited directly in a1.json and is left as it is. Run: python3 tools/build_content.py
"""
import json, pathlib, random, re

JSON = pathlib.Path("app/src/main/assets/content/a1.json")
SRC = pathlib.Path("content_src/a1")

UNIT1_REPLIES = [("What is your name?", "My name is Omar.", "I am from Jeddah.", "Yes, I am."),
                 ("Where are you from?", "I am from Riyadh.", "My name is Ali.", "Nice to meet you."),
                 ("Nice to meet you.", "Nice to meet you too.", "I am a student.", "No, I am not.")]


def voice(flag):
    return "male" if flag == "m" else "female"


def clip(audio, en, ar, who="female", **extra):
    return dict(audio=audio, en=en, ar=ar, voice=who, **extra)


def choice(rng, prompt, right, wrong, why="", show="", heard=None):
    options = [right] + wrong
    assert len(set(options)) == len(options), f"repeated option: {options}"
    rng.shuffle(options)
    q = {"type": "choice", "prompt": prompt, "options": options, "answer": options.index(right), "why": why}
    if show:
        q["show"] = show
    if heard:
        q.update(audio=heard["audio"], en=heard["en"], voice=heard["voice"])
    return q


def cloze(rng, parts):
    sentence, options, index = parts[0], parts[1].split(";"), int(parts[2])
    right = options[index]
    return choice(rng, "أكمل الجملة", right, [o for o in options if o != right],
                  parts[3] if len(parts) > 3 else "", sentence)


def order(parts):
    return {"type": "order", "prompt": "رتّب: " + parts[0], "answer": parts[1]}


def reply(rng, parts):
    return choice(rng, "اختر الرد المناسب", parts[1], list(parts[2:4]), show=parts[0])


FEMALE_NAMES = re.compile(r"\b(Sara|Lina|Emma|Mia)\b")
NEEDS_MALE = re.compile(r"\b(you|two)\b", re.I)  # only the male voice says these clearly


def nodes(node):
    if isinstance(node, dict):
        yield node
        for v in node.values():
            yield from nodes(v)
    elif isinstance(node, list):
        for v in node:
            yield from nodes(v)


def assign_voices(data):
    """Every sentence with "you" or "two" is male, and so is every third word card and second
    grammar example, so both voices are heard. A card and its example share one voice."""
    male = set()
    for step in (n for n in nodes(data) if "type" in n):
        cards = [[w, w["example"]] for w in step.get("items", [])][2::3]
        examples = [[x] for x in step.get("examples", [])][1::2]
        for group in cards + examples:
            if not any(FEMALE_NAMES.search(c["en"]) for c in group):
                male.update(c["audio"] for c in group)
        for w in step.get("items", []):
            pair = [w, w["example"]]
            if any(c["audio"] in male or c["voice"] == "male" or NEEDS_MALE.search(c["en"]) for c in pair):
                male.update(c["audio"] for c in pair)
    for n in nodes(data):
        if "audio" in n and (n["audio"] in male or NEEDS_MALE.search(n["en"])):
            n["voice"] = "male"


# Other orders of the same words that are also right English for the Arabic sentence.
# Tiles keep their capitals, so the app accepts these exactly as written here.
ALSO = {
    "I sometimes cook": ["sometimes I cook", "I cook sometimes"],
    "We sometimes cook together": ["sometimes We cook together", "We cook together sometimes"],
    "I went home yesterday": ["yesterday I went home"],
    "We went to the park yesterday": ["yesterday We went to the park"],
    "He was at work yesterday": ["yesterday He was at work"],
    "Today is Thursday": ["Thursday is Today"],
    "Today is Monday": ["Monday is Today"],
    "It is Saturday today": ["today It is Saturday"],
    "It is hot today": ["today It is hot"],
    "It is not hot today": ["today It is not hot"],
    "It is cloudy and cold today": ["It is cold and cloudy today", "today It is cloudy and cold",
                                    "today It is cold and cloudy"],
    "Let's play together today": ["Let's play today together"],
    "My room is small and clean": ["My room is clean and small"],
    "I like rice and chicken": ["I like chicken and rice"],
    "I am happy because you are here": ["because you are here I am happy"],
    "I would like apple juice please": ["please I would like apple juice"],
    "I would like a sandwich please": ["please I would like a sandwich"],
    "Please speak slowly": ["speak slowly Please"],
    "See you tomorrow in the morning": ["See you in the morning tomorrow"],
    "I work on Sunday": ["on Sunday I work"],
    "She studies in the morning": ["in the morning She studies"],
    "Winter is my favorite season": ["my favorite season is Winter"],
    "My favorite season is fall": ["fall is My favorite season"],
    "It doesn't snow in Riyadh": ["in Riyadh It doesn't snow"],
    "We see them every week": ["every week We see them"],
    "He likes swimming very much": ["He very much likes swimming"],
}


def accept_other_orders(data):
    used = set()
    for q in [n for n in nodes(data) if n.get("type") == "order" and n["answer"] in ALSO]:
        q["also"] = ALSO[q["answer"]]
        used.add(q["answer"])
        assert all(sorted(a.split()) == sorted(q["answer"].split()) for a in q["also"]), q["answer"]
    assert used == set(ALSO), f"no such sentence: {set(ALSO) - used}"


def explain(data):
    """Gives every question without a reason one that is taken from the lesson's own material."""
    words = {w["en"]: w for w in nodes(data) if "pos" in w}
    heard = {n["audio"]: n for n in nodes(data) if "audio" in n and "ar" in n}
    written = {}
    for line in (SRC / "why.txt").read_text(encoding="utf-8").splitlines():
        if line:
            key, right, why = line.split("|")
            written[key, right] = why
    for q in [n for n in nodes(data) if "prompt" in n and not n.get("why")]:
        if q["type"] == "order":
            q["why"] = f"معنى الجملة: {q['prompt'].removeprefix('رتّب: ').rstrip('.')}"
            continue
        right = q["options"][q["answer"]]
        word = words.get(q["prompt"].removeprefix("ما معنى ").removesuffix("؟"))
        if word and right == word["ar"]:
            q["why"] = f"{word['en']} تعني «{right}». مثال: {word['example']['en']}"
        elif q.get("audio") in heard and (right == heard[q["audio"]]["ar"] or right == heard[q["audio"]]["en"]):
            q["why"] = f"سمعت: \u2066{q['en']}\u2069 ومعناها: {heard[q['audio']]['ar']}"
        else:
            q["why"] = written.get((q.get("show") or q.get("en") or q["prompt"], right), "")


def parse(path):
    title, blocks = None, []
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith("# "):
            title = line[2:]
        elif line.startswith("= "):
            blocks.append({"title": line[2:], "rows": []})
        else:
            key, _, rest = line.partition(" ")
            if key.endswith(":"):
                blocks[-1]["rows"].append((key[:-1], rest))
            else:
                blocks[-1]["rows"].append((key, rest))
    return title, blocks


def rows(block, key):
    return [rest.split("|") for k, rest in block["rows"] if k == key]


def lesson(rng, unit, number, block):
    prefix = f"u{unit}l{number}"
    words = [clip(f"{prefix}w{i}", w, ar, pos=pos, example=clip(f"{prefix}x{i}", ex, exar))
             for i, (w, ar, pos, ex, exar) in enumerate(rows(block, "w"), 1)]
    (g_title, g_intro), = rows(block, "g")
    grammar = {
        "type": "grammar", "title": g_title, "intro": g_intro,
        "explain": [{"title": t, "text": x} for t, x in rows(block, "e")],
        "rules": [{"subject": s, "verb": v, "example": e, "ar": a} for s, v, e, a in rows(block, "r")],
        "mistakes": [{"wrong": w, "right": r, "note": n} for w, r, n in rows(block, "x")],
        "examples": [clip(f"{prefix}g{i}", en, ar) for i, (en, ar) in enumerate(rows(block, "s"), 1)],
        "highlight": next(rest for k, rest in block["rows"] if k == "hl").split(),
    }
    lines = [clip(f"{prefix}d{i}", en, ar, voice(v), speaker=who)
             for i, (who, v, en, ar) in enumerate(rows(block, "d"), 1)]
    clozes = [cloze(rng, p) for p in rows(block, "c")]
    orders = [order(p) for p in rows(block, "o")]
    replies = [reply(rng, p) for p in rows(block, "rp")]

    def meaning(word):
        others = [w["ar"] for w in words if w["ar"] != word["ar"]]
        return choice(rng, f"ما معنى {word['en']}؟", word["ar"], rng.sample(others, 2))

    def heard(line, field, prompt):
        others = [x[field] for x in lines if x[field] != line[field]]
        return choice(rng, prompt, line[field], rng.sample(others, 2), heard=line)

    a, b, c, d = rng.sample(words, 4)
    spoken, understood = rng.sample(lines, 2)
    practice = [clozes[0], meaning(a), heard(spoken, "en", "استمع، ماذا سمعت؟"), orders[0]] + replies
    quiz = [meaning(b), meaning(c), clozes[1], heard(understood, "ar", "استمع واختر المعنى."), orders[1]]
    goals = next(rest for k, rest in block["rows"] if k == "goals").split("; ")
    scene = block["title"].rstrip("؟?")
    result = {"id": f"a1u{unit}l{number}", "title": block["title"], "steps": [
        {"type": "text", "title": "ماذا ستتعلم؟", "points": goals},
        {"type": "vocab", "title": "كلمات الدرس", "items": words},
        grammar,
        {"type": "dialogue", "title": f"محادثة: {scene}", "lines": lines},
        {"type": "practice", "title": "تدرّب", "questions": practice},
        {"type": "quiz", "title": "اختبار قصير", "questions": quiz},
        {"type": "summary", "title": "ملخص الدرس", "points": [
            "الكلمات: " + "، ".join(w["en"] for w in words), "القاعدة: " + g_title]},
    ]}
    d_meaning = meaning(d)
    return result, {"vocabulary": [meaning(w) for w in words], "grammar": clozes, "writing": orders,
                    "communication": replies, "listening": [heard(x, "ar", "استمع واختر المعنى.") for x in lines],
                    "extra": d_meaning}


def wordings(pattern):
    """Every sentence a pattern stands for: {a|b} is a choice, " / " separates whole sentences."""
    out = []
    for whole in pattern.split(" / "):
        forms = [""]
        for part in re.split(r"(\{[^}]*\})", whole.strip()):
            choices = part[1:-1].split("|") if part.startswith("{") else [part]
            forms = [f + c for f in forms for c in choices]
        out += [re.sub(r" +", " ", f).replace(" ,", ",").strip() for f in forms]
    return list(dict.fromkeys(out))


def translations():
    """content_src/a1/translations.txt as {unit: [text, …]}."""
    units, unit = {}, None
    for line in (SRC / "translations.txt").read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        if line.startswith("@unit"):
            unit = int(line.split()[1])
            units[unit] = []
        elif line.startswith("="):
            units[unit].append({"title": line[1:].strip(), "rows": []})
        else:
            arabic, english = (part.strip() for part in line.split("|", 1))
            accept = wordings(english)
            units[unit][-1]["rows"].append({"ar": arabic, "model": accept[0], "accept": accept})
    assert all(len(texts) == 2 and all(4 <= len(t["rows"]) <= 6 for t in texts) for texts in units.values()), \
        "each unit needs two texts of 4 to 6 lines"
    return units


def translation_writing(units):
    """Every unit's writing step is translation from Arabic, unit 1 included."""
    texts = translations()
    for unit in units:
        for les in unit["lessons"]:
            les["steps"] = [{"type": "writing", "title": "ترجم",
                             "ar": "ترجم كل سطر إلى الإنجليزية، ثم اضغط «تحقق».", "texts": texts[unit["id"]]}
                            if step["type"] == "writing" else step for step in les["steps"]]


def review(rng, unit, block, banks, glossary):
    for item in next(rest for k, rest in block["rows"] if k == "gl").split("; "):
        word, _, meaning = item.partition("=")
        glossary[word.strip().lower()] = meaning.strip()
    writing = {"type": "writing"}  # filled by translation_writing
    test = []
    for bank in banks:  # two questions from each lesson of the unit, not the ones just asked
        test += [bank["extra"], rng.choice(bank["grammar"])]
    test += [rng.choice(banks[0]["listening"]), rng.choice(banks[1]["communication"]),
             rng.choice(banks[2]["writing"])]
    result = {"id": f"a1u{unit}l4", "title": "قصة ومراجعة الوحدة", "steps": [
        {"type": "story", "title": "",
         "intro": "اضغط أي كلمة لتعرف معناها، واضغط السماعة لتسمع الجملة.",
         "sentences": [], "questions": []},
        writing,
        {"type": "quiz", "title": "اختبار الوحدة", "questions": test},
        {"type": "summary", "title": "ملخص الوحدة", "points": [
            "أنهيت دروس الوحدة", "قرأت جزءاً من قصة عمر", "ترجمت نصين إلى الإنجليزية"]},
    ]}
    return result


def story_of_unit_one(unit):
    story = next(s for les in unit["lessons"] for s in les["steps"] if s["type"] == "story")
    return {"passage": [s["en"] for s in story["sentences"]], "questions": story["questions"]}


def normal(text):
    return re.sub(r"[^a-z' ]", "", text.lower()).strip()


def exam_bank(units):
    """The questions from exam.txt. Three of each kind per unit give three different exam forms."""
    rng = random.Random(100)
    taught = {normal(n[k]) for n in nodes(units) for k in ("en", "show", "answer")
              if isinstance(n.get(k), str)}
    bank = {k: [] for k in ("vocabulary", "grammar", "listening", "communication", "writing")}
    text = (SRC / "exam.txt").read_text(encoding="utf-8")
    repeated = []
    blocks = re.split(r"^= (\d+)\n", text, flags=re.M)[1:]
    assert [int(n) for n in blocks[::2]] == list(range(1, len(units) + 1)), "a unit has no exam block"
    for number, body in zip(map(int, blocks[::2]), blocks[1::2]):
        found = {k: [] for k in "vcrlo"}
        for line in body.splitlines():
            if line:
                key, rest = line.split(" ", 1)
                key, _, at = key.partition("@")
                found[key].append((rest.split("|"), int(at) if at else None))
        assert all(len(found[k]) >= n for k, n in zip("vcrlo", (3, 3, 3, 3, 2))), f"unit {number} is incomplete"

        def add(kind, question, sentence, lesson=None):
            if normal(sentence) in taught:
                repeated.append(sentence)
            extra = {"lesson": f"a1u{number}l{lesson}"} if lesson else {}
            bank[kind].append({"unit": number, **extra, **question})

        for key, kind, prompt in (("v", "vocabulary", "اختر الكلمة المناسبة"), ("c", "grammar", "أكمل الجملة")):
            for i, ((show, right, w1, w2, why), at) in enumerate(found[key], 1):
                add(kind, choice(rng, prompt, right, [w1, w2], why, show), show, at or i)
        for (said, right, w1, w2, why), _ in found["r"]:
            add("communication", choice(rng, "اختر الرد المناسب", right, [w1, w2], why, said), said)
        for i, ((en, ar, w1, w2), _) in enumerate(found["l"], 1):
            heard = clip(f"e{number}l{i}", en, ar, "male" if (number + i) % 2 else "female")
            why = f"سمعت: \u2066{en}\u2069 ومعناها: {ar}"
            add("listening", choice(rng, "استمع واختر المعنى.", ar, [w1, w2], why, heard=heard), en)
        for parts, _ in found["o"]:
            add("writing", {**order(parts), "why": f"معنى الجملة: {parts[0]}"}, parts[1])
    assert not repeated, f"already in a lesson: {repeated}"
    return bank


def grammar_topics(units):
    """The map of grammar topics from topics.txt, with each topic's own assessment."""
    rng = random.Random(200)
    lessons = [les for u in units for les in u["lessons"]]
    with_grammar = {les["id"] for les in lessons if any(s["type"] == "grammar" for s in les["steps"])}
    taught = {normal(n[k]) for n in nodes(units) for k in ("en", "show", "answer") if isinstance(n.get(k), str)}
    topics, repeated, phrases = [], [], set()
    for line in (SRC / "topics.txt").read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        key, rest = line.split(" ", 1)
        if key == "N":  # lessons of useful phrases, which belong to no rule
            phrases = set(rest.split())
        elif key == "T":
            tid, title, goal, needs = rest.split("|")
            topics.append({"id": tid, "title": title, "level": "A1", "goal": goal, "needs": needs.split(), "parts": []})
        elif key == "can":
            topics[-1]["canDo"] = rest.split("; ")
        elif key == "P":
            title, ids = rest.split("|")
            assert set(ids.split()) <= with_grammar, f"no grammar lesson: {ids}"
            topics[-1]["parts"].append({"title": title, "lessons": ids.split(), "questions": []})
        else:
            f = rest.split("|")
            if key == "o":
                q, sentence = {**order(f), "why": f"معنى الجملة: {f[0]}"}, f[1]
            elif key == "s":
                q, sentence = choice(rng, "أي جملة صحيحة؟", f[0], f[1:3], f[3]), f[0]
            else:
                prompt = {"c": "أكمل الجملة", "x": "صحّح الخطأ", "r": "اختر الرد المناسب"}[key]
                q, sentence = choice(rng, prompt, f[1], f[2:4], f[4], f[0]), f[0]
            if normal(sentence) in taught:
                repeated.append(sentence)
            topics[-1]["parts"][-1]["questions"].append(q)
    assert not repeated, f"already in a lesson: {repeated}"
    ids = [t["id"] for t in topics]
    for topic in topics:
        assert set(topic["needs"]) <= set(ids), topic["id"]
        assert all(len(p["questions"]) == 4 for p in topic["parts"]), f"{topic['id']}: four questions a part"
    covered = {i for t in topics for p in t["parts"] for i in p["lessons"]}
    assert covered == with_grammar - phrases, f"grammar lessons outside every topic: {with_grammar - covered}"
    return topics


def add_extra_lessons(unit, first_number, after):
    """Lessons added later, from uNN_extra.txt. They take new numbers so no saved lesson changes its id."""
    number = unit["id"]
    _, blocks = parse(SRC / f"u{number:02}_extra.txt")
    extra = [lesson(random.Random(100 + 10 * number + i), number, n, block)[0]
             for i, (n, block) in enumerate(zip(first_number, blocks, strict=True))]
    lessons = [les for les in unit["lessons"] if les["id"] not in {x["id"] for x in extra}]
    for new, previous in zip(extra, after, strict=True):
        at = next(i for i, les in enumerate(lessons) if les["id"] == previous) + 1
        lessons.insert(at, new)
    unit["lessons"] = lessons


def write_stories(units, glossary):
    """Puts each unit's story, from stories.txt, into its review lesson."""
    rng, stories = random.Random(400), {}
    for line in (SRC / "stories.txt").read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        key, rest = line.split(" ", 1)
        if key == "=":
            number, title = rest.split("|")
            story = stories[int(number)] = {"title": title, "sentences": [], "questions": []}
        elif key == "gl":
            for item in rest.split("; "):
                word, _, meaning = item.partition("=")
                glossary.setdefault(word.strip().lower(), meaning.strip())
        elif key == "q":
            question, options, right, at = rest.split("|")
            options = options.split(";")
            heard = story["sentences"][int(at) - 1]["en"]
            story["questions"].append(choice(rng, question, options[int(right)],
                                             [o for n, o in enumerate(options) if n != int(right)],
                                             f"من القصة: \u2066{heard}\u2069"))
        else:
            voice_ = "male" if key == "t!" else "female"
            story["sentences"].append(clip(f"st{number}s{len(story['sentences']) + 1}", *rest.split("|"), voice_))
    for block in (SRC / "words.txt").read_text(encoding="utf-8").splitlines():
        if block.count("|") == 4:
            word, ar = block.split("|")[:2]
            glossary.setdefault(word.lower(), ar)
    missing = set()
    for unit in units:
        story = stories[unit["id"]]
        step = next(s for les in unit["lessons"] for s in les["steps"] if s["type"] == "story")
        words = {w.lower() for s in story["sentences"] for w in re.findall(r"[A-Za-z']+", s["en"])}
        own = step.get("glossary", {})
        missing |= words - glossary.keys() - own.keys()
        step.update(title=f"قصة: {story['title']}", sentences=story["sentences"], questions=story["questions"],
                    glossary={w: own.get(w) or glossary[w] for w in sorted(words) if w in own or w in glossary})
    assert not missing, f"add meanings for: {sorted(missing)}"


def extend_unit_tests(units):
    """The unit test also asks one word from each of the unit's word lessons."""
    rng = random.Random(500)
    for unit in units:
        test = [s for s in unit["lessons"][-1]["steps"] if s["type"] == "quiz"][-1]
        test["questions"] = [q for q in test["questions"] if not q.get("added")]
        for les in unit["lessons"]:
            if int(les["id"].split("l")[-1]) < 20:
                continue
            words = next(s["items"] for s in les["steps"] if s["type"] == "vocab")
            word, *others = rng.sample(words, 3)
            q = choice(rng, f"ما معنى {word['en']}؟", word["ar"], [w["ar"] for w in others],
                       f"{word['en']} تعني «{word['ar']}»")
            test["questions"].append({**q, "added": True})


def word_talks():
    talks = []
    for block in (SRC / "word_talks.txt").read_text(encoding="utf-8").split("\n= ")[1:]:
        head, *lines = block.strip().splitlines()
        names = head.split("|")
        talks.append([(names[i % 2], "male" if i % 2 == 0 else "female", *line.split("|"))
                      for i, line in enumerate(lines)])
    return talks


def word_lessons(units):
    """Short lessons of new words at the end of each unit, before its review, from words.txt."""
    taught = {w["en"].lower() for u in units for les in u["lessons"] if int(les["id"].split("l")[-1]) < 20
              for s in les["steps"] if s["type"] == "vocab" for w in s["items"]}
    added, talks = {}, iter(word_talks())
    for block in (SRC / "words.txt").read_text(encoding="utf-8").split("\n= ")[1:]:
        head, *lines = block.strip().splitlines()
        number, title = head.split("|")
        unit = added.setdefault(int(number), [])
        n = 20 + len(unit)
        prefix, rng = f"u{number}l{n}", random.Random(1000 * int(number) + n)
        words = []
        for i, line in enumerate(lines, 1):
            w, ar, pos, example, exar = line.split("|")
            assert w.lower() not in taught, f"word taught twice: {w}"
            taught.add(w.lower())
            words.append(clip(f"{prefix}w{i}", w, ar, pos=pos, example=clip(f"{prefix}x{i}", example, exar)))
        assert len({w["ar"] for w in words}) == len(words) == 8, f"eight different meanings: {title}"

        def meaning(word):
            others = [w["ar"] for w in words if w is not word]
            return choice(rng, f"ما معنى {word['en']}؟", word["ar"], rng.sample(others, 2),
                          f"{word['en']} تعني «{word['ar']}»")

        def reverse(word):
            others = [w["en"] for w in words if w is not word]
            return choice(rng, f"كيف تقول «{word['ar']}»؟", word["en"], rng.sample(others, 2),
                          f"«{word['ar']}» هي \u2066{word['en']}\u2069")

        def heard(word):
            line = word["example"]
            others = [w["example"]["ar"] for w in words if w is not word]
            return choice(rng, "استمع واختر المعنى.", line["ar"], rng.sample(others, 2),
                          f"سمعت: \u2066{line['en']}\u2069", heard=line)

        lines_ = [clip(f"{prefix}d{i}", en, ar_, who, speaker=name)
                  for i, (name, who, en, ar_) in enumerate(next(talks), 1)]

        def understood(line):
            others = [x["ar"] for x in lines_ if x is not line]
            return choice(rng, "استمع واختر المعنى.", line["ar"], rng.sample(others, 2),
                          f"سمعت: \u2066{line['en']}\u2069", heard=line)

        first, second = rng.sample(lines_, 2)
        mixed = rng.sample(words, 8)
        practice = [meaning(w) for w in mixed[:4]] + [reverse(w) for w in mixed[4:]] + [understood(first)]
        quiz = [heard(w) for w in mixed[:4]] + [reverse(w) for w in mixed[:2]] + [meaning(w) for w in mixed[4:6]] + [understood(second)]
        unit.append({"id": f"a1u{number}l{n}", "title": title, "steps": [
            {"type": "text", "title": "ماذا ستتعلم؟", "points": ["ثماني كلمات جديدة مع مثال لكل كلمة"]},
            {"type": "vocab", "title": "كلمات الدرس", "items": words},
            {"type": "dialogue", "title": f"محادثة: {title.removeprefix('كلمات: ')}", "lines": lines_},
            {"type": "practice", "title": "تدرّب", "questions": practice},
            {"type": "quiz", "title": "اختبار قصير", "questions": quiz},
            {"type": "summary", "title": "ملخص الدرس", "points": ["الكلمات: " + "، ".join(w["en"] for w in words)]},
        ]})
    assert next(talks, None) is None, "a talk without a word lesson"
    for unit in units:
        new = added[unit["id"]]
        lessons = [les for les in unit["lessons"] if les["id"] not in {x["id"] for x in new}]
        unit["lessons"] = lessons[:-1] + new + lessons[-1:]


def place_rules_first(units, topics):
    """A lesson teaches its rule before the words and talk that use it, and the first lesson of a
    rule that runs over several lessons opens with all of it, so no form comes as a surprise."""
    intros = []
    for line in (SRC / "intros.txt").read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        key, rest = line.split(" ", 1)
        if key == "I":
            topic, idea = rest.split("|")
            intros.append({"topic": topic, "text": idea, "rows": []})
        elif key == "later":
            intros[-1]["later"] = rest
        else:
            subject, form, example, ar = rest.split("|")
            intros[-1]["rows"].append({"subject": subject, "form": form, "example": example, "ar": ar})
    long = {t["id"]: t for t in topics if len(t["parts"]) > 1}
    assert {i["topic"] for i in intros} == set(long), "every rule of several parts needs one introduction"
    lessons = [les for u in units for les in u["lessons"]]
    openers = {}
    for intro in intros:
        topic = long[intro["topic"]]
        teaching = {i for p in topic["parts"] for i in p["lessons"]}
        first = next(les["id"] for les in lessons if les["id"] in teaching)
        openers.setdefault(first, []).append({**intro, "title": topic["title"]})
    for lesson in lessons:
        steps = [s for s in lesson["steps"] if s["type"] != "rule_intro"]
        grammar = [s for s in steps if s["type"] == "grammar"]
        if not grammar:
            continue
        rest = [s for s in steps if s["type"] != "grammar"]
        opening = []
        if lesson["id"] in openers:
            opening = [{"type": "rule_intro", "title": "القاعدة قبل ما تبدأ", "rules": openers[lesson["id"]]}]
        lesson["steps"] = rest[:1] + opening + grammar + rest[1:]


def listening_tasks(units):
    """A longer conversation for each unit, with what was understood from it."""
    rng = random.Random(300)
    tasks = []
    for line in (SRC / "listening.txt").read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        key, rest = line.split(" ", 1)
        fields = rest.split("|")
        if key == "=":
            tasks.append({"unit": int(fields[0]), "title": fields[1], "lines": [], "questions": []})
        elif key == "d":
            task = tasks[-1]
            name, v, en, ar = fields
            audio = f"ls{task['unit']}_{len(task['lines']) + 1}"
            task["lines"].append(clip(audio, en, ar, voice(v), speaker=name))
        else:
            question, right, w1, w2, at = fields
            heard = tasks[-1]["lines"][int(at) - 1]["en"]
            tasks[-1]["questions"].append(choice(rng, question, right, [w1, w2], f"سمعت: \u2066{heard}\u2069"))
    assert [t["unit"] for t in tasks] == [u["id"] for u in units], "one conversation a unit, in order"
    return tasks


def main():
    data = json.loads(JSON.read_text(encoding="utf-8"))
    first = data["units"][0]
    add_extra_lessons(first, [6, 7, 8], ["a1u1l2", "a1u1l4", "a1u1l7"])
    rng = random.Random(1)
    exam = {}

    glossary = {"sara": "سارة (اسم)"}
    for les in first["lessons"]:
        for step in les["steps"]:
            glossary.update(step.get("glossary", {}))
    units = [first]
    for path in sorted(SRC.glob("u??.txt")):
        number = int(path.stem[1:])
        rng = random.Random(number)
        title, blocks = parse(path)
        lessons, banks = [], []
        for i, block in enumerate(blocks[:-1], 1):
            les, bank = lesson(rng, number, i, block)
            lessons.append(les)
            banks.append(bank)
        last = review(rng, number, blocks[-1], banks, glossary)
        lessons.append(last)
        units.append({"id": number, "title": title, "lessons": lessons})

    write_stories(units, glossary)
    bank = exam_bank(units)
    exam.update(bank)
    exam["writingTask"] = {
        "type": "writing", "title": "الكتابة الحرة",
        "ar": "اكتب خمس جمل على الأقل: عرّف بنفسك، وعائلتك، ويومك، وما تحب.",
        "starters": ["My name is …", "I have …", "Every day I …", "I like …"], "minSentences": 5,
        "model": "My name is Omar. I am from Jeddah. I have one sister. Every day I study English. I like football.",
        "checks": ["عرّفت بنفسي", "ذكرت عائلتي أو يومي", "استخدمت أفعالاً مناسبة", "راجعت الحروف الكبيرة والنقاط"]}
    speaking = ["Hello! My name is Omar. Nice to meet you.", "I usually wake up at six.",
                "Excuse me, how much is this jacket?"]
    exam["speaking"] = [clip(f"exam_sp{i}", en, "") for i, en in enumerate(speaking, 1)]
    add_extra_lessons(units[1], [5, 6, 7], ["a1u2l3", "a1u2l5", "a1u2l6"])
    five = next(u for u in units if u["id"] == 5)
    add_extra_lessons(five, [5, 6], ["a1u5l2", "a1u5l5"])
    word_lessons(units)
    extend_unit_tests(units)
    exam["reading"] = [{"unit": u["id"], **story_of_unit_one(u)} for u in units]
    translation_writing(units)
    data["units"], data["exam"] = units, exam
    data["topics"] = grammar_topics(units)
    place_rules_first(units, data["topics"])
    data["listening"] = listening_tasks(units)
    assign_voices(data)
    explain(data)
    accept_other_orders(data)
    JSON.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
    print(len(units), "units,", sum(len(u["lessons"]) for u in units), "lessons,",
          sum(len(v) for v in bank.values()), "exam questions")


if __name__ == "__main__":
    main()
