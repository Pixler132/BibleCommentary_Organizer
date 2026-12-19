"""Turn commentary text into sentences to speak, each tied to its place in the original text.

sentences(body, commentary) gives (start, end, spoken): body[start:end] is what the app highlights,
and spoken is what the voice reads. Text that is not read at all is left out.
"""
import re
import unicodedata

#: Raise this when the rules change. It is stored with each chapter, so it stays clear which rules made
#: it. Finished chapters are NOT redone because of it: delete their files to have that happen.
VERSION = 1

#: The voice takes about 500 sounds at a time, so longer sentences are split at ; : or a comma.
MAX_CHARS = 340

BOOKS = {
    "Genesis": "Gen Ge", "Exodus": "Exod Exo Ex", "Leviticus": "Lev Le", "Numbers": "Num Numb Nu",
    "Deuteronomy": "Deut Deu De", "Joshua": "Josh Jos", "Judges": "Judg Jdg", "Ruth": "Rut Rth Ru",
    "Samuel": "Sam Sa", "Kings": "Kgs Ki", "Chronicles": "Chron Chr Ch", "Ezra": "Ezr",
    "Nehemiah": "Neh Ne", "Esther": "Esth Est Es", "Job": "Job", "Psalm": "Ps Psa Psal",
    "Proverbs": "Prov Pro Pr", "Ecclesiastes": "Eccl Eccles Ecc Ec",
    "Song of Solomon": "Cant Sol Son", "Isaiah": "Isa", "Jeremiah": "Jer", "Lamentations": "Lam La",
    "Ezekiel": "Ezek Eze", "Daniel": "Dan Da", "Hosea": "Hos Ho", "Joel": "Joe", "Amos": "Amo Am",
    "Obadiah": "Obad Oba", "Jonah": "Jon", "Micah": "Mic Mi", "Nahum": "Nah Na",
    "Habakkuk": "Hab", "Zephaniah": "Zeph Zep", "Haggai": "Hag", "Zechariah": "Zech Zec",
    "Malachi": "Mal", "Matthew": "Matt Mat Mt", "Mark": "Mar Mr Mk", "Luke": "Luk Lu Lk",
    "John": "Joh Jn", "Acts": "Act Ac", "Romans": "Rom Ro", "Corinthians": "Cor Co",
    "Galatians": "Gal Ga", "Ephesians": "Eph Ephes", "Philippians": "Phil Phi Php",
    "Colossians": "Col Colos", "Thessalonians": "Thess Thes Th", "Timothy": "Tim Ti",
    "Titus": "Tit", "Philemon": "Philem Phm", "Hebrews": "Heb", "James": "Jam Jas", "Peter": "Pet Pe",
    "Jude": "Jud", "Revelation": "Rev Re", "Maccabees": "Mac Macc",
}
SHORT = {short: name for name, shorts in BOOKS.items() for short in shorts.split()}
SHORT.update({name: name for name in BOOKS})
SHORT["Psalms"] = "Psalm"
ORDINAL = {"1": "First ", "2": "Second ", "3": "Third ", "": ""}

ROMAN = r"(?=[ivxlc]+\b)(?:c{0,3})(?:xc|xl|l?x{0,3})(?:ix|iv|v?i{0,3})"
VALUE = {"i": 1, "v": 5, "x": 10, "l": 50, "c": 100}

#: A full stop after one of these never ends a sentence.
ABBREVIATIONS = set("""
    v ver vv ch chap chaps c l p pp vol vols lib fol sect sec cap par art col tom ib ibid viz cf comp
    st dr mr mrs rev no ed edit vid ep epist hist antiq antiqu ant mss ms etc arab syr heb gr lat ges ew
    pal comm lit marg intro sc seq que qu aen od il sat nat onom rem fut inf plur prop pers fem masc accus
    perf acc hiph niph piel targ maimon misn gloss hilch hilchot jud apud
""".split()) | {short.lower() for short in SHORT if SHORT[short] != short}
ABBREVIATIONS -= {"no", "son", "am", "art", "par", "it", "ant", "col", "que", "re", "la", "na", "mal"}

WORDS = [  # (pattern, what is said)
    (r"&c\.?|\betc\.", "et cetera"),
    (r"\b[Ii]\. ?e\.", "that is"),
    (r"\b[Ee]\. ?g\.", "for example"),
    (r"\b[Vv]iz\.", "namely"),
    (r"\b[Cc]f\.", "compare"),
    (r"\b[Cc]omp\.", "compare"),
    (r"\bMSS\.?", "manuscripts"), (r"\bMS\.", "manuscript"),
    (r"\b[Ll]ib\. ?", "book "), (r"\b[Ff]ol\. ?", "folio "), (r"\b[Vv]ols?\. ?", "volume "),
    (r"\bpp\. ?", "pages "), (r"\bp\. ?(?=\d)", "page "), (r"\bl\. ?(?=\d)", "book "),
    (r"\b[Ss]ect?\. ?(?=\d|[ivxl]+\b)", "section "), (r"\b[Cc]ap\. ?", "chapter "),
    (r"\bMarg\.", "margin"), (r"\bSt\. ?(?=[A-Z])", "Saint "), (r"\bDr\. ?", "Doctor "),
    (r"&", " and "), (r"=", " equals "),
]
WORDS = [(re.compile(pattern), said) for pattern, said in WORDS]

_books = "|".join(sorted((re.escape(s) for s in SHORT), key=len, reverse=True))
#: 'Isa. liv. 1', '1 Cor. i. 2, 3', 'Job xxviii. 4', and also 'Gen 1:20', 'Ro 8:3-5', '1Pet 4:5'
BOOK_ROMAN = re.compile(rf"\b(?:([123]) ?)?({_books})\.? ({ROMAN})\b\.?(?:,? ?(?:v\. ?)?(\d+)((?:-\d+)?(?:, ?\d+\b(?! [A-Z]))*))?")
BOOK_COLON = re.compile(rf"\b(?:([123]) ?)?({_books})\.? ?(\d+):(\d+)((?:-\d+)?(?:, ?\d+\b(?!:))*)")
BOOK_PLAIN = re.compile(rf"\b([123]) ({_books})\.(?= )")
CHAPTER = re.compile(rf"\b[Cc]h(?:ap)?s?\. ({ROMAN}|\d+)\b\.?(?:,? ?(?:v(?:er)?\. ?)?(\d+)((?:-\d+)?(?:, ?\d+\b)*))?")
CHAPTER_C = re.compile(r"\bc\. ?(?=\d)")
VERSE = re.compile(r"\b(?:[Vv]{1,2}|[Vv]er)\. ?(\d+)((?:-\d+)?(?:, ?\d+\b(?! [A-Z]))*)")
LOOSE_ROMAN = re.compile(rf"(?<![\w.])({ROMAN})\. (\d+)((?:-\d+)?(?:, ?\d+\b)*)")
LEFT_ROMAN = re.compile(rf"\b(?=[ivxlc]{{2}})({ROMAN})\b(?:\.(?=\s*[a-z0-9,;:)-]))?")
LOOSE_COLON = re.compile(r"\b(\d+):(\d+)((?:-\d+)?)")
YEAR = re.compile(r"\b([abAB])\. ?([cdCD])\. ?(\d+)?")
HEADING = re.compile(r"(?<![\w.])([IVXL]+)\.(?=\s|$)")
NOTE_LINE = re.compile(r"\((?:[a-z]|[*+|]{1,3})\)+ ?")  # a footnote block starts with its marker
CAPS = re.compile(r"\b[A-Z]{2,}(?:['’-][A-Z]+)*\b")


def roman(text):
    values = [VALUE[ch] for ch in text.lower()]
    return sum(-v if v < after else v for v, after in zip(values, values[1:] + [0]))


def _verses(first, more):
    """('4', '-16') gives 'verses 4 to 16'."""
    many = "s" if more else ""
    return f"verse{many} {first}{(more or '').replace('-', ' to ')}"


def _place(number, first, more):
    number = number if number.isdigit() else str(roman(number))
    return number + (f", {_verses(first, more)}" if first else "")


def _book(match):
    which, book, chapter, first, more = match.groups()
    return f"{ORDINAL[which or '']}{SHORT[book]} {_place(chapter, first, more)}"


def _year(match):
    era = " ".join(match[1] + match[2]).upper()
    year = match[3]
    if not year:
        return era
    if len(year) == 4 and year[0] == "1" and year[1] != "0" and year[2] != "0":
        year = f"{year[:2]} {year[2:]}"
    return f"{year} {era}" if match[1] in "bB" else f"{era} {year}"


def _caps(match):
    """Capitals make the voice spell words out, so AND THE LORD becomes And The Lord."""
    word = match[0]
    if len(word) <= 5 and not set(word) - set("IVXL"):
        return str(roman(word))
    return word if len(word) < 2 else word.capitalize()


def spoken(text, commentary=""):
    """The words the voice reads for one piece of original text."""
    text = text.replace("\u00ad", "").replace("\u00a0", " ")
    text = text.replace("’", "'").replace("‘", "'").replace("“", '"').replace("”", '"')
    text = text.replace("æ", "ae").replace("Æ", "Ae").replace("œ", "oe").replace("Œ", "Oe").replace("ı", "i")
    text = re.sub(r"\[[A-Z][A-Z .,'&-]{2,}(?:, [^\]]*)?\]", " ", text)   # a source's name: [CALVIN]
    if commentary in ("john-gill", "barnes"):
        text = re.sub(r"\s?\((?:[a-z]|[*+|]{1,3})\)", "", text)          # a footnote marker: (p)
    text = re.sub(r"\(b\. c\. (\d+)\.\)", r"b. c. \1.", text)
    text = re.sub(r"[(\[](\d+)\.[)\]]", r"\1,", text)                     # (1.) and [1.]
    text = re.sub(r"[(\[]\s*(?=[)\]])|[\[\]{}]", "", text)               # Blessed [are] the meek
    text = BOOK_ROMAN.sub(_book, text)
    text = BOOK_COLON.sub(_book, text)
    text = BOOK_PLAIN.sub(lambda m: ORDINAL[m[1]] + SHORT[m[2]], text)
    text = YEAR.sub(_year, text)
    text = CHAPTER.sub(lambda m: "chapter " + _place(*m.groups()), text)
    text = VERSE.sub(lambda m: _verses(*m.groups()), text)
    text = LOOSE_ROMAN.sub(lambda m: _place(*m.groups()), text)
    text = CHAPTER_C.sub("chapter ", text)
    text = re.sub(r"\b(?:lxx|LXX)\b\.?", "Septuagint", text)
    text = LEFT_ROMAN.sub(lambda m: str(roman(m[1])), text)
    text = LOOSE_COLON.sub(lambda m: _place(*m.groups()), text)
    for pattern, said in WORDS:
        text = pattern.sub(said, text)
    text = HEADING.sub(lambda m: f"{roman(m[1])}.", text)
    text = CAPS.sub(_caps, text)
    # Letters of other alphabets go; accents on Latin ones are dropped: ĥ becomes h.
    text = unicodedata.normalize("NFKD", text)
    text = "".join(ch if ord(ch) < 128 or ch in "—–" else "" if unicodedata.combining(ch) else " " for ch in text)
    text = re.sub(r"\.(?:[ .]*\.)+|,\.{2,}", ", ", text)                 # . . . and ,....
    text = re.sub(r"--+|\s-\s", " — ", text)
    text = re.sub(r"[\\/_*|<>~^#@`+]", " ", text)
    text = re.sub(r"^(\d+) (?=[A-Z])", r"\1, ", text.strip())            # a verse number: 3 And she went
    text = re.sub(r"\(\s*[,;.]?\s*\)", " ", text)
    text = re.sub(r"\s+([,;:.!?)])", r"\1", text)
    text = re.sub(r"([,;:])(?:\s*[,;:])+", r"\1", text)
    text = re.sub(r"[\s\x00-\x1f]+", " ", text).strip(" ,;:—–-")
    return text if re.search(r"[A-Za-z0-9]", text) else ""


#: What comes before a verse number: 'v. ', 'Isa. liv. ', 'v. 4, '
REFERENCE_BEFORE = re.compile(rf"(?:\b(?:[Vv]{{1,2}}|[Vv]er|{ROMAN})\.|\b\d+,)\s*$")
END = re.compile(r"[.!?]+[\"'”’)\]]*(?=\s+[\"'“‘(\[]*[A-Z0-9]|\s*$)")


def _ends_sentence(line, match):
    """Is this full stop the end of a sentence, or part of 'Isa. liv. 1', 'II. The' or 'St. Paul'?"""
    if line[match.start()] != "." or match.end() == len(line):
        return True
    word = re.search(r"[\w&]*$", line[:match.start()])[0]
    before = line[:match.start() - len(word)]
    after = line[match.end():].lstrip()
    if word == "c" and before.endswith("&") or word in ("&c", "etc"):
        return after[:1].isupper()
    if word.lower() in ABBREVIATIONS or word in SHORT and re.match(rf"\d|{ROMAN}\b", after):
        return False
    if re.fullmatch(r"[IVXL]+|[A-Z]|[a-z]", word):
        return False
    if word and re.fullmatch(ROMAN, word):
        return after[:1].isupper()
    if word.isdigit():  # '1. There is then' numbers a point; 'ver. 4. There is' ends a sentence
        if REFERENCE_BEFORE.search(before):
            return True
        return bool(before.strip(" ([—")) and not re.search(r"(?:[,;:.!?—]|--)[\"'”)]?\s*[(\[]?$", before)
    return True


def _split_long(line, start, end):
    while end - start > MAX_CHARS:
        piece = line[start:start + MAX_CHARS]
        for pattern in (r"[;:]\s", r"—|--|,\s", r"\s"):
            cuts = [m.end() for m in re.finditer(pattern, piece) if m.end() > MAX_CHARS // 4]
            if cuts:
                break
        cut = start + (cuts[-1] if cuts else MAX_CHARS)
        yield start, cut
        start = cut
    yield start, end


def spans(body, commentary=""):
    """(start, end) of every sentence in the original text, footnotes left out."""
    for found in re.finditer(r"[^\n]+", body):
        line = found[0]
        if commentary in ("john-gill", "barnes") and NOTE_LINE.match(line):
            continue
        start = 0
        ends = [m.end() for m in END.finditer(line) if _ends_sentence(line, m)]
        for end in ends + [len(line)]:
            for a, b in _split_long(line, start, end):
                while a < b and line[a].isspace():
                    a += 1
                while b > a and line[b - 1].isspace():
                    b -= 1
                if a < b:
                    yield found.start() + a, found.start() + b
            start = end


def sentences(body, commentary=""):
    for start, end in spans(body, commentary):
        said = spoken(body[start:end], commentary)
        if said:
            yield start, end, said
