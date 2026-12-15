#!/usr/bin/env bash
# Restaure une sauvegarde dans une base CIBLE explicite (procédure de docs/operations.md §4.3).
#
# Usage :
#   scripts/db-restore.sh <sauvegarde.dump[.gpg]> <url-de-la-base-cible> [--yes]
#
# ⚠️ La restauration SUPPRIME puis recrée les objets de la base cible (--clean).
#    Restaurez d'abord dans une base DISTINCTE (ex. boulangerie_restore) pour vérifier la sauvegarde,
#    et ne visez la production qu'en connaissance de cause. Sans --yes, la cible est affichée et
#    vous devez retaper le nom de la base pour confirmer.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=scripts/_pg-url.sh
source "$here/_pg-url.sh"

file="${1:-}"; target="${2:-}"; confirm="${3:-}"
if [[ -z "$file" || -z "$target" ]]; then
  sed -n '2,11p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//' >&2
  exit 2
fi
[[ -f "$file" ]] || { echo "Fichier introuvable : $file" >&2; exit 1; }
command -v pg_restore >/dev/null || { echo "pg_restore introuvable : installer les outils clients PostgreSQL." >&2; exit 1; }

pg_export_from_url "$target"

echo "Restauration de : $file"
echo "Vers            : $(pg_describe_target)"
if [[ "$confirm" != "--yes" ]]; then
  read -r -p "Les objets de cette base seront supprimés puis recréés. Retapez le nom de la base pour confirmer : " answer
  [[ "$answer" == "$PGDATABASE" ]] || { echo "Annulé." >&2; exit 1; }
fi

if [[ "$file" == *.gpg ]]; then
  command -v gpg >/dev/null || { echo "Fichier chiffré mais gpg est introuvable." >&2; exit 1; }
  gpg --batch --decrypt "$file" | pg_restore --no-owner --no-privileges --clean --if-exists --dbname="$PGDATABASE"
else
  pg_restore --no-owner --no-privileges --clean --if-exists --dbname="$PGDATABASE" "$file"
fi

echo "Restauration terminée. Au prochain démarrage, Flyway applique les migrations manquantes."
