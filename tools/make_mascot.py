"""Builds the buddy's mood animations (assets/mascot/*.json) from a single Lottie character.

  python tools/make_mascot.py Breathe.json app/src/main/assets/mascot
The source is a stack of three rounded blobs with a face. This recolours it to Tempo's palette,
removes its caption, and derives one looping animation per mood (new faces, speed, bounce and a
few sparkles), so the app can switch moods without needing more artwork.
"""
import json, sys, copy, os

SRC, OUT = sys.argv[1], sys.argv[2]
GREEN = [0.31, 0.682, 0.361]   # 0xff4fae5c, the app's green
INK = [0.106, 0.122, 0.102]    # 0xff1b1f1a
EASE = {"o": {"x": 0.45, "y": 0}, "i": {"x": 0.55, "y": 1}}

def kf(frames):
    out = []
    for t, v in frames[:-1]:
        out.append({"o": EASE["o"], "i": EASE["i"], "s": v if isinstance(v, list) else [v], "t": t})
    t, v = frames[-1]
    out.append({"s": v if isinstance(v, list) else [v], "t": t})
    return {"a": 1, "k": out}

def static(v):
    return {"a": 0, "k": v}

def recolour(o):
    if isinstance(o, dict):
        if o.get("ty") == "fl": o["c"] = {"a": 0, "k": GREEN}
        if o.get("ty") == "st": o["c"] = {"a": 0, "k": INK}
        for v in o.values(): recolour(v)
    elif isinstance(o, list):
        for v in o: recolour(v)

def fix_times(o, old, new):
    if isinstance(o, dict):
        if o.get("t") == old and "s" in o: o["t"] = new
        for v in o.values(): fix_times(v, old, new)
    elif isinstance(o, list):
        for v in o: fix_times(v, old, new)

def path(v, i, o, closed=False):
    return {"ty": "sh", "nm": "p", "d": 1, "ks": {"a": 0, "k": {"c": closed, "i": i, "o": o, "v": v}}}

def stroke(w, color=INK):
    return {"ty": "st", "nm": "s", "lc": 2, "lj": 2, "ml": 4, "o": static(100), "w": static(w), "c": static(color)}

def fill(color):
    return {"ty": "fl", "nm": "f", "r": 1, "o": static(100), "c": static(color)}

def tr(a=(0, 0), p=None, s=(100, 100), r=0, o=100):
    p = a if p is None else p
    return {"ty": "tr", "a": static(list(a)), "p": static(list(p)) if not isinstance(p, dict) else p,
            "s": static(list(s)) if not isinstance(s, dict) else s, "sk": static(0), "r": static(r) if not isinstance(r, dict) else r,
            "sa": static(0), "o": static(o) if not isinstance(o, dict) else o}

def group(items, name="g"):
    return {"ty": "gr", "nm": name, "it": items}

def blink(center, at):
    s = kf([(0, [100, 100]), (at, [100, 100]), (at + 3, [100, 8]), (at + 7, [100, 100]), (120, [100, 100])])
    return tr(center, center, s)

# ---- face parts (coordinates are in the face layer's own space, about 330 x 100) ----
def eyes(style, blink_at):
    L, R = (93, 28), (250, 28)
    if style == "closed":
        arc = lambda cx: path([[cx + 49, 11], [cx, 46], [cx - 49, 11]],
                              [[0, 0], [27.06, 0], [0, 19.33]], [[0, 19.33], [-27.06, 0], [0, 0]])
    elif style == "happy":
        arc = lambda cx: path([[cx + 49, 46], [cx, 11], [cx - 49, 46]],
                              [[0, 0], [27.06, 0], [0, -19.33]], [[0, -19.33], [-27.06, 0], [0, 0]])
    else:  # open dots
        arc = lambda cx: path([[cx, 14], [cx, 36]], [[0, 0], [0, 0]], [[0, 0], [0, 0]])
    out = []
    for c in (L, R):
        t = blink(c, blink_at) if style == "dot" else tr(c, c)
        out.append(group([arc(c[0]), stroke(30 if style == "dot" else 21), t], "eye"))
    return out

def smile(trim_anim=True):
    items = [path([[10, 71], [318, 71]], [[0, 0], [-116, 98]], [[57, 42], [0, 0]]), stroke(20)]
    if trim_anim:
        items.append({"ty": "tm", "nm": "t", "m": 1, "o": static(0),
                      "e": kf([(0, 100), (60, 78), (120, 100)]), "s": kf([(0, 0), (60, 39), (120, 0)])})
    items.append(tr())
    return group(items, "mouth")

def flat():
    return group([path([[104, 84], [224, 84]], [[0, 0], [-40, 14]], [[40, 14], [0, 0]]), stroke(18), tr()], "mouth")

def open_mouth(depth=170, talk=False):
    def shape(d):
        h = (d - 80) * .7
        return {"c": True, "v": [[60, 80], [165, d], [270, 80]],
                "i": [[0, 0], [-62, 0], [0, h]], "o": [[0, h], [62, 0], [0, 0]]}
    if talk:
        ks = {"a": 1, "k": [
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(185)], "t": 0},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(108)], "t": 8},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(172)], "t": 16},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(104)], "t": 26},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(178)], "t": 36},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(108)], "t": 46},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(172)], "t": 58},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(106)], "t": 70},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(172)], "t": 82},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(108)], "t": 94},
            {"o": EASE["o"], "i": EASE["i"], "s": [shape(172)], "t": 106},
            {"s": [shape(185)], "t": 120}]}
        p = {"ty": "sh", "nm": "p", "d": 1, "ks": ks}
    else:
        p = {"ty": "sh", "nm": "p", "d": 1, "ks": static(shape(depth))}
    return group([p, fill(INK), stroke(16), tr()], "mouth")

# ---- decorations ----
def star(cx, cy, size, color, start, length=40):
    s = kf([(0, [0, 0]), (start, [0, 0]), (start + length * .4, [100, 100]), (start + length, [0, 0]), (120, [0, 0])])
    spin = kf([(0, 0), (120, 120)])
    return group([{"ty": "sr", "nm": "star", "sy": 1, "pt": static(4), "p": static([0, 0]), "r": static(0),
                   "or": static(size), "os": static(0), "ir": static(size * .28), "is": static(0)},
                  fill(color), tr((0, 0), (cx, cy), s, spin)], "star")

def zed(cx, cy, start):
    pos = kf([(0, [cx, cy]), (start, [cx, cy]), (start + 55, [cx + 40, cy - 70]), (120, [cx + 40, cy - 70])])
    op = kf([(0, 0), (start, 0), (start + 10, 100), (start + 45, 100), (start + 55, 0), (120, 0)])
    sc = kf([(0, [70, 70]), (start, [70, 70]), (start + 55, [110, 110]), (120, [110, 110])])
    return group([path([[-18, -20], [18, -20], [-18, 20], [18, 20]], [[0, 0]] * 4, [[0, 0]] * 4), stroke(9, [0.44, 0.46, 0.42]),
                  {"ty": "tr", "a": static([0, 0]), "p": pos, "s": sc, "sk": static(0), "r": static(0), "sa": static(0), "o": op}], "z")

def deco_layer(ind, items, parent):
    return {"ty": 4, "nm": "deco", "ind": ind, "ip": 0, "op": 120, "st": 0, "sr": 1, "ao": 0, "bm": 0, "ddd": 0, "parent": parent,
            "ks": {"a": static([0, 0]), "p": static([0, 0]), "s": static([100, 100]), "r": static(0), "sk": static(0), "sa": static(0), "o": static(100)},
            "shapes": items}

# ---- build ----
base = json.load(open(SRC))
recolour(base)
base["assets"] = []
layers = [l for l in base["layers"] if l["ty"] == 4]   # drops the 'Breathe in/out' caption precomps
for l in layers: fix_times(l, 125, 120)
by = {l["ind"]: l for l in layers}
FACE, TOP, BOTTOM, MID = by[3], by[4], by[5], by[6]

def scale_amp(layer, k):
    p = layer["ks"]["p"]
    if p["a"] != 1 or k == 1: return
    rest = p["k"][0]["s"]
    for e in p["k"]:
        e["s"] = [e["s"][0], rest[1] + (e["s"][1] - rest[1]) * k]

def root_layer(frames_y, sway, squash):
    y = kf([(t, [250, 575 + v]) for t, v in frames_y])
    rot = kf([(0, 0), (30, sway), (60, 0), (90, -sway), (120, 0)]) if sway else static(0)
    sc = kf([(t, [100 + (sq), 100 - (sq)]) for t, sq in squash]) if squash else static([100, 100])
    return {"ty": 3, "nm": "root", "ind": 10, "ip": 0, "op": 120, "st": 0, "sr": 1, "ao": 0, "bm": 0, "ddd": 0,
            "ks": {"a": static([250, 575]), "p": y, "s": sc, "r": rot, "sk": static(0), "sa": static(0), "o": static(100)}}

def build(name, fr, amp, eye, mouth, y=None, sway=0, squash=None, deco=None, blink_at=70):
    d = copy.deepcopy(base)
    d["fr"], d["op"], d["w"], d["h"] = fr, 120, 500, 600
    ls = [copy.deepcopy(l) for l in (FACE, TOP, MID, BOTTOM)]
    for l in ls: scale_amp(l, amp)
    face = ls[0]
    face["shapes"] = eyes(eye, blink_at) + [mouth]
    y = y or [(0, 0), (120, 0)]
    root = root_layer(y, sway, squash)
    for l in ls: l["parent"] = 10
    extra = []
    if deco: extra.append(deco_layer(11, deco, 10))
    d["layers"] = [face] + extra + ls[1:] + [root]
    json.dump(d, open(os.path.join(OUT, name + ".json"), "w"), separators=(",", ":"))

os.makedirs(OUT, exist_ok=True)
hop = lambda h, n: [(i * (120 // (2 * n)), -h if i % 2 else 0) for i in range(2 * n + 1)]
YELLOW, PINK, BLUE = [0.957, 0.761, 0.239], [0.914, 0.31, 0.604], [0.227, 0.557, 0.902]
build("wave", 30, 1.0, "dot", smile(), sway=2.5)
build("happy", 36, 0.85, "dot", open_mouth(165), y=hop(26, 2), sway=3, squash=[(i * 30, 3 if i % 2 == 0 else -2) for i in range(5)])
build("cheer", 36, 0.8, "happy", open_mouth(185), y=hop(70, 3), sway=4,
      squash=[(i * 20, 4 if i % 2 == 0 else -4) for i in range(7)],
      deco=[star(70, 170, 26, PINK, 0), star(430, 140, 30, YELLOW, 20), star(440, 300, 22, BLUE, 40),
            star(60, 320, 24, YELLOW, 60), star(380, 60, 22, PINK, 80), star(130, 60, 20, BLUE, 100)])
build("proud", 30, 0.85, "closed", smile(False), y=hop(18, 1), sway=2,
      deco=[star(75, 160, 30, YELLOW, 0, 50), star(430, 130, 34, YELLOW, 35, 50), star(440, 290, 24, YELLOW, 70, 50)])
build("sleepy", 15, 0.7, "closed", flat(), sway=3,
      deco=[zed(380, 150, 0), zed(380, 150, 60)])
build("talk", 30, 0.75, "dot", open_mouth(talk=True), y=hop(10, 2), sway=2)
print("done", os.listdir(OUT))
