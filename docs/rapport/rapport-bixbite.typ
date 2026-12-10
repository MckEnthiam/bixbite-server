// Rapport de session Bixbite - compilé avec : typst compile rapport-bixbite.typ
#let red = rgb("#b3001b")
#let darkred = rgb("#6e0010")
#let muted = rgb("#5b5b66")
#let soft = rgb("#f7f1f2")
#let line-col = rgb("#e4d6d9")

#set document(title: "Bixbite - rapport de session", author: "Claude")
#set page(
  paper: "a4",
  margin: (x: 2.1cm, top: 2.2cm, bottom: 2.2cm),
  footer: context [
    #set text(8pt, fill: muted)
    Bixbite - rapport du 10 décembre 2026 #h(1fr) #counter(page).display("1 / 1", both: true)
  ],
)
#set text(font: ("Inter", "Noto Sans", "DejaVu Sans"), size: 10pt, lang: "fr")
#set par(justify: true, leading: 0.62em)
#set heading(numbering: "1.1")
#show heading.where(level: 1): it => {
  v(0.9em)
  block(text(15pt, weight: "bold", fill: darkred, it))
  v(-0.35em)
  line(length: 100%, stroke: 0.8pt + red)
  v(0.3em)
}
#show heading.where(level: 2): it => {
  v(0.5em)
  text(11.5pt, weight: "bold", fill: red, it)
  v(0.15em)
}
#show raw: set text(font: "DejaVu Sans Mono", size: 8.6pt)
#show raw.where(block: false): it => box(fill: soft, inset: (x: 3pt, y: 0pt), outset: (y: 3pt), radius: 2pt, it)
#set table(stroke: 0.5pt + line-col, inset: 6pt)
#show table.cell.where(y: 0): set text(weight: "bold", fill: white)

#let note(title, body, color: red) = block(
  width: 100%, fill: soft, stroke: (left: 3pt + color), inset: 10pt, radius: 2pt,
  [#text(weight: "bold", fill: color, title) \ #body],
)
#let check = box(width: 8pt, height: 8pt, stroke: 0.7pt + muted, radius: 1pt)
#let todo(body) = grid(columns: (12pt, 1fr), gutter: 4pt, check, body)

// ------------------------------------------------------------------ couverture
#align(center)[
  #v(2.2cm)
  #text(34pt, weight: "black", fill: darkred, tracking: 3pt)[BIXBITE]
  #v(0.2em)
  #text(13pt, fill: muted)[Serveur survie faction - plugin Paper 26.3]
  #v(1.4cm)
  #text(17pt, weight: "bold")[Rapport de session]
  #v(0.2em)
  #text(11pt, fill: muted)[Phases 6 et 7 : territoire, zones, progression et événements]
  #v(0.2em)
  #text(10pt, fill: muted)[10 décembre 2026]
]
#v(1.6cm)

#note("En bref")[
  Tu m'as laissé choisir les fonctionnalités. J'ai livré *9 commits* (36 fichiers, environ 3 100 lignes) qui couvrent toute la phase 6 et l'essentiel de la phase 7 :
  - deux corrections importantes, dont une qui *remettait la semaine à zéro à chaque redémarrage* ;
  - points x2 en fin de semaine ;
  - territoire par chunk avec protection et carte ;
  - zones à capturer ;
  - niveaux de faction et coffre de faction ;
  - primes ;
  - largages ;
  - sidebar mise à jour.

  Tout compile et chaque fonctionnalité est notée dans `docs/DECISIONS.md` (sections 10 à 18). *Rien n'a été testé en jeu* : je ne lance jamais Paper. La section 4 donne la marche à suivre et la section 5 la liste de tests.
]

#v(0.6cm)
#text(weight: "bold", fill: darkred)[Ce qu'il te reste à faire, dans l'ordre]
+ Arrêter le serveur, mettre à jour `config.yml` (section 4), lancer `./deploy.sh`.
+ Dérouler la liste de tests (section 5) avec Ethiam et Ethiam2, sur 26.3 et 1.16.5.
+ Ajuster les valeurs d'équilibrage dans `config.yml` (coûts, points, intervalles) selon tes sensations.

#pagebreak()
#outline(title: [Sommaire], depth: 2, indent: 1em)
#pagebreak()

// ------------------------------------------------------------------ 1
= Ce qui a été livré

#table(
  columns: (auto, 1fr, auto),
  fill: (x, y) => if y == 0 { darkred } else if calc.odd(y) { white } else { soft },
  [Commit], [Contenu], [Phase],
  [`74f70d9`], [Corrections : semaine conservée au redémarrage, sauvegardes regroupées, podium sans emoji], [fix],
  [`2fea1ba`], [Fenêtre de points multipliés (x2) en fin de semaine], [7],
  [`9295def`], [Territoire par chunk, protection, carte en menu, commandes `/f claim`], [6],
  [`e779010`], [Zones à capturer avec barre de progression], [6],
  [`83c896b`], [Niveaux de faction achetés avec le trésor], [7],
  [`81a28d3`], [Coffre de faction partagé, débloqué par le niveau], [7],
  [`bfa0e5e`], [Primes sur la tête des joueurs (`/prime`)], [7],
  [`adb7655`], [Largages de coffres de butin], [7],
  [`d47f18a`], [Sidebar : zone, niveau, territoire, bonus x2 (config-version 4)], [sidebar],
)

Chaque commit compile seul et ne touche que ses fichiers (`git add` ciblés). Les choix de conception sont justifiés dans `docs/DECISIONS.md`. J'ai aussi mis à jour la section « État d'avancement » de `CLAUDE.md` (fichier non suivi par git, laissé hors des commits).

== Pourquoi ces choix
Je suis parti de la feuille de route de `CLAUDE.md` et j'ai donné la priorité à ce qui crée une *boucle de jeu complète* :
+ On farm des points.
+ Les points rapportent du Bixbite en fin de semaine.
+ Le Bixbite achète du territoire, des niveaux et des primes.
+ Le territoire protège ce qu'on a construit et les zones donnent une raison de se battre.

Sans usage du Bixbite, l'économie de la phase 4 tournait à vide ; c'est maintenant le carburant de toute la progression.

Je n'ai pas fait le boss mondial, les missions ni les titres : ce sont les plus coûteux à équilibrer et à tester sans retour en jeu. Ils sont décrits en section 7.

// ------------------------------------------------------------------ 2
= Les corrections

== La semaine repartait à zéro à chaque redémarrage
Dans `onDisable`, le plugin libérait le gestionnaire de semaine *avant* la sauvegarde finale. Celle-ci écrivait alors une semaine neuve (semaine 1, 0 seconde écoulée) dans `week.json`. Chaque `stop` effaçait donc la progression de la semaine en cours. L'état est maintenant capturé avant la libération.

== Une sauvegarde complète à chaque bloc miné
`PointsManager.award()` copiait toutes les données et lançait une écriture disque *à chaque point gagné*. En farm intensif, ça fait des dizaines d'écritures par seconde, et deux écritures simultanées pouvaient se marcher dessus sur le même fichier temporaire.

Maintenant :
- les points lèvent un simple drapeau ;
- une tâche écrit au plus une fois toutes les 10 secondes (`storage.flush-seconds`) ;
- l'écriture est verrouillée ;
- la sauvegarde finale à l'arrêt reste synchrone.

== Divers
- Médailles emoji de l'annonce de fin de semaine remplacées par « 1er / 2e / 3e », conformément à la règle « aucun emoji ».
- Nouvel utilitaire `JsonFile<T>` : lecture tolérante et écriture atomique pour tous les nouveaux fichiers de données.

// ------------------------------------------------------------------ 3
= Les nouvelles fonctionnalités

== Points x2 en fin de semaine (phase 7)
Pendant les `events.double-points-minutes` dernières minutes (5 par défaut), tous les gains de points sont multipliés par `events.double-points-multiplier` (2,0). Les pertes (mort) ne le sont pas.

À l'ouverture de la fenêtre : annonce dans le chat avec un son, bossbar violette avec « Points x2 » dans le titre, « x2 » sur la ligne Semaine de la sidebar. Tout passe par `award()`, qui reste la seule porte d'entrée des points.

== Territoire par chunk (phase 6)
#table(
  columns: (auto, 1fr),
  fill: (x, y) => if y == 0 { darkred } else if calc.odd(y) { white } else { soft },
  [Règle], [Valeur par défaut (`territory.*`)],
  [Qui peut revendiquer], [Chef et Officiers d'une faction *personnalisée*. Aurore et Noone n'ont pas de territoire : c'est la motivation pour fonder sa faction.],
  [Coût], [5 Bixbite par chunk, pris dans le trésor. Aucun remboursement à l'abandon.],
  [Limite], [4 + 2 par membre + 3 par niveau au-dessus de 1],
  [Adjacence], [Chaque nouveau chunk doit toucher le territoire (sauf le premier). Impossible de voler le chunk d'une autre faction.],
  [Protection], [Dans le territoire d'une autre faction : ni casser, ni poser, ni ouvrir coffres et portes, ni seaux, ni feu, ni cadres, ni porte-armures. Explosions, pistons et liquides ne traversent pas les frontières.],
  [Contournement], [Op *en créatif* seulement : ton compte op en survie est soumis aux règles, donc tu peux tester la protection avec.],
)

Interface :
- *Carte* (`/f carte` ou bouton « Territoire » du menu `/f`) : 9 x 5 chunks autour du joueur, nord en haut. Couleurs : vert pour nous, rouge pour une autre faction, violet pour une zone à capturer, blanc pour un chunk libre. Clic sur un chunk libre pour le revendiquer, sur un chunk à nous pour l'abandonner (avec confirmation).
- *Raccourcis* : `/f claim` et `/f unclaim` sur le chunk où l'on se trouve.
- *Actionbar* « Territoire de X » ou « Zone libre » quand on change de territoire.
- *Dissolution* : le territoire d'une faction dissoute est libéré automatiquement. Une future faction du même nom n'en hérite jamais.

== Zones à capturer (phase 6)
Un admin crée une zone circulaire à sa position : `/bixbite zone create <nom> <rayon>`. Ensuite, chaque seconde :
- *Une seule faction présente* : elle capture la zone en 60 s. Ses membres présents gagnent 50 points à la capture et tout le serveur est prévenu.
- *Zone tenue* : les membres présents de la faction qui la tient gagnent 20 points par minute.
- *Plusieurs factions présentes* : zone contestée, rien ne bouge.

Une barre de boss violette, visible seulement de ceux qui sont dans la zone, affiche l'état : neutre, capture à n %, tenue par X, contestée. Les zones sont ouvertes à *toutes* les factions, Aurore et Noone comprises : c'est le contenu PvP commun. On ne peut pas les revendiquer ni y construire. `/zones` liste les zones et leurs détenteurs.

== Niveaux de faction (phase 7)
Le Chef ou un Officier dépense le trésor pour monter de niveau (bouton « Niveau » du menu `/f`). Par défaut :

#table(
  columns: (auto, auto, auto, 1fr),
  fill: (x, y) => if y == 0 { darkred } else if calc.odd(y) { white } else { soft },
  [Niveau], [Coût], [Chunks bonus], [Coffre de faction],
  [1], [-], [+0], [aucun],
  [2], [100], [+3], [27 places],
  [3], [300], [+6], [36 places],
  [4], [700], [+9], [45 places],
  [5], [1 500], [+12], [54 places],
)
Le champ `level` est compatible avec ton `factions.json` actuel : absent, il vaut niveau 1 (règle Gson respectée).

== Coffre de faction (phase 7)
Un inventaire partagé par faction (`/f coffre`), débloqué au niveau 2. Il est ouvert à tous les membres ; deux membres qui l'ouvrent en même temps voient le même contenu, sans duplication possible.

Le contenu est sauvegardé dans `chests.json` à chaque fermeture et à l'arrêt, au format officiel de Paper. Le coffre grandit avec le niveau et ne rétrécit jamais. Un joueur qui change de faction voit le coffre de son ancienne faction se fermer.

== Primes (phase 7)
`/prime <joueur> <montant>` : on paie en Bixbite *physiques* de son inventaire pour mettre une prime sur un joueur. Les primes se cumulent et sont annoncées à tous. Celui qui tue la cible empoche la prime (au sol si son inventaire est plein). `/prime` affiche les 10 plus fortes primes.

Il n'y a aucune restriction sur le tueur : la prime a été payée, aucun Bixbite n'est créé, il n'y a donc rien à exploiter.

== Largages (phase 7)
Toutes les 10 minutes, s'il y a au moins 2 joueurs en ligne, un coffre de butin tombe à moins de 500 blocs du spawn, jamais dans un territoire ni dans une zone. Ses coordonnées sont annoncées.

Le coffre contient : diamants, fer, pommes dorées, perles, fioles d'XP, nourriture (table configurable) et 5 à 20 Bixbite. Le premier qui l'ouvre gagne 25 points. Le coffre disparaît au bout de 5 minutes. `/bixbite airdrop` en lance un tout de suite.

== Sidebar (config-version 4)
Toujours 15 lignes. Chaque ligne a été vérifiée avec la vraie découpe legacy : elle tient en 2 x 16 caractères pour les vieux clients.
#block(fill: soft, inset: 10pt, radius: 2pt, width: 100%)[
  #set text(font: "DejaVu Sans Mono", size: 8.6pt)
  #grid(columns: (1fr, 1fr), gutter: 6pt,
    [PROFIL \ Ethiam (Chef) \ Faction » Aurore \ Mes points » 120 (\#3) \ Zone » Libre \ \ FACTION niv. 2 \ Points » 450 (\#1)],
    [Trésor » 230 \ Terres » 6/16 \ \ SEMAINE \ Semaine 12 » 4min 59s x2 \ \ bixbite],
  )
]
« Membres » disparaît (visible dans `/f`) au profit de « Zone » et « Terres ».

// ------------------------------------------------------------------ 4
= Mise en route

#note("Important : config-version passe à 4")[
  Ton `config.yml` doit être mis à jour, au minimum le bloc `sidebar.lines`. Les nouvelles sections (`territory`, `zones`, `levels`, `airdrops`, `storage`) n'ont *pas* besoin d'être recopiées : Bukkit lit automatiquement les valeurs par défaut du jar pour toute clé absente de ton fichier.
]

*Option simple (recommandée).* Serveur arrêté :
+ Renomme `server/plugins/Bixbite/config.yml` en `config.yml.old`.
+ `./deploy.sh`, puis démarre le serveur : un `config.yml` neuf (version 4) est créé. Tape `stop`.
+ Recopie tes valeurs depuis le `.old` :
  - `week.duration-minutes: 30`
  - `economy.rank-multipliers: [10, 5, 2]`
  - `top.*`
  - `display-name` des factions de base
  - tout autre réglage que tu avais changé
+ Relance le serveur. La console ne doit plus afficher d'avertissement de version.

*Option rapide.* Dans ton `config.yml` existant, supprime tout le bloc `lines:` sous `sidebar:` (le jar fournira la nouvelle disposition) et mets `config-version: 4`.

Nouveaux fichiers créés automatiquement dans `plugins/Bixbite/` : `claims.json`, `zones.json`, `chests.json`, `bounties.json`. Les fichiers existants ne changent pas de format.

// ------------------------------------------------------------------ 5
= Liste de tests en jeu

Ethiam est op, Ethiam2 non. Fais chaque bloc sur 26.3 et vérifie l'affichage sur 1.16.5.

== Corrections
#todo[Note la semaine et le temps restant (`/bixbite week info`), `stop`, relance : la semaine et le temps écoulé sont conservés.]
#todo[Mine beaucoup de pierre pendant 30 s : aucun ralentissement, points à jour dans la sidebar. Après un `stop`, les points sont toujours là.]

== Points x2
#todo[`/bixbite week set 290` : à 5 min de la fin, annonce « Points x2 », bossbar violette, « x2 » dans la sidebar.]
#todo[Mine un minerai : le gain affiché est doublé. Meurs : la perte n'est pas doublée.]
#todo[À la fin de semaine (`/bixbite week end`), la bossbar redevient rouge et les gains reviennent à la normale.]

== Territoire
#todo[Ethiam crée une faction personnalisée et dépose du Bixbite (`/bixbite treasury add <id> 200`).]
#todo[`/f claim` : chunk revendiqué, 5 Bixbite en moins dans le trésor. Un chunk non collé : refus « doit toucher ».]
#todo[`/f carte` : chunks verts, vitre pleine au centre ; clic sur un chunk blanc voisin : revendiqué.]
#todo[Ethiam2 (autre faction) dans le territoire : ne peut ni casser, ni poser, ni ouvrir un coffre ou une porte ; actionbar « Territoire de ... ». Il peut quand même manger.]
#todo[Ethiam2 mine dans le territoire : aucun point gagné.]
#todo[TNT ou creeper dans le territoire : aucun bloc détruit. Seau de lave versé depuis l'extérieur : la lave ne rentre pas.]
#todo[Ethiam en créatif : peut construire partout. En survie dans le territoire d'Ethiam2 : bloqué.]
#todo[Aurore / Noone : `/f claim` refusé avec le message des factions de base. Dissolution de la faction : ses chunks redeviennent libres.]

== Zones à capturer
#todo[`/bixbite zone create centre 15` : zone créée ; `/zones` la liste ; chunk violet sur la carte ; construction impossible dedans (même pour les membres).]
#todo[Ethiam2 seul dans la zone : barre violette qui progresse jusqu'à 100 %, annonce de capture, +50 points.]
#todo[Ethiam rentre : « contestée », la progression s'arrête.]
#todo[Zone tenue : +20 points par minute pour les membres présents. Après un redémarrage, la zone reste à la même faction.]

== Niveaux, coffre, primes, largages
#todo[Menu `/f` > Niveau : passage au niveau 2 (100 Bixbite), annonce, « niv. 2 » et « Terres » augmentées dans la sidebar.]
#todo[`/f coffre` refusé au niveau 1, ouvert au niveau 2 (27 places). Ethiam et un membre l'ouvrent en même temps : même contenu.]
#todo[Mets des objets dans le coffre, `stop`, relance : les objets sont toujours là.]
#todo[`/prime Ethiam2 10` avec 10 Bixbite dans l'inventaire : annonce, Bixbite retirés. Ethiam tue Ethiam2 : il reçoit 10 Bixbite.]
#todo[`/bixbite airdrop` : annonce des coordonnées, coffre au sol rempli ; le premier qui l'ouvre gagne 25 points ; disparition après 5 min.]

== Sidebar et anciens clients
#todo[26.3 : 15 lignes, pas de nombres rouges, « Zone » change en entrant dans un territoire.]
#todo[1.16.5 : mêmes textes et couleurs (nombres rouges à droite : normal), carte du territoire lisible, barres de boss visibles.]

// ------------------------------------------------------------------ 6
= Limites connues et risques

#note("Aucun test en jeu", color: darkred)[
  Toutes les API Paper utilisées ont été vérifiées dans le jar 26.3 et le projet compile après chaque commit, mais le comportement réel n'a pas été observé. Les points les plus susceptibles de demander un ajustement : la protection (cas d'interaction oubliés), le placement des largages (terrain, eau) et l'équilibrage des valeurs.
]

- *Protection* : la propagation du feu et les monstres ne sont pas bloqués dans les territoires. Tuer les animaux d'une autre faction reste possible.
- *Coffre de faction* : perdu avec la faction quand le dernier membre part. Le message de confirmation ne mentionne que le trésor.
- *Zones* : la progression de capture en cours est perdue au redémarrage (la faction détentrice est conservée).
- *Largages* : un coffre encore présent à l'arrêt du serveur reste un coffre normal. La première génération d'un chunk lointain peut provoquer un petit à-coup.
- *Sidebar* : un pseudo de 16 lettres avec le rôle « Officier » est coupé par « … » sur les clients antérieurs à 1.13 seulement.
- *Reload* : un `/bixbite reload` pendant la fenêtre x2 répète l'annonce « Points x2 ».
- *Sauvegardes* : en cas de crash brutal (pas de `stop`), au plus 10 secondes de points peuvent être perdues.

// ------------------------------------------------------------------ 7
= La suite (non réalisée)

Ces trois éléments de la phase 7 restent à faire. Voici comment je les aborderais, en réutilisant ce qui existe :

- *Boss mondial* : sur le modèle de `AirdropManager`, un monstre renforcé (Wither squelette ou Ravageur avec beaucoup de vie, nom rouge) apparaît à heure fixe dans la semaine. Points via `award()` pour chaque joueur au prorata des dégâts infligés, Bixbite pour le coup final. À rendre visible avec une bossbar Adventure, comme les zones.
- *Missions* : 3 objectifs tirés au hasard chaque semaine pour chaque faction (miner N minerais, tenir une zone N minutes, tuer N joueurs). Un `MissionManager` écoute les mêmes événements que `PointsListener` et verse une récompense en Bixbite au trésor. Fichier `missions.json`, remise à zéro dans `WeekManager.triggerWeekEnd`.
- *Titres* : préfixe de chat débloqué par des exploits (vainqueur de semaine, chasseur de primes, conquérant de zone). Champ nullable dans `PlayerData` (règle Gson), affichage dans `ChatListener`, choix dans un menu coffre.

*Pour continuer avec un autre agent* : `CLAUDE.md` et `docs/DECISIONS.md` sont à jour et suffisent comme point de départ. Demande-lui de les lire en premier, comme le prévoit ton `CLAUDE.md`.

// ------------------------------------------------------------------ annexe
= Annexe : commandes et permissions

#table(
  columns: (auto, 1fr),
  fill: (x, y) => if y == 0 { darkred } else if calc.odd(y) { white } else { soft },
  [Joueurs], [Effet],
  [`/f`], [Menu des factions (nouveaux boutons : Territoire, Niveau, Coffre)],
  [`/f claim` · `/f unclaim`], [Revendiquer ou abandonner le chunk actuel (Chef, Officiers)],
  [`/f carte`], [Carte du territoire 9 x 5],
  [`/f coffre`], [Coffre de faction (à partir du niveau 2)],
  [`/zones`], [Liste des zones à capturer],
  [`/prime` · `/prime <joueur> <montant>`], [Liste des primes, ou mettre une prime],
)
#v(0.4em)
#table(
  columns: (auto, 1fr),
  fill: (x, y) => if y == 0 { darkred } else if calc.odd(y) { white } else { soft },
  [Admin (`bixbite.admin`)], [Effet],
  [`/bixbite territory info|unclaim`], [Propriétaire du chunk actuel, ou libération forcée],
  [`/bixbite territory clear <faction>`], [Retire tout le territoire d'une faction],
  [`/bixbite zone create <nom> <rayon>`], [Crée une zone centrée sur toi (libère les chunks touchés)],
  [`/bixbite zone delete|reset <nom>` · `list`], [Supprimer, remettre à neutre, lister],
  [`/bixbite level set <faction> <niveau>`], [Forcer le niveau d'une faction],
  [`/bixbite bounty clear <joueur>`], [Retirer une prime (non remboursée)],
  [`/bixbite airdrop`], [Lancer un largage immédiatement],
)
#v(0.4em)
Permission `bixbite.territory.bypass` (op par défaut) : construire partout, uniquement en mode créatif.
