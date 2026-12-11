#!/usr/bin/env python3
"""Construit le resource pack Bixbite (optionnel) : public/pack/bixbite-pack.zip.

Contenu, tout dessiné ou synthétisé ici (voir aussi pack_visuals.py) :
- monnaie : seule l'émeraude portant custom_model_data = 1 (la monnaie Bixbite) devient la gemme rouge ;
- barres de boss (planche 1.16 et sprites 26.3), soleil pourpre, icônes de police, sons « coin » et « fanfare » ;
- generic_54.png : menus coffre en parchemin, cases en bois, cadre brun (même géométrie que l'interface vanilla,
  chemin identique de la 1.16.5 à la 26.3) ;
- pack.png : icône du pack.
Le zip est déterministe (dates fixes, ordre fixe) : son SHA-1 ne change que si le contenu change.

Usage : python3 tools/build-pack.py   (depuis website/, après generate-assets.py)
"""
import hashlib
import importlib.util
import io
import json
import zipfile
from pathlib import Path

import sys

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import pack_visuals  # noqa: E402
import title_font  # noqa: E402
import identity_visuals  # noqa: E402
import castle_visuals  # noqa: E402
import vibrant  # noqa: E402
import spawn_visuals  # noqa: E402
import lucky_visuals  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "public" / "pack"

spec = importlib.util.spec_from_file_location("assets", Path(__file__).with_name("generate-assets.py"))
assets = importlib.util.module_from_spec(spec)
spec.loader.exec_module(assets)

RNG = np.random.default_rng(2026)

# Pack formats : 1.16.5 = 6 (pack_format lu par les anciens clients), 26.3 = 97.1 (version.json du jeu).
# max_format large : les versions futures ne marquent pas le pack « incompatible ».
MCMETA = {
    "pack": {
        "description": {"text": "Bixbite", "color": "dark_red", "bold": True},
        "pack_format": 6,
        "supported_formats": {"min_inclusive": 6, "max_inclusive": 200},
        "min_format": 6,
        "max_format": 200,
    }
}


def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def sprite(rows, scale=1):
    img = np.zeros((16, 16, 4), dtype=np.uint8)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img[y, x] = (*hex_rgb(assets.PALETTE[ch]), 255)
    im = Image.fromarray(img, "RGBA")
    return im.resize((16 * scale, 16 * scale), Image.NEAREST) if scale > 1 else im


# --------------------------------------------------------------------------- menu coffre

OUTLINE = (42, 20, 8)
LIGHT = (255, 241, 208)
SHADOW = (110, 74, 34)
SLOT_DARK = (58, 36, 16)
SLOT_LIGHT = (240, 222, 180)


def parchment_fill(w, h):
    n = assets.fbm(256, RNG, 4, 8)[:h, :w]
    t = 0.86 + n * 0.12
    return np.stack([224 * t, 204 * t, 160 * t], axis=-1)


def slot_fill():
    n = assets.fbm(256, RNG, 3, 32)[:16, :16]
    t = 0.85 + n * 0.25
    return np.stack([128 * t, 90 * t, 52 * t], axis=-1)


# Coins 5x5 du cadre (contour K, reflet W, ombre S, fond B, transparent .), même géométrie que l'interface du jeu.
CORNERS = {
    "tl": ["..KKK", ".KWWW", "KWWWW", "KWWWB", "KWWBB"],
    "tr": ["KK...", "WWK..", "WWBK.", "BBSSK", "BBSSK"],
    "bl": ["KWWBB", "KWWBB", ".KBSS", "..KSS", "...KK"],
    "br": ["BBSSK", "BSSSK", "SSSSK", "SSSK.", "KKK.."],
}


def panel(img, alpha, x0, y0, w, h):
    """Cadre de panneau : contour 1 px, reflet 2 px en haut et à gauche, ombre 2 px en bas et à droite."""
    x1, y1 = x0 + w - 1, y0 + h - 1
    img[y0:y1 + 1, x0:x1 + 1] = parchment_fill(w, h)
    alpha[y0:y1 + 1, x0:x1 + 1] = 255
    img[y0, x0:x1 + 1] = OUTLINE
    img[y1, x0:x1 + 1] = OUTLINE
    img[y0:y1 + 1, x0] = OUTLINE
    img[y0:y1 + 1, x1] = OUTLINE
    img[y0 + 1:y0 + 3, x0 + 1:x1 - 2] = LIGHT
    img[y0 + 1:y1 - 2, x0 + 1:x0 + 3] = LIGHT
    img[y1 - 2:y1, x0 + 3:x1] = SHADOW
    img[y0 + 3:y1, x1 - 2:x1] = SHADOW
    colors = {"K": OUTLINE, "W": LIGHT, "S": SHADOW}
    for key, (cx, cy) in {"tl": (x0, y0), "tr": (x1 - 4, y0), "bl": (x0, y1 - 4), "br": (x1 - 4, y1 - 4)}.items():
        for dy, row in enumerate(CORNERS[key]):
            for dx, ch in enumerate(row):
                if ch == ".":
                    alpha[cy + dy, cx + dx] = 0
                elif ch in colors:
                    img[cy + dy, cx + dx] = colors[ch]


def slot(img, x, y):
    img[y, x:x + 18] = SLOT_DARK
    img[y:y + 18, x] = SLOT_DARK
    img[y + 17, x + 1:x + 18] = SLOT_LIGHT
    img[y + 1:y + 18, x + 17] = SLOT_LIGHT
    fill = slot_fill()
    img[y + 1:y + 17, x + 1:x + 17] = fill
    img[y, x + 17] = fill.mean(axis=(0, 1))
    img[y + 17, x] = fill.mean(axis=(0, 1))


def chest_gui():
    img = np.zeros((256, 256, 3))
    alpha = np.zeros((256, 256), dtype=np.uint8)
    panel(img, alpha, 0, 0, 176, 222)
    for row in range(6):
        for col in range(9):
            slot(img, 7 + col * 18, 17 + row * 18)
    for row in range(3):
        for col in range(9):
            slot(img, 7 + col * 18, 139 + row * 18)
    for col in range(9):
        slot(img, 7 + col * 18, 197)
    rgba = np.dstack([np.clip(img, 0, 255).astype(np.uint8), alpha])
    return Image.fromarray(rgba, "RGBA")


# --------------------------------------------------------------------------- icône du pack

def pack_icon():
    leather = Image.open(ROOT / "public" / "assets" / "leather.png").convert("RGBA").resize((128, 128))
    gem = sprite(assets.ICONS["gem"], 7)
    leather.alpha_composite(gem, (8, 15))
    return leather


def server_icon():
    """Icône 64x64 de la liste des serveurs (envoyée par le plugin) : gemme pixel sur halo pourpre, fond transparent."""
    gem = np.array(sprite(assets.ICONS["gem"], 3).crop((0, 0, 64, 64))).astype(float)
    alpha = gem[:, :, 3] > 0
    ys, xs = np.nonzero(alpha)
    yy, xx = np.mgrid[0:64, 0:64]
    cy, cx = (ys.min() + ys.max()) / 2, (xs.min() + xs.max()) / 2
    d = np.hypot(yy - 32, xx - 32)
    glow = np.clip(1 - d / 32, 0, 1) ** 1.6
    out = np.zeros((64, 64, 4))
    out[:, :, 0], out[:, :, 1], out[:, :, 2], out[:, :, 3] = 200, 20, 40, glow * 150
    shifted = np.zeros_like(gem)
    dy, dx = int(round(32 - cy)), int(round(32 - cx))
    shifted[max(0, dy):64 + min(0, dy), max(0, dx):64 + min(0, dx)] = gem[max(0, -dy):64 - max(0, dy), max(0, -dx):64 - max(0, dx)]
    mask = shifted[:, :, 3] > 0
    out[mask] = shifted[mask]
    return Image.fromarray(out.clip(0, 255).astype(np.uint8), "RGBA")


# --------------------------------------------------------------------------- zip déterministe

def png_bytes(im):
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def build():
    files = {
        "pack.mcmeta": (json.dumps(MCMETA, indent=2, ensure_ascii=False) + "\n").encode(),
        "pack.png": png_bytes(pack_icon()),
        "assets/minecraft/textures/gui/container/generic_54.png": png_bytes(chest_gui()),
    }
    icon_png = lambda name: png_bytes(sprite(assets.ICONS[name]))  # noqa: E731
    files.update(pack_visuals.currency_model(icon_png("gem")))
    files.update(pack_visuals.boss_bars())
    files.update(pack_visuals.sun())
    files.update(pack_visuals.font(icon_png))
    files.update(pack_visuals.sounds())
    files.update(title_font.files())
    identity_visuals.emblem_files(files)
    identity_visuals.boss_files(files)
    identity_visuals.portal_files(files)
    identity_visuals.rune_files(files)
    identity_visuals.spirit_files(files)
    identity_visuals.aura_files(files)
    castle_visuals.tower_files(files)
    castle_visuals.sfx_files(files)
    castle_visuals.exit_files(files)
    spawn_visuals.dice_files(files)
    print(f"vibrant : {vibrant.vibrant_files(files)} textures vanilla ravivées")
    lucky_visuals.lucky_files(files)  # après vibrant : remplace l'éponge
    OUT.mkdir(parents=True, exist_ok=True)
    target = OUT / "bixbite-pack.zip"
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as zf:
        for name in sorted(files):
            info = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            zf.writestr(info, files[name])
    # aperçus pour la page /pack du site
    preview = ROOT / "public" / "assets" / "pack"
    preview.mkdir(parents=True, exist_ok=True)
    chest_gui().crop((0, 0, 176, 222)).save(preview / "chest.png", optimize=True)
    sprite(assets.ICONS["gem"]).save(preview / "gem.png", optimize=True)
    for name in ("logo", "medal_1", "medal_2", "medal_3"):
        (preview / f"{name}.png").write_bytes(files[f"assets/bixbite/textures/font/{name}.png"])
    bars = Image.open(io.BytesIO(files["assets/minecraft/textures/gui/bars.png"])).crop((0, 0, 182, 70))
    bars.save(preview / "bars.png", optimize=True)
    sample = np.array(title_font.preview("Fin de la semaine", 1)).astype(float)
    sample[:, :, 1] *= 0.67
    sample[:, :, 2] *= 0.0
    Image.fromarray(sample.clip(0, 255).astype(np.uint8), "RGBA").save(preview / "font.png", optimize=True)
    emblems = Image.new("RGBA", (len(identity_visuals.EMBLEMS) * 10 - 2, 8))
    for i, rows in enumerate(identity_visuals.EMBLEMS.values()):
        emblems.paste(identity_visuals.emblem_image(rows), (i * 10, 0))
    emblems.save(preview / "emblems.png", optimize=True)
    identity_visuals.blade().save(preview / "blade.png", optimize=True)
    identity_visuals.portal_texture().crop((0, 0, 16, 16)).save(preview / "portal.png", optimize=True)
    runes = Image.new("RGBA", (4 * 18 - 2, 16))
    for k, c in enumerate((1, 14, 3, 5)):
        runes.paste(identity_visuals.rune_tile(c, k).crop((0, 0, 16, 16)), (k * 18, 0))
    runes.save(preview / "runes.png", optimize=True)
    identity_visuals.mask_front().save(preview / "mask.png", optimize=True)
    (preview / "sun.png").write_bytes(files["assets/minecraft/textures/environment/sun.png"])
    server_icon().save(ROOT.parent / "plugin" / "src" / "main" / "resources" / "server-icon.png", optimize=True)
    sha1 = hashlib.sha1(target.read_bytes()).hexdigest()
    print("écrit", target.relative_to(ROOT), target.stat().st_size, "octets, sha1", sha1)
    return files


if __name__ == "__main__":
    build()
