"""Identité Bixbite, suite : emblèmes de faction (police) et apparence du boss mondial (masque cornu, lame, rugissement).

Tout est dessiné ou synthétisé ici. Les emblèmes sont gris clair : la couleur de la faction les teinte.
EMBLEMS doit rester identique à l'enum Emblem du plugin (même ordre, codes U+E010 et suivants).
"""
import json

import numpy as np
from PIL import Image

from pack_visuals import RATE, ogg, png, rgba

EMBLEMS = {  # '#' remplissage clair, '+' teinte moyenne, 'x' noir ; contour sombre ajouté autour
    "soleil": ["#..#..#.", ".#.#.#..", "..###...", "###+###.", "..###...", ".#.#.#..", "#..#..#.", "........"],
    "lune": ["..####..", ".##.....", "##......", "##......", "##......", ".##.....", "..####..", "........"],
    "crane": [".######.", "########", "#xx##xx#", "#xx##xx#", "###xx###", ".######.", ".#.#.#..", "........"],
    "arbre": ["...##...", "..####..", ".######.", "..####..", ".######.", "########", "...++...", "...++..."],
    "flamme": ["....#...", "...##...", "..###.#.", ".######.", ".##+###.", "##+++###", ".#+++##.", "..####.."],
    "vague": ["........", ".###....", "#...#..#", "....###.", ".###....", "#...#..#", "....###.", "........"],
    "etoile": ["...##...", "...##...", "########", ".######.", "..####..", ".##..##.", "##....##", "........"],
    "ancre": ["...##...", "..#..#..", "...##...", ".######.", "...##...", "#..##..#", "##.##.##", ".######."],
    "eclair": ["....###.", "...###..", "..###...", ".######.", "...###..", "..###...", ".##.....", "#......."],
    "bouclier": ["########", "###++###", "###++###", "++++++++", ".##++##.", ".##++##.", "..#++#..", "...##..."],
    "oeil": ["........", "..####..", ".######.", "###xx###", "###xx###", ".######.", "..####..", "........"],
    "tour": ["#.#..#.#", "########", ".######.", ".##x###.", ".######.", ".##xx##.", ".##xx##.", "########"],
}
FIRST_CODE = 0xE010
OUTLINE = (40, 30, 30, 255)


def emblem_image(rows):
    grid = np.array([list(r) for r in rows])
    filled = grid != "."
    img = np.zeros((8, 8, 4), dtype=np.uint8)
    for y in range(8):
        for x in range(8):
            if filled[y, x]:
                continue
            if any(0 <= y + dy < 8 and 0 <= x + dx < 8 and filled[y + dy, x + dx]
                   for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1))):
                img[y, x] = OUTLINE
    for y in range(8):
        light = int(255 - 60 * y / 7)
        for x in range(8):
            c = grid[y, x]
            if c == "#":
                img[y, x] = (light, light, light, 255)
            elif c == "+":
                img[y, x] = (int(light * 0.62),) * 3 + (255,)
            elif c == "x":
                img[y, x] = (22, 16, 16, 255)
    return Image.fromarray(img, "RGBA")


def emblem_files(files):
    """Ajoute les emblèmes à la police par défaut déjà présente dans files."""
    font = json.loads(files["assets/minecraft/font/default.json"])
    for i, (name, rows) in enumerate(EMBLEMS.items()):
        path = f"assets/bixbite/textures/font/emblem_{name}.png"
        files[path] = png(emblem_image(rows))
        font["providers"].append({"type": "bitmap", "file": f"bixbite:font/emblem_{name}.png", "height": 8, "ascent": 7,
                                  "chars": [chr(FIRST_CODE + i)]})
    files["assets/minecraft/font/default.json"] = json.dumps(font, indent=2, ensure_ascii=True).encode()


# --------------------------------------------------------------------------- boss : masque cornu

BOSS_MODEL_DATA = 1


def _noise(seed, shape):
    return np.random.default_rng(seed).random(shape)


def mask_front():
    """Crâne d'os noirci, fissures cramoisies, orbites noires avec yeux rouges, rangée de crocs."""
    n = _noise(7, (16, 16))
    base = np.stack([58 + n * 22, 46 + n * 16, 44 + n * 14], -1)
    img = np.concatenate([base, np.full((16, 16, 1), 255)], -1)
    for x, y in ((2, 1), (3, 2), (3, 3), (4, 4), (12, 1), (12, 2), (11, 3), (13, 12), (14, 13), (1, 12), (2, 13)):
        img[y, x, :3] = (150, 18, 30)
    for ex in (3, 10):
        img[6:9, ex:ex + 3, :3] = (12, 8, 8)
        img[7, ex + 1, :3] = (255, 40, 40)
        img[6, ex + 1, :3] = (190, 20, 28)
    img[10, 7:9, :3] = (12, 8, 8)
    img[12, 3:13, :3] = (12, 8, 8)
    for x in range(3, 13, 2):
        img[12, x, :3] = (205, 196, 180)
        img[13, x, :3] = (170, 160, 146)
    img[13, 3:13:2, :3] = (12, 8, 8)
    img[0, :, :3] *= 1.25
    img[15, :, :3] *= 0.6
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def mask_side():
    """Plaques de fer sombre, joints, rivets rouges."""
    n = _noise(11, (16, 16))
    v = 34 + n * 14
    img = np.stack([v + 6, v, v, np.full((16, 16), 255)], -1)
    img[5, :, :3] = (16, 12, 12)
    img[11, :, :3] = (16, 12, 12)
    img[:, 8, :3] = (16, 12, 12)
    for x, y in ((2, 2), (13, 2), (2, 8), (13, 8), (5, 14), (11, 14)):
        img[y, x, :3] = (200, 30, 40)
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def horn():
    """Corne : noir à la base, cramoisi brûlant à la pointe (haut de la texture)."""
    img = np.zeros((16, 16, 4))
    for y in range(16):
        k = 1 - y / 15
        img[y, :, :3] = (30 + 190 * k ** 2, 18 + 20 * k, 20 + 18 * k)
        img[y, :, 3] = 255
    img[:, ::4, :3] *= 0.7
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def _cube(frm, to, faces, rotation=None):
    el = {"from": frm, "to": to, "faces": {f: {"uv": [0, 0, 16, 16], "texture": t} for f, t in faces.items()}}
    if rotation:
        el["rotation"] = rotation
    return el


def mask_model():
    sides = {f: "#side" for f in ("east", "south", "west", "up", "down")}
    horn_faces = {f: "#horn" for f in ("north", "east", "south", "west", "up", "down")}
    elements = [_cube([-0.5, -0.5, -0.5], [16.5, 16.5, 16.5], {"north": "#front", **sides})]
    for side in (-1, 1):
        def x(a, b):
            return [a, b] if side < 0 else [16 - b, 16 - a]
        angle = 22.5 * (1 if side < 0 else -1)
        bx, mx, tx = x(-3, 1), x(-5, -2), x(-6, -4)
        elements.append(_cube([bx[0], 12, 6], [bx[1], 15, 10], horn_faces))
        elements.append(_cube([mx[0], 15, 6.5], [mx[1], 20, 9.5], horn_faces,
                              {"origin": [sum(mx) / 2, 15, 8], "axis": "z", "angle": angle}))
        elements.append(_cube([tx[0], 20, 7], [tx[1], 25, 9], horn_faces,
                              {"origin": [sum(tx) / 2, 20, 8], "axis": "z", "angle": angle}))
    return {
        "textures": {"front": "bixbite:item/boss_mask_front", "side": "bixbite:item/boss_mask_side",
                     "horn": "bixbite:item/boss_horn", "particle": "bixbite:item/boss_mask_side"},
        "elements": elements,
        "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.45, 0.45, 0.45]}},
    }


def blade():
    """Grande lame dentelée 32x32, en diagonale comme une épée vanilla (poignée en bas à gauche)."""
    img = np.zeros((32, 32, 4))
    for y in range(32):
        for x in range(32):
            px, py = x + 0.5, y + 0.5
            along = (px - (31 - py)) / 2 ** 0.5 * 0 + ((px - 2) + (30 - py)) / 2 ** 0.5   # distance le long de l'axe
            across = ((px - 2) - (30 - py)) / 2 ** 0.5                                  # distance perpendiculaire
            if along < 0 or along > 41:
                continue
            if along < 8:  # poignée et pommeau
                if abs(across) < 1.1:
                    img[y, x] = (96, 58, 40, 255) if int(along) % 2 else (60, 34, 26, 255)
                elif along < 1.6 and abs(across) < 1.8:
                    img[y, x] = (150, 20, 30, 255)
                continue
            if along < 10:  # garde
                if abs(across) < 5.5:
                    img[y, x] = (40, 30, 30, 255) if abs(across) > 4.2 else (150, 20, 30, 255)
                continue
            width = 3.6 if along < 34 else 3.6 * (41 - along) / 7
            teeth = 0.9 if int(along) % 3 == 0 else 0
            if abs(across) > width + teeth:
                continue
            if abs(across) > width - 1.0:
                img[y, x] = (24, 16, 16, 255)
            elif abs(across) < 0.8:
                img[y, x] = (255, 80, 64, 255)
            else:
                img[y, x] = (150, 16, 28, 255) if (x + y) % 5 else (120, 10, 22, 255)
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def blade_model():
    return {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": "bixbite:item/boss_blade"},
        "display": {
            "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 8.5, 1], "scale": [1.5, 1.5, 1.5]},
            "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 8.5, 1], "scale": [1.5, 1.5, 1.5]},
        },
    }


def _override(item, legacy_model, model_name):
    legacy = dict(legacy_model)
    legacy["overrides"] = [{"predicate": {"custom_model_data": BOSS_MODEL_DATA}, "model": f"bixbite:item/{model_name}"}]
    modern = {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": BOSS_MODEL_DATA, "model": {"type": "minecraft:model", "model": f"bixbite:item/{model_name}"}}],
        "fallback": {"type": "minecraft:model", "model": f"minecraft:item/{item}"},
    }}
    return {
        f"assets/minecraft/models/item/{item}.json": json.dumps(legacy, indent=2).encode(),
        f"assets/minecraft/items/{item}.json": json.dumps(modern, indent=2).encode(),
    }


def roar():
    """Rugissement grave : dents de scie désaccordées qui descendent, souffle bruité, saturation."""
    n = int(RATE * 2.4)
    t = np.arange(n) / RATE
    f = 95 * np.exp(-t * 0.45) + 38
    phase = 2 * np.pi * np.cumsum(f) / RATE
    tone = sum(np.sin(k * phase * d) / k for d in (1.0, 1.013, 0.987) for k in range(1, 12))
    rng = np.random.default_rng(3)
    breath = np.convolve(rng.standard_normal(n), np.ones(40) / 40, mode="same") * 4
    growl = 1 + 0.6 * np.sin(2 * np.pi * 23 * t)
    env = np.minimum(1, t / 0.12) * np.exp(-np.maximum(0, t - 1.2) * 2.2)
    return np.tanh((tone * growl + breath) * 0.6) * env


def boss_files(files):
    """Masque (os, custom_model_data 1), lame (épée en netherite, custom_model_data 1), rugissement."""
    files.update(_override("bone", {"parent": "item/handheld", "textures": {"layer0": "item/bone"}, "display": {
        "head": {"rotation": [0, 0, -45], "translation": [0, -4.5, -6.5], "scale": [1, 1, 1]}}}, "boss_mask"))
    files.update(_override("netherite_sword", {"parent": "minecraft:item/handheld",
                                               "textures": {"layer0": "minecraft:item/netherite_sword"}}, "boss_blade"))
    files["assets/bixbite/models/item/boss_mask.json"] = json.dumps(mask_model(), indent=2).encode()
    files["assets/bixbite/models/item/boss_blade.json"] = json.dumps(blade_model(), indent=2).encode()
    files["assets/bixbite/textures/item/boss_mask_front.png"] = png(mask_front())
    files["assets/bixbite/textures/item/boss_mask_side.png"] = png(mask_side())
    files["assets/bixbite/textures/item/boss_horn.png"] = png(horn())
    files["assets/bixbite/textures/item/boss_blade.png"] = png(blade())
    sounds = json.loads(files["assets/bixbite/sounds.json"])
    sounds["boss_roar"] = {"sounds": ["bixbite:boss_roar"]}
    files["assets/bixbite/sounds.json"] = json.dumps(sounds, indent=2).encode()
    files["assets/bixbite/sounds/boss_roar.ogg"] = ogg(roar())


# --------------------------------------------------------------------------- portail : flammes pourpres animées

PORTAL_FRAMES = 32


def portal_texture():
    """Texture animée du portail du Nether (lobby, et portails de la survie) : voile pourpre ondulant qui monte,
    étincelles roses. Motif périodique sur 16 px pour se raccorder d'un bloc à l'autre, boucle sur 32 images."""
    out = np.zeros((16 * PORTAL_FRAMES, 16, 4))
    rng = np.random.default_rng(5)
    yy, xx = np.mgrid[0:16, 0:16] / 16.0
    for f in range(PORTAL_FRAMES):
        p = f / PORTAL_FRAMES
        v = (0.55 * np.sin(2 * np.pi * (xx + 0.3 * np.sin(2 * np.pi * (yy + p))))
             + 0.45 * np.sin(2 * np.pi * (2 * yy + 2 * p + 0.25 * np.sin(2 * np.pi * xx))))
        t = (v + 1) / 2
        r = 70 + 185 * t ** 1.2
        g = 6 + 40 * t ** 3
        b = 22 + 60 * t ** 2
        a = 150 + 90 * t
        frame = np.stack([r, g, b, a], -1)
        for _ in range(3):
            x, y = rng.integers(0, 16, 2)
            frame[y, x] = (255, 170, 190, 255)
        out[f * 16:(f + 1) * 16] = frame
    return Image.fromarray(out.clip(0, 255).astype(np.uint8), "RGBA")


def portal_files(files):
    files["assets/minecraft/textures/block/nether_portal.png"] = png(portal_texture())
    files["assets/minecraft/textures/block/nether_portal.png.mcmeta"] = json.dumps(
        {"animation": {"frametime": 2, "interpolate": True}}, indent=2).encode()


# --------------------------------------------------------------------------- contours du pack : dalles runiques et esprits

DYE_RGB = [0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
           0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21]  # ordre de DyePalette (plugin)
FACINGS = ["down", "east", "north", "south", "up", "west"]
RUNES = [  # 10x10
    ["....##....", "...#..#...", "..#....#..", "....##....", "....##....", "....##....", "..######..", "....##....", "....##....", "....##...."],
    ["##......##", ".##....##.", "..##..##..", "...####...", "....##....", "....##....", "...####...", "..##..##..", ".##....##.", "##......##"],
    ["....##....", "....##....", "#...##...#", ".#..##..#.", "..#.##.#..", "...####...", "....##....", "...#..#...", "..#....#..", ".#......#."],
    [".########.", ".#......#.", ".#.####.#.", ".#.#..#.#.", ".#.#..#.#.", ".#.####.#.", ".#......#.", ".####.###.", "....#.#...", "....###..."],
]
RUNE_FRAMES = 6


def _rgb(hex_value):
    return np.array([(hex_value >> 16) & 255, (hex_value >> 8) & 255, hex_value & 255], dtype=float)


def rune_tile(color_index, rune_index):
    """Dalle de pierre sombre, rune lumineuse à la couleur de la teinte, halo ; 6 images qui pulsent."""
    color = _rgb(DYE_RGB[color_index])
    bright = color + (255 - color) * 0.45
    rng = np.random.default_rng(100 + rune_index)
    stone = 38 + rng.random((16, 16)) * 16
    base = np.stack([stone + 4, stone, stone + 2], -1)
    base[0, :] *= 1.35
    base[:, 0] *= 1.25
    base[15, :] *= 0.6
    base[:, 15] *= 0.7
    rune = np.zeros((16, 16), dtype=bool)
    for y, row in enumerate(RUNES[rune_index]):
        for x, ch in enumerate(row):
            rune[y + 3, x + 3] = ch == "#"
    halo = np.zeros_like(rune)
    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        halo |= np.roll(np.roll(rune, dy, 0), dx, 1)
    halo &= ~rune
    frames = []
    for f in range(RUNE_FRAMES):
        k = 0.72 + 0.28 * (0.5 + 0.5 * np.cos(2 * np.pi * f / RUNE_FRAMES))
        img = base.copy()
        img[halo] = img[halo] * 0.45 + color * 0.55 * k
        img[rune] = bright * k
        frames.append(np.concatenate([img, np.full((16, 16, 1), 255)], -1))
    return Image.fromarray(np.vstack(frames).clip(0, 255).astype(np.uint8), "RGBA")


def _variant_key(block, conditional, facing):
    return f"conditional={conditional},facing={facing}"


def rune_files(files):
    """Blockstates des blocs de commande (jamais présents en survie) redirigés vers les dalles runiques."""
    def models(index):
        return [{"model": f"bixbite:block/rune_{index}_{k}"} for k in range(len(RUNES))]

    chain, repeating = {}, {}
    i = 0
    for conditional in ("false", "true"):
        for facing in FACINGS:
            chain[_variant_key("chain", conditional, facing)] = models(i)
            i += 1
    for conditional in ("false", "true"):
        for n, facing in enumerate(FACINGS):
            index = 12 + n if conditional == "false" and n < 4 else 15
            repeating[_variant_key("repeating", conditional, facing)] = models(index)
    files["assets/minecraft/blockstates/chain_command_block.json"] = json.dumps({"variants": chain}, indent=2).encode()
    files["assets/minecraft/blockstates/repeating_command_block.json"] = json.dumps({"variants": repeating}, indent=2).encode()
    mcmeta = json.dumps({"animation": {"frametime": 4, "interpolate": True}}).encode()
    for c in range(16):
        for k in range(len(RUNES)):
            name = f"rune_{c}_{k}"
            files[f"assets/bixbite/textures/block/{name}.png"] = png(rune_tile(c, k))
            files[f"assets/bixbite/textures/block/{name}.png.mcmeta"] = mcmeta
            files[f"assets/bixbite/models/block/{name}.json"] = json.dumps(
                {"parent": "minecraft:block/cube_all", "textures": {"all": f"bixbite:block/{name}"}}).encode()


def spirit_sprites():
    """11 images de la particule « âme de sculk » : rune rouge qui brille puis s'efface en montant."""
    sprites = []
    glyph = RUNES[2]
    for f in range(11):
        img = np.zeros((10, 10, 4))
        fade = 1 - f / 11
        for y, row in enumerate(glyph):
            for x, ch in enumerate(row):
                if ch == "#":
                    img[y, x] = (255, 70 + 90 * fade, 90 + 60 * fade, 255 * fade ** 0.7)
        sprites.append(Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA"))
    return sprites


def spirit_files(files):
    names = []
    for i, sprite in enumerate(spirit_sprites()):
        files[f"assets/bixbite/textures/particle/spirit_{i}.png"] = png(sprite)
        names.append(f"bixbite:spirit_{i}")
    files["assets/minecraft/particles/sculk_soul.json"] = json.dumps({"textures": names}, indent=2).encode()


# --------------------------------------------------------------------------- aura : mur lumineux en dégradé

AURA_FRAMES = 8


def aura_texture():
    """Panneau blanc (teinté par la couleur de la faction) : brillant au sol, s'estompe vers le haut puis s'arrête net
    avant les tons sombres (couleur toujours pleine, seule l'opacité varie) ; reflets qui montent (8 images)."""
    top = 4                                         # lignes du haut laissées vides : fin du mur
    frames = []
    for f in range(AURA_FRAMES):
        img = np.zeros((16, 16, 4))
        for y in range(top, 16):
            h = (15 - y) / (15 - top)               # 0 au sol, 1 au sommet du mur
            shimmer = 0.5 + 0.5 * np.sin(2 * np.pi * (h * 2 - f / AURA_FRAMES))
            img[y, :, :3] = 255
            img[y, :, 3] = 235 - 120 * h + 15 * shimmer   # de ~240 au sol à ~125 au sommet
        img[15, :, 3] = 255
        frames.append(img)
    return Image.fromarray(np.vstack(frames).clip(0, 255).astype(np.uint8), "RGBA")


def aura_files(files):
    """Objet bixbite:aura_wall (composant item_model) : plan vertical double face, teinte = 1re couleur du custom_model_data."""
    files["assets/bixbite/items/aura_wall.json"] = json.dumps({"model": {
        "type": "minecraft:model", "model": "bixbite:item/aura_wall",
        "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 0xFFFFFF}]}}, indent=2).encode()
    face = {"uv": [0, 0, 16, 16], "texture": "#wall", "tintindex": 0}
    files["assets/bixbite/models/item/aura_wall.json"] = json.dumps({
        "textures": {"wall": "bixbite:item/aura_wall", "particle": "bixbite:item/aura_wall"},
        "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "shade": False, "faces": {"north": face, "south": face}}],
    }, indent=2).encode()
    files["assets/bixbite/textures/item/aura_wall.png"] = png(aura_texture())
    files["assets/bixbite/textures/item/aura_wall.png.mcmeta"] = json.dumps({"animation": {"frametime": 3, "interpolate": True}}).encode()
