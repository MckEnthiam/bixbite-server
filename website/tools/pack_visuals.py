"""Éléments visuels et sonores du pack Bixbite, tous dessinés ou synthétisés ici.

Chaque fonction renvoie un dict {chemin dans le zip: octets}. Les chemins couvrent les anciens clients (1.16.5)
et les récents (26.3) : un client ignore simplement les fichiers qu'il ne connaît pas.
"""
import io
import json
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np
from PIL import Image

# Caractères privés (zone Unicode réservée) utilisés par le plugin : à garder synchronisés avec Glyphs.java.
GLYPHS = {
    "logo": "",
    "logo_small": "",
    "gem": "",
    "leader": "",
    "officer": "",
    "member": "",
    "medal_1": "",
    "medal_2": "",
    "medal_3": "",
}

# Valeur de custom_model_data portée par la monnaie Bixbite (Currency.java).
CURRENCY_MODEL_DATA = 1


def png(im):
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def rgba(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# --------------------------------------------------------------------------- monnaie : modèle dédié

def currency_model(gem_png):
    """L'émeraude reste verte ; seule la monnaie (custom_model_data = 1) devient la gemme rouge."""
    legacy = {  # 1.14 à 1.21.3 : overrides par prédicat
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "minecraft:item/emerald"},
        "overrides": [{"predicate": {"custom_model_data": CURRENCY_MODEL_DATA}, "model": "bixbite:item/bixbite"}],
    }
    modern = {  # 1.21.4+ : définition d'objet avec range_dispatch
        "model": {
            "type": "minecraft:range_dispatch",
            "property": "minecraft:custom_model_data",
            "index": 0,
            "entries": [{"threshold": CURRENCY_MODEL_DATA, "model": {"type": "minecraft:model", "model": "bixbite:item/bixbite"}}],
            "fallback": {"type": "minecraft:model", "model": "minecraft:item/emerald"},
        }
    }
    gem_model = {"parent": "minecraft:item/generated", "textures": {"layer0": "bixbite:item/bixbite"}}
    return {
        "assets/minecraft/models/item/emerald.json": json.dumps(legacy, indent=2).encode(),
        "assets/minecraft/items/emerald.json": json.dumps(modern, indent=2).encode(),
        "assets/bixbite/models/item/bixbite.json": json.dumps(gem_model, indent=2).encode(),
        "assets/bixbite/textures/item/bixbite.png": gem_png,
    }


# --------------------------------------------------------------------------- barres de boss

BAR_COLORS = {  # ordre de la planche 1.16 (bars.png), une teinte par couleur de barre
    "pink": "#e05ab0", "blue": "#3d8fe0", "red": "#d8203a", "green": "#4fb83a",
    "yellow": "#e8b830", "purple": "#9a4ad8", "white": "#d8d4cc",
}
NOTCHES = (6, 10, 12, 20)
W = 182


def _shade(color, k):
    return tuple(int(max(0, min(255, c * k))) for c in color[:3]) + (255,)


def bar_background(color):
    """Fond : cadre de fer sombre, rainure teintée, rivets tous les 26 px."""
    c = rgba(color)
    img = np.zeros((5, W, 4), dtype=np.uint8)
    iron, iron_light = (34, 28, 30, 255), (70, 60, 58, 255)
    img[0, 1:W - 1] = iron_light
    img[4, 1:W - 1] = iron
    img[1:4, :] = iron
    img[2, 1:W - 1] = _shade(c, 0.22)
    img[1, 1:W - 1] = _shade(c, 0.16)
    img[3, 1:W - 1] = _shade(c, 0.12)
    for x in range(13, W - 1, 26):
        img[2, x] = (150, 128, 90, 255)
    return img


def bar_progress(color):
    """Remplissage : couleur vive avec reflet en haut, ombre en bas, léger martelage."""
    c = rgba(color)
    img = np.zeros((5, W, 4), dtype=np.uint8)
    img[0, 1:W - 1] = _shade(c, 0.45)
    img[4, 1:W - 1] = _shade(c, 0.35)
    img[1, :] = tuple(int(min(255, v * 0.6 + 255 * 0.4)) for v in c[:3]) + (255,)
    img[2, :] = _shade(c, 1.0)
    img[3, :] = _shade(c, 0.7)
    for x in range(0, W, 6):
        img[2, x] = _shade(c, 1.15)
    return img


def bar_notches(n):
    """Crans : traits verticaux sombres aux limites des segments."""
    img = np.zeros((5, W, 4), dtype=np.uint8)
    for i in range(1, n):
        x = round(i * W / n)
        img[1:4, x] = (10, 4, 6, 170)
    return img


def boss_bars():
    files = {}
    sheet = np.zeros((256, 256, 4), dtype=np.uint8)
    for i, (name, color) in enumerate(BAR_COLORS.items()):
        bg, pr = bar_background(color), bar_progress(color)
        sheet[i * 10:i * 10 + 5, :W] = bg
        sheet[i * 10 + 5:i * 10 + 10, :W] = pr
        base = "assets/minecraft/textures/gui/sprites/boss_bar/"
        files[base + f"{name}_background.png"] = png(Image.fromarray(bg, "RGBA"))
        files[base + f"{name}_progress.png"] = png(Image.fromarray(pr, "RGBA"))
    for j, n in enumerate(NOTCHES):
        notch = bar_notches(n)
        sheet[80 + j * 10:85 + j * 10, :W] = notch
        sheet[85 + j * 10:90 + j * 10, :W] = notch
        base = "assets/minecraft/textures/gui/sprites/boss_bar/"
        files[base + f"notched_{n}_background.png"] = png(Image.fromarray(notch, "RGBA"))
        files[base + f"notched_{n}_progress.png"] = png(Image.fromarray(notch, "RGBA"))
    files["assets/minecraft/textures/gui/bars.png"] = png(Image.fromarray(sheet, "RGBA"))
    return files


# --------------------------------------------------------------------------- soleil pourpre

def sun():
    """Disque pourpre et halo ; le noir est transparent dans le ciel (mélange additif)."""
    yy, xx = np.mgrid[0:32, 0:32]
    d = np.sqrt((xx - 15.5) ** 2 + (yy - 15.5) ** 2)
    img = np.zeros((32, 32, 4), dtype=np.uint8)
    img[:, :, 3] = 255
    glow = np.clip(1 - (d - 7) / 9, 0, 1) ** 2
    img[:, :, 0] = np.clip(120 * glow, 0, 255)
    img[:, :, 1] = np.clip(18 * glow, 0, 255)
    img[:, :, 2] = np.clip(30 * glow, 0, 255)
    disc = d <= 7.5
    img[disc] = (255, 70, 60, 255)
    img[d <= 5.5] = (255, 120, 90, 255)
    img[(d <= 3) & (xx < 15) & (yy < 15)] = (255, 200, 170, 255)
    data = png(Image.fromarray(img, "RGBA"))
    return {
        "assets/minecraft/textures/environment/sun.png": data,
        "assets/minecraft/textures/environment/celestial/sun.png": data,
    }


# --------------------------------------------------------------------------- police : icônes et logo

LETTERS = {
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "I": ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
}
OUTLINE = (42, 4, 10, 255)


def word_image(word, scale):
    """Lettres pixel dessinées ici, contour sombre, dégradé rouge vers rouge sombre."""
    gap = scale
    cols = sum(len(LETTERS[ch][0]) * scale + gap for ch in word) - gap
    h = 7 * scale
    img = np.zeros((h + 2, cols + 2, 4), dtype=np.uint8)
    x = 1
    for ch in word:
        rows = LETTERS[ch]
        for r, row in enumerate(rows):
            for c, px in enumerate(row):
                if px == "#":
                    img[1 + r * scale:1 + (r + 1) * scale, x + c * scale:x + (c + 1) * scale] = (1, 1, 1, 255)
        x += len(rows[0]) * scale + gap
    mask = img[:, :, 3] > 0
    out = np.zeros_like(img)
    # contour : tout voisin d'un pixel plein
    grown = mask.copy()
    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1), (-1, -1), (1, 1), (-1, 1), (1, -1)):
        grown |= np.roll(np.roll(mask, dy, 0), dx, 1)
    out[grown] = OUTLINE
    for y in range(img.shape[0]):
        t = y / max(1, img.shape[0] - 1)
        col = (int(255 - 70 * t), int(80 - 60 * t), int(90 - 60 * t), 255)
        out[y][mask[y]] = col
    top = mask & ~np.roll(mask, 1, 0)
    out[top] = (255, 170, 175, 255)
    return out


def logo_image(scale, gem_rows):
    word = word_image("BIXBITE", scale)
    gem = np.array(Image.open(io.BytesIO(gem_rows)).convert("RGBA"))
    size = word.shape[0]
    gem = np.array(Image.fromarray(gem, "RGBA").resize((size, size), Image.NEAREST))
    out = np.zeros((size, size + 2 + word.shape[1], 4), dtype=np.uint8)
    out[:, :size] = gem
    out[:, size + 2:] = word
    return Image.fromarray(out, "RGBA")


def medal(rank):
    """Médaille ronde avec chiffre 3x5, or / argent / bronze."""
    metal = {1: ("#ffd75a", "#b8861a"), 2: ("#e8eef2", "#8a96a0"), 3: ("#e89a5a", "#8a4a1a")}[rank]
    digits = {1: [".#.", "##.", ".#.", ".#.", "###"], 2: ["##.", "..#", ".#.", "#..", "###"], 3: ["##.", "..#", ".#.", "..#", "##."]}
    img = np.zeros((11, 11, 4), dtype=np.uint8)
    yy, xx = np.mgrid[0:11, 0:11]
    d = np.sqrt((xx - 5) ** 2 + (yy - 5) ** 2)
    img[d <= 5.4] = rgba("#2a1408")
    img[d <= 4.5] = rgba(metal[0])
    img[(d <= 4.5) & (yy + xx > 11)] = rgba(metal[1])
    for r, row in enumerate(digits[rank]):
        for c, ch in enumerate(row):
            if ch == "#":
                img[3 + r, 4 + c] = rgba("#2a1408")
    return Image.fromarray(img, "RGBA")


def font(icon_png):
    """Fournisseurs bitmap ajoutés à la police par défaut (les packs fusionnent leurs polices)."""
    files, providers = {}, []

    def add(name, image, height, ascent):
        path = f"bixbite:font/{name}.png"
        files[f"assets/bixbite/textures/font/{name}.png"] = png(image)
        providers.append({"type": "bitmap", "file": path, "height": height, "ascent": ascent, "chars": [GLYPHS[name]]})

    gem_png = icon_png("gem")
    add("logo", logo_image(2, gem_png), 16, 12)
    add("logo_small", logo_image(1, gem_png), 9, 8)
    for name, icon in (("gem", "gem"), ("leader", "crown"), ("officer", "swords"), ("member", "flag")):
        add(name, Image.open(io.BytesIO(icon_png(icon))), 8, 7)
    for rank in (1, 2, 3):
        add(f"medal_{rank}", medal(rank), 8, 7)
    files["assets/minecraft/font/default.json"] = json.dumps({"providers": providers}, indent=2, ensure_ascii=True).encode()
    return files


# --------------------------------------------------------------------------- sons synthétisés

RATE = 44100


def _env(n, attack, decay):
    t = np.arange(n) / RATE
    return np.minimum(1, t / attack) * np.exp(-t / decay)


def coin():
    """Deux coups de clochette (mi6 puis si6), partiels inharmoniques."""
    n = int(RATE * 0.9)
    out = np.zeros(n)
    for start, f in ((0.0, 1318.5), (0.085, 1975.5)):
        s = int(start * RATE)
        t = np.arange(n - s) / RATE
        tone = sum(a * np.sin(2 * np.pi * f * k * t) for k, a in ((1, 1.0), (2.76, 0.35), (5.4, 0.12)))
        out[s:] += tone * _env(n - s, 0.002, 0.18)
    return out


def fanfare():
    """Fanfare de cuivres : do, mi, sol puis do aigu tenu (harmoniques en dents de scie adoucies)."""
    notes = ((0.0, 523.3, 0.18), (0.2, 659.3, 0.18), (0.4, 784.0, 0.18), (0.6, 1046.5, 0.9))
    n = int(RATE * 1.7)
    out = np.zeros(n)
    for start, f, length in notes:
        s, m = int(start * RATE), int(length * RATE)
        t = np.arange(m) / RATE
        vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t)
        tone = sum(np.sin(2 * np.pi * f * k * t * vib) / k ** 1.3 for k in range(1, 9))
        env = np.minimum(1, t / 0.03) * np.minimum(1, (length - t) / 0.08)
        out[s:s + m] += tone * env
    return out


def ogg(samples):
    samples = samples / max(1e-9, np.abs(samples).max()) * 0.8
    pcm = (samples * 32767).astype(np.int16)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path, ogg_path = Path(tmp) / "s.wav", Path(tmp) / "s.ogg"
        with wave.open(str(wav_path), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(wav_path), "-c:a", "libvorbis", "-q:a", "4",
                        "-fflags", "+bitexact", "-flags:a", "+bitexact", "-map_metadata", "-1", str(ogg_path)], check=True)
        return ogg_path.read_bytes()


def sounds():
    defs = {name: {"sounds": [f"bixbite:{name}"]} for name in ("coin", "fanfare")}
    return {
        "assets/bixbite/sounds.json": json.dumps(defs, indent=2).encode(),
        "assets/bixbite/sounds/coin.ogg": ogg(coin()),
        "assets/bixbite/sounds/fanfare.ogg": ogg(fanfare()),
    }
