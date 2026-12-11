"""Dé géant du spawn : bloc de quartz affiché (custom_model_data 1) redessiné en dé blanc à points rouges, et son de
roulement."""

import json

import numpy as np
from PIL import Image

from pack_visuals import RATE, ogg, png

DICE_MODEL_DATA = 1
PIPS = {  # positions des points sur une grille 3x3 (colonne, ligne)
    1: [(1, 1)],
    2: [(0, 0), (2, 2)],
    3: [(0, 0), (1, 1), (2, 2)],
    4: [(0, 0), (2, 0), (0, 2), (2, 2)],
    5: [(0, 0), (2, 0), (1, 1), (0, 2), (2, 2)],
    6: [(0, 0), (2, 0), (0, 1), (2, 1), (0, 2), (2, 2)],
}


def dice_face(n):
    """Face 32x32 : ivoire, bord arrondi ombré, points rouges Bixbite en creux."""
    size = 32
    img = np.zeros((size, size, 4))
    for y in range(size):
        for x in range(size):
            edge = min(x, y, size - 1 - x, size - 1 - y)
            shade = 0.78 + 0.22 * min(1, edge / 3)
            img[y, x] = (250 * shade, 246 * shade, 236 * shade, 255)
    for col, row in PIPS[n]:
        px, py = 7 + col * 9, 7 + row * 9
        for y in range(size):
            for x in range(size):
                d = np.hypot(x + 0.5 - px - 0.5, y + 0.5 - py - 0.5)
                if d <= 3.3:
                    k = 0.75 + 0.25 * min(1, (3.3 - d) / 1.5)
                    img[y, x, :3] = (215 * k, 25 * k, 40 * k)
                elif d <= 4.1:
                    img[y, x, :3] *= 0.85
    return Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGBA")


def dice_files(files):
    faces = {"north": 1, "south": 6, "east": 2, "west": 5, "up": 3, "down": 4}
    model = {
        "textures": {f"f{n}": f"bixbite:block/dice_{n}" for n in range(1, 7)} | {"particle": "bixbite:block/dice_1"},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "shade": False,
                      "faces": {side: {"uv": [0, 0, 16, 16], "texture": f"#f{n}"} for side, n in faces.items()}}],
        "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.625, 0.625, 0.625]}},
    }
    files["assets/bixbite/models/item/dice.json"] = json.dumps(model, indent=2).encode()
    for n in range(1, 7):
        files[f"assets/bixbite/textures/block/dice_{n}.png"] = png(dice_face(n))
    files["assets/minecraft/models/item/quartz_block.json"] = json.dumps({
        "parent": "minecraft:block/quartz_block",
        "overrides": [{"predicate": {"custom_model_data": DICE_MODEL_DATA}, "model": "bixbite:item/dice"}],
    }, indent=2).encode()
    files["assets/minecraft/items/quartz_block.json"] = json.dumps({"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": DICE_MODEL_DATA, "model": {"type": "minecraft:model", "model": "bixbite:item/dice"}}],
        "fallback": {"type": "minecraft:model", "model": "minecraft:block/quartz_block"},
    }}, indent=2).encode()
    sounds = json.loads(files["assets/bixbite/sounds.json"])
    sounds["dice"] = {"sounds": ["bixbite:dice"]}
    files["assets/bixbite/sounds.json"] = json.dumps(sounds, indent=2).encode()
    files["assets/bixbite/sounds/dice.ogg"] = ogg(dice_roll())


def dice_roll():
    """Dé qui roule : chocs boisés de plus en plus rapprochés et faibles, puis un dernier rebond."""
    out = np.zeros(int(RATE * 1.4))
    rng = np.random.default_rng(11)
    t0, gap, amp = 0.0, 0.16, 1.0
    while t0 < 1.2 and amp > 0.08:
        n = int(0.05 * RATE)
        t = np.arange(n) / RATE
        f = 700 + rng.random() * 500
        hit = (np.sin(2 * np.pi * f * t) + 0.6 * np.sin(2 * np.pi * f * 2.3 * t)) * np.exp(-t / 0.012)
        hit += rng.uniform(-1, 1, n) * np.exp(-t / 0.004) * 0.6
        s = int(t0 * RATE)
        out[s:s + n] += hit[:len(out) - s] * amp
        t0 += gap
        gap *= 0.82
        amp *= 0.86
    return out
