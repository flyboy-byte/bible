# Turns openbible.info topic scores (CC BY) into shared/resources/daily/themes.tsv. Run from the repo root.
import collections, gzip, json, sys
THEMES = {"Faith":["faith","trust"],"Hope":["hope"],"Love":["love"],"Prayer":["prayer","how to pray","pray","praying","pray without ceasing"],"Forgiveness":["forgiveness"],
 "Peace":["peace"],"Fear not":["fear","anxiety"],"Strength":["strength","courage"],"Humility":["humility","pride"],
 "Patience":["patience","perseverance"],"Joy":["joy"],"Wisdom":["wisdom","guidance"],"Grace":["grace","mercy"],
 "Salvation":["salvation","new birth","eternal life"],"Repentance":["repentance"],"Obedience":["obedience"],
 "Holiness":["holiness","purity"],"Service":["service","serving others"],"Giving":["giving","money"],"Work":["work"],
 "Marriage":["marriage"],"Family":["family","children","parenting"],"Suffering":["suffering","trials"],"Comfort":["comfort","grief"],
 "Temptation":["temptation"],"Anger":["anger","enemies"],"The tongue":["the tongue","gossip"],"Contentment":["contentment"],
 "Gratitude":["gratitude","thankfulness"],"The Holy Spirit":["the holy spirit"],"The Word":["the word of god","truth"],
 "Friendship":["friendship","kindness"],"Rest":["rest","sabbath"],"The church":["the church","fellowship"],
 "Baptism":["baptism"],"His coming":["second coming","heaven"]}
OSIS = "Gen Exod Lev Num Deut Josh Judg Ruth 1Sam 2Sam 1Kgs 2Kgs 1Chr 2Chr Ezra Neh Esth Job Ps Prov Eccl Song Isa Jer Lam Ezek Dan Hos Joel Amos Obad Jonah Mic Nah Hab Zeph Hag Zech Mal Matt Mark Luke John Acts Rom 1Cor 2Cor Gal Eph Phil Col 1Thess 2Thess 1Tim 2Tim Titus Phlm Heb Jas 1Pet 2Pet 1John 2John 3John Jude Rev".split()
books = json.load(gzip.open("shared/resources/translations/kjv.json.gz","rt"))["books"]
topics = collections.defaultdict(list)
for line in open(sys.argv[1]).read().split("\n")[1:]:
    p = line.split("\t")
    if len(p) >= 3: topics[p[0]].append((p[1], int(p[2])))
out = []
for theme, names in THEMES.items():
    best = {}
    for name in names:
        for ref, score in topics.get(name, []):
            a, _, b = ref.partition("-")
            x, c, v = a.split("."); y, c2, v2 = (b or a).split(".")
            if x not in OSIS or (x, c) != (y, c2) or score < 1: continue
            bi, c, v, v2 = OSIS.index(x), int(c), int(v), int(v2)
            have = [n["n"] for n in books[bi]["chapters"][c-1]] if c <= len(books[bi]["chapters"]) else []
            if v in have and v2 in have: best[(bi, c-1, v, v2)] = max(score, best.get((bi, c-1, v, v2), 0))
    assert best, theme
    out += [f"{theme}\t{b}\t{c}\t{v}\t{e}\t{s}" for (b, c, v, e), s in sorted(best.items())]
# Widen each theme with the verses its own verses point to (openbible.info cross references, CC BY).
def place(ref):
    x, c, v = ref.split(".")
    return (OSIS.index(x), int(c)-1, int(v)) if x in OSIS else None
text = {(b, c, n["n"]): n["t"] for b, book in enumerate(books) for c, ch in enumerate(book["chapters"]) for n in ch}
def stands_alone(t):
    # A notification has no context: a whole sentence, not too long, not a genealogy or a threat.
    return (40 <= len(t) <= 260 and t[0].isupper() and t[-1] in ".!?" and not t.startswith(("And he said", "Then ", "And it came", "Now it came"))
            and not any(w in t for w in ("begat", "cubits", "slew", "smote", "whore", "harlot", "curse", "dung")))
links = collections.defaultdict(list)
for line in open(sys.argv[2]).read().split("\n")[1:]:
    p = line.split("\t")
    if len(p) < 3 or int(p[2]) < 30: continue
    a, b = place(p[0]), place(p[1].split("-")[0])
    if a and b: links[a].append((b, int(p[2])))
have = collections.defaultdict(set)
rows = [l.split("\t") for l in out]
for t, b, c, v, e, s in rows:
    have[t] |= {(int(b), int(c), n) for n in range(int(v), int(e)+1)}
for theme in THEMES:
    found = {}
    for seed in sorted(have[theme]):
        for to, votes in links.get(seed, []):
            if to not in have[theme] and to in text and stands_alone(text[to]): found[to] = max(votes, found.get(to, 0))
    best = sorted(found, key=lambda k: (-found[k], k))[:220]
    out += [f"{theme}\t{b}\t{c}\t{v}\t{v}\t0" for b, c, v in sorted(best)]
short = {(l.split("\t")[1], l.split("\t")[2], l.split("\t")[3]) for l in out if int(l.split("\t")[4]) - int(l.split("\t")[3]) < 3}
open("shared/resources/daily/themes.tsv","w").write("\n".join(out)+"\n")
short = {(l.split("\t")[1], l.split("\t")[2], l.split("\t")[3]) for l in out if int(l.split("\t")[4]) - int(l.split("\t")[3]) < 3}
print(len(out), "entries;", len(short), "different short verses;", len(THEMES), "themes")
