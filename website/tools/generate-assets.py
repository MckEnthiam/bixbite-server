#!/usr/bin/env python3
"""Génère les assets du site Bixbite : textures procédurales raccordables (PNG) et icônes pixel art (SVG).

Usage : python3 tools/generate-assets.py   (depuis le dossier website/)
Dépendances : numpy, Pillow. Les fichiers produits sont versionnés : ce script ne sert qu'à les refaire.
"""
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "public" / "assets"
RNG = np.random.default_rng(1977)


# --------------------------------------------------------------------------- bruit raccordable

def tile_noise(size, cells, rng):
    """Bruit de valeur raccordable : grille aléatoire sur un tore, interpolation cosinus."""
    grid = rng.random((cells, cells))
    coords = np.arange(size) * cells / size
    i0 = np.floor(coords).astype(int)
    t = coords - i0
    t = (1 - np.cos(t * np.pi)) / 2
    i1 = (i0 + 1) % cells
    i0 %= cells
    a = grid[np.ix_(i0, i0)]
    b = grid[np.ix_(i0, i1)]
    c = grid[np.ix_(i1, i0)]
    d = grid[np.ix_(i1, i1)]
    ty = t[:, None]
    tx = t[None, :]
    return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty


def fbm(size, rng, octaves=5, base=4):
    total = np.zeros((size, size))
    amp, norm = 1.0, 0.0
    for o in range(octaves):
        cells = base * 2 ** o
        if cells > size:
            break
        total += tile_noise(size, cells, rng) * amp
        norm += amp
        amp *= 0.5
    return total / norm


def save(arr, name):
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))
    img.save(OUT / name, optimize=True)
    print("écrit", name, img.size)


# --------------------------------------------------------------------------- mur de pierre

def stone_wall(size=256):
    """Pierres taillées en rangées décalées, joints de mortier, biseau clair en haut à gauche."""
    grain = fbm(size, RNG, 5, 8)
    img = np.zeros((size, size, 3))
    mortar = np.array([22, 18, 17])
    rows = 8
    h = size // rows
    for r in range(rows):
        # largeurs aléatoires qui remplissent exactement la ligne : la texture se raccorde
        widths = []
        while sum(widths) < size:
            widths.append(int(RNG.integers(36, 76)))
        widths[-1] -= sum(widths) - size
        if widths[-1] < 20:
            widths[-2] += widths.pop()
        x = int(RNG.integers(0, size)) if r % 2 else 0
        for w in widths:
            tone = RNG.uniform(0.78, 1.12)
            base = np.array([54, 46, 44]) * tone
            for yy in range(h):
                for xx in range(w):
                    px, py = (x + xx) % size, r * h + yy
                    if yy < 2 or xx < 2:
                        img[py, px] = mortar
                        continue
                    g = grain[py, px]
                    col = base * (0.72 + g * 0.6)
                    if yy == 2 or xx == 2:
                        col = col * 1.35  # arête éclairée
                    elif yy == h - 1 or xx == w - 1:
                        col = col * 0.6  # arête dans l'ombre
                    img[py, px] = col
            x += w
    save(img, "stone.png")


# --------------------------------------------------------------------------- planches de bois

def wood(size=256):
    """Planches horizontales : veinage par sinus déformé, nœuds sombres, rainures entre planches."""
    warp = fbm(size, RNG, 4, 4)
    fine = fbm(size, RNG, 5, 16)
    y = np.arange(size)[:, None]
    x = np.arange(size)[None, :]
    grain = np.sin((y * 0.9 + warp * 38 + np.sin(x * 2 * np.pi / size) * 3) * 0.9) * 0.5 + 0.5
    light = 0.62 + grain * 0.22 + fine * 0.28
    img = np.stack([118 * light, 74 * light, 42 * light], axis=-1)
    plank = size // 4
    for p in range(4):
        tint = RNG.uniform(0.85, 1.1)
        img[p * plank:(p + 1) * plank] *= tint
        img[p * plank] = [30, 18, 10]
        img[p * plank + 1] *= 1.3
        img[(p + 1) * plank - 1] *= 0.55
    save(img, "wood.png")


# --------------------------------------------------------------------------- parchemin

def parchment(size=256):
    low = fbm(size, RNG, 3, 2)
    mid = fbm(size, RNG, 5, 8)
    fibre = tile_noise(size, 64, RNG)
    t = 0.8 + low * 0.18 + mid * 0.1 - fibre * 0.05
    img = np.stack([238 * t, 222 * t, 186 * t], axis=-1)
    save(img, "parchment.png")


# --------------------------------------------------------------------------- cuir rouge

def leather(size=128):
    """Grain de cuir : cellules de Worley raccordables, relief rouge sombre."""
    points = RNG.random((320, 2)) * size
    yy, xx = np.mgrid[0:size, 0:size]
    best = np.full((size, size), 1e9)
    second = np.full((size, size), 1e9)
    for px, py in points:
        dx = np.abs(xx - px)
        dy = np.abs(yy - py)
        dx = np.minimum(dx, size - dx)
        dy = np.minimum(dy, size - dy)
        d = np.sqrt(dx * dx + dy * dy)
        second = np.where(d < best, best, np.minimum(second, d))
        best = np.minimum(best, d)
    edge = np.clip((second - best) / 2.5, 0, 1)
    noise = fbm(size, RNG, 4, 8)
    t = 0.62 + edge * 0.16 + noise * 0.22
    img = np.stack([112 * t, 20 * t, 26 * t], axis=-1)
    save(img, "leather.png")


# --------------------------------------------------------------------------- bannière pixel art

def ridge(width, rng, base, amp, cells):
    line = tile_noise(width, cells, rng)[0]
    return (base - line * amp).astype(int)


def banner(w=640, h=140):
    """Paysage au crépuscule en pixel art : ciel en bandes, montagnes, collines, forteresse au drapeau rouge."""
    img = np.zeros((h, w, 3))
    sky = [(34, 10, 18), (58, 14, 24), (92, 20, 30), (138, 34, 36), (186, 64, 44), (222, 112, 62)]
    band = h // 2 // len(sky)
    for i, col in enumerate(sky):
        img[i * band:(i + 1) * band] = col
    img[len(sky) * band:] = sky[-1]
    # soleil couchant
    cx, cy, r = 548, 64, 17
    yy, xx = np.mgrid[0:h, 0:w]
    img[(xx - cx) ** 2 + (yy - cy) ** 2 <= r * r] = (255, 196, 120)
    # étoiles
    for _ in range(90):
        x, y = int(RNG.integers(0, w)), int(RNG.integers(0, band * 2))
        img[y, x] = (240, 200, 200)
    layers = [
        (ridge(w, RNG, 84, 36, 14), (70, 22, 34)),
        (ridge(w, RNG, 104, 20, 10), (46, 16, 26)),
        (ridge(w, RNG, 122, 12, 18), (26, 12, 18)),
    ]
    for i, (line, col) in enumerate(layers):
        for x in range(w):
            img[line[x]:, x] = col
        if i == 1:
            castle(img, layers[1][0])
    # sol en blocs : herbe sombre puis terre
    for x in range(w):
        top = layers[2][0][x]
        img[top:top + 2, x] = (40, 70, 34) if (x // 4) % 2 else (34, 62, 30)
    save(img, "banner.png")


def castle(img, line):
    """Forteresse posée sur la crête du milieu, créneaux et drapeau rouge."""
    x0, width = 250, 44
    ground = int(line[x0:x0 + width].max())
    dark = (20, 8, 14)
    top = ground - 26
    img[top:ground, x0:x0 + width] = dark
    for x in range(x0, x0 + width, 4):
        img[top - 3:top, x:x + 2] = dark
    for tx in (x0 - 4, x0 + width - 4):
        img[top - 12:ground, tx:tx + 8] = dark
        for x in range(tx, tx + 8, 3):
            img[top - 15:top - 12, x:x + 2] = dark
    # fenêtres allumées
    for wx, wy in ((x0 + 8, top + 8), (x0 + 20, top + 8), (x0 + 32, top + 8), (x0 + 14, top + 16), (x0 + 28, top + 16)):
        img[wy:wy + 3, wx:wx + 2] = (255, 170, 80)
    # porte
    img[ground - 8:ground, x0 + 19:x0 + 25] = (8, 2, 6)
    # mât et drapeau rouge Bixbite
    mx = x0 + width // 2
    img[top - 22:top, mx] = (120, 110, 100)
    img[top - 22:top - 16, mx + 1:mx + 9] = (196, 18, 45)
    img[top - 21:top - 17, mx + 3:mx + 6] = (255, 107, 125)


# --------------------------------------------------------------------------- icônes pixel art

PALETTE = {
    "K": "#1a0e10", "R": "#c4122d", "r": "#7d0a1c", "P": "#ff6b7d", "W": "#fff4e8",
    "S": "#d8dde3", "s": "#8a939c", "G": "#5c5c64", "Y": "#f2c14e", "y": "#a8741a",
    "B": "#8a5a2e", "b": "#5a3818", "N": "#5fae3c", "n": "#2f6e1e", "V": "#a55cd6",
    "v": "#5e2a86", "C": "#e9d9b0", "c": "#b59f6c",
}

ICONS = {
    "gem": [
        "................",
        "................",
        ".....KKKKKK.....",
        "....KWPPRRrK....",
        "...KWPPRRRrrK...",
        "..KPPRRRRRRrrK..",
        "..KKKKKKKKKKKK..",
        "..KRPRRRRRrrrK..",
        "...KRRRRRrrrK...",
        "....KRRRRrrK....",
        ".....KRRrrK.....",
        "......KRrK......",
        ".......KK.......",
        "................",
        "................",
        "................",
    ],
    "swords": [
        "................",
        ".KK..........KK.",
        ".KSK........KSK.",
        "..KSK......KSK..",
        "...KSK....KSK...",
        "....KSK..KSK....",
        ".....KSKKSK.....",
        "......KSSK......",
        "......KSSK......",
        ".....KSKKSK.....",
        "..yKKSK..KSKKy..",
        "..KyKK....KKyK..",
        "..KbyK....KybK..",
        ".KbK..........Kb",
        ".KK............K",
        "................",
    ],
    "hourglass": [
        "................",
        "...KKKKKKKKKK...",
        "...KbbbbbbbbK...",
        "....KWWWWWWK....",
        "....KWYYYYWK....",
        ".....KWYYWK.....",
        "......KWYK......",
        ".......KK.......",
        "......KWYK......",
        ".....KW.YWK.....",
        "....KW.YYYWK....",
        "....KWYYYYYK....",
        "...KbbbbbbbbK...",
        "...KKKKKKKKKK...",
        "................",
        "................",
    ],
    "flag": [
        "................",
        "..KK............",
        "..KyKKKKKKKK....",
        "..KyKRRRRRRrK...",
        "..KyKRPRRRRRrK..",
        "..KyKRRRRRRRrK..",
        "..KyKRRRRRRrK...",
        "..KyKRRRRRrK....",
        "..KyKKKKKKK.....",
        "..KyK...........",
        "..KyK...........",
        "..KyK...........",
        ".KKyKK..........",
        "KbbbbbK.........",
        "KKKKKKK.........",
        "................",
    ],
    "target": [
        "................",
        ".....KKKKKK.....",
        "...KKVVVVVVKK...",
        "..KVVvvvvvvVVK..",
        "..KVvvWWWWvvVK..",
        ".KVvvWVVVVWvvVK.",
        ".KVvWVVvvVVWvVK.",
        ".KVvWVvWWvVWvVK.",
        ".KVvWVvWWvVWvVK.",
        ".KVvWVVvvVVWvVK.",
        ".KVvvWVVVVWvvVK.",
        "..KVvvWWWWvvVK..",
        "..KVVvvvvvvVVK..",
        "...KKVVVVVVKK...",
        ".....KKKKKK.....",
        "................",
    ],
    "skull": [
        "................",
        "....KKKKKKKK....",
        "...KWWWWWWWWK...",
        "..KWWWWWWWWWWK..",
        "..KWWWWWWWWWWK..",
        "..KWKKKWWKKKWK..",
        "..KWKRKWWKRKWK..",
        "..KWKKKWWKKKWK..",
        "..KWWWWKKWWWWK..",
        "...KWWWKKWWWK...",
        "....KWWWWWWK....",
        "....KWKWKWKK....",
        "....KWKWKWKK....",
        ".....KKKKKK.....",
        "................",
        "................",
    ],
    "chest": [
        "................",
        "................",
        "..KKKKKKKKKKKK..",
        ".KBBBBBBBBBBBBK.",
        ".KBbbbbbbbbbbBK.",
        ".KBBBBBBBBBBBBK.",
        ".KKKKKKYYKKKKKK.",
        ".KBBBBKyyKBBBBK.",
        ".KBbbbBKKBbbbBK.",
        ".KBBBBBBBBBBBBK.",
        ".KBbbbbbbbbbbBK.",
        ".KBBBBBBBBBBBBK.",
        ".KKKKKKKKKKKKKK.",
        "................",
        "................",
        "................",
    ],
    "poster": [
        "................",
        "..KKKKKKKKKKKK..",
        "..KCCCCCCCCCCK..",
        "..KCrrrrrrrrCK..",
        "..KCCCCCCCCCCK..",
        "..KCCCKKKKCCCK..",
        "..KCCKWWWWKCCK..",
        "..KCCKWKKWKCCK..",
        "..KCCKWWWWKCCK..",
        "..KCCCKKKKCCCK..",
        "..KCCCCCCCCCCK..",
        "..KCcRRRRRRcCK..",
        "..KCCCCCCCCCcK..",
        "..KcCCCCCCCcCK..",
        "..KKKKKKKKKKKK..",
        "................",
    ],
    "book": [
        "................",
        "...KKKKKKKKKK...",
        "..KrRRRRRRRRRK..",
        "..KrRYYYYYYRRK..",
        "..KrRRRRRRRRRK..",
        "..KrRRYYYYRRRK..",
        "..KrRRRRRRRRRK..",
        "..KrRRRRRRRRRK..",
        "..KrRRRRRRRRRK..",
        "..KrRRRRRRRRRK..",
        "..KrRRRRRRRRRK..",
        "..KrKKKKKKKKKK..",
        "..KrWWWWWWWWWK..",
        "...KKKKKKKKKKK..",
        "................",
        "................",
    ],
    "crown": [
        "................",
        "................",
        "................",
        "..K....K....K...",
        ".KYK..KYK..KYK..",
        ".KYK..KYK..KYK..",
        ".KYYK.KYK.KYYK..",
        ".KYYYKYYYKYYYK..",
        ".KYYYYYYYYYYYK..",
        ".KYRYYYPYYYRYK..",
        ".KYYYYYYYYYYYK..",
        ".KyyyyyyyyyyyK..",
        ".KKKKKKKKKKKKK..",
        "................",
        "................",
        "................",
    ],
    "anvil": [
        "................",
        "................",
        "................",
        ".KKKKKKKKKKKKK..",
        "KSSSSSSSSSSSSSK.",
        "KGGGGGGGGGGGGK..",
        ".KKKGGGGGGGKK...",
        "....KGGGGGK.....",
        "....KGGGGGK.....",
        "...KGGGGGGGK....",
        "..KSSSSSSSSSK...",
        "..KGGGGGGGGGK...",
        "..KKKKKKKKKKK...",
        "................",
        "................",
        "................",
    ],
    "lantern_on": [
        "......KKKK......",
        ".....K....K.....",
        "......KKKK......",
        "....KKKKKKKK....",
        "....KGGGGGGK....",
        "....KGYYYYGK....",
        "....KGYWWYGK....",
        "....KYWWWWYK....",
        "....KYWYYWYK....",
        "....KGYYYYGK....",
        "....KGyyyyGK....",
        "....KGGGGGGK....",
        "....KKKKKKKK....",
        ".....KGGGGK.....",
        "......KKKK......",
        "................",
    ],
    "lantern_off": [
        "......KKKK......",
        ".....K....K.....",
        "......KKKK......",
        "....KKKKKKKK....",
        "....KGGGGGGK....",
        "....KGsssGGK....",
        "....KGssGsGK....",
        "....KsssKssK....",
        "....KssCCssK....",
        "....KGsCCsGK....",
        "....KGsccsGK....",
        "....KGGGGGGK....",
        "....KKKKKKKK....",
        ".....KGGGGK.....",
        "......KKKK......",
        "................",
    ],
    "bag": [
        "................",
        "......KKKK......",
        ".....KyYYyK.....",
        "......KyyK......",
        ".....KKKKKK.....",
        "....KBBBBBBK....",
        "...KBBBBBBBBK...",
        "..KBBBRRRBBBbK..",
        "..KBBRPRRrBBbK..",
        "..KBBRRRRrBBbK..",
        "..KBBBRrrBBBbK..",
        "..KBBBBBBBBbbK..",
        "...KbBBBBBbbK...",
        "....KKKKKKKK....",
        "................",
        "................",
    ],
    "bolt": [
        "................",
        ".........KKKK...",
        "........KYYYK...",
        ".......KYYYK....",
        "......KYYYK.....",
        ".....KYYYK......",
        "....KYYYYKKKK...",
        "...KYYYYYYYYK...",
        "...KKKKKYYYK....",
        ".......KYYK.....",
        "......KYYK......",
        ".....KYyK.......",
        "....KYyK........",
        "....KyK.........",
        "....KK..........",
        "................",
    ],
    "map": [
        "................",
        ".KKKKKKKKKKKKKK.",
        ".KCCCCCCCCCCCCK.",
        ".KCNNNCCCCRRCCK.",
        ".KCNnNCCCCRRCCK.",
        ".KCNNNCCcCCCCCK.",
        ".KCCCCCcCCCCCCK.",
        ".KCCCCcCCCCVVCK.",
        ".KCRRCcCCCCVVCK.",
        ".KCRRCCcCCCCCCK.",
        ".KCCCCCCcccCCCK.",
        ".KCCNNCCCCCcCCK.",
        ".KCCNNCCCCCCCCK.",
        ".KKKKKKKKKKKKKK.",
        "................",
        "................",
    ],
    "castle": [
        "................",
        ".KKK..KKK..KKK..",
        ".KSK..KSK..KSK..",
        ".KSKKKKSKKKKSK..",
        ".KSSSSSSSSSSSK..",
        ".KSsSSSSSSSsSK..",
        "..KSSSSSSSSSK...",
        "..KSSRRSRRSSK...",
        "..KSSRRSRRSSK...",
        "..KSSSSSSSSSK...",
        "..KSSSKKKSSSK...",
        "..KSSKbbbKSSK...",
        "..KSSKbbbKSSK...",
        ".KKKKKbbbKKKKK..",
        "................",
        "................",
    ],
    "horse": [
        "................",
        ".........K.K....",
        "........KbKbK...",
        ".......KbbbbbK..",
        "......KbbKbbbK..",
        ".....KbbbbbbbbK.",
        "....KbbbbbbbbbK.",
        "...KbbbbKKbbbbK.",
        "..KbbbbK.KbbbbK.",
        ".KbbbbK..KbbbbK.",
        ".KBbbK...KbbbbK.",
        "..KKK....KbbbbK.",
        ".........KbbbbK.",
        "........KbbbbbbK",
        "........KKKKKKKK",
        "................",
    ],
    "dice": [
        "................",
        "................",
        "..KKKKKKKKKKKK..",
        "..KWWWWWWWWWSK..",
        "..KWRWWWWWRWSK..",
        "..KWWWWWWWWWSK..",
        "..KWWWWWWWWWSK..",
        "..KWWWWRWWWWSK..",
        "..KWWWWWWWWWSK..",
        "..KWWWWWWWWWSK..",
        "..KWRWWWWWRWSK..",
        "..KWWWWWWWWWSK..",
        "..KSSSSSSSSSSK..",
        "..KKKKKKKKKKKK..",
        "................",
        "................",
    ],
    "lucky": [
        "................",
        ".KKKKKKKKKKKKKK.",
        ".KYYYYYYYYYYYyK.",
        ".KYYYYWWWWYYYyK.",
        ".KYYYWWYYWWYYyK.",
        ".KYYYYYYYWWYYyK.",
        ".KYYYYYYWWYYYyK.",
        ".KYYYYYWWYYYYyK.",
        ".KYYYYYWWYYYYyK.",
        ".KYYYYYYYYYYYyK.",
        ".KYYYYYWWYYYYyK.",
        ".KYYYYYWWYYYYyK.",
        ".KYYYYYYYYYYYyK.",
        ".KyyyyyyyyyyyyK.",
        ".KKKKKKKKKKKKKK.",
        "................",
    ],
    "island": [
        "................",
        "......NN........",
        ".....NnnN.......",
        "....NnNNnN......",
        ".....NnnN.......",
        "......bb........",
        "..NNNNbbNNNNNN..",
        ".NnNNNNNNNNNnNN.",
        ".KbbbbbbbbbbbbK.",
        "..KbbsbbbbsbbK..",
        "...KbbbbbsbbK...",
        "....KsbbbbbK....",
        ".....KbbsbK.....",
        "......KbbK......",
        ".......KK.......",
        "................",
    ],
    "key": [
        "................",
        "................",
        "...KKKK.........",
        "..KYYYYK........",
        ".KYyKKyYK.......",
        ".KYK..KYK.......",
        ".KYK..KYKKKKKKK.",
        ".KYyKKyYYYYYYYYK",
        "..KYYYYKKKKYKYK.",
        "...KKKK...KYKYK.",
        "..........KK.KK.",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
}


def icon_svg(rows):
    """SVG net : un rectangle par suite de pixels de même couleur sur une ligne."""
    rects = []
    for y, row in enumerate(rows):
        x = 0
        while x < len(row):
            ch = row[x]
            if ch == ".":
                x += 1
                continue
            start = x
            while x < len(row) and row[x] == ch:
                x += 1
            rects.append(f'<rect x="{start}" y="{y}" width="{x - start}" height="1" fill="{PALETTE[ch]}"/>')
    return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16" shape-rendering="crispEdges">'
            + "".join(rects) + "</svg>\n")


def icons():
    target = OUT / "icons"
    target.mkdir(parents=True, exist_ok=True)
    for name, rows in ICONS.items():
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
        (target / f"{name}.svg").write_text(icon_svg(rows))
        print("écrit", f"icons/{name}.svg")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    stone_wall()
    wood()
    parchment()
    leather()
    banner()
    icons()
