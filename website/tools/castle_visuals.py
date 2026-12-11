"""Bloc castle (lodestone redessinée en tour noire à l'œil incandescent) et effets sonores du serveur."""

import json

import numpy as np
from PIL import Image

from pack_visuals import RATE, ogg, png

# --------------------------------------------------------------------------- tour à l'œil

TOWER_MODEL_DATA = 1


def tower_stone():
    """Roche noire veinée de braise."""
    rng = np.random.default_rng(7)
    v = 22 + rng.random((16, 16)) * 20
    img = np.stack([v + 3, v, v - 1, np.full((16, 16), 255)], -1)
    for x0, y0, length in ((3, 2, 6), (11, 7, 5), (6, 11, 4)):
        for k in range(length):
            x, y = (x0 + k // 2) % 16, (y0 + k) % 16
            img[y, x, :3] = (230, 90 + 25 * (k % 2), 20)
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def tower_eye():
    """Œil de feu : orange au bord, jaune au centre, pupille fendue noire."""
    img = np.zeros((16, 16, 4))
    for y in range(16):
        for x in range(16):
            r = np.hypot((x - 7.5) / 7.5, (y - 7.5) / 5.5)
            if r > 1:
                continue
            k = 1 - r
            img[y, x] = (255, 70 + 160 * k, 20 + 80 * k ** 2, 255)
            if abs(x - 7.5) < 1.2 * (1 - abs(y - 7.5) / 8) + 0.3:
                img[y, x, :3] = (15, 5, 5)
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def _faces(fr, to, texture, emissive=False):
    size = [to[i] - fr[i] for i in range(3)]
    def uv(w, h):
        return [0, 0, min(16, w), min(16, h)]
    faces = {
        "north": {"uv": uv(size[0], size[1]), "texture": texture},
        "south": {"uv": uv(size[0], size[1]), "texture": texture},
        "east": {"uv": uv(size[2], size[1]), "texture": texture},
        "west": {"uv": uv(size[2], size[1]), "texture": texture},
        "up": {"uv": uv(size[0], size[2]), "texture": texture},
        "down": {"uv": uv(size[0], size[2]), "texture": texture},
    }
    element = {"from": fr, "to": to, "faces": faces}
    if emissive:
        for face in faces.values():
            face["uv"] = [0, 0, 16, 16]
        element["light_emission"] = 15
        element["shade"] = False
    return element


def tower_model():
    s = "#stone"
    elements = [
        _faces([1, 0, 1], [15, 3, 15], s),
        _faces([2, 3, 2], [14, 6, 14], s),
        _faces([4, 6, 4], [12, 16, 12], s),
        _faces([5, 16, 5], [11, 23, 11], s),
        _faces([6, 23, 6], [10, 27, 10], s),
    ]
    for x, z in ((1, 1), (12, 1), (1, 12), (12, 12)):   # tourelles d'angle
        elements.append(_faces([x, 3, z], [x + 3, 10, z + 3], s))
        elements.append(_faces([x + 1, 10, z + 1], [x + 2, 12, z + 2], s))
    for x0 in (4, 10.5):                                 # deux cornes
        elements.append(_faces([x0, 26, 7], [x0 + 1.5, 30, 9], s))
    elements.append(_faces([3, 28.5, 7.5], [4, 32, 8.5], s))
    elements.append(_faces([12, 28.5, 7.5], [13, 32, 8.5], s))
    elements.append(_faces([5.5, 27, 7.5], [10.5, 30.6, 8.5], "#eye", emissive=True))
    return {
        "textures": {"stone": "bixbite:block/tower_stone", "eye": "bixbite:block/tower_eye", "particle": "bixbite:block/tower_stone"},
        "elements": elements,
    }


def tower_files(files):
    model = tower_model()
    files["assets/bixbite/models/block/castle_tower.json"] = json.dumps(model, indent=2).encode()
    item = dict(model)
    item["display"] = {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -3.5, 0], "scale": [0.42, 0.42, 0.42]},
        "ground": {"translation": [0, 2, 0], "scale": [0.25, 0.25, 0.25]},
        "fixed": {"scale": [0.4, 0.4, 0.4]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_lefthand": {"rotation": [0, 45, 0], "scale": [0.3, 0.3, 0.3]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
        "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
    }
    files["assets/bixbite/models/item/castle_tower.json"] = json.dumps(item, indent=2).encode()
    files["assets/bixbite/textures/block/tower_stone.png"] = png(tower_stone())
    files["assets/bixbite/textures/block/tower_eye.png"] = png(tower_eye())
    # toutes les lodestones posées deviennent des tours (bloc rare, réservé de fait au bloc castle)
    files["assets/minecraft/blockstates/lodestone.json"] = json.dumps(
        {"variants": {"": {"model": "bixbite:block/castle_tower"}}}, indent=2).encode()
    # objet : seul le bloc castle (custom_model_data 1) devient la tour
    files["assets/minecraft/models/item/lodestone.json"] = json.dumps({
        "parent": "minecraft:block/lodestone",
        "overrides": [{"predicate": {"custom_model_data": TOWER_MODEL_DATA}, "model": "bixbite:item/castle_tower"}],
    }, indent=2).encode()
    files["assets/minecraft/items/lodestone.json"] = json.dumps({"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": TOWER_MODEL_DATA, "model": {"type": "minecraft:model", "model": "bixbite:item/castle_tower"}}],
        "fallback": {"type": "minecraft:model", "model": "minecraft:block/lodestone"},
    }}, indent=2).encode()


# --------------------------------------------------------------------------- effets sonores

def _t(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def _noise(n, seed):
    return np.random.default_rng(seed).uniform(-1, 1, n)


def _lowpass(x, k):
    out = np.empty_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc += k * (v - acc)
        out[i] = acc
    return out


def click():
    t = _t(0.06)
    return np.sin(2 * np.pi * 2600 * t) * np.exp(-t / 0.008) + 0.3 * _noise(len(t), 1) * np.exp(-t / 0.003)


def open_menu():
    t = _t(0.35)
    whoosh = _lowpass(_noise(len(t), 2), 0.08) * np.sin(np.pi * t / t[-1]) * 3
    chime = 0.25 * np.sin(2 * np.pi * 880 * t) * np.exp(-(t - 0.12).clip(0) / 0.1) * (t > 0.12)
    return whoosh + chime


def deny():
    out = np.zeros(int(RATE * 0.32))
    for start, f in ((0.0, 233.1), (0.13, 174.6)):
        t = _t(0.18)
        s = int(start * RATE)
        tone = np.sign(np.sin(2 * np.pi * f * t)) * 0.5 + np.sin(2 * np.pi * f * t)
        out[s:s + len(t)] += _lowpass(tone, 0.25) * np.exp(-t / 0.09)
    return out


def ping():
    t = _t(0.7)
    return sum(a * np.sin(2 * np.pi * 1567.98 * k * t) for k, a in ((1, 1), (2.0, 0.3), (3.01, 0.1))) * np.exp(-t / 0.2)


def kill():
    t = _t(0.8)
    bell = sum(a * np.sin(2 * np.pi * 1174.7 * k * t) for k, a in ((1, 1), (2.76, 0.5), (5.4, 0.25))) * np.exp(-t / 0.25)
    crack = _noise(len(t), 3) * np.exp(-t / 0.015)
    sub = np.sin(2 * np.pi * 70 * t) * np.exp(-t / 0.12)
    return bell + crack + sub


def death():
    t = _t(1.6)
    f = 110 * np.exp(-t * 0.45)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    tone = np.sin(phase) + 0.5 * np.sin(2 * phase + 0.3) + 0.3 * np.sin(3.02 * phase)
    return tone * np.minimum(1, t / 0.05) * np.exp(-t / 0.7)


def gong():
    t = _t(3.0)
    partials = ((1.0, 1.0), (1.48, 0.6), (2.09, 0.45), (2.94, 0.3), (3.62, 0.2), (4.7, 0.1))
    tone = sum(a * np.sin(2 * np.pi * 98 * k * t + 0.5 * np.sin(2 * np.pi * 0.7 * t)) * np.exp(-t / (1.4 / k ** 0.5))
               for k, a in partials)
    hit = _lowpass(_noise(len(t), 4), 0.2) * np.exp(-t / 0.02)
    return tone + hit


def alarm():
    out = np.zeros(int(RATE * 1.8))
    for i in range(4):
        f = 466.2 if i % 2 == 0 else 349.2
        t = _t(0.4)
        s = int(i * 0.42 * RATE)
        saw = sum(np.sin(2 * np.pi * f * k * t) / k for k in range(1, 7))
        out[s:s + len(t)] += saw * np.minimum(1, t / 0.02) * np.minimum(1, (0.4 - t) / 0.05)
    return out


def portal():
    t = _t(1.1)
    f = 260 * np.exp(t * 1.3)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    shimmer = np.sin(phase) + 0.6 * np.sin(phase * 1.503) + 0.4 * np.sin(phase * 2.01)
    sub = np.sin(2 * np.pi * 55 * t)
    return (shimmer * 0.6 + sub * 0.5) * np.sin(np.pi * t / t[-1]) ** 0.7


SFX = {"click": click, "open": open_menu, "deny": deny, "ping": ping, "kill": kill,
       "death": death, "gong": gong, "alarm": alarm, "portal": portal}


def sfx_files(files):
    sounds = json.loads(files["assets/bixbite/sounds.json"])
    for name, synth in SFX.items():
        sounds[name] = {"sounds": [f"bixbite:{name}"]}
        files[f"assets/bixbite/sounds/{name}.ogg"] = ogg(synth())
    files["assets/bixbite/sounds.json"] = json.dumps(sounds, indent=2).encode()


# --------------------------------------------------------------------------- arche de sortie des châteaux

EXIT_MODEL_DATA = 1


def exit_portal_frames(n=16):
    """Voile de portail animé : spirale rouge et rose qui tourne, cœur clair."""
    frames = []
    for k in range(n):
        img = np.zeros((16, 16, 4))
        for y in range(16):
            for x in range(16):
                dx, dy = (x - 7.5) / 8, (y - 7.5) / 8
                r = np.hypot(dx, dy)
                a = np.arctan2(dy, dx)
                swirl = 0.5 + 0.5 * np.sin(a * 3 + r * 9 - k * 2 * np.pi / n)
                glow = max(0.0, 1 - r)
                img[y, x] = (140 + 115 * swirl, 15 + 45 * swirl * glow + 150 * glow ** 3, 20 + 35 * swirl + 60 * glow ** 3, 210 + 45 * glow)
        frames.append(img)
    return Image.fromarray(np.concatenate(frames, 0).clip(0, 255).astype(np.uint8), "RGBA")


def exit_model():
    s = "#stone"
    e = [
        _faces([-5, 0, 4], [0, 2, 12], s), _faces([16, 0, 4], [21, 2, 12], s),          # socles
        _faces([-4, 2, 5], [-1, 18, 11], s), _faces([17, 2, 5], [20, 18, 11], s),       # piliers
        _faces([-5, 18, 4.5], [21, 21, 11.5], s),                                        # linteau
        _faces([-2, 21, 5], [18, 23, 11], s),
        _faces([5, 23, 5.5], [11, 26, 10.5], s),                                         # clé de voûte
        _faces([-1, 0, 7.5], [17, 18, 8.5], "#portal", emissive=True),                   # voile
        _faces([-3, 5, 4.6], [-2, 15, 5], "#glow", emissive=True),                      # runes des piliers
        _faces([18, 5, 4.6], [19, 15, 5], "#glow", emissive=True),
        _faces([7, 24, 5.1], [9, 25.5, 5.5], "#glow", emissive=True),
    ]
    return {
        "textures": {"stone": "bixbite:block/tower_stone", "portal": "bixbite:block/exit_portal",
                     "glow": "bixbite:block/tower_eye", "particle": "bixbite:block/tower_stone"},
        "elements": e,
    }


def exit_files(files):
    files["assets/bixbite/models/item/castle_exit.json"] = json.dumps(exit_model(), indent=2).encode()
    files["assets/bixbite/textures/block/exit_portal.png"] = png(exit_portal_frames())
    files["assets/bixbite/textures/block/exit_portal.png.mcmeta"] = json.dumps(
        {"animation": {"frametime": 2, "interpolate": True}}, indent=2).encode()
    files["assets/minecraft/models/item/crying_obsidian.json"] = json.dumps({
        "parent": "minecraft:block/crying_obsidian",
        "overrides": [{"predicate": {"custom_model_data": EXIT_MODEL_DATA}, "model": "bixbite:item/castle_exit"}],
    }, indent=2).encode()
    files["assets/minecraft/items/crying_obsidian.json"] = json.dumps({"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": EXIT_MODEL_DATA, "model": {"type": "minecraft:model", "model": "bixbite:item/castle_exit"}}],
        "fallback": {"type": "minecraft:model", "model": "minecraft:block/crying_obsidian"},
    }}, indent=2).encode()
