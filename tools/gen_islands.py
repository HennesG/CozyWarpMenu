"""
Generates placeholder pixel-art island pictures for CozyWarpMenu (only the Rift map still uses them).

Each island is a small floating island: a flat top surface and a jagged underside, with a few decorations
that hint at the place. Run from the project root:  python tools/gen_islands.py
Pictures land in src/main/resources/assets/cozywarpmenu/textures/island/. Replace them freely.
"""
import json
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/cozywarpmenu"
OUT = ASSETS / "textures/island"
PX_PER_CELL = 10


def hexc(s):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)


def shade(c, f):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3]) + (c[3],)


class Canvas:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = [[(0, 0, 0, 0)] * w for _ in range(h)]

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = c

    def get(self, x, y):
        return self.px[y][x] if 0 <= x < self.w and 0 <= y < self.h else (0, 0, 0, 0)

    def rect(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, c)

    def outline(self, c):
        """Dark 1-pixel outline around everything that is drawn."""
        solid = [[self.px[y][x][3] > 0 for x in range(self.w)] for y in range(self.h)]
        for y in range(self.h):
            for x in range(self.w):
                if solid[y][x]:
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < self.w and 0 <= ny < self.h and solid[ny][nx]:
                        self.px[y][x] = c
                        break

    def png(self, path):
        raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in self.px)
        def chunk(t, d):
            return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
        data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
        data += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
        path.write_bytes(data)


# ---------------------------------------------------------------- decorations

def tree(c, x, y, leaf, trunk, rnd, tall=False):
    h = 3 + (2 if tall else rnd.randint(0, 1))
    c.rect(x, y - h, 1, h, trunk)
    r = 2
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if abs(dx) + abs(dy) <= r + (1 if rnd.random() < 0.3 else 0):
                c.set(x + dx, y - h - 1 + dy, shade(leaf, 1.15 if dy < 0 and dx < 1 else 1.0))


def pine(c, x, y, leaf, trunk):
    c.set(x, y - 1, trunk)
    for i, w in enumerate((0, 1, 1, 2, 2, 3)):
        for dx in range(-w, w + 1):
            c.set(x + dx, y - 7 + i, shade(leaf, 1.12 if dx < 0 else 0.95))


def house(c, x, y, wall, roof):
    c.rect(x, y - 3, 5, 3, wall)
    c.set(x + 2, y - 1, shade(wall, 0.55))
    for i in range(3):
        c.rect(x - 1 + i, y - 4 - i, 7 - 2 * i, 1, shade(roof, 1.0 - i * 0.08))


def tower(c, x, y, wall, roof, h=7):
    c.rect(x, y - h, 3, h, wall)
    c.set(x + 1, y - h + 2, (255, 230, 120, 255))
    c.rect(x - 1, y - h - 1, 5, 1, roof)
    c.set(x + 1, y - h - 2, roof)


def crystal(c, x, y, col, h=5):
    for i in range(h):
        w = 0 if i < 2 else 1
        for dx in range(-w, w + 1):
            c.set(x + dx, y - h + i, shade(col, 1.25 if dx < 0 else 0.9))


def mushroom(c, x, y, cap, big=False):
    s = 2 if big else 1
    c.rect(x, y - 2 - s, 1, 2 + s, (230, 220, 200, 255))
    c.rect(x - 1 - s, y - 3 - s, 3 + 2 * s, 1 + s, cap)
    c.set(x - s, y - 3 - s, (255, 255, 255, 255))


def spots(c, top_rows, col, n, rnd):
    for _ in range(n):
        x, y = rnd.choice(top_rows)
        c.set(x, y, col)


def pillar(c, x, y, col, h=6):
    c.rect(x, y - h, 2, h, col)
    c.set(x, y - h, shade(col, 1.3))


def flag(c, x, y, col):
    c.rect(x, y - 6, 1, 6, (120, 90, 60, 255))
    c.rect(x + 1, y - 6, 3, 2, col)


# ---------------------------------------------------------------- islands

STYLES = {
    # id: (top, side, deco)
    "home": ("#5DBB4C", "#8A5A35", "home"),
    "park": ("#4FA645", "#7A5030", "park"),
    "galatea": ("#3E9A6A", "#5E4A34", "galatea"),
    "jerry": ("#EEF6FF", "#7FA7C9", "jerry"),
    "dungeon_hub": ("#5B5F66", "#34363B", "dungeon"),
    "hub": ("#61C04E", "#8E5B33", "hub"),
    "end": ("#E8E6A8", "#B9B57A", "end"),
    "spider": ("#3F6E3A", "#4D3A2A", "spider"),
    "crimson": ("#B8323A", "#6E1E26", "crimson"),
    "golemforge": ("#8E8E8E", "#5E5E5E", "gold"),
    "rift": ("#9A6FD0", "#4E3478", "rift_tower"),
    "bayou": ("#5E8A4A", "#4A3A2A", "rift_lagoon"),
    "lotus": ("#7FD08A", "#3E7A5A", "rift_lagoon"),
    "deep": ("#7A7A80", "#4A4A50", "deep"),
    "barn": ("#7FC84E", "#8A5A35", "barn"),
    "desert": ("#E3CF8A", "#B08A52", "desert"),
    "garden": ("#6CCB52", "#8A5A35", "garden"),
    "rift_wizard_tower": ("#9A6FD0", "#4E3478", "rift_tower"),
    "rift_lagoon": ("#4FB3A8", "#2E6A66", "rift_lagoon"),
    "rift_dreadfarm": ("#6E7A3E", "#3E3A26", "rift_farm"),
    "rift_plaza": ("#B07FD6", "#5A3C7A", "rift_plaza"),
    "rift_colosseum": ("#C9B38A", "#7A6A4E", "rift_colosseum"),
    "rift_chateau": ("#7A3048", "#3E1A28", "rift_chateau"),
    "rift_mountaintop": ("#EAF0F6", "#8C96A6", "rift_mountain"),
}


def island(id_, w, h, style):
    top_c, side_c, deco = style
    top, side = hexc(top_c), hexc(side_c)
    rnd = random.Random(id_)
    c = Canvas(w, h)

    margin = 2
    surf_y = max(6, round(h * 0.42))            # top surface line
    under_h = h - surf_y - 2
    # jagged underside: width shrinks towards the bottom
    for y in range(surf_y, surf_y + under_h):
        t = (y - surf_y) / max(1, under_h)
        half = (w / 2 - margin) * (1 - t ** 1.35) + rnd.uniform(-1.2, 1.2) * (1 - t)
        cx = w / 2 + rnd.uniform(-0.6, 0.6)
        x0, x1 = round(cx - half), round(cx + half)
        for x in range(x0, x1):
            f = 1.0 - 0.35 * t - (0.12 if x > cx + half * 0.3 else 0)
            col = shade(side, f)
            if rnd.random() < 0.08:
                col = shade(col, 0.8)
            c.set(x, y, col)
    # top surface: 3 rows of grass/stone with lighter rim
    top_rows = []
    for y in range(surf_y - 3, surf_y + 1):
        for x in range(margin, w - margin):
            edge = y == surf_y - 3 and (x == margin or x == w - margin - 1)
            if edge:
                continue
            light = 1.18 if y == surf_y - 3 else (1.0 if y < surf_y else 0.82)
            c.set(x, y, shade(top, light))
            if y < surf_y:
                top_rows.append((x, y))

    ground = surf_y - 3                          # decorations stand on this line
    xs = list(range(margin + 3, w - margin - 3))

    def at(frac):
        return margin + round((w - 2 * margin) * frac)

    if deco in ("home", "garden"):
        house(c, at(0.25), ground, hexc("#D9B98C"), hexc("#B0483C"))
        tree(c, at(0.72), ground, hexc("#3E8E3A"), hexc("#6B4A2A"), rnd)
        if deco == "garden":
            for x in range(at(0.5), at(0.9), 2):
                c.set(x, ground - 1, hexc("#F2D14B"))
                c.set(x, ground, hexc("#3E8E3A"))
    elif deco == "park":
        for f in (0.12, 0.3, 0.55, 0.78, 0.9):
            tree(c, at(f), ground, hexc("#2F7F3A") if f < 0.5 else hexc("#D9E3C0"), hexc("#7A5A3A"), rnd, tall=True)
    elif deco == "galatea":
        for f in (0.2, 0.45, 0.75):
            pine(c, at(f), ground, hexc("#2C6E4F"), hexc("#5A3E2A"))
    elif deco == "jerry":
        for f in (0.15, 0.85):
            pine(c, at(f), ground, hexc("#2F6E4A"), hexc("#5A3E2A"))
        house(c, at(0.42), ground, hexc("#C0392B"), hexc("#F4F8FF"))
        spots(c, top_rows, hexc("#BFD8F0"), 8, rnd)
    elif deco == "dungeon":
        tower(c, at(0.3), ground, hexc("#3A3D44"), hexc("#7A2E2E"), 9)
        tower(c, at(0.62), ground, hexc("#3A3D44"), hexc("#7A2E2E"), 6)
        spots(c, top_rows, hexc("#7A2E2E"), 5, rnd)
    elif deco == "hub":
        house(c, at(0.12), ground, hexc("#E0C9A0"), hexc("#3E6FB0"))
        tower(c, at(0.82), ground, hexc("#B9B0C9"), hexc("#7C5CFF"), 10)
        house(c, at(0.42), ground, hexc("#E0C9A0"), hexc("#B0483C"))
        tree(c, at(0.66), ground, hexc("#3E8E3A"), hexc("#6B4A2A"), rnd)
        tree(c, at(0.3), ground, hexc("#3E8E3A"), hexc("#6B4A2A"), rnd)
    elif deco == "end":
        for f in (0.2, 0.5, 0.8):
            pillar(c, at(f), ground, hexc("#2A1F3A"), 6 + rnd.randint(0, 4))
        spots(c, top_rows, hexc("#B9A0E8"), 6, rnd)
    elif deco == "spider":
        tree(c, at(0.25), ground, hexc("#2F5A2C"), hexc("#4A3A2A"), rnd, tall=True)
        tree(c, at(0.75), ground, hexc("#2F5A2C"), hexc("#4A3A2A"), rnd)
        for _ in range(6):
            x, y = rnd.choice(xs), ground - rnd.randint(1, 6)
            c.set(x, y, (235, 235, 235, 255))
    elif deco == "crimson":
        for f in (0.2, 0.55, 0.85):
            mushroom(c, at(f), ground, hexc("#D84A3A"), big=f == 0.55)
        spots(c, top_rows, hexc("#FFB347"), 7, rnd)
    elif deco == "gold":
        spots(c, top_rows, hexc("#FFD84A"), 10, rnd)
        flag(c, at(0.5), ground, hexc("#FFD84A"))
    elif deco == "deep":
        spots(c, top_rows, hexc("#5EE6E0"), 6, rnd)
        spots(c, top_rows, hexc("#3E3E44"), 8, rnd)
        crystal(c, at(0.5), ground, hexc("#5EE6E0"), 4)
    elif deco == "mines":
        spots(c, top_rows, hexc("#4ED6C0"), 9, rnd)
        house(c, at(0.3), ground, hexc("#8C6A4A"), hexc("#5A4A3A"))
        crystal(c, at(0.72), ground, hexc("#7FE0D0"), 5)
    elif deco == "hollows":
        for f in (0.2, 0.42, 0.62, 0.82):
            crystal(c, at(f), ground, hexc(rnd.choice(["#E87FE0", "#7FD0FF", "#FFE07F", "#9FFF8F"])), 4 + rnd.randint(0, 3))
    elif deco == "barn":
        house(c, at(0.18), ground, hexc("#B0483C"), hexc("#6E2A22"))
        for x in range(at(0.5), at(0.92)):
            if x % 2 == 0:
                c.set(x, ground - 1, hexc("#E8C64A"))
                c.set(x, ground - 2, hexc("#E8C64A"))
    elif deco == "desert":
        mushroom(c, at(0.25), ground, hexc("#C0392B"), big=True)
        mushroom(c, at(0.7), ground, hexc("#A0703C"))
        c.rect(at(0.5), ground - 4, 1, 4, hexc("#5E8E3A"))
        c.set(at(0.5) - 1, ground - 3, hexc("#5E8E3A"))
    elif deco == "rift_tower":
        tower(c, at(0.45), ground, hexc("#3A2A5A"), hexc("#C080FF"), 11)
        spots(c, top_rows, hexc("#E0A0FF"), 6, rnd)
    elif deco == "rift_lagoon":
        house(c, at(0.3), ground, hexc("#A07A4A"), hexc("#6A4A2A"))
        for x in range(at(0.55), at(0.9)):
            c.set(x, ground, hexc("#3A8ED0"))
    elif deco == "rift_farm":
        for f in (0.2, 0.4, 0.6, 0.8):
            c.rect(at(f), ground - 3, 1, 3, hexc("#2A2A1A"))
            c.set(at(f), ground - 4, hexc("#8E2A3A"))
    elif deco == "rift_plaza":
        house(c, at(0.15), ground, hexc("#C9A0E0"), hexc("#5A3C7A"))
        house(c, at(0.62), ground, hexc("#C9A0E0"), hexc("#3C5A7A"))
        flag(c, at(0.45), ground, hexc("#FF80C0"))
    elif deco == "rift_colosseum":
        for f in (0.15, 0.3, 0.45, 0.6, 0.75):
            pillar(c, at(f), ground, hexc("#E0D0A8"), 5)
    elif deco == "rift_chateau":
        tower(c, at(0.25), ground, hexc("#2A1A22"), hexc("#B03050"), 9)
        tower(c, at(0.6), ground, hexc("#2A1A22"), hexc("#B03050"), 12)
    elif deco == "rift_mountain":
        peak = at(0.5)
        for i in range(9):
            for dx in range(-i, i + 1):
                c.set(peak + dx, ground - 9 + i, shade(hexc("#AAB4C4"), 1.1 if dx < 0 else 0.9))
        for i in range(3):
            for dx in range(-i, i + 1):
                c.set(peak + dx, ground - 9 + i, (250, 252, 255, 255))

    c.outline((24, 20, 36, 255))
    return c


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    # the overworld uses renders from the Hypixel SkyBlock Wiki (see textures/island/CREDITS.md)
    for layout in ("rift",):
        data = json.loads((ASSETS / "layout" / f"{layout}.json").read_text(encoding="utf-8"))
        for isl in data["islands"]:
            tex = isl.get("texture")
            if not tex:
                continue
            name = tex.split("/")[-1][:-4]
            style = STYLES.get(name)
            if style is None:
                print("no style for", name)
                continue
            w = isl["w"] * PX_PER_CELL
            h = isl["h"] * PX_PER_CELL - 6
            island(name, w, h, style).png(OUT / f"{name}.png")
            print("wrote", name, w, "x", h)


if __name__ == "__main__":
    main()
