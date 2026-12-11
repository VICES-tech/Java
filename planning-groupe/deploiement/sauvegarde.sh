#!/bin/bash
# =====================================================================
# Sauvegarde de PlanIt : la base de données et les fichiers joints.
# À lancer chaque nuit (voir GUIDE.md, « Sauvegardes automatiques »).
# Les sauvegardes de plus de 14 jours sont supprimées.
# =====================================================================
set -euo pipefail

cd "$(dirname "$0")"
mkdir -p sauvegardes
date=$(date +%Y-%m-%d_%H%M)

# la base, au format de pg_dump (se restaure avec pg_restore)
docker compose exec -T base pg_dump -U planit -d planit --format=custom > "sauvegardes/base_${date}.dump"

# les fichiers joints (audio, vidéo, PDF…)
docker compose exec -T app tar -czf - -C /app/data fichiers > "sauvegardes/fichiers_${date}.tar.gz"

# ménage : on garde 14 jours
find sauvegardes -type f -mtime +14 -delete

echo "Sauvegarde terminée : sauvegardes/base_${date}.dump et sauvegardes/fichiers_${date}.tar.gz"
