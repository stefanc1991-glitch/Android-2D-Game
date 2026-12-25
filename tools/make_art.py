#!/usr/bin/env python3
"""Draws the game's pixel art into app/src/main/res/drawable-nodpi.

The style follows RPG Maker 2000: 16x16 tiles, small characters with big heads
and few colours. Needs Pillow. You can also skip this script and edit the PNG
files in any pixel editor, as long as the pictures stay where they are.
"""
import math
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable-nodpi"
CLEAR = (0, 0, 0, 0)


def rgb(text):
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def sheet(width, height):
    return Image.new("RGBA", (width, height), CLEAR)


def paint(rows, palette):
    """Turns rows of letters into a picture, one letter per pixel."""
    img = sheet(max(map(len, rows)), len(rows))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".":
                img.putpixel((x, y), palette[c])
    return img


def mirror(rows):
    return [r[::-1] for r in rows]


# --- Ground -----------------------------------------------------------------

GRASS = [rgb("4c9a3c"), rgb("5cac46"), rgb("3e8834"), rgb("74c054")]
SAND = [rgb("e4cc8c"), rgb("eedaa0"), rgb("d4b874")]
WATER = [rgb("2f6cc4"), rgb("3c7cd4"), rgb("2860b4"), rgb("8cc0f0")]


def grass_tile(seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), GRASS[0])
    for _ in range(16):
        x, y = rnd.randrange(16), rnd.randrange(16)
        img.putpixel((x, y), GRASS[rnd.choice([1, 1, 2])])
    for _ in range(4):  # small tufts
        x, y = rnd.randrange(1, 14), rnd.randrange(1, 14)
        img.putpixel((x, y), GRASS[3])
        img.putpixel((x + 2, y), GRASS[3])
        img.putpixel((x + 1, y + 1), GRASS[1])
        img.putpixel((x, y + 1), GRASS[2])
    return img


def sand_tile(seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), SAND[0])
    for _ in range(14):
        img.putpixel((rnd.randrange(16), rnd.randrange(16)), SAND[rnd.choice([1, 1, 2])])
    return img


def water_tile(frame):
    img = Image.new("RGBA", (16, 16), WATER[0])
    for y in range(16):
        for x in range(16):
            wave = math.sin((x + frame * 16 / 3) * math.tau / 16 + (y // 4) * 2.4)
            if y % 4 == 1 and wave > 0.55:
                img.putpixel((x, y), WATER[3] if wave > 0.93 else WATER[1])
            elif y % 4 == 3 and wave < -0.4:
                img.putpixel((x, y), WATER[2])
    return img


def edges(base, rim, outer):
    """Five versions of a ground tile. Each quarter of a tile is picked from:
    0 no edge, 1 edge at the side, 2 edge above/below, 3 outer corner, 4 inner corner.
    """
    out = sheet(80, 16)
    wobble = [2, 3, 3, 2, 2, 3, 4, 3]
    for state in range(5):
        for y in range(16):
            for x in range(16):
                qx, qy = min(x, 15 - x), min(y, 15 - y)
                dx, dy = qx - wobble[y % 8], qy - wobble[x % 8]
                if state == 0:
                    d = 9
                elif state == 1:
                    d = dx
                elif state == 2:
                    d = dy
                elif state == 3:
                    d = min(dx, dy, round(6 - math.hypot(8.5 - qx, 8.5 - qy)) + 1)
                else:
                    d = round(math.hypot(qx, qy) - 4)
                if d >= 1:
                    color = base.getpixel((x, y))
                elif d == 0:
                    color = rim
                elif d == -1:
                    color = outer
                else:
                    color = CLEAR
                out.putpixel((state * 16 + x, y), color)
    return out


# --- Things on the ground ---------------------------------------------------

def blob(img, circles, colors, rnd, light=(-0.5, -0.7)):
    """Leafy mass: overlapping balls lit from the top left, with a dark outline."""
    w, h = img.size
    height = {}
    for y in range(h):
        for x in range(w):
            for i, (cx, cy, r) in enumerate(circles):
                nx, ny = (x + .5 - cx) / r, (y + .5 - cy) / r
                if nx * nx + ny * ny <= 1:
                    height[x, y] = (nx * light[0] + ny * light[1]) + rnd.uniform(-.17, .17)
    for (x, y), lit in height.items():
        rim = any((x + a, y + b) not in height for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        shade = 0 if rim else 1 if lit < -.3 else 2 if lit < .12 else 3 if lit < .52 else 4
        img.putpixel((x, y), colors[shade])


LEAF = [rgb(c) for c in ("163c20", "215a2c", "2f7836", "4a9a42", "7cc45c")]
WOOD = {"K": rgb("38200f"), "D": rgb("64401f"), "M": rgb("8c5c2c"), "L": rgb("b8854a"),
        "T": rgb("e0b878"), "t": rgb("c49858")}


def shadow(img, cx, cy, rx, ry):
    for y in range(img.height):
        for x in range(img.width):
            if ((x + .5 - cx) / rx) ** 2 + ((y + .5 - cy) / ry) ** 2 <= 1:
                img.putpixel((x, y), (16, 40, 24, 96))


def tree():
    img = sheet(32, 40)
    shadow(img, 16, 36, 11, 3.5)
    trunk = paint(["KDMMLMDK"] * 9 + ["KDMMLLMK", "KDDMLMMDK"[:8], ".KKDDKK."], WOOD)
    img.alpha_composite(trunk, (12, 26))
    leaves = sheet(32, 40)
    blob(leaves, [(9, 21, 8), (23, 21, 8), (16, 24, 8), (10, 12, 8), (22, 12, 8), (16, 8, 8), (16, 16, 9)],
         LEAF, random.Random(4))
    img.alpha_composite(leaves)
    return img


def bush(berries):
    img = sheet(16, 16)
    shadow(img, 8, 13.5, 7.5, 2.5)
    leaves = sheet(16, 16)
    blob(leaves, [(4.5, 9.5, 4.5), (11.5, 9.5, 4.5), (8, 6, 5), (8, 10.5, 4.5)], LEAF, random.Random(7))
    img.alpha_composite(leaves)
    if berries:
        for x, y in ((4, 8), (8, 4), (11, 8), (7, 10), (12, 11), (3, 11)):
            for a, b, c in ((0, 0, "f08090"), (1, 0, "d82840"), (0, 1, "d82840"), (1, 1, "8c1028")):
                img.putpixel((x + a, y + b), rgb(c))
    return img


STONE = {"K": rgb("34343e"), "D": rgb("5c5c6a"), "M": rgb("84848f"), "L": rgb("acacb4"), "W": rgb("d8d8dc")}

ROCK = """
................
.....KKKKK......
...KKLLWWLKK....
..KLLWWWLLMMK...
..KLWWLLMMMMDK..
.KLLWLLMMDMMDKK.
.KLLLLMMDKMMMDDK
KLLLLMMMDKKMMMDK
KLLMLMMMMMDKMMDK
KLMMMMDMMMMDDMDK
KMMDDMMDMMMMDDDK
KMMMDDMMDDMMDDK.
.KDMMMDDDDDDDK..
..KKDDDDKKKKK...
....KKKK........
................""".strip("\n").split("\n")

PEBBLES = """
................
................
................
................
................
................
................
......KKK.......
.....KLLMK......
.....KMMDK.KKK..
..KK..KKK.KLWMK.
.KLMK.....KMMDK.
.KMDK..KK..KKK..
..KK..KLMK......
.......KK.......
................""".strip("\n").split("\n")

STUMP = """
................
................
................
................
................
....KKKKKKKK....
...KTTTTTTTTK...
..KTTttttttTTK..
..KTtTTTTTTtTK..
..KTTttttttTTK..
..KLTTTTTTTTMK..
..KMLKKKKKKMDK..
..KMLMDMMDMMDK..
.KDMLMDMMDMMDDK.
..KKKDKKKKDKKK..
................""".strip("\n").split("\n")

WALL = """
..K...KK...K....
.KTK.KTTK.KTK.KK
KTLMKTLMDKTLMKTL
KLLMKLLMDKLLMKLL
KLMDKLMMDKLMDKLM
KKKKKKKKKKKKKKKK
TTTtTTTTtTTTTTtT
MMMMDMMMMMMDMMMM
KKKKKKKKKKKKKKKK
KLMDKLMMDKLMDKLM
KLMDKLMMDKLMDKLM
KKKKKKKKKKKKKKKK
TTtTTTTTTTtTTTTT
DMMMMMMDMMMMMDMM
KKKKKKKKKKKKKKKK
KDDDKDDDDKDDDKDD""".strip("\n").split("\n")

LOGS = """
................
................
................
................
................
................
................
................
................
..KK........KK..
.KTMKK....KKMTK.
.KKDMMKKKKMMDKK.
.SKKKDMMMMDKKKS.
SWSKMMDKKDMMKSWS
SDSKKKKSSKKKKSDS
.SS..SWWDDS..SS.""".strip("\n").split("\n")

FLAMES = [
    ["......o.....", "....o.oo....", "....ooyo.o..", "...ooyyooo..", "..ooyyyyoo..", "..oyywwyyo..",
     ".rooywwwyoo.", ".rroywwwyor.", "..rooyyyor..", "...rroorr..."],
    [".....o......", ".....oo.....", "..o.ooyo....", "..oooyyoo...", "..oyyyyyoo..", ".ooywwyyyo..",
     ".rooywwwyor.", ".rroywwyoor.", "..rroyyoor..", "...rroorr..."],
    ["............", ".......o....", "...o..oo....", "...ooooyo...", "..ooyyyyoo..", "..oyywwyyoo.",
     ".rooywwwyor.", ".rooywwwyor.", "..rooyyorr..", "...rroorr..."],
]
FIRE = {"r": rgb("c83018"), "o": rgb("f07820"), "y": rgb("fcc83c"), "w": rgb("fff4b8")}


def campfire(frame):
    img = paint(LOGS, {**WOOD, "S": rgb("5c5c6a"), "W": rgb("acacb4")})
    if frame is not None:
        img.alpha_composite(paint(FLAMES[frame], FIRE), (2, 3))
    return img


def plants():
    p = {"g": rgb("2f7836"), "G": rgb("7cc45c"), "r": rgb("e85858"), "y": rgb("fcd84c"), "w": rgb("f8f8f0"),
         "b": rgb("6c84e8")}
    flowers = paint(["................", "..r.............", ".ryr......w.....", "..r......wyw....", "..g.......w.....",
                     ".gG.......g.....", "..........Gg....", "................", ".....b..........", "....byb.....r...",
                     ".....b.....ryr..", ".....g......r...", "....gG......g...", "............Gg..", "................",
                     "................"], p)
    tall = paint(["................", "...G......G.....", "...G..G...G..G..", ".G.gG.G.G.gG.G..", ".G.gG.gGG.gG.gG.",
                  ".gGgg.gGg.gg.gG.", "..ggGgggGgggGgg.", "..gggggggggggg..", "...G....G....G..", ".G.G..G.G..G.G..",
                  ".G.gG.G.gG.G.gG.", ".gGgG.gGgg.gGgG.", "..ggggGgggGgggg.", "..ggggggggggggg.", "................",
                  "................"], p)
    return flowers, tall


# --- People and animals -----------------------------------------------------

HEAD_DOWN = """
.....KKKKKK.....
...KKHHHHHHKK...
..KHHhhhhHHHHK..
.KHHhhhhhhHHHHK.
.KHhhHHHHHhHHHK.
.KHHHHHHHHHHHHK.
.KHHSHHSSHHSHHK.
.KHSSSSSSSSSSHK.
.KHSEWSSSSWESHK.
.KKSEESSSSEESKK.
..KSSSSSSSSSSK..
...KsSSSSSSsK...
....KKssssKK....""".strip("\n").split("\n")

HEAD_UP = """
.....KKKKKK.....
...KKHHHHHHKK...
..KHHhhhhhhHHK..
.KHHhhhhhhhhHHK.
.KHHhhHHHHhhHHK.
.KHHHHHHHHHHHHK.
.KHHHHHHHHHHHHK.
.KHHHHhHHHHHHHK.
.KHHHHHHHHhHHHK.
.KKHHHHHHHHHHKK.
..KHHHKHHKHHHK..
...KHKKHHKKHK...
....KKssssKK....""".strip("\n").split("\n")

HEAD_RIGHT = """
.....KKKKKK.....
...KKHHHHHHK....
..KHHhhhhHHHKK..
.KHHhhhhhhHHHHK.
.KHhhHHHHHHHHHK.
.KHHHHHHHHHSHHK.
.KHHHHHHHSSSSK..
.KHHHHSHSSSSSK..
.KHHHSSsSSEWSK..
.KKHHSSSSSEESSK.
..KHHKSSSSSSSK..
...KKKsSSSSsK...
.....KKssKKK....""".strip("\n").split("\n")

BODY_DOWN = """
...KRRRWWRRRK...
..KRRrRRRRrRRK..
..KRKRRRRRRKRK..
..KSKRRRRRRKSK..
..KSKGGYYGGKSK..
...KBBBBBBBBK...""".strip("\n").split("\n")

BODY_UP = """
...KRRRRRRRRK...
..KRRrRRRRrRRK..
..KRKRRRRRRKRK..
..KSKRRrrRRKSK..
..KSKGGGGGGKSK..
...KBBBBBBBBK...""".strip("\n").split("\n")

BODY_RIGHT = """
.....KRRRRRK....
....KRRrRRRK....
....KRRRrRRK....
....KrRRSRRK....
....KGGSSGYK....
....KBBBBBBK....""".strip("\n").split("\n")

LEGS = {  # standing, one step
    "front": (["...KBBBKKBBBK...", "...KBBbKKbBBK...", "...KFFFKKFFFK...", "....KKK..KKK...."],
              ["...KBBBKKBBbK...", "...KBBbKKFFFK...", "...KFFFK.KKK....", "....KKK........."]),
    "side": (["....KBBBBBBK....", "....KbBBBBBK....", "....KFFFFFFFK...", ".....KKKKKKK...."],
             ["....KBBBBBBK....", "...KbBBKKBBBK...", "..KFFFK..KFFFK..", "...KKK....KKK..."],
             ["....KBBBBBBK....", ".....KbBBBK.....", ".....KFFFFFK....", "......KKKKK....."]),
}


def person(colors):
    """Rows: up, right, down, left. Columns: step, stand, other step."""
    palette = {k: rgb(v) for k, v in colors.items()}
    front, side = LEGS["front"], LEGS["side"]
    rows = []
    for head, body in ((HEAD_UP, BODY_UP), (HEAD_DOWN, BODY_DOWN)):
        rows.append([head + body + front[1], head + body + front[0], head + body + mirror(front[1])])
    right = [HEAD_RIGHT + BODY_RIGHT + side[i] for i in (1, 0, 2)]
    order = [rows[0], right, rows[1], [mirror(f) for f in right]]
    img = sheet(48, 96)
    for y, frames in enumerate(order):
        for x, frame in enumerate(frames):
            bob = 0 if x == 1 else 1
            cell = sheet(16, 24)
            shadow(cell, 8, 22, 6, 2)
            cell.alpha_composite(paint(frame, palette), (0, 0))
            if bob:  # the body dips one pixel on each step
                top = cell.crop((0, 0, 16, 19))
                cell.paste(CLEAR, (0, 0, 16, 19))
                cell.paste(top, (0, 1), top)
            img.paste(cell, (x * 16, y * 24))
    return img


HERO = dict(K="301c18", H="8c4c20", h="c07c38", S="f8d0a0", s="d89c70", E="283058", W="f8f8f8", R="c83838",
            r="8c2030", G="5c3c20", Y="f0c840", B="3c5ca8", b="283c78", F="7c4c28")
ZOMBIE = dict(K="1c2420", H="38403c", h="545c50", S="88b078", s="5c8058", E="d82828", W="f0e070", R="6c5c70",
              r="483c50", G="3c3430", Y="585048", B="545040", b="3c382c", F="3c3028")

SLIME = [
    """
................
................
................
................
................
......KKKK......
....KKmmmmKK....
...KmlwwmmmmK...
..KmlwwmmmmmmK..
..KmlmmmmmmmmK..
.KmmmEmmmEmmmmK.
.KmmmEmmmEmmmmK.
.KmmmmmmmmmmmdK.
.KdmmmmKKmmmddK.
..KdddddddddKK..
...KKKKKKKKK....""",
    """
................
................
................
................
................
................
................
................
.....KKKKKK.....
...KKmlwwmmKK...
..KmmlwmmmmmmK..
.KmmmEmmmEmmmmK.
KmmmmEmmmEmmmmmK
KmmmmmmmmmmmmmdK
KddmmmmKKmmmmddK
.KKKKKKKKKKKKKK.""",
]

RABBIT = {
    "right": """
................
................
................
................
.......KK.KK....
......KpwKpwK...
......KpwKpwK...
.......KwwwwK...
......KwwwwwwK..
...KKKKwwwEwwK..
..KwwwwwwwwwpK..
.KwwwwwwwwwwK...
KwwgwwwwwggK....
KwwgggwwwgK.....
.KKwwgKKKwwK....
...KKK...KK.....""",
}


def beast(frames, colors, bounce=0):
    """Same sheet layout as a person, for creatures that look much the same from every side."""
    palette = {k: rgb(v) for k, v in colors.items()}
    img = sheet(48, 96)
    for row in range(4):
        for col in range(3):
            rows = frames[row][col]
            cell = sheet(16, 24)
            shadow(cell, 8, 22, 6, 2)
            cell.alpha_composite(paint(rows, palette), (0, 7 - (bounce if col != 1 else 0)))
            img.paste(cell, (col * 16, row * 24))
    return img


def slime():
    a, b = (s.strip("\n").split("\n") for s in SLIME)
    return beast([[a, b, a]] * 4, dict(K="102c50", m="48a0d8", l="80c8f0", w="f0fcff", d="2c70b0", E="102040"))


def rabbit():
    right = RABBIT["right"].strip("\n").split("\n")
    left = mirror(right)
    return beast([[left] * 3, [right] * 3, [right] * 3, [left] * 3],
                 dict(K="503828", w="f0e4d4", g="c8b49c", p="e8a0a0", E="301c18"), bounce=2)


# --- Letters ----------------------------------------------------------------

# Five columns per letter, lowest bit at the top.
LETTERS = {
    " ": "0000", "!": "5f", '"': "070007", "%": "2313086462", "&": "3649552250", "'": "07", "(": "1c2241",
    ")": "41221c", "+": "08083e0808", ",": "5030", "-": "080808", ".": "6060", "/": "2010080402", ":": "3636",
    "?": "0201510906", "0": "3e5149453e", "1": "427f40", "2": "4261514946", "3": "2141454b31", "4": "1814127f10",
    "5": "2745454539", "6": "3c4a494930", "7": "0171090503", "8": "3649494936", "9": "064949291e",
    "A": "7e1111117e", "B": "7f49494936", "C": "3e41414122", "D": "7f4141221c", "E": "7f49494941",
    "F": "7f09090901", "G": "3e4149497a", "H": "7f0808087f", "I": "417f41", "J": "2040413f01", "K": "7f08142241",
    "L": "7f40404040", "M": "7f020c027f", "N": "7f0408107f", "O": "3e4141413e", "P": "7f09090906",
    "Q": "3e4151215e", "R": "7f09192946", "S": "4649494931", "T": "01017f0101", "U": "3f4040403f",
    "V": "1f2040201f", "W": "3f4038403f", "X": "6314081463", "Y": "0708700807", "Z": "6151494543",
    "a": "2054545478", "b": "7f48444438", "c": "3844444420", "d": "384444487f", "e": "3854545418", "f": "087e0902",
    "g": "0c5252523e", "h": "7f08040478", "i": "447d40", "j": "2040443d", "k": "7f102844", "l": "417f40",
    "m": "7c04180478", "n": "7c08040478", "o": "3844444438", "p": "7c14141408", "q": "081414187c",
    "r": "7c08040408", "s": "4854545420", "t": "043f4420", "u": "3c4040207c", "v": "1c2040201c",
    "w": "3c4030403c", "x": "4428102844", "y": "0c5050503c", "z": "4464544c44",
}
ORDER = "".join(LETTERS)


def font():
    """One 8x9 cell per letter; rows are white, grey and yellow. The shadow is part of the picture."""
    ramps = [("ffffff", "b4ccf4"), ("a0a8b8", "7480a0"), ("fff0a0", "f0b040")]
    img = sheet(8 * len(ORDER), 9 * len(ramps))
    for row, (top, bottom) in enumerate(ramps):
        a, b = rgb(top), rgb(bottom)
        for i, c in enumerate(ORDER):
            columns = bytes.fromhex(LETTERS[c])
            dots = [(x, y) for x, bits in enumerate(columns) for y in range(8) if bits >> y & 1]
            for x, y in dots:
                img.putpixel((i * 8 + x + 1, row * 9 + y + 1), (8, 12, 40, 255))
            for x, y in dots:
                img.putpixel((i * 8 + x, row * 9 + y),
                             tuple(round(a[k] + (b[k] - a[k]) * y / 7) for k in range(3)) + (255,))
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    ground = sheet(80, 80)
    ground.paste(edges(grass_tile(1), rgb("357a30"), rgb("b89c5c")), (0, 0))
    ground.paste(edges(sand_tile(2), rgb("c4a464"), rgb("c8e8fc")), (0, 16))
    for i in range(3):
        ground.paste(water_tile(i), (i * 16, 32))
    for i in range(4):
        ground.paste(grass_tile(10 + i), (i * 16, 48))
        ground.paste(sand_tile(20 + i), (i * 16, 64))
    ground.save(OUT / "ground.png")

    things = sheet(128, 56)
    flowers, tall = plants()
    row = [bush(True), bush(False), paint(ROCK, STONE), paint(PEBBLES, STONE), paint(STUMP, WOOD), paint(WALL, WOOD),
           flowers, tall]
    for i, img in enumerate(row):
        things.paste(img, (i * 16, 0))
    for i, frame in enumerate((0, 1, 2, None)):
        things.paste(campfire(frame), (i * 16, 16))
    things.paste(tree(), (96, 16))
    things.save(OUT / "things.png")

    for name, img in (("hero", person(HERO)), ("zombie", person(ZOMBIE)), ("slime", slime()), ("rabbit", rabbit())):
        img.save(OUT / f"{name}.png")
    # Android cuts the icon to a round or square shape, so the hero stays in the middle.
    icon = sheet(432, 432)
    standing = person(HERO).crop((16, 48, 32, 72)).resize((160, 240), Image.NEAREST)
    icon.paste(standing, (136, 100))
    icon.save(OUT / "icon.png")
    font().save(OUT / "font.png")
    print("letters, in order:", ORDER)


if __name__ == "__main__":
    main()
