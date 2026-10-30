# Journal des Décisions d'Architecture et de Design - Bixbite

Ce document consigne les choix de conception, règles de design et formules mathématiques appliquées sur le serveur Bixbite.

---

## 1. Principes Fondamentaux
- **Autonomie totale** : 100% plugin custom Paper, zéro dépendance tierce ou plugin d'économie / faction externe.
- **Vibecoding par petites étapes** : progression incrémentale, testable après chaque phase.
- **Boucle de dev & sécurité** :
  - Déploiement via `deploy.sh` qui empêche la compilation/copie si `paper.jar` tourne (évite les corruptions de `session.lock`).
  - Aucun modification automatique de `server/` hors de `server/plugins/`.

---

## 2. Décisions de Design Fixées

### 2.1 Modèle de Faction
- **Structure** : Deux factions de base prédéfinies configurables dans `config.yml` (noms et couleurs). Tout nouveau joueur est affecté automatiquement à la faction de base la moins peuplée.
- **Règle d'unicité** : 1 joueur = 1 seule faction.
- **Création / Dissolution** :
  - Créer une faction impose de quitter son ancienne faction via un écran de confirmation.
  - Si une faction se vide (0 membre), elle est automatiquement dissoute.
  - Si le chef quitte sa faction, le rôle est automatiquement transféré au membre le plus ancien.
- **Hiérarchie des rôles** : `CHEF`, `OFFICIER`, `MEMBRE`.

### 2.2 Système de Points et Farm
- **Points cumulatifs** : chaque action octroie des points enregistrés pour le joueur ET pour sa faction (blocs minés/détruits pondérés dans `config.yml`, éliminations de joueurs, morts).
- **Philosophie de farm** : aucun cooldown, aucun système anti-farm. Le farm libre est encouragé.

### 2.3 Semaine de Jeu & Économie
- **Timer de semaine** : horloge personnalisée basée uniquement sur le temps d'activité du serveur (uptime en ticks/secondes), persistée sur disque (ne dépend ni du jour Minecraft ni du Nether/sommeil). Durée par défaut : ~2h20 réelles (représentant 7 jours Minecraft à 20 min/jour).
- **Fin de cycle** : calcul des gains, distribution dans le trésor de faction, annonce du podium dans le chat.
- **Monnaie Bixbite** :
  - Émeraude nommée "Bixbite" en rouge avec effet d'enchantement (`glint`), protégée par un tag `PersistentDataContainer` (impossible d'utiliser une émeraude renommée à l'enclume).
  - Trésor virtuel de faction avec possibilité de retrait sous forme d'item physique.
  - Abstraction via une classe d'interface `Currency` pour flexibilité.

### 2.4 Stockage & Thread Safety
- **Stockage** : Fichiers JSON locaux dans le dossier de données du plugin (via Gson), mémoire en cache. Sauvegarde atomique (écriture dans fichier temporaire puis renommage). Sauvegarde périodique et sur `onDisable`.
- **Thread Safety** : Aucune interaction avec l'API Bukkit hors du thread principal du serveur. Les écritures disque sont asynchrones à partir de snapshots immuables des données en mémoire.

### 2.5 Expérience Utilisateur & Menus
- **Interface coffre** : Tous les menus utilisent des inventaires coffre (`Menu`, `Button`, `MenuListener`) avec annulation systématique des clics/drags.
- **Thème visuel** : Rouge (`RED`, `DARK_RED`), textes en français avec accents complets, aucun emoji.
