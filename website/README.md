# Site Bixbite

Site statique (public/) et une fonction serverless (api/status.js) qui interroge le serveur Minecraft. Aucune dépendance npm.

## Local

    npm run dev        # http://localhost:3000

## Vercel

1. Importer le dépôt, Root Directory : `website`, Framework : Other.
2. Variables d'environnement : `MC_HOST` (adresse du serveur) et `MC_PORT` (25565 par défaut).
3. Adresse affichée sur la page : constante `SERVER_ADDRESS` dans `public/js/site.js`.

## Assets

Tout est généré par `tools/generate-assets.py` (numpy, Pillow) : textures pierre, bois, parchemin, cuir, bannière pixel art, icônes 16x16 en SVG. Le logo est `public/assets/logo.svg`.

## Resource pack

`python3 tools/build-pack.py` (après `generate-assets.py`) produit `public/pack/bixbite-pack.zip` et les aperçus de la page `/pack`. Côté serveur : `resource-pack.url` = l'adresse publique du zip.
