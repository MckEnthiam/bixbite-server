"""Textures vanilla plus vibrantes : saturation et contraste relevés sur les blocs, objets, entités, particules,
tableaux et palettes de biomes (herbe, feuillage). Source : le jar du client Minecraft (variable BIXBITE_MC_JAR,
sinon celui de Prism Launcher). Les textures déjà redessinées par Bixbite ne sont pas touchées."""

import io
import os
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

from pack_visuals import png

DEFAULT_JAR = Path.home() / ".local/share/PrismLauncher/libraries/com/mojang/minecraft/26.3/minecraft-26.3-client.jar"
FOLDERS = ("block", "item", "entity", "particle", "painting", "colormap")
SATURATION = 1.45
CONTRAST = 1.10
BRIGHTNESS = 1.04


def vibrant(image):
    """Saturation relevée (écart à la luminance), léger contraste autour du gris moyen, alpha intact."""
    rgba = np.asarray(image.convert("RGBA")).astype(float)
    rgb, alpha = rgba[..., :3], rgba[..., 3:]
    luma = (rgb @ np.array([0.299, 0.587, 0.114]))[..., None]
    rgb = luma + (rgb - luma) * SATURATION
    rgb = (rgb - 128) * CONTRAST + 128
    rgb = rgb * BRIGHTNESS
    return Image.fromarray(np.concatenate([rgb.clip(0, 255), alpha], -1).astype(np.uint8), "RGBA")


def client_jar():
    path = Path(os.environ.get("BIXBITE_MC_JAR", DEFAULT_JAR))
    return path if path.is_file() else None


def vibrant_files(files):
    """Ajoute les textures vibrantes absentes de files ; renvoie leur nombre (0 sans jar client)."""
    jar = client_jar()
    if jar is None:
        print("vibrant : jar du client introuvable (BIXBITE_MC_JAR), textures vanilla laissées telles quelles")
        return 0
    count = 0
    with zipfile.ZipFile(jar) as z:
        for name in sorted(z.namelist()):
            if not name.endswith(".png") or name in files:
                continue
            parts = name.split("/")
            if len(parts) < 4 or parts[:3] != ["assets", "minecraft", "textures"] or parts[3] not in FOLDERS:
                continue
            files[name] = png(vibrant(Image.open(io.BytesIO(z.read(name)))))
            count += 1
    return count
