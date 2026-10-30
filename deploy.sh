#!/usr/bin/env bash
set -euo pipefail

# Racine du projet
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PLUGIN_DIR="${ROOT_DIR}/plugin"
SERVER_PLUGINS_DIR="${ROOT_DIR}/server/plugins"

echo "=== Déploiement Bixbite ==="

# 1. Vérifier si un processus paper.jar est en cours d'exécution
if pgrep -f "paper.jar" > /dev/null 2>&1; then
    echo "ERREUR : Un processus Paper est actuellement en cours d'exécution !" >&2
    echo "Arrêtez d'abord le serveur (tapez 'stop' dans la console du serveur) avant de déployer." >&2
    exit 1
fi

# 2. Compiler le plugin
echo "Compilation du plugin avec Gradle..."
(
    cd "${PLUGIN_DIR}"
    ./gradlew build
)

# 3. Copier le jar dans server/plugins/
mkdir -p "${SERVER_PLUGINS_DIR}"

JAR_FILE=$(find "${PLUGIN_DIR}/build/libs" -maxdepth 1 -name "bixbite-*.jar" ! -name "*-plain.jar" | head -n 1)

if [ -z "${JAR_FILE}" ] || [ ! -f "${JAR_FILE}" ]; then
    echo "ERREUR : Aucun fichier bixbite-*.jar trouvé dans ${PLUGIN_DIR}/build/libs !" >&2
    exit 1
fi

cp -f "${JAR_FILE}" "${SERVER_PLUGINS_DIR}/"
echo "Succès : $(basename "${JAR_FILE}") copié dans server/plugins/"
echo "Vous pouvez maintenant lancer le serveur :"
echo "  cd server && java -Xms1G -Xmx2G -jar paper.jar --nogui"
