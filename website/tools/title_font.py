"""Police « titre » Bixbite (bixbite:title) : capitales pixel 5x7 avec contour, dans le style du logo.

Minuscules = petites capitales (5 lignes), accents français, Ç, chiffres, ponctuation courante.
Glyphes en niveaux de gris : la couleur du texte les teinte (or, rouge, couleur de faction...).
La liste des caractères doit rester identique à TitleFont.SUPPORTED (plugin).
"""
import io
import json

import numpy as np
from PIL import Image

UPPER = {
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "D": ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "F": ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    "G": [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
    "J": ["..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."],
    "K": ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "M": ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "Q": [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "S": [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#"],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "Y": ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "0": [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    "1": [".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###"],
    "2": [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    "3": ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
    "4": ["#...#", "#...#", "#...#", "#####", "....#", "....#", "....#"],
    "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    "6": [".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."],
    "!": ["#", "#", "#", "#", "#", ".", "#"],
    "?": [".###.", "#...#", "...#.", "..#..", "..#..", ".....", "..#.."],
    ".": [".", ".", ".", ".", ".", ".", "#"],
    ",": [".", ".", ".", ".", ".", "#", "#"],
    ":": [".", ".", "#", ".", ".", "#", "."],
    "'": ["#", "#", ".", ".", ".", ".", "."],
    "-": ["...", "...", "...", "###", "...", "...", "..."],
    "+": ["...", "...", ".#.", "###", ".#.", "...", "..."],
    "/": ["....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#...."],
    "#": [".#.#.", ".#.#.", "#####", ".#.#.", "#####", ".#.#.", ".#.#."],
    "(": [".#", "#.", "#.", "#.", "#.", "#.", ".#"],
    ")": ["#.", ".#", ".#", ".#", ".#", ".#", "#."],
    "%": ["##..#", "##.#.", "...#.", "..#..", ".#...", ".#.##", "#..##"],
    "»": [".....", "#.#..", ".#.#.", "..#.#", ".#.#.", "#.#..", "....."],
}
SMALL_ROWS = (0, 1, 3, 5, 6)
SMALL_OVERRIDES = {
    "x": ["#...#", ".#.#.", "..#..", ".#.#.", "#...#"],
    "y": ["#...#", ".#.#.", "..#..", "..#..", "..#.."],
    "z": ["#####", "...#.", "..#..", ".#...", "#####"],
}
ACCENTS = {"aigu": "..#", "grave": "#..", "circ": ".#.", "trema": "#.#"}
ACCENTED = {  # caractère : (base, accent)
    "é": ("e", "aigu"), "è": ("e", "grave"), "ê": ("e", "circ"), "ë": ("e", "trema"),
    "à": ("a", "grave"), "â": ("a", "circ"), "î": ("i", "circ"), "ï": ("i", "trema"),
    "ô": ("o", "circ"), "ù": ("u", "grave"), "û": ("u", "circ"), "ü": ("u", "trema"),
    "É": ("E", "aigu"), "È": ("E", "grave"), "Ê": ("E", "circ"), "Ë": ("E", "trema"),
    "À": ("A", "grave"), "Â": ("A", "circ"), "Î": ("I", "circ"), "Ï": ("I", "trema"),
    "Ô": ("O", "circ"), "Ù": ("U", "grave"), "Û": ("U", "circ"), "Ü": ("U", "trema"),
}
CELL_W = 7  # 5 colonnes + contour


def small(ch):
    if ch in SMALL_OVERRIDES:
        return SMALL_OVERRIDES[ch]
    rows = UPPER[ch.upper()]
    return [rows[i] for i in SMALL_ROWS]


def canvas(rows_top_pad, rows, total):
    """Grille booléenne total x 5, glyphe posé à rows_top_pad."""
    grid = np.zeros((total, 5), dtype=bool)
    for r, row in enumerate(rows):
        for c, px in enumerate(row):
            if px == "#":
                grid[rows_top_pad + r, c] = True
    return grid


def glyph_grid(ch, total, top):
    """Grille du caractère dans une cellule de « total » lignes, ligne de base en bas de top + 7."""
    if ch in ACCENTED:
        base, accent = ACCENTED[ch]
        rows = small(base) if base.islower() else UPPER[base]
        width = len(rows[0])
        acc = ACCENTS[accent]
        start = (width - 3) // 2
        if base.islower():
            grid = canvas(top + 2, rows, total)
            row_acc = top
        else:
            grid = canvas(top, rows, total)
            row_acc = top - 2
        for c, px in enumerate(acc):
            if px == "#" and 0 <= start + c < 5:
                grid[row_acc, start + c] = True
        return grid
    if ch in "Çç":
        rows = UPPER["C"] if ch == "Ç" else small("c")
        grid = canvas(top if ch == "Ç" else top + 2, rows, total)
        grid[top + 7, 2] = True
        grid[top + 8, 1] = True
        return grid
    if ch.islower():
        return canvas(top + 2, small(ch), total)
    return canvas(top, UPPER[ch], total)


def render(grid):
    """Contour sombre, remplissage en dégradé de gris clair, reflet en haut."""
    h, w = grid.shape
    padded = np.zeros((h + 2, w + 2), dtype=bool)
    padded[1:-1, 1:-1] = grid
    grown = padded.copy()
    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1), (-1, -1), (1, 1), (-1, 1), (1, -1)):
        grown |= np.roll(np.roll(padded, dy, 0), dx, 1)
    img = np.zeros((h + 2, w + 2, 4), dtype=np.uint8)
    img[grown] = (46, 40, 40, 255)
    for y in range(h + 2):
        v = int(255 - 75 * y / (h + 1))
        img[y][padded[y]] = (v, v, v, 255)
    top_edge = padded & ~np.roll(padded, 1, 0)
    img[top_edge] = (255, 255, 255, 255)
    return img


def sheet(chars, total, top):
    """Planche d'une ligne : une cellule de CELL_W x (total + 2) par caractère, glyphe calé à gauche."""
    cell_h = total + 2
    out = np.zeros((cell_h, CELL_W * len(chars), 4), dtype=np.uint8)
    for i, ch in enumerate(chars):
        img = render(glyph_grid(ch, total, top))
        out[:, i * CELL_W:i * CELL_W + img.shape[1]] = img[:, :CELL_W]
    return Image.fromarray(out, "RGBA")


BASIC = "".join(UPPER) + "abcdefghijklmnopqrstuvwxyz" + "éèêëàâîïôùûü"
TALL = "ÉÈÊËÀÂÎÏÔÙÛÜ"
CEDILLA = "Çç"
SUPPORTED = BASIC + TALL + CEDILLA


def png(im):
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def files():
    """Police bixbite:title : 3 planches (normale, capitales accentuées, cédilles)."""
    out, providers = {}, []
    for name, chars, total, top, ascent in (
            ("title_basic", BASIC, 7, 0, 8),       # 9 px : contour + 7 lignes + contour
            ("title_tall", TALL, 9, 2, 10),        # 2 lignes d'accent au-dessus
            ("title_cedilla", CEDILLA, 9, 0, 8),   # 2 lignes de cédille en dessous
    ):
        image = sheet(chars, total, top)
        out[f"assets/bixbite/textures/font/{name}.png"] = png(image)
        providers.append({"type": "bitmap", "file": f"bixbite:font/{name}.png",
                          "height": image.height, "ascent": ascent, "chars": [chars]})
    out["assets/bixbite/font/title.json"] = json.dumps({"providers": providers}, indent=2, ensure_ascii=True).encode()
    return out


def preview(text, scale=4):
    """Aperçu d'un texte (pour le site et les vérifications)."""
    parts = []
    for ch in text:
        if ch == " ":
            parts.append(np.zeros((11, 4, 4), dtype=np.uint8))
            continue
        if ch in TALL:
            img = render(glyph_grid(ch, 9, 2))
        elif ch in CEDILLA:
            img = render(glyph_grid(ch, 9, 0))
            img = np.vstack([np.zeros((2, img.shape[1], 4), dtype=np.uint8), img])
        else:
            img = render(glyph_grid(ch, 7, 0))
            img = np.vstack([np.zeros((2, img.shape[1], 4), dtype=np.uint8), img, np.zeros((2, img.shape[1], 4), dtype=np.uint8)])
        img = img[:11]
        cols = np.nonzero(img[:, :, 3].any(axis=0))[0]
        img = img[:, :cols.max() + 1] if len(cols) else img
        parts.append(img)
        parts.append(np.zeros((11, 1, 4), dtype=np.uint8))
    full = np.hstack(parts)
    return Image.fromarray(full, "RGBA").resize((full.shape[1] * scale, full.shape[0] * scale), Image.NEAREST)
