"""Lucky Island : l'éponge devient un lucky block (or, point d'interrogation, reflet qui balaie la face, animé) et
son d'ouverture (arpège scintillant)."""

import json

import numpy as np
from PIL import Image

from pack_visuals import RATE, ogg, png

QUESTION = [  # 6 x 9, point d'interrogation
    ".####.",
    "##..##",
    "....##",
    "...##.",
    "..##..",
    "..##..",
    "......",
    "..##..",
    "..##..",
]
FRAMES = 12


def lucky_frame(k):
    """Face 16x16 : or chaud, bord biseauté, « ? » blanc à contour sombre, reflet diagonal à la position k."""
    size = 16
    img = np.zeros((size, size, 4))
    for y in range(size):
        for x in range(size):
            edge = min(x, y, size - 1 - x, size - 1 - y)
            base = np.array([255, 196, 30]) if edge >= 1 else np.array([196, 120, 10])
            if edge == 1:
                base = np.array([255, 226, 90]) if (x == 1 or y == 1) else np.array([222, 150, 14])
            grain = 1 + 0.05 * np.sin(x * 2.1 + y * 1.3)
            img[y, x] = (*(base * grain), 255)
    # reflet : bande diagonale qui traverse la face pendant la première moitié de l'animation
    band = -8 + k * 3.2
    for y in range(size):
        for x in range(size):
            d = abs((x + y) / 2 - band)
            if d < 1.6 and min(x, y, size - 1 - x, size - 1 - y) >= 1:
                img[y, x, :3] = img[y, x, :3] + (255 - img[y, x, :3]) * (0.65 * (1 - d / 1.6))
    ox, oy = 5, 3
    glyph = [(ox + c, oy + r) for r, row in enumerate(QUESTION) for c, ch in enumerate(row) if ch == "#"]
    for gx, gy in glyph:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (gx + dx, gy + dy) not in glyph:
                img[gy + dy, gx + dx, :3] = (120, 60, 0)
    pulse = 0.88 + 0.12 * np.cos(2 * np.pi * k / FRAMES)
    for gx, gy in glyph:
        img[gy, gx, :3] = (255 * pulse, 255 * pulse, 245 * pulse)
    return img


def lucky_files(files):
    strip = np.concatenate([lucky_frame(k) for k in range(FRAMES)], axis=0)
    files["assets/minecraft/textures/block/sponge.png"] = png(Image.fromarray(strip.clip(0, 255).astype(np.uint8), "RGBA"))
    files["assets/minecraft/textures/block/sponge.png.mcmeta"] = json.dumps(
        {"animation": {"frametime": 2, "interpolate": False}}, indent=2).encode()
    sounds = json.loads(files["assets/bixbite/sounds.json"])
    sounds["lucky"] = {"sounds": ["bixbite:lucky"]}
    files["assets/bixbite/sounds.json"] = json.dumps(sounds, indent=2).encode()
    files["assets/bixbite/sounds/lucky.ogg"] = ogg(sparkle())


def sparkle():
    """Arpège majeur montant de clochettes, puis un scintillement aigu."""
    out = np.zeros(int(RATE * 1.1))
    notes = [523.25, 659.25, 783.99, 1046.5, 1318.5]
    for i, f in enumerate(notes):
        n = int(0.6 * RATE)
        t = np.arange(n) / RATE
        tone = (np.sin(2 * np.pi * f * t) + 0.35 * np.sin(2 * np.pi * f * 2.01 * t) + 0.15 * np.sin(2 * np.pi * f * 3.98 * t))
        tone *= np.minimum(1, t / 0.004) * np.exp(-t / 0.18)
        s = int(i * 0.07 * RATE)
        out[s:s + n] += tone[:len(out) - s] * (0.7 + 0.08 * i)
    rng = np.random.default_rng(5)
    for _ in range(14):
        n = int(0.08 * RATE)
        t = np.arange(n) / RATE
        f = 2600 + rng.random() * 2400
        s = int((0.35 + rng.random() * 0.5) * RATE)
        out[s:s + n] += np.sin(2 * np.pi * f * t) * np.exp(-t / 0.02) * 0.25
    return out
