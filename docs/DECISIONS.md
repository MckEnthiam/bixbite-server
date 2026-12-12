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
- **Timer de semaine** : horloge personnalisée basée uniquement sur le temps d'activité du serveur (uptime en ticks/secondes), persistée sur disque (ne dépend ni du jour Minecraft ni du Nether/sommeil). **Une semaine dure 30 minutes réelles par défaut** (`week.duration-minutes: 30`).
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

---

## 3. Architecture Technique - Phase 1 (Fondations)

### 3.1 Source de Vérité et Appartenance aux Factions
- **Source unique** : L'appartenance d'un joueur à une faction réside exclusivement dans la `Map<UUID, FactionMember>` de chaque objet `Faction`.
- **Index inversé en mémoire** : `FactionManager` maintient une `Map<UUID, String> playerFactionIndex` en mémoire, mise à jour automatiquement pour autoriser les résolutions `getFactionOf(UUID)` en $O(1)$.
- **Point de mutation unique** : Toute modification de membership (rejoindre, quitter, changer de rôle) s'effectue via `FactionManager#setPlayerMembership(UUID, String, Role)`.
- **Règles métier de départ** :
  - Quand un joueur quitte sa faction, la faction conserve l'intégralité de ses points (`weeklyPoints` et `totalPoints`) et le joueur conserve ses points personnels.
  - Si le chef part, le membre le plus ancien (`min joinedAtMillis`) est automatiquement promu `LEADER`.
  - Si une faction non-base se retrouve à 0 membre, elle est dissoute automatiquement. Les factions de base (`isBaseFaction == true`) ne sont jamais dissoutes.

### 3.2 Modèle de Points et Hall of Fame
- **Séparation temporelle** : Pour chaque joueur (`PlayerData`) et chaque faction (`Faction`), deux compteurs distincts sont tenus :
  - `weeklyPoints` : réinitialisé à la fin de chaque semaine lors du calcul des gains.
  - `totalPoints` : compteur cumulé permanent (historique global).
- **Hall of Fame** : La structure `WeekRecord` enregistre les podiums des semaines clôturées (classement top factions et top joueurs) sous forme sérialisable dans `history.json`.

### 3.3 Couche de Persistance JSON
- **Fichiers** : `factions.json`, `players.json`, `history.json` stockés dans le dossier `plugins/Bixbite/`.
- **Sérialisation primitive** : Dates en millisecondes (`long`), `TextColor` en chaîne de caractères (`"GOLD"`, `"#FFAA00"`), `Material` par son nom d'enum (`"SUNFLOWER"`).
- **Écriture atomique** : Écriture dans un fichier temporaire (`.tmp`) puis remplacement atomique via `StandardCopyOption.ATOMIC_MOVE` pour prévenir toute corruption en cas d'extinction brutale.
- **Thread Safety** :
  - En jeu : Les sauvegardes périodiques génèrent un `StorageSnapshot` immuable sur le thread principal Bukkit (coût $< 1$ ms), puis délèguent la sérialisation et l'écriture disque à une tâche asynchrone Paper.
  - À l'extinction (`onDisable`) : Sauvegarde synchrone bloquante obligatoire pour garantir la persistance de l'état final.

### 3.4 Outils d'Administration
- Commande `/bixbite dump` (permission `bixbite.admin`, par défaut pour les ops) permettant d'inspecter en direct l'état en mémoire des factions, des membres et des joueurs.
- Commande `/bixbite save` pour forcer une écriture disque synchrone immédiate.

---

## 4. Architecture Technique - Phase 2 (Factions & Menus Coffre)

### 4.1 Affectation Automatique et Règle d'Appartenance Permanente
- **Premier Join** : Tout joueur se connectant sans faction est automatiquement affecté à la faction de base la moins peuplée. En cas d'égalité de population, l'ordre défini dans `config.yml` est respecté (ex: Aurore avant Noone).
- **Règle absolue** : Un joueur a toujours une faction. S'il quitte sa faction personnalisée ou si celle-ci est dissoute, il est immédiatement réaffecté à la faction de base la moins peuplée.

### 4.2 Système d'Interfaces Coffre & Pagination
- **`PaginatedMenu<T>`** : Composant de menu réutilisable à 6 rangées (45 slots de données + 9 slots de navigation avec flèches précédent/suivant et bouton retour).
- **`ConfirmMenu`** : Écran générique de confirmation avec laine verte et laine rouge pour sécuriser toutes les actions sensibles (quitter une faction, exclure, céder le lead, dissoudre).
- **Menu contextuel `/f` (`FactionMenu`)** :
  - Consultation des informations de sa faction (nom coloré, rôle, solde de trésor, points de la semaine et points totaux).
  - Gestion des membres avec têtes de joueurs (`MembersMenu`) et actions selon le rang (`MemberActionMenu`).
  - Envoi d'invitations aux joueurs connectés (`InviteMenu`).
  - Consultation et acceptation/refus des invitations reçues (`InvitationsMenu`).
  - Passage libre et sans cooldown vers Aurore ou Noone (`BaseFactionsMenu`).
  - Processus guidé de création d'une nouvelle faction.
  - Quitter sa faction (avec confirmation).

### 4.3 Processus de Création de Faction (4 Étapes)
1. **Nom via ChatPrompt** : Interception du chat sans diffusion publique, délai d'expiration de 60 secondes, possibilité d'annuler en tapant `annuler`. Validation par regex (`^[a-zA-Z0-9 _-]{3,16}$`) et unicité insensible à la casse.
2. **Couleur via `ColorPickerMenu`** : Sélection parmi les laines colorées, en interdisant formellement `RED` et `DARK_RED` (réservés à l'identité Bixbite) ainsi que les couleurs attribuées aux factions de base (`GOLD` et `DARK_GRAY`).
3. **Icône via `IconPickerMenu`** : Sélection parmi une liste de matériaux basiques configurables dans `config.yml`.
4. **Confirmation via `CreationConfirmMenu`** : Récapitulatif avec avertissement que le joueur quitte son ancienne faction pour devenir Chef de la nouvelle.

### 4.4 Système d'Invitations
- **Durée de vie** : 5 minutes (300 secondes), gérées en mémoire dans `InvitationManager`.
- **Transmission** : Notification interactive dans le chat du destinataire avec composant cliquable pour ouvrir `/f`.
- **Validation** : Réservée aux Officiers et au Chef (`Role.isAtLeast(Role.OFFICER)`). Accepter une invitation fait automatiquement quitter l'ancienne faction pour rejoindre la nouvelle avec le rôle de Membre.

### 4.5 Identité Visuelle et Thread Safety
- **Chat (`AsyncChatEvent`)** : Renderer personnalisé au format `[NomFaction] Pseudo : message`. L'accès aux données des factions utilise des structures thread-safe (`ConcurrentHashMap`) pour garantir zéro blocage et zéro appel Bukkit non-thread-safe hors du thread principal.
- **Liste des Joueurs (Tablist)** : Mise à jour du `playerListName` en `[NomFaction] Pseudo` avec la couleur de la faction dès le join ou lors de tout changement de faction.

### 4.6 Commandes d'Administration pour les Tests
- `/bixbite join <joueur> <faction>` : force un joueur (en ligne ou hors-ligne) à rejoindre une faction spécifique.
- `/bixbite leave <joueur>` : force le départ d'un joueur avec réaffectation automatique en faction de base.
- `/bixbite dump`, `/bixbite save` et `/bixbite reload` conservés.

---

## 5. Architecture Technique - Sidebar (Scoreboard Individuel)

### 5.1 Référence Visuelle et Design (Style Craftok)
- **Titre** : `<bold><dark_red>BIXBITE</dark_red></bold>` centré en haut.
- **Sections épurées** : Intitulés en `<gold><bold>SECTION</bold></gold>`, séparés par des lignes vides (`""`), sans emojis ni fioritures.
- **Format des lignes** : `<gray>Libellé »</gray> <white>Valeur</white>`, la valeur de la faction adoptant sa couleur respective (`<faction_color>`).
- **Pied de page** : `<dark_gray>bixbite</dark_gray>` (placeholder d'adresse serveur).
- **Longueur maîtrisée** : Largeur maximale bornée à ~28 caractères, tronquée avec `"…"` pour garantir une sidebar fine et non envahissante.

### 5.2 Règles Techniques & API Moderne Paper 26.3
- **Scoreboard individuel** : Créé à la connexion via `Bukkit.getScoreboardManager().getNewScoreboard()` et assigné via `player.setScoreboard(...)`. Détruit proprement à la déconnexion (`PlayerQuitEvent`).
- **Suppression native des nombres rouges** : API moderne 1.20.3+ / Paper : `objective.numberFormat(NumberFormat.blank())` et `score.numberFormat(NumberFormat.blank())`. Ne fonctionne que sur les clients 1.20.3+ (voir 5.5).
- **Identifiants de lignes uniques** : Clés d'entrées invisibles stables (`"§" + hex + "§r"`) avec texte injecté dynamiquement via `score.customName(Component)` pour éviter toute collision sur les lignes vides.
- **Rendu anti-scintillement** : La tâche périodique (20 ticks par défaut, configurable) compare l'état rendu précédent et n'envoie de mise à jour au client que pour les lignes dont le contenu a effectivement changé.
- **Mise à jour immédiate** : Appel systématique de `sidebarManager.update(player)` lors de tout changement d'état (rejoindre, quitter, changer de rôle, création de faction, etc.).
- **Rendu par teams pour toutes les versions (corrigé le 2026-12-10)** : chaque ligne est une entrée invisible (`§<hex>§r`, unique par index) placée dans une team privée `bb_line_<index>` ; le texte est dans le `prefix`/`suffix` de la team, lu par tous les clients. Le `customName` du score est vide et `NumberFormat.blank()` masque les nombres sur 1.20.3+.
  - Erreur corrigée : la version précédente mettait aussi le texte dans `score.customName`, en supposant que les clients 1.20.3+ ignorent la team. Ils affichent en réalité prefix + customName + suffix : chaque ligne apparaissait en double et la sidebar prenait deux fois la largeur.
  - Ces teams n'existent que sur le scoreboard individuel du joueur : aucun impact sur la tablist, le chat ou les tags de faction. L'entrée est ajoutée à la team une seule fois, à sa création ; seuls prefix/suffix sont réémis quand la ligne change (anti-flicker conservé).
  - Nettoyage : teams, scores et objectif supprimés à la déconnexion, au reload et à l'arrêt ; le joueur retrouve le scoreboard principal.
- **Limite des clients < 1.13** : prefix et suffix limités à 16 caractères chacun, codes couleur compris (`LegacyLineSplitter`). Découpe à 16 sans jamais couper un code couleur ; le suffix reprend la couleur active du prefix (l'entrée se termine par un reset) ; au-delà de 2 x 16, le suffix est tronqué avec `…`, sur toutes les versions (même rendu partout).
- **Nombres rouges sur clients < 1.20.3** : ils restent visibles à droite, le protocole de ces clients ne permet pas de les masquer.
- **Limite de 15 lignes** : lignes vides comprises, titre non compté. Au démarrage et au `/bixbite reload`, un layout plus long émet un avertissement console et seules les 15 premières lignes sont rendues (aucun plantage).
- **Disposition retenue (config-version 3)** : PROFIL (`<player> (<role>)`, `Faction »`, `Mes points » N (#rang)`), vide, FACTION (Membres, Points, Rang, Trésor), vide, SEMAINE (`Semaine N » temps`), vide, pied de page `bixbite`. Le rôle est accolé au pseudo plutôt qu'à la faction pour que la ligne tienne en 2 x 16 caractères même avec un nom de faction de 16 caractères.

### 5.3 Extensibilité & Règle des Phases Suivantes
- **Règle absolue** : À chaque phase de développement suivante, enrichir le fournisseur de placeholders (`SidebarPlaceholderContext`) et ajouter les lignes correspondantes dans la sidebar :
  - **Phase 3 (Points)** : Points personnels de la semaine et cumulés du joueur.
  - **Phase 4 (Cycle & Bixbite)** : Compte à rebours de la semaine et solde du trésor en Bixbite.
  - **Phase 5 (Leaderboard)** : Rang / position de la faction et du joueur au classement.

### 5.4 Commande Utilisateur et Règle d'Or de Persistance des Modèles
- **Commande `/sidebar` (alias `/sb`) : Permet à chaque joueur de masquer ou réafficher sa sidebar.
- **Règle absolue de modélisation persistée** :
  > [!IMPORTANT]
  > Lors de la désérialisation JSON via Gson, l'absence d'un champ primitif dans le fichier attribue toujours la valeur par défaut JVM (`false` pour un boolean, `0` pour un nombre, `null` pour un objet), contournant les initialiseurs de champs Java.
  > Par conséquent : **tout nouveau champ dans un modèle persisté doit avoir une valeur correcte quand il est absent du JSON** :
  > 1. Utiliser une sémantique inversée où la valeur par défaut JVM `false` représente le comportement par défaut souhaité (ex: `sidebarHidden = false` plutôt que `sidebarEnabled = true`).
  > 2. Ou utiliser un type enveloppe nullable (`Boolean`, `Long`) avec migration explicite lors du chargement.
  > 3. Rétrocompatibilité : l'ancien champ `sidebarEnabled` est automatiquement migré vers `sidebarHidden` s'il est détecté dans les fichiers JSON existants.
- **Vérification globale des modèles** : Vérifié qu'aucun autre champ existant (`Faction`, `FactionMember`, `PlayerData`, `WeekRecord`) n'utilise de booléen primitif dont la valeur par défaut devrait être `true`. Tous les compteurs sont des scalaires initialisés à `0L` et les collections sont sécurisées.

### 5.5 Limites Connues de Compatibilité Multi-Versions (ViaVersion)
- Les fonctionnalités natives `NumberFormat.blank()` et `score.customName(Component)` dépendent du protocole réseau Minecraft 1.20.3+ (protocole $\ge 765$).
- Pour les clients plus anciens (ex: 1.8 à 1.20.2) se connectant via ViaVersion/ViaRewind : le texte des lignes passe par les teams privées (voir 5.2), mais les nombres de scores (valeurs de tri) restent visibles en rouge à droite, le masquage n'existant pas dans leur protocole. Sur les clients 1.20.3+ à 26.x, l'affichage est sans nombres.

---

## 6. Architecture Technique - Phase 3 (Système de Points)

### 6.1 Porte d'Entrée Unique (`PointsManager.award`)
- Toute modification de points (gains ou pertes) transite impérativement par une unique méthode :
  `award(UUID playerId, int amount, PointsReason reason)`.
- Elle effectue les opérations suivantes de manière atomique :
  1. Application du multiplicateur global (`globalMultiplier`, par défaut `1.0`, point d'extension pour les 10 dernières minutes de la Phase 7).
  2. Mise à jour synchrone du joueur (`PlayerData`) et de sa faction d'appartenance (`Faction`).
  3. Mise en mémoire tampon pour regroupement d'affichage ActionBar (fenêtre de 1 seconde / 20 ticks).
  4. Rafraîchissement immédiat de la sidebar du joueur s'il est en ligne (`SidebarManager.update`).
  5. Sauvegarde asynchrone non-bloquante du snapshot JSON (`JsonStorage.saveAsynchronously`).

### 6.2 Règles de Calcul et Mathématiques
1. **Points de la semaine (`weeklyPoints`)** :
   - Total **net** (gains + pertes).
   - Plancher strict à **0** pour le joueur comme pour sa faction : `weeklyPoints = Math.max(0L, weeklyPoints + delta)`.
2. **Points cumulés (`totalPoints`)** :
   - Somme exclusive des **gains positifs** stricts.
   - **Ne diminuent jamais** : les pénalités de mort et les retraits n'affectent que `weeklyPoints`.
3. **Pénalité de mort (`DEATH`)** :
   - Par défaut `-5` points (configurable dans `config.yml`).
   - Retiré à la fois des points hebdomadaires du joueur et de ceux de sa faction, tous deux bornés à 0.
4. **Départ / Changement de Faction** :
   - Un joueur qui quitte sa faction conserve l'intégralité de ses points personnels (`weeklyPoints` et `totalPoints`).
   - La faction conserve l'ensemble des points accumulés en son sein. Cela prévient tout griefing de fin de semaine par désertion de membres.

### 6.3 Détection et Analyse d'Impacts Potentiels
- **Absence d'anti-farm / cooldown (voulu)** :
  - La conception autorise expressément l'absence de cooldown ou d'anti-farm. Le minage intensif peut générer des dizaines d'événements par seconde.
  - *Atténuation réseau* : L'ActionBar est regroupée via un tampon `ConcurrentHashMap<UUID, Integer>` vidé chaque seconde (20 ticks), affichant un seul paquet "+N points" (vert) ou "-N points" (rouge), évitant tout flood de paquets réseau tout en conservant un calcul comptable immédiat et exact.
### 6.4 Barème Précis des Blocs et Résolution Hiérarchique
- **Ordre de résolution** (`BlockPointsConfig.evaluate(Material)`) :
  1. Si le matériau n'est pas un bloc (`!material.isBlock()`) : 0 pt (`non-bloc`).
  2. Si le bloc est dans `ignored-blocks` : 0 pt (`ignoré`).
  3. Si le matériau a une surcharge directe dans `overrides` : valeur de la surcharge (`surcharge (<MAT>)`).
  4. Si le bloc correspond à un tag dans `tag-overrides` : valeur du tag (`tag (#<TAG>)`).
  5. Sinon : valeur par défaut `default-value` (strictement **0 pt**).
- **Barème standard par défaut** :
  - **0 pt** :
    - Terre et dérivés (`DIRT`, `GRASS_BLOCK`, `COARSE_DIRT`, `PODZOL`, `MYCELIUM`, `FARMLAND`, `MUD`, etc.)
    - Sable et gravier (`SAND`, `RED_SAND`, `GRAVEL`, versions suspectes)
    - Argile (`CLAY`) et Nether trivial (`NETHERRACK`, `SOUL_SAND`, `SOUL_SOIL`)
    - Neige et glace (`SNOW`, `POWDER_SNOW`, `ICE`, `PACKED_ICE`, `BLUE_ICE`)
    - Végétaux, feuilles, fleurs, cultures (`#LEAVES`, `#FLOWERS`, `#CROPS`, herbes, lianes, champignons, canne à sucre, bambou)
  - **1 pt** : Pierres et roches (`STONE`, `COBBLESTONE`, `DEEPSLATE`, `COBBLED_DEEPSLATE`, `ANDESITE`, `DIORITE`, `GRANITE`, `SANDSTONE`, `RED_SANDSTONE`, `BASALT`, `BLACKSTONE`, `END_STONE`, `TUFF`)
  - **2 pts** : Bûches et bois (`#LOGS`), minerai de charbon (`COAL_ORE`, `DEEPSLATE_COAL_ORE`)
  - **3 pts** : Minerai de cuivre (`COPPER_ORE`, `DEEPSLATE_COPPER_ORE`), minerai de quartz (`NETHER_QUARTZ_ORE`), minerai d'or du Nether (`NETHER_GOLD_ORE`)
  - **4 pts** : Minerai de fer (`IRON_ORE`, `DEEPSLATE_IRON_ORE`), minerai de lapis-lazuli (`LAPIS_ORE`, `DEEPSLATE_LAPIS_ORE`), minerai de redstone (`REDSTONE_ORE`, `DEEPSLATE_REDSTONE_ORE`)
  - **6 pts** : Minerai d'or (`GOLD_ORE`, `DEEPSLATE_GOLD_ORE`)
  - **10 pts** : Minerai de diamant (`DIAMOND_ORE`, `DEEPSLATE_DIAMOND_ORE`), minerai d'émeraude (`EMERALD_ORE`, `DEEPSLATE_EMERALD_ORE`)
  - **25 pts** : Débris antiques (`ANCIENT_DEBRIS`)
- **Inspection en jeu** : Commande `/bixbite points value <MATERIAL>` accessible avec `bixbite.admin` pour auditer instantanément la valeur et l'origine de calcul de n'importe quel bloc.

---

## 7. Architecture Technique - Phase 4 (Cycle Hebdomadaire & Bixbite)

### 7.1 Horloge Monotone et Persistance d'État (`WeekManager` & `week.json`)
- **Mesure monotone du temps** :
  - Utilise `System.nanoTime()` entre deux passages de la boucle (20 ticks / 1s) :
    `long deltaMillis = (System.nanoTime() - lastNanoTime) / 1_000_000L`.
  - Les deltas négatifs (`delta <= 0`) sont ignorés.
  - Le temps d'arrêt du serveur n'est jamais comptabilisé dans le temps écoulé (`elapsedMillis`).
- **Source unique de vérité** :
  - `week.json` ne persiste strictement que `weekNumber` et `elapsedMillis`.
  - La durée totale de la semaine est issue exclusivement de `config.yml` (`week.duration-minutes`).
  - `/bixbite reload` applique à chaud une nouvelle durée sans altérer le temps déjà écoulé.

### 7.2 Contribution Hebdomadaire des Membres
- **Compteur de contribution** :
  - Champ `weeklyContribution` dans `FactionMember` initialisé à `0L` (règle Gson de modélisation : absence du champ dans les anciens fichiers = valeur par défaut correcte).
  - Incrémenté lors des gains positifs réels (`actualGain > 0`) et remis à zéro à chaque changement de faction ou fin de semaine.
  - Il sert au tri des membres dans « Ma faction » et peut alimenter le classement d’activité; il n’intervient plus dans le calcul des gains de fin de semaine.

### 7.3 Économie & Gains de Fin de Semaine
- Le gain ne dépend plus du nombre de membres actifs ni d’une formule de taille.
- **Calcul** : `gain = points_semaine_faction × multiplicateur_du_rang`.
- Multiplicateurs par défaut : rang 1 ×10, rang 2 ×5, rang 3 ×2, rangs suivants ×1 (`economy.rank-multipliers: [10, 5, 2]`, `economy.default-multiplier: 1`).
- Une faction à 0 point gagne 0, même si elle possède un rang élevé.
- Les rangs proviennent exclusivement de `RankingService`, avec les mêmes départages que `/top` et le podium. Les égalités sont départagées de manière déterministe.
- Cette règle crée un effet boule de neige volontaire: le premier reçoit davantage de Bixbite et peut creuser l’écart économique, au prix d’une pression accrue sur sa position.
- Le solde du trésor est crédité dans la séquence de fin de semaine, sauvegardé de manière synchrone, puis affiché depuis ce même état dans le podium, le menu Trésor et la sidebar.
- Utilisation du type primitif `long` pour tous les soldes afin de prévenir tout dépassement de capacité.

### 7.4 Monnaie Physique Bixbite (`Currency`) & Anti-Détournement
- **Identification** :
  - Item : Émeraude avec enchantement glow (`UNBREAKING 1` masqué) et nom rouge `Bixbite`.
  - Tag persistant : `PersistentDataContainer` clé `bixbite:currency` de type `STRING` valeur `"bixbite"`.
  - Aucun identifiant unique n'est stocké afin de garantir un empilement parfait jusqu'à 64 items.
  - Réservation de `currency.item-model` pour un futur resource pack.
- **Protections anti-craft et anti-trade** :
  - `PrepareItemCraftEvent` : Annule immédiatement tout craft contenant un Bixbite (empêche la conversion en bloc d'émeraude).
  - `InventoryClickEvent` et `InventoryDragEvent` : Bloque tout placement ou clic de Bixbite dans l'interface de négociation des villageois (`InventoryType.MERCHANT`).

### 7.5 Barre de Boss & Limites Multi-Versions (ViaVersion)
- **BossBar Adventure partagée** :
  - Titre dynamique : `Semaine N » <format>` mis à jour chaque seconde (le titre n'est réémis que si le texte change).
  - Progression fluide : $\text{temps\_restant} / \text{durée}$.
  - Couleur : `RED`, bascule en `YELLOW` sous le seuil d'alerte `week.warning-minutes` (5 min par défaut).
  - Seuils d'annonce par défaut : 10, 5 et 1 minute avant la fin. Tout seuil supérieur ou égal à la durée est ignoré avec avertissement console.

---

## 8. Feuille de Route - Phase 7 (Événements & Progression)

- La fenêtre finale à points doublés n'est plus fixée aux 10 dernières minutes. Elle est configurable via `events.double-points-minutes`, avec une valeur par défaut de 5 minutes.
- Cette valeur est bornée automatiquement à la moitié de la durée totale de la semaine. Pour une semaine de 30 minutes, le maximum est donc 15 minutes.
- Toute modification ultérieure de `week.duration-minutes` doit préserver le temps écoulé courant ; si le temps sauvegardé dépasse la nouvelle durée, le ticker déclenche une seule fin de semaine au prochain passage, puis remet le cycle à zéro.

---

## 9. Phase 5 - Leaderboard en Jeu
- `RankingService` est la source unique des classements hebdomadaires et cumulés, utilisée par `/top`, les menus, la sidebar et la fin de semaine.
- Classement des factions : points hebdomadaires ou cumulés, puis départages configurés; les rangs sont uniques grâce à des départages déterministes.
- Classement des joueurs : points hebdomadaires puis cumulés, puis date de première connexion, avec la limite configurable `top.players-limit`.
- Les menus sont rafraîchis uniquement sur action « Actualiser »; ils ne sont pas mis à jour en direct.
- Les fichiers de serveur existants ne sont pas écrasés automatiquement; `config-version` permet d’avertir lorsqu’une migration manuelle est nécessaire.








---

## 10. Corrections de fond (après la phase 5)

- **Semaine perdue au redémarrage** : `onDisable` libérait le `WeekManager` avant la sauvegarde finale, qui écrivait alors une semaine neuve (semaine 1, 0 s écoulée) dans `week.json`. L'état de la semaine est maintenant capturé avant la libération et passé explicitement à `createSnapshot(WeekState)`.
- **Sauvegardes regroupées** (`SaveScheduler`) : `PointsManager.award()` ne lance plus une copie complète des données et une écriture disque à chaque bloc miné. Il lève un drapeau (`markDirty()`) et une tâche écrit au plus une fois toutes les `storage.flush-seconds` secondes (10 par défaut). Perte maximale en cas de crash brutal : ces quelques secondes de points. La sauvegarde finale synchrone de `onDisable` est inchangée.
- **Écritures concurrentes** : `JsonStorage.saveSynchronously` est synchronisée, deux tâches asynchrones ne peuvent plus écrire le même fichier `.tmp` en même temps. Pendant l'arrêt du plugin, une sauvegarde « asynchrone » s'exécute en synchrone (le planificateur refuse les nouvelles tâches).
- **`JsonFile<T>`** : utilitaire générique (lecture tolérante, écriture atomique synchronisée) pour tous les nouveaux fichiers de données (`claims.json`, `zones.json`, `chests.json`, `bounties.json`). `JsonStorage` reste inchangé pour les données historiques.
- **Podium sans emoji** : les médailles emoji de l'annonce de fin de semaine sont remplacées par « 1er », « 2e », « 3e ».

---

## 11. Phase 7a - Fenêtre de points multipliés

- `DoublePointsWindow` (appelée chaque seconde par `WeekManager.tick`) active la fenêtre quand le temps restant passe sous `events.double-points-minutes` (5 min par défaut, borné à la moitié de la semaine, cf. section 8).
- Effet : `PointsManager.setGlobalMultiplier(events.double-points-multiplier)` (2.0 par défaut, borné entre 1 et 10). `award()` reste la seule porte d'entrée ; les pertes (mort) ne sont pas multipliées, seuls les gains le sont.
- Annonce dans le chat + son au début de la fenêtre, bossbar violette avec « Points x2 » dans le titre, placeholder sidebar `<week_bonus>` (vide hors fenêtre).
- La fenêtre est coupée (multiplicateur remis à 1) à la fin de semaine, au `/bixbite reload` et à l'arrêt. Elle n'est pas persistée : au redémarrage, le premier tick la réactive si on est encore dans les dernières minutes.

---

## 12. Phase 6 - Territoire (claims par chunk)

### 12.1 Règles
- **Unité** : le chunk (16 x 16, toute la hauteur), identifié par `monde;x;z`. Source unique : `ClaimManager` (fichier `claims.json`, map chunk -> id de faction).
- **Qui** : uniquement les factions personnalisées. Aurore et Noone n'ont pas de territoire : c'est la motivation pour fonder sa faction. Seuls le Chef et les Officiers revendiquent ou abandonnent.
- **Coût** : `territory.claim-cost` Bixbite (5 par défaut) prélevés sur le trésor de la faction. Aucun remboursement à l'abandon. Le Bixbite sert ainsi à quelque chose dès la phase 6.
- **Limite** : `claims-base + claims-per-member x membres` (+ bonus de niveau, section 14). Si des membres partent, les chunks déjà possédés sont conservés, mais aucun nouveau chunk tant que la faction dépasse la limite.
- **Adjacence** : sauf le premier, un chunk doit toucher (4 directions) le territoire de la faction (`require-adjacent`). Pas de vol de chunk : un chunk d'une autre faction n'est jamais revendicable.
- **Mondes** : `territory.disabled-worlds` interdit les revendications dans certains mondes.
- **Dissolution** : `FactionManager` prévient ses abonnés (`addRemovalListener`) quand une faction disparaît ; `ClaimManager` libère alors tout son territoire. Une nouvelle faction du même nom n'hérite donc jamais des anciens chunks. Au chargement, les chunks de factions inexistantes sont ignorés.

### 12.2 Protection (`TerritoryProtectionListener`, priorité LOW)
- Dans le territoire d'une autre faction : impossible de casser, poser, utiliser un bloc (coffres, portes, leviers, boutons...), vider ou remplir un seau, allumer un feu, poser ou casser un cadre / tableau, manipuler un porte-armure. Plaques de pression et piétinement des cultures bloqués sans message. Manger reste possible même en visant un bloc.
- Environnement : explosions sans effet sur les blocs revendiqués (`explosion-protection`), pistons qui ne poussent ni ne tirent de blocs à travers une frontière, eau et lave qui ne coulent pas dans le territoire d'une autre faction.
- PvP inchangé partout (survie faction). Le feu qui se propage et les mobs ne sont pas bloqués (limites connues).
- Comme l'annulation a lieu en LOW et que `PointsListener` écoute en MONITOR avec `ignoreCancelled`, un bloc protégé ne rapporte jamais de points.
- **Contournement** : permission `bixbite.territory.bypass` (op par défaut) ET mode créatif. Un op en survie est soumis aux règles, ce qui permet de tester la protection avec le compte op.
- Message de refus en actionbar, au plus une fois toutes les 2 secondes par joueur (anti-spam d'affichage, pas une limite de jeu).

### 12.3 Interface
- `/f claim`, `/f unclaim`, `/f carte` (alias `revendiquer`, `abandonner`, `map`, `territoire`) et bouton « Territoire » du menu `/f`.
- `TerritoryMenu` : carte 9 x 5 chunks centrée sur le joueur, nord en haut, vitres colorées (vert : à nous, rouge : autre faction, violet : zone à capturer, blanc : libre ; vitre pleine au centre). Clic : revendiquer un chunk libre, abandonner un chunk à nous (confirmation).
- Actionbar « Territoire de X » / « Zone libre » au changement de territoire (calcul seulement au passage d'un chunk à l'autre).
- Placeholders sidebar : `<zone>` (propriétaire du chunk actuel, coloré), `<claims>`, `<claims_max>`.
- Admin : `/bixbite territory info|unclaim` (chunk actuel), `/bixbite territory clear <faction>`.

---

## 13. Phase 6b - Zones à capturer

- **Forme** : cercle (centre x/z, rayon, toute la hauteur) créé par un admin à sa position : `/bixbite zone create <nom> <rayon>` (rayon borné par `zones.max-radius`), `delete`, `reset`, `list`. Joueurs : `/zones` (nom, coordonnées, faction qui tient la zone).
- **Capture** : chaque seconde (`ZoneManager.tick`), on compte les joueurs en survie ou aventure présents, par faction.
  - Une seule faction présente et ce n'est pas la détentrice : la capture progresse d'une seconde ; à `zones.capture-seconds` (60), la zone change de main, chaque membre présent gagne `capture-bonus-points` (50) et tout le serveur est prévenu. Si une autre faction prend le relais seule, la progression repart de zéro pour elle.
  - Une seule faction présente et c'est la détentrice : ses membres présents gagnent `points-per-interval` (20) toutes les `reward-interval-seconds` (60).
  - Plusieurs factions présentes : zone contestée, rien ne bouge. Personne : la capture entamée redescend d'une seconde par seconde.
- **Toutes les factions** peuvent capturer, y compris Aurore et Noone : c'est le contenu PvP commun du serveur.
- **Points** : uniquement via `PointsManager.award()` (raisons `ZONE_CAPTURE`, `ZONE_HOLD`), donc multipliés pendant la fenêtre de fin de semaine.
- **Affichage** : une barre de boss violette par zone, visible seulement des joueurs présents (neutre / capture par X n % / tenue par X / contestée).
- **Territoire** : une zone ne peut pas être revendiquée (`ClaimManager.setReservedChunks`), les chunks touchés à la création d'une zone sont libérés. Construction interdite à tous dans la zone (`zones.protect-build`), explosions sans effet.
- **Persistance** : `zones.json` (nom, monde, centre, rayon, faction détentrice). La progression de capture est transitoire (`transient`) et repart de zéro au redémarrage. Une faction dissoute perd ses zones (abonné `addRemovalListener`).

---

## 14. Phase 7b - Niveaux de faction

- **But** : donner un usage durable au Bixbite gagné en fin de semaine. Le trésor finance la montée de niveau.
- **Modèle** : champ `level` de `Faction`. RÈGLE GSON : absent des anciens fichiers, Gson met 0 ; `level()` renvoie `max(1, level)`, donc 0 = niveau 1. Aucune migration nécessaire.
- **Coûts** : `levels.upgrade-costs` (100, 300, 700, 1500 par défaut : niveau maximal 5). Le nombre d'entrées fixe le niveau maximal.
- **Avantages** : `levels.claims-per-level` chunks en plus par niveau (3) ; coffre de faction de `levels.chest-rows[niveau]` rangées (0, 3, 4, 5, 6 : pas de coffre au niveau 1).
- **Qui** : Chef et Officiers (comme le retrait du trésor). Toutes les factions, base comprises : Aurore et Noone n'ont pas de territoire mais peuvent avoir un coffre.
- **Interface** : bouton « Niveau » du menu `/f` -> `FactionLevelMenu` (avantages de chaque niveau, achat avec confirmation). Annonce aux membres en ligne. Placeholder sidebar `<faction_level>`. Admin : `/bixbite level set <faction> <niveau>`.

---

## 15. Phase 7c - Coffre de faction

- **Accès** : tous les membres de la faction, dès que le niveau le permet (`levels.chest-rows`, 27 places au niveau 2 jusqu'à 54 au niveau 5). `/f coffre` ou bouton « Coffre de faction » du menu `/f`.
- **Inventaire partagé** : une seule instance d'`Inventory` par faction en mémoire (holder `FactionChestHolder`, qui n'est pas un `Menu` : les objets sont déplaçables). Deux membres qui l'ouvrent en même temps voient et modifient le même contenu, sans duplication possible.
- **Taille** : recalculée à l'ouverture ; elle grandit avec le niveau et ne rétrécit jamais (si un admin baisse le niveau, aucun objet n'est perdu).
- **Persistance** : `chests.json`, faction -> (numéro de case -> objet sérialisé en base64 avec `ItemStack.serializeAsBytes`, format officiel Paper qui survit aux mises à jour de version). Écriture à chaque fermeture du coffre et à l'arrêt (les coffres ouverts sont fermés d'abord). Un objet illisible est ignoré avec un avertissement, sans bloquer le reste.
- **Changement de faction** : le coffre de l'ancienne faction est fermé immédiatement (`onPlayerFactionChanged`).
- **Dissolution** : le contenu du coffre est perdu avec la faction (comme le trésor). Limite connue : le message de confirmation de départ du dernier membre ne mentionne que le trésor.

---

## 16. Phase 7d - Primes

- `/prime <joueur> <montant>` : le joueur paie en Bixbite **physiques** de son inventaire (pas le trésor de faction) pour mettre une prime sur un joueur connu du serveur (en ligne ou non). Les primes se cumulent. Annonce publique. Impossible sur soi-même.
- `/prime` (alias `/primes`, `/bounty`) : les 10 plus fortes primes.
- **Récupération** : à la mort de la cible tuée par un autre joueur, le tueur reçoit la prime en Bixbite physiques (`Currency.giveOrDrop` : ce qui ne rentre pas tombe au sol). N'importe quel tueur, même de la même faction : la prime a été payée, aucun Bixbite n'est créé, il n'y a donc rien à exploiter (et aucune règle anti-farm, conformément aux décisions fixées).
- Persistance : `bounties.json` (UUID -> montant). Admin : `/bixbite bounty clear <joueur>` (prime retirée, non remboursée).

---

## 17. Phase 7e - Largages

- Toutes les `airdrops.interval-minutes` (10), s'il y a au moins `min-players` (2) joueurs en ligne, un coffre apparaît à la surface, à moins de `radius` (500) blocs du spawn du monde `airdrops.world`, dans la bordure du monde, jamais dans un territoire, une zone à capturer ou sur un liquide (20 essais, sinon avertissement console). Coordonnées annoncées dans le chat avec un son.
- Contenu : table `airdrops.loot` (matériau, min, max, chance) + entre `bixbite-min` et `bixbite-max` Bixbite physiques.
- Le premier joueur qui ouvre le coffre gagne `open-points` (25) points via `award()` (raison `AIRDROP`), annoncé à tous.
- Après `despawn-minutes` (5), le coffre est vidé et retiré. Les largages actifs ne sont pas persistés : un coffre encore là à l'arrêt du serveur reste un coffre normal.
- Admin : `/bixbite airdrop` lance un largage immédiatement. `/bixbite reload` relance la minuterie avec le nouvel intervalle.
- Matériaux de base uniquement : visibles par tous les clients.

---

## 18. Sidebar - disposition config-version 4

Toujours 15 lignes (règle de la section 5.2), avec les informations des phases 6 et 7 :

```
 1 PROFIL
 2 Ethiam (Chef)
 3 Faction » Aurore
 4 Mes points » 120 (#3)
 5 Zone » Libre                 (propriétaire du chunk où l'on se trouve)
 6
 7 FACTION niv. 2
 8 Points » 450 (#1)            (points de la semaine et rang de la faction)
 9 Trésor » 230
10 Terres » 6/16                ("-/-" pour Aurore et Noone)
11
12 SEMAINE
13 Semaine 12 » 4min 59s x2     ("x2" seulement pendant la fenêtre de fin de semaine)
14
15 bixbite
```

- La ligne « Membres » disparaît (visible dans `/f`) au profit de « Zone » et « Terres » ; le rang de la faction rejoint la ligne de ses points.
- Chaque ligne tient en 2 x 16 caractères legacy avec des noms de 16 caractères (sauf cas extrêmes, coupés proprement par `…`).
- `config-version: 4` : `config.yml` existant à mettre à jour (au minimum le bloc `sidebar.lines`). Les nouvelles sections (`territory`, `zones`, `levels`, `airdrops`, `storage`, `events.double-points-multiplier`) n'ont pas besoin d'être recopiées : Bukkit lit les valeurs par défaut du jar pour toute clé absente du fichier.

---

## 19. Phase 7f - Titres

- Six titres (`PlayerTitle`) : Fondateur (fonder une faction), Champion (membre de la faction 1re en fin de semaine, si elle a marqué des points), Conquérant (présent dans une zone au moment de sa capture), Chasseur de primes (empocher une prime), Tueur de boss (coup final au boss mondial), Légende (`titles.legend-points` points cumulés, 10 000 par défaut).
- Un titre débloqué l'est pour toujours. `/titres` (menu coffre) pour choisir celui qui s'affiche, ou aucun. Chat : `[Faction] [Titre] Pseudo : message`, titre en doré.
- Données dans `PlayerData` : `titles` (liste d'identifiants) et `activeTitle`. RÈGLE GSON : absents des anciens `players.json`, Gson laisse `null`, lu comme « aucun titre ». Un identifiant inconnu (titre retiré plus tard) est ignoré. Pas de titre dans la sidebar (15 lignes déjà utilisées).

---

## 20. Phase 7g - Boss mondial

- Une apparition par semaine de jeu, quand il reste moins de `boss.spawn-at-remaining-minutes` (15) et qu'au moins `min-players` (2) joueurs sont en ligne. Emplacement en surface à moins de `radius` (300) blocs du spawn, hors territoire et zone (`SurfaceFinder`, partagé avec les largages). Annonce des coordonnées et son.
- Monstre configurable (`boss.entity`, Wither squelette par défaut : existe sur tous les clients), nommé, `health` (300) points de vie, dégâts x`damage-multiplier`, résistant au recul, équipé en netherite (non lâchée).
- Barre de boss rouge (vie restante) pour tous les joueurs en ligne, y compris ceux qui se connectent pendant le combat.
- Récompenses : `points-pool` (300) points partagés au prorata des dégâts infligés (projectiles compris), via `award()` ; `kill-bixbite` (30) Bixbite physiques et le titre Tueur de boss pour le coup final ; `experience` (500) XP. Le top 3 des dégâts est annoncé.
- Retrait sans récompense après `lifetime-minutes` (10). Non persisté : le boss est retiré à l'arrêt du serveur. Admin : `/bixbite boss` (apparition immédiate), `/bixbite boss kill`.

---

## 21. Phase 7h - Missions de faction

- Chaque faction (base comprise) reçoit `missions.per-week` (3) missions tirées parmi 5 types : miner des minerais (blocs `*_ORE` et débris antiques, en survie), éliminer des monstres hostiles, éliminer des joueurs d'une autre faction, tenir une zone (secondes, comptées une fois par seconde pour la faction détentrice, pas par membre), ouvrir des largages.
- Tirage déterministe (graine = identifiant de faction + numéro de semaine), effectué à la première consultation ou progression de la semaine. Une nouvelle semaine de jeu efface toutes les missions.
- Objectif et récompense par type dans `missions.types` ; la récompense (Bixbite) est versée au trésor de la faction dès que la mission est accomplie, avec message et son pour les membres en ligne.
- Menu « Missions de la semaine » dans `/f` (et `/f missions`) : barre de progression en caractères simples, lisible sur tous les clients.
- Persistance : `missions.json` (semaine + missions par faction), écrit toutes les 30 s si modifié, à chaque mission accomplie et à l'arrêt. Une faction dissoute perd ses missions.

---

## 22. Site web vitrine (website/)

- Node sans dépendance, déployable sur Vercel (Root Directory `website`) : pages statiques dans `public/`, une fonction `api/status.js` qui fait un Server List Ping en TCP (`lib/ping.js`) sur `MC_HOST`/`MC_PORT`, `server.js` pour le développement local.
- Quatre pages distinctes (`/`, `/jeu`, `/faq`, `/reglement`, plus 404) : accueil (adresse à copier, état en direct, déroulé d'une semaine), fonctionnalités et commandes, FAQ, règlement. En-tête collant sur ordinateur, pied de page toujours en bas, navigation en grille sur mobile.
- Aucun élément hors époque : l'adresse est gravée sur une plaque de laiton, l'état du serveur est un avis sur parchemin avec une lanterne pixel art (allumée : ouvert, éteinte : fermé). PAS de classement (règle : leaderboard en jeu uniquement) ni de lien Discord tant qu'il n'existe pas.
- Style skeuomorphe (bois, pierre, cuir cousu, parchemin, laiton, boutons vitrés), rouge Bixbite. Assets faits maison par `tools/generate-assets.py`, aucune police ni image externe.
- L'adresse `play.bixbite.fr` est provisoire : à remplacer dans `public/js/site.js`.

---

## 23. Événements éclair

- Toutes les `flash-events.interval-minutes` (8), une source de points rapporte x`multiplier` (2) pendant `duration-minutes` (3) : Ruée vers la mine (blocs), Grande chasse (monstres), Soif de sang (joueurs). Tirage au hasard, Title + message + son à tous.
- Le bonus est appliqué dans `PointsManager.award()` (seule porte d'entrée) via `FlashEventManager.multiplierFor(reason)`, cumulable avec le multiplicateur global. Aucun événement pendant la fenêtre x2 de fin de semaine ni sans joueur en ligne. Non persisté. Admin : `/bixbite event [mine|chasse|sang]`.
- Pas de ligne de sidebar (15 lignes déjà utilisées) : l'événement en cours est affiché dans la tablist.

## 24. Marché de faction

- `/marche` (et bouton Marché, case 29 de `/f`) : lots d'objets achetés avec le trésor, définis dans `market.offers` (material, amount, price). Tout membre consulte, chef et officiers achètent (même règle que le retrait du trésor). Objets donnés à l'acheteur, surplus au sol. Offres invalides ignorées avec avertissement.
- But : donner un usage aux Bixbite accumulés (puits de monnaie). Noms d'objets en composants traduisibles : chaque client les affiche dans sa langue.

## 25. Tablist

- En-tête : BIXBITE, semaine et temps restant (et « points x2 »), événement éclair en cours. Pied : faction, rang, points de la semaine, trésor, joueurs en ligne. Rafraîchi chaque seconde (`tablist.enabled`). Fonctionne sur tous les clients depuis la 1.8.

## 26. Resource pack esthétique (facultatif)

- Contenu dessiné par `website/tools/build-pack.py` : l'émeraude devient la gemme rouge Bixbite (donc toutes les émeraudes, y compris celles des villageois), menus coffre en parchemin et cases en bois (même géométrie que l'interface du jeu ; textes des menus restés lisibles car le fond reste clair), icône du pack. Chemins vérifiés identiques en 1.16.5 et 26.3.
- `pack.mcmeta` : `pack_format` 6 pour les anciens clients, plage `supported_formats` / `min_format` / `max_format` de 6 à 200 pour les récents (26.3 = 97.1 d'après `version.json`).
- Envoi automatique à la connexion, OBLIGATOIRE par défaut à la demande de l'utilisateur (2026-12-10) : `resource-pack.required: true` = le client affiche Accepter / Se déconnecter, un refus déconnecte (kick explicite pour les clients < 1.17 qui n'ont pas cette option). Le gameplay, lui, ne dépend toujours d'aucune texture ; `required: false` revient à une simple proposition, `/pack` la répète. Aucun serveur ne peut installer un pack sans accord du client : pour supprimer la fenêtre, le joueur règle « Packs de ressources du serveur : Activé » dans l'entrée du serveur.
- Hébergement : par défaut le pack est EMBARQUÉ dans le jar (Gradle copie `website/public/pack/bixbite-pack.zip`) et servi par le plugin avec le serveur HTTP du JDK (`com.sun.net.httpserver`, aucune dépendance, thread dédié sans appel Bukkit) sur `resource-pack.port` (8124). Adresse annoncée : `http://<hôte>:<port>/bixbite-pack.zip`, où l'hôte est celui que le joueur a tapé pour se connecter (`player.getConnection().getVirtualHost()`) : localhost en local, IP locale en LAN, domaine public pour l'extérieur, sans configuration. `resource-pack.host` force une adresse si besoin. Les joueurs extérieurs exigent l'ouverture du port 8124 (TCP). SHA-1 calculé depuis les octets embarqués.
- Alternative : `resource-pack.url` vers le site (`/pack/bixbite-pack.zip`, page `/pack`) ; le SHA-1 est alors calculé en téléchargeant le zip hors du thread principal.

## 27. Pack : visuels et sons

- Tout est dessiné ou synthétisé par `website/tools/pack_visuals.py` (aucun fichier de Mojang). Chemins fournis pour les anciens clients (1.16.5) ET les récents (26.3) quand ils diffèrent : un client ignore ce qu'il ne connaît pas.
- Monnaie : SEULE la monnaie Bixbite (custom_model_data = 1, posé par `Currency.create` et ajouté au join sur les anciens stacks pour qu'ils s'empilent) devient la gemme rouge ; les émeraudes normales restent vertes (remplace la retexture globale de l'émeraude). Overrides de modèle pour 1.14–1.21.3, définition `items/emerald.json` (range_dispatch) pour 1.21.4+.
- Barres de boss en ferronnerie, 7 couleurs et 4 crans (planche `gui/bars.png` et sprites `gui/sprites/boss_bar`). Soleil pourpre (`environment/sun.png` et `environment/celestial/sun.png`).
- Icônes de police (caractères privés U+E000 à U+E008 ajoutés à la police par défaut, les packs fusionnent leurs polices) : logo BIXBITE grand et petit, gemme, rôles (couronne, épées, drapeau), médailles 1 à 3. Sons `bixbite:coin` et `bixbite:fanfare` (ogg, ffmpeg).
- RÈGLE : icônes et sons ne sont envoyés qu'aux joueurs dont le client a confirmé le chargement du pack (`SUCCESSFULLY_LOADED`, `ResourcePackService.hasPack`) ; les autres gardent le texte et des sons vanilla, jamais de carrés vides. Utilisation : logo en titre de sidebar et en tête de Tab, médaille de rang et gemme dans le pied de Tab, icône de rôle devant les messages du chat (selon le lecteur), écran d'accueil avec le logo et la fanfare au chargement du pack, pièce au marché et aux missions, fanfare aux événements éclair.

## 28. Identité visuelle : police des titres et contours

- Police `bixbite:title` (website/tools/title_font.py) : capitales pixel avec contour, dans le style du logo, minuscules en petites capitales, accents français et cédille. Glyphes gris clair, teintés par la couleur du texte.
- RÈGLE : pour les joueurs dont le pack est chargé, tout texte en GRAS passe dans cette police (`TitleFont.bold`) : annonces de fin de semaine, boss, largages, zones, fenêtre x2, événements, en-têtes de la sidebar. Titres à l'écran, titres de menus et noms des boutons de menu : entièrement dans la police (`TitleFont.whole`). Titre de joueur dans le chat aussi. Les caractères absents de la police restent dans la police normale ; ⛃ et ♚ deviennent les icônes gemme et couronne. Les autres joueurs reçoivent le texte d'origine.
- `TitleFont.SUPPORTED` doit rester identique à `title_font.SUPPORTED`.
- Sidebar des joueurs avec pack : ligne entière dans le prefix (client 1.13+ minimum, sans limite de 16 caractères), le découpage legacy perdrait la police.
- Outil de test : `/bixbite territory claim <idFaction>` donne le chunk courant à une faction, sans coût, limite ni règle (factions de base comprises).
- Contours (`cosmetic/border/`, `borders.enabled`), propres à chaque joueur, rayon d'un chunk et 20 blocs ; bords de territoire là où le propriétaire change (couleur de la faction) et cercles des zones (propriétaire, or en capture, blanc si neutre). CHAQUE JOUEUR choisit son style (`/contours`, menu ou argument ; champ nullable `PlayerData.borderStyle`, null = `borders.style`) : `sol` (bloc de surface remplacé côté client par du béton de la teinte la plus proche), `particules` (rideau ondulant DUST_COLOR_TRANSITION, éclats END_ROD), `verre` (mur de verre teinté de 3 blocs dans l'air au-dessus du sol, ouvert dans un rayon de 3 blocs autour du joueur sinon le client bloquerait le passage), `aucun`. Blocs factices (`FakeBlocks`) : monde intact, rétablis dès qu'ils ne sont plus montrés, au changement de style et à l'arrêt.

## 29. Téléportation, emblèmes, noms colorés, apparence du boss

- Téléportation (package `teleport`, en mémoire) : `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny`, `/spawn` (spawn du monde principal), `/f home` et `/f sethome` (chef et officiers, dans le territoire de la faction ; champ nullable `Faction.home`). Une demande par cible, la plus récente remplace l'ancienne, expirée après `tp.request-timeout-seconds`. La cible reçoit un menu coffre (Accepter / Refuser, fermer laisse la demande en attente) et des boutons cliquables dans le chat. Délai `tp.warmup-seconds` (3, 0 = immédiat) annulé si on bouge d'un bloc ou prend des dégâts : anti-fuite en combat, PAS un cooldown, on peut relancer aussitôt.
- Emblèmes de faction (enum `cosmetic.Emblem`, glyphes U+E010 à U+E01B, `identity_visuals.py`) : 12 dessins gris clair teintés par la couleur de la faction. Choisi par le chef (`/f embleme`, slot 33 du menu /f, champ nullable `Faction.emblem`), sinon `base-factions.<id>.emblem`, sinon tiré de l'id.
- Noms au-dessus des têtes et dans le Tab (`NameTagManager`, chaque seconde) : une équipe par joueur sur le scoreboard de chaque spectateur ; couleur de faction (couleur nommée la plus proche) pour tous ; emblème puis icône de rôle devant le nom pour les spectateurs avec pack. Le scoreboard principal (sidebar masquée) reçoit la version sans icône.
- Chat, lecteurs avec pack : emblème (nom de la faction au survol), rôle, titre, pseudo à la couleur de la faction. Sans pack : format texte inchangé.
- Boss : masque de crâne cornu (os, custom_model_data 1) et grande lame dentelée (épée en netherite, custom_model_data 1) dessinés dans le pack, taille `boss.scale` (1.5, clients 1.20.5+), aura (flammes d'âme, brume rouge, fumée) et rugissement `bixbite:boss_roar` à l'apparition et au hasard près de lui (repli vanilla : apparition du Wither).

## 30. Présentation dans la liste des serveurs

- `ServerListService` (`PaperServerListPingEvent`, `server-list.enabled`, vrai par défaut) : icône 64x64 embarquée dans le jar (`server-icon.png`, gemme sur halo pourpre, générée par `build-pack.py`), MOTD de deux lignes centrées au pixel près (largeur 270 px de la police par défaut) : identité « »» BIXBITE » Faction Survie (1.8 - 26.3) », puis l'actualité (boss en vie, sinon événement éclair, sinon faction en tête de la semaine). Le survol du compteur de joueurs montre la semaine, le temps restant, le podium et le nombre de joueurs.
- Le ping arrive hors du thread principal : MOTD et infobulle sont préparés chaque seconde sur le thread principal (champs volatils), l'événement ne fait que les lire. Ni server.properties ni server-icon.png du serveur ne sont modifiés.

## 31. Relations, tir allié, combat log, /rtp, kit de départ, messages privés

- Relations (`relation/RelationService`, champ nullable `Faction.relations` : id -> ALLY | ENEMY, souhait de chaque faction). Alliance = les deux factions la souhaitent (`/f allie <faction>` propose ou accepte) ; ennemi = l'une des deux le déclare (`/f ennemi`, annonce à tout le serveur) ; l'hostilité l'emporte ; `/f neutre` retire son souhait ; `/f relations` liste. Factions personnalisées seulement, chef et officiers.
- Noms au-dessus des têtes et dans le Tab : vert pour un allié du spectateur, rouge pour un ennemi (couleur de relation, pas une couleur de faction : RED reste interdit comme couleur de faction), couleur de faction sinon.
- Tir allié (`pvp/FriendlyFireListener`) : aucun dégât entre membres d'une même faction (factions de base comprises) ni entre alliés, coups directs, projectiles et TNT allumée ; `pvp.friendly-fire` et `pvp.ally-damage` (faux par défaut).
- Combat log (`pvp/CombatTagManager`, en mémoire) : un coup entre joueurs marque les deux « en combat » `combat.tag-seconds` (15), compte à rebours dans l'actionbar ; se déconnecter en combat tue le joueur (il lâche son stuff, annonce) ; aucune téléportation en combat (vérifié dans `TeleportWarmup`). Mécanique PvP voulue, pas un cooldown de farm.
- `/rtp` (alias `/wild`) : surface libre au hasard dans `rtp.radius` (1500) autour du spawn du monde principal, hors territoires et zones (`SurfaceFinder`, rendu public), avec le délai de téléportation.
- Kit de départ (`welcome/StarterKit`, `kit.enabled`) à la première connexion : outils en pierre, 16 pains, 16 torches, livre « Guide Bixbite » (`welcome/GuideBook`, aussi ouvert par `/guide`).
- Messages privés (`chat/PrivateMessageCommand`) : `/msg` (alias tell, w, m, whisper) et `/r`, format « Moi → [emblème] Pseudo : message » à la couleur de la faction, emblème pour les lecteurs avec pack, son de cloche. Dernier interlocuteur en mémoire.
- Sidebar inchangée (déjà à 15 lignes) : l'état de combat passe par l'actionbar.

## 32. Animations de téléportation et de revendication

- Téléportation (`teleport/TeleportEffects`, visible par tous, particules vanilla) : pendant le délai, tourbillon de trois brins rouges qui s'enroulent, se resserrent et accélèrent (plus portail et runes) ; au départ, rayon de lumière façon balise de 40 blocs à l'endroit quitté pendant 1,5 s (particules forcées, visibles de loin), anneau au sol et son de balise ; à l'arrivée, éclat et carillon. Le délai tourne désormais toutes les 2 ticks pour l'animation.
- Revendication (`territory/ClaimAnimation`, /f claim, carte /f, `/bixbite territory claim`) : carré de particules à la couleur de la faction qui part du bloc du joueur (centre du chunk s'il n'y est pas) et s'agrandit en 1,8 s jusqu'aux bords du chunk en suivant le relief, notes montantes, puis colonnes aux quatre coins et son de validation. Les contours habituels du joueur sont suspendus pendant l'animation (`BorderRenderer.pause`).

## 33. Lobby et monde survie

- Deux mondes : le monde principal du serveur reste la survie (`worlds.survival`, « world », avec son Nether et son End) ; le lobby (`worlds.lobby`, « bixbite_lobby ») est un monde vide créé et rechargé par le plugin à chaque démarrage (`lobby/LobbyWorld`, générateur vide). Le dossier `server/bixbite_lobby` est créé par Paper au premier lancement.
- Île construite par le code (`lobby/LobbyBuilder`, VERSION dans le PDC du monde : l'incrémenter reconstruit l'île) : plateau circulaire de rayon 16 à y = 100 (deepslate, anneaux de briques rouges du Nether, obsidienne pleureuse au centre, shroomlights), dessous en cône rocheux veiné de magma, muret à lanternes, portail au nord (cadre en briques de blackstone, intérieur en portail du Nether posé sans physique), hologrammes en armor stands marqueurs (tag `bixbite_lobby`). Nuit tombante fixe, pas de mobs, pas de météo, paisible.
- Stations (`lobby/LobbyStation`, clic droit = commande du joueur) : Factions (`/f`), Guide, Classements (`/top`), Titres, Contours.
- Règles du lobby (`lobby/LobbyListener`) : aucun bloc cassé, posé ni jeté (sauf permission `bixbite.territory.bypass` en créatif), aucun dégât, pas de faim, chute = retour au point d'arrivée, portails vanilla annulés, jamais de territoire.
- Portail (`lobby/SurvivalGate`) : dernière position en survie (`PlayerData.survivalLocation`, nullable, enregistrée à chaque téléportation de la survie vers le lobby), sinon surface libre au hasard (rayon `rtp.radius`). Passage immédiat avec l'animation de téléportation.
- Connexion : première connexion au lobby (kit de départ compris) ; ensuite le joueur réapparaît là où il s'est déconnecté. `/hub` (alias `/lobby`) ramène au lobby avec le délai ; `/spawn` reste le spawn du monde survie ; `/rtp` vise toujours le monde survie.
- Pack : texture animée du portail du Nether (voile pourpre ondulant, 32 images, motif raccordable). Elle s'applique aussi aux portails du Nether de la survie, en accord avec l'identité rouge.

## 34. Barre du lobby, réglages, skins, contours du pack

- Lobby reconstruit (LobbyBuilder.VERSION 2) ; `/bixbite lobby` le reconstruit à la demande.
- Barre d'objets du lobby (`lobby/LobbyHotbar`) : Monde survie (boussole), Ma faction, Réglages, Classements, Guide, au clic droit. À l'entrée du lobby, l'inventaire de survie est mis de côté (`PlayerData.lobbyStash`, base64 de `ItemStack.serializeItemsAsBytes`, nullable, sauvegarde immédiate) puis rendu à la sortie (changement de monde). Un joueur déjà au lobby à sa connexion voit son inventaire mis de côté de la même façon. Objets tagués PDC, inventaire bloqué au lobby (sauf bypass en créatif).
- Réglages (`menu/SettingsMenu`, `/reglages`) : contours, titre, skin, sidebar, barre de semaine, pack.
- Skins sans plugin externe (`skin/SkinService`, `skin/MojangSkins`) : `/skin <pseudo>` copie le skin signé d'un compte officiel via l'API publique de Mojang (hors thread principal), mémorisé dans PlayerData (`skinName`, `skinValue`, `skinSignature`, nullables) et réappliqué à chaque connexion (`Player.setPlayerProfile`) ; `/skin reset`. `skins.own-name-default` : sans choix, skin du compte officiel portant le même pseudo. Le choix d'un équivalent maison plutôt que SkinsRestorer suit la règle « aucun plugin existant ».
- Deux styles de contours du pack (repli automatique sans pack : runes -> sol, esprits -> particules) :
  - `runes` : dalles de pierre gravées d'une rune lumineuse à la teinte de la faction, pulsantes, 4 runes tirées au hasard par bloc. Blocs factices = variantes des blocs de commande en chaîne (12) et répétitifs (4), jamais présents en survie, que le pack redessine (une variante par teinte, ordre de DyePalette). Effet de bord assumé : un bloc de commande posé par un OP apparaît comme une dalle runique avec le pack.
  - `esprits` : la particule « âme de sculk » (rare en jeu) est redessinée en rune rouge qui s'élève et s'efface, au-dessus d'un liseré à la couleur de la faction.

## 35. Contours « Aura »

- Style `aura` (pack) : mur lumineux à la couleur de la faction, haut de 1 bloc + 2 px, opaque et brillant au sol, qui s'efface jusqu'au transparent en haut. Tous les pixels de la texture sont blancs (même transparents) pour que le filtrage ne mélange aucun noir au dégradé ; les reflets qui montent ne jouent que sur l'opacité.
- Rendu : un `ItemDisplay` par segment de bord (1 bloc pour les claims, corde du cercle pour les zones), non persistant, invisible par défaut et montré au seul joueur concerné (`showEntity`), luminosité maximale. Objet `bixbite:aura_wall` (composant item_model) = plan vertical double face, teinté par la 1re couleur du custom_model_data. Orientation portée par `BorderPoint.angle`, largeur par `BorderPoint.width`.
- Repli sans pack : particules. Limite assumée : les entités d'affichage et le composant item_model n'existent que sur les clients récents (1.21.4+) ; un client ancien avec ce style ne voit rien, il choisit un autre style.

## 36. Châteaux de faction et bloc castle

- Monde `worlds.castle` (« bixbite_castle ») : survie alternative pour le stockage et les raids. Terrain de plaine douce (`castle/CastleTerrain`, hauteur 61 à 67, graine fixe, biome plaines avec arbres et mobs), PvP actif, pas de territoire (ClaimManager le désactive) : tout le monde peut casser, poser, ouvrir les coffres, comme en survie.
- Un château par faction, Aurore et Noone comprises : construit à la création de la faction (nouvel abonnement `FactionManager.addCreationListener`) ou au démarrage s'il manque, effacé (terrain naturel rendu) à la dissolution. Emplacements en anneaux sur une grille de `castle.spacing` (4000) blocs (`CastlePlots`) : très loin les uns des autres, mais joignables à pied. `/bixbite castle <id>` reconstruit un château.
- Château (`CastleBuilder`, design original) : esplanade aplanie, enceinte crénelée à chemin de ronde, quatre tours à toit conique, porte au sud, donjon de trois étages (tonneaux de stockage), flèche à deux cornes portant l'Œil de Bixbite. Couleur de la faction : bandeaux, vitraux, bannières, pointes. Station « Sortie » (obsidienne pleureuse) dans la cour : retour à l'endroit d'où l'on vient, sinon au spawn survie.
- Bloc castle (`/cblock`, `/cblock get`, `/cblock revoque`) : lodestone marquée (PDC id de faction + jeton). Réservé au chef ; pour Aurore et Noone, aux administrateurs (OP), qui peuvent viser une faction (`/cblock get <id>`). Un seul bloc valide par faction (`Faction.castleToken`), objet révoqué inerte (tombe en poussière à la pose).
  - Pose uniquement dans le monde survie, partout, territoire ennemi compris (exemption dans TerritoryProtectionListener). Clic droit dessus : entrée au château de SA faction, même s'il a été volé et reposé ailleurs. Refusé en combat.
  - Miné par une autre faction : l'objet tombe, la faction propriétaire reçoit titre, alarme et coordonnées. Insensible aux explosions et aux pistons.
  - Révocation possible seulement si le bloc est posé (il disparaît), dans l'inventaire d'un membre en ligne (il est retiré), ou détruit (objet au sol supprimé par lave, feu, cactus, disparition, vide ou explosion : `EntityRemoveEvent`). Un membre hors ligne qui le détient doit se reconnecter.
  - Champs persistés de Faction, tous nullables : `castleSlot`, `castleToken`, `castleBlock`, `castleDestroyed`.
- Pack : la lodestone posée devient une tour noire à l'œil de feu (blockstate redirigé, effet de bord assumé : toutes les lodestones posées) ; en main, seul le bloc castle (custom_model_data 1) a ce modèle. Autour du bloc posé : anneau d'aura à la couleur de la faction (joueurs avec pack) et braises (tous).

## 37. Effets sonores

- Sons du pack synthétisés (`website/tools/castle_visuals.py`), avec repli vanilla sans pack (`PackSounds`) : clic et ouverture des menus (pas de son pour les cases décoratives ni à la réouverture d'un menu), refus (protection de territoire, commandes refusées), invitation reçue, élimination (tueur) et mort (victime), gong d'entrée au château, alarme de vol du bloc castle, portail (pose, obtention, sortie du château).

## 38. Carte des châteaux (castlemap)

- Boussole marquée (PDC `castle_map`, scintillante), réutilisable, vendue au marché de faction à part des offres configurables : case dédiée, prix `market.castle-map-price` (150 Bixbite), achat par le chef et les officiers comme le reste du marché.
- Clic droit : menu des châteaux (coordonnées dans le monde castle, distance si on y est). Choisir un château fait pointer la boussole dessus (`CompassMeta.setLodestone`, non suivie) et l'enregistre sur l'objet ; dans le monde castle, la distance s'affiche dans la barre d'action tant qu'on la tient.
- `/bixbite castlemap` (admin) donne une carte.

## 39. Textures vibrantes

- Le pack ravive toutes les textures vanilla des blocs, objets, entités, particules, tableaux et palettes de biomes (herbe et feuillage) : saturation x1,45, contraste x1,10, luminosité x1,04, transparence intacte (`website/tools/vibrant.py`). Interfaces, polices et ciel ne changent pas ; les textures redessinées par Bixbite sont prioritaires.
- Source : le jar du client 26.3 (variable `BIXBITE_MC_JAR`, sinon celui de Prism Launcher). Sans jar, le pack se construit sans cette retouche. Le pack passe d'environ 0,3 à 3,1 Mo. Les anciens clients ignorent les fichiers qu'ils ne connaissent pas ; les textures renommées depuis restent vanilla chez eux.
- L'eau suit la couleur du biome fixée par le jeu : elle n'est pas ravivée.

## 40. Spawn survie : kiosque et dé géant

- Le plugin construit au point d'apparition du monde survie un kiosque (`spawn/SpawnBuilder`, inspiré de la référence fournie par l'utilisateur) : esplanade d'herbe aplanie, socle en quartz à quatre escaliers, piliers d'angle en briques de quartz, colonnes d'andésite à lanternes, arches, dôme en gradins couronné d'azalées fleuries, plancher en bois, dé géant au centre. Construit une fois (version et centre enregistrés dans le PDC du monde) puis à chaque nouvelle `SpawnBuilder.VERSION` ; `/bixbite spawn` le reconstruit. Le point d'apparition du monde devient l'arrivée devant le kiosque.
- Première entrée en survie (portail du lobby sans position mémorisée) : arrivée au kiosque, au lieu du hasard direct. `/spawn` et la mort sans lit y mènent aussi. Les joueurs neufs arrivent toujours d'abord au lobby (section 33).
- Dé géant (`spawn/SpawnDice`) : ItemDisplay d'un bloc de quartz (custom_model_data 1, dé ivoire à points rouges avec le pack, bloc de quartz sans), posé sur une pointe, qui tourne lentement. Clic droit (entité Interaction, ou le socle pour les anciens clients) : le dé roule environ 1 s avec un son de dés, puis téléportation aléatoire dans le monde survie (`rtp.radius`) avec l'animation de téléportation. Pas de délai entre deux lancers (règle : aucun cooldown) ; un même joueur ne peut pas lancer deux fois pendant le roulement. Entités non persistantes, recréées quand le chunk est chargé.
- Régénérer le monde survie reste une opération de l'utilisateur (dossiers du serveur) ; le kiosque se construit alors au nouveau point d'apparition.

## 41. Connexion par mot de passe, remise à zéro, protection du spawn

- Connexion sans plugin externe (`auth/`), le serveur étant en mode hors ligne : `/register <mdp> <mdp>` à la première venue, `/login <mdp>` ensuite, `/changepassword <ancien> <nouveau>`. Comptes dans `auth.json` (clé = pseudo en minuscules), mots de passe hachés PBKDF2-SHA256 (120 000 itérations, sel aléatoire, calcul hors thread principal), jamais en clair. Lignes « issued server command: /login ... » retirées de la console par un filtre log4j branché par réflexion.
- Avant connexion : immobile (la tête peut tourner), aveuglé, ni chat ni autre commande, aucune interaction, aucun dégât reçu ou infligé, pas de faim ; expulsé après `auth.timeout-seconds` (90) ou `auth.max-attempts` (5) erreurs (limite de sécurité, pas un délai de jeu). Les listeners qui agissent même sur un événement annulé vérifient `AuthManager.locked`.
- Session : reconnexion sans mot de passe depuis la même IP pendant `auth.session-minutes` (15, 0 = désactivé).
- Usurpation : une connexion avec un pseudo déjà en ligne est refusée (personne ne peut expulser un joueur en prenant son pseudo) ; un pseudo enregistré doit garder la même casse (les UUID hors ligne en dépendent). `/bixbite unregister <pseudo>` supprime un compte.
- Remise à zéro : `/bixbite reset confirm` (ou un fichier `reset-pending` dans plugins/Bixbite) ; au démarrage suivant, avant tout chargement, factions, joueurs, historique, semaine, territoires, coffres, zones, primes et missions sont déplacés (jamais effacés) dans `plugins/Bixbite/backup-<date>/`. Conservés : config.yml et auth.json.
- Spawn survie protégé (`spawn/SpawnProtection`, carré de `spawn.protection-radius` = 24 blocs autour du kiosque, toute la hauteur) : ni pose ni casse, ni seaux, ni usage des blocs ou des objets sur les blocs (le socle du dé reste cliquable), ni explosion, feu, coulée entrante, piston, mob qui modifie un bloc ; pas de PvP ; pas d'apparition naturelle de monstres ; aucune revendication de chunk touchant la zone. OP en créatif : libres.

## 42. Second mode de jeu : Lucky Island 1v1

- Mini-jeu séparé de la survie faction (`lucky/`), dans son propre monde vide `worlds.lucky` (`bixbite_lucky`) : plein jour figé, pas de mobs naturels, réapparition immédiate. Il ne touche pas à l'économie : points, primes, missions, combat log, tir allié et territoires ignorent ce monde. L'inventaire de survie est mis de côté à l'entrée (même mécanisme que le hub) et rendu à la sortie.
- Accès : objet éponge « Lucky Island » de la barre du hub (case 1), station « Lucky Island » du hub, ou `/lucky` (immédiat depuis le hub, avec le délai de téléportation ailleurs). Depuis un autre monde, on n'entre que par le lobby du mini-jeu, jamais dans une arène.
- Lobby (y = 120) : plateau rond aux rayons arc-en-ciel, anneau d'or, lanternes, six îlots de démonstration flottants (un par thème). Au centre, un lucky block géant (ItemDisplay x4,2) qui tourne et flotte, et qui s'emballe à chaque duel lancé ; clic droit dessus = entrer ou sortir de la file. Hologrammes : file d'attente, cinq meilleurs joueurs (victoires). Mode aventure, aucun dégât ni faim. Barre : Jouer (file), Défier (menu des joueurs présents), Statistiques, Retour au hub.
- Matchmaking : file d'attente (les deux premiers s'affrontent) ou défi direct `/lucky defi <joueur>`, accepté par un clic dans le chat ou `/lucky accepter <joueur>`, valable 60 s (expiration d'une invitation, pas un délai de jeu).
- Arène par duel (emplacement x = 1000 x (n + 1), réutilisé une fois vidé) : deux îles de joueurs d'un même thème tiré au hasard (Plaines, Désert, Toundra, Nether, End, Champignons, Cerisiers), une île Trésor au centre (or, balise), deux îlots latéraux, des lucky blocks partout, une cage de verre par joueur. Kit : épée en bois, 16 blocs de pont du thème, 4 pains.
- Déroulé : compte à rebours de 5 s, cages ouvertes au « GO ». Une seule vie : mort, chute dans le vide, déconnexion ou départ du monde = défaite. Mort subite à `lucky.sudden-death-seconds` (300 s : lueur, foudre toutes les 12 s), égalité à `lucky.max-seconds` (480 s). Victoire : titre, fanfare, feux d'artifice, retour au lobby 5 s plus tard, arène vidée. Victoires et défaites dans `PlayerData` (`luckyWins`, `luckyLosses`, nullables).
- Lucky block = éponge (seule source de surprises, posée par l'arène ; le pack la redessine en bloc doré à « ? » avec reflet animé, donc les éponges de la survie aussi). À la casse : un mini lucky block jaillit en tournoyant, éclate (couleur du tirage : vert bonus, rouge malus, violet chaos) avec un son scintillant, et l'adversaire est prévenu du résultat. Tirage pondéré parmi 40 effets : armes, armures, arc, pommes, perles, bâton de l'exil (recul III), charges de vent, totem, trident, élytres ; zombies, squelettes, toiles, TNT, enclume, foudre, lévitation, abeilles ; échange de places, pont instantané vers le centre, tour express, pluie de flèches sur l'adversaire, météore, pluie de cookies, lucky blocks en plus, mouton arc-en-ciel.
- Dé du destin (tirage chaos le plus fréquent) : le dé géant du spawn apparaît au-dessus du joueur, roule de plus en plus lentement et se pose sur une face : 1 foudre (-3 coeurs), 2 lenteur et faiblesse, 3 blocs, 4 armure de fer, 5 épée en diamant, 6 jackpot (pomme divine, plastron en diamant, perles).
- Sans le pack : l'éponge reste une éponge, le dé un bloc de quartz, les sons ont un repli vanilla ; tout reste jouable sur les anciens clients (hologrammes en ArmorStand, menus coffre).
- Config : nouvelles clés `worlds.lucky` et `lucky.*`, lues avec des valeurs par défaut (pas besoin de modifier config.yml existant).

## 43. Retours des testeurs : hub à la connexion, île du spawn, châteaux par niveaux

- Connexion : tout le monde arrive au hub à chaque connexion (remplace « seuls les nouveaux joueurs », section 33). Le portail et la boussole « Monde survie » ramènent à la dernière position dans le monde survie uniquement : une position de Lucky Island, du monde castle ou du hub n'est plus jamais mémorisée ni utilisée (cause du bug où « aller en survie » renvoyait ailleurs et où il fallait /spawn). Si la position mémorisée est prise dans un bloc ou au-dessus du vide (monde régénéré), arrivée sur le plus haut bloc de la colonne. Sans position : le kiosque du spawn.
- Spawn survie (`SpawnBuilder.VERSION` 2) : le kiosque est inchangé mais posé sur une île flottante à `spawn.island-height` (70) blocs au-dessus du sol : dessus d'herbe fleurie au bord irrégulier, dessous en cône de terre et de roche veinée de minerais, racines, lianes lumineuses et lichen qui pendent, quatre îlots satellites. Le dé reste le moyen normal d'en descendre. Sauter de l'île (`spawn/SpawnFall`) : Chute lente tant que la chute dure, retirée au contact du sol ou de l'eau, à la téléportation et à la déconnexion. La protection du spawn couvre toute la colonne sous l'île.
- Châteaux à niveaux (0 à 3, `castle/CastleModel` et un modèle par niveau, inspirés des références de l'utilisateur), aux couleurs de la faction (pans de toit en terre cuite, faîtages et bandeaux en béton, vitraux, drapeaux de laine, bannières, tapis), pierre et bois neutres :
  - 0 `CastleFort` : petit fort, cour carrée crénelée, trois tours à créneaux, une tour à toit conique, donjon à drapeau ;
  - 1 `CastleRing` : enceinte ronde, châtelet, logis à colombages sous toit à deux pans, grande tour conique, puits et jardin ;
  - 2 `CastleManor` : enceinte carrée à quatre tours coniques, châtelet à deux tours, grand logis et deux ailes, tours de façade, beffroi ;
  - 3 `CastleCitadel` : citadelle sur une colline gravie par un grand escalier, enceinte ronde à six tours, grand donjon de pierre claire à hauts vitraux, quatre tours d'angle et flèche centrale.
- XP de château : à chaque fin de semaine, la faction gagne ses points de la semaine / `castle.points-per-xp` (20) XP, soit une XP proportionnelle aux points ; 100 XP = un niveau, le surplus est gardé ; au niveau 3, plus d'XP. Message aux membres ; montée de niveau : titre, fanfare et reconstruction (étalée de 2 s en 2 s entre factions). Champs `Faction.castleLevel` et `castleXp` (nullables, absents = 0). Hologramme du nom, du niveau et de l'XP au-dessus de l'arrivée. Indépendant des niveaux de faction achetés au trésor (section 14).
- Changement de modèle : le contenu de tous les contenants de l'emprise (coffres, tonneaux, fours, entonnoirs, alambics, boîtes de Shulker avec leur contenu) est remis dans des coffres de récupération dans la cour ; les autres blocs posés par les joueurs sont perdus. Joueurs présents ramenés à l'arrivée. Un marqueur dans le PDC du monde castle (`castle_slot_<n>` = faction, niveau, version des modèles) fait construire les châteaux manquants (monde régénéré) et reconstruire ceux d'un autre niveau ou d'une version plus ancienne au démarrage.
- Admin : `/bixbite castlelevel <idFaction> [niveau]` (sans niveau : +1), remet l'XP à 0 et reconstruit.
- Sortie stylisée : avec le pack, une arche de pierre noire veinée de braise et un voile de portail rouge animé (obsidienne pleureuse, custom_model_data 1, ItemDisplay x2) se dresse sur la station ; clic sur l'arche ou sur le bloc = sortie. Sans le pack, le bloc d'obsidienne pleureuse seul, comme avant.
- Toutes les maps ont été régénérées le 2026-12-11 (ancien dossier `server/world` renommé `server/world-ancien-2`) : survie, lobby, Lucky Island et monde castle. Les données du plugin (factions, trésor, revendications) sont conservées ; les inventaires et positions vanilla repartent de zéro.

## 44. Château légendaire (niveau 4) et monde castle sans mobs

- Niveau 4 « légendaire » (`castle/CastleLegendary`, d'après la référence de l'utilisateur) : forteresse de tours carrées en pierre grise (briques de pierre et de tuf, soubassements de deepslate) adossée à une montagne enneigée et boisée d'épicéas. Cour basse fermée par une enceinte épaisse, grand châtelet à porte en arc et herse, tours d'angle et latérales ; terrasse taillée dans la roche, gravie par un escalier ; grand donjon surmonté d'une haute tour, tour avant, tours arrière dont une à pavillon de bois ; passerelles de bois. Couleurs de la faction : vitraux, pavillons, bandeau, drapeaux.
- Paliers d'XP : 100 XP pour passer des niveaux 0 à 3, 1000 XP du niveau 3 au niveau 4 (`CastleModel.xpToNext`). Plus d'XP au niveau 4. Hologramme « Niveau 4 - Légendaire ». `/bixbite castlelevel` accepte 0 à 4.
- Monde castle sans mobs : règles du monde (apparitions de mobs, monstres, patrouilles, phantoms, marchands ambulants) désactivées, générateur sans mobs, toute apparition annulée sauf celles d'un joueur (œuf, commande, distributeur, reproduction, golems). Les mobs d'avant cette règle sont retirés au chargement de leur chunk (ceux venus d'un joueur sont marqués et gardés, ainsi que les mobs nommés ou apprivoisés).

## 45. Niveau individuel et montures

- Niveau individuel (`progression/PlayerLevels`) : tiré des points cumulés du joueur (gains positifs seulement, ceux de /top), rien de nouveau à stocker. Niveau L atteint à `player-level.points-factor` x (L - 1)^2 points (20 : niveau 10 à 1 620 points, niveau 50 à 48 020), plafond 100. Affiché en jaune après le pseudo, au-dessus de la tête et dans le Tab (suffixe d'équipe de `NameTagManager`, lisible par tous les clients), dans la sidebar (`<player_level>`, ligne « PROFIL niv. X » du config.yml par défaut) et dans l'écurie. Montée de niveau : titre, fanfare, annonce des montures débloquées. Admin : `/bixbite playerlevel <joueur> <niveau>` fixe les points cumulés au seuil du niveau (le classement cumulé de /top suit ; points de la semaine et de la faction inchangés).
- Montures (`mount/`), 16 au choix, débloquées par le niveau : âne (1), mule (3), cheval de ferme (5), cheval de bannière en caparaçon de cuir teint à la couleur de la faction (8), chameau (12), destriers de cuivre (16) et de fer (20), cheval squelette (24), nautile marin (28, à appeler dans l'eau), cheval zombie (30), destrier doré (34), chameau momifié (38), destriers de diamant (42) et de netherite (45, traînée de braises), coursier de Bixbite (48, caparaçon rouge, traînée rouge, le plus rapide), ghast joyeux volant (50, harnais à la couleur de la faction, clients récents uniquement). Vitesse et saut croissants (attributs de l'entité).
- Écurie : menu coffre `/monture` (alias `/montures`, `/mount`, `/cheval`), aussi dans `/reglages`. En-tête : niveau et barre de progression ; clic gauche sur une monture débloquée = l'appeler, clic droit = favorite (glint) ; `/monture appeler` appelle la favorite, `/monture renvoyer`. Champ `PlayerData.mount` (nullable).
- Règles : une monture par joueur, apparue sous lui dans le monde survie ou le monde castle, jamais en combat (anti-fuite, comme la téléportation, pas un délai). Invulnérable, sans butin, réservée à son maître (personne d'autre ne monte, n'ouvre son inventaire, ne la nourrit ni ne l'attache). Elle disparaît dans un nuage quand il descend, meurt, change de monde ou se déconnecte ; non persistante (retirée au chargement si un arrêt brutal l'a laissée).

## 46. Raids de château

- Choix de l'utilisateur : attaque seulement pendant la fenêtre des points multipliés de fin de semaine ; butin 10 % du trésor et 25 % de l'XP de château ; cœur à points de vie, reformé la semaine suivante.
- Cœur (`castle/CastleRaid`) : cristal de l'End posé dans la cour de chaque modèle (`CastleModel.heart()`, entre l'arrivée et le donjon, emplacement vérifié sur les rendus), visible par tous les clients, nom au-dessus avec les points de vie. Non persistant, recréé chaque seconde s'il manque ou si le château a changé de modèle ; les cristaux orphelins sont retirés au chargement.
- Points de vie : `castle.raid.heart-health` (300) + `health-per-level` (150) x niveau du château. Tous les dégâts vanilla sont annulés (pas d'explosion) ; seuls les coups et projectiles des joueurs comptent, à la valeur de leur arme. Interdit à sa propre faction et aux alliés ; hors fenêtre, message dans la barre d'action. Pas de régénération pendant la fenêtre ; points de vie remis à plein à sa fermeture.
- Bossbar « Raid » montrée aux défenseurs connectés (partout) et aux joueurs présents dans le château dès le premier coup ; les défenseurs reçoivent un titre et l'alarme au premier coup de la fenêtre.
- Destruction : `castle.raid.treasury-percent` (10) % du trésor et `xp-percent` (25) % de l'XP de château en cours passent à la faction du joueur qui donne le coup final (jamais de perte de niveau ; l'XP reçue peut faire monter le château des attaquants). Annonce à tout le serveur, titres aux deux factions. `Faction.raidedWeek` (nullable) retient la semaine : un seul pillage par château et par semaine, même après un redémarrage.
- `CastleManager.grantXp` regroupe désormais l'ajout d'XP de château (fin de semaine et pillage).
