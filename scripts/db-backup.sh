#!/usr/bin/env bash
# Sauvegarde la base PostgreSQL (procédure de docs/operations.md §4).
#
# Usage :
#   DATABASE_URL='postgres://utilisateur:motdepasse@hôte/base' scripts/db-backup.sh [dossier]
#
# Variables :
#   DATABASE_URL         URL de la base (Render : « External Database URL » depuis votre poste).
#   BACKUP_DIR           Dossier de destination (défaut : ./backups, ignoré par Git).
#   RETENTION_DAYS       Supprime les sauvegardes plus anciennes (défaut : 30 ; 0 = ne rien supprimer).
#   BACKUP_GPG_RECIPIENT Chiffre le fichier pour ce destinataire GPG (clé publique suffisante).
#                        La base contient des données financières et personnelles : à utiliser dès
#                        que les sauvegardes quittent votre poste.
#
# À lancer AVANT chaque migration (voir docs/operations.md §5).
# Ne jamais versionner les sauvegardes dans Git.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=scripts/_pg-url.sh
source "$here/_pg-url.sh"

: "${DATABASE_URL:?Définir DATABASE_URL (postgres://utilisateur:motdepasse@hôte/base)}"
dir="${1:-${BACKUP_DIR:-./backups}}"
retention="${RETENTION_DAYS:-30}"

command -v pg_dump >/dev/null || { echo "pg_dump introuvable : installer les outils clients PostgreSQL." >&2; exit 1; }
[[ "$retention" =~ ^[0-9]+$ ]] || { echo "RETENTION_DAYS doit être un entier." >&2; exit 1; }
if [[ -n "${BACKUP_GPG_RECIPIENT:-}" ]]; then
  command -v gpg >/dev/null || { echo "BACKUP_GPG_RECIPIENT défini mais gpg est introuvable." >&2; exit 1; }
fi

pg_export_from_url "$DATABASE_URL"
unset DATABASE_URL   # ne le garde pas dans l'environnement des sous-processus

mkdir -p "$dir"
chmod 700 "$dir"
stamp="$(date +%Y-%m-%d_%H%M%S)"
final="$dir/${PGDATABASE}_${stamp}.dump"
partial="$final.partial"
trap 'rm -f "$partial"' EXIT   # jamais de fichier à moitié écrit sous le nom définitif

echo "Sauvegarde de $(pg_describe_target)…"
umask 077
pg_dump --format=custom --no-owner --no-privileges --file="$partial"

# Contrôle : une archive illisible n'est pas une sauvegarde.
tables="$(pg_restore --list "$partial" | grep -c ' TABLE public ' || true)"
if [[ "$tables" -lt 1 ]]; then
  echo "Sauvegarde invalide : aucune table dans l'archive." >&2
  exit 1
fi

if [[ -n "${BACKUP_GPG_RECIPIENT:-}" ]]; then
  gpg --batch --yes --trust-model always --encrypt --recipient "$BACKUP_GPG_RECIPIENT" \
      --output "$final.gpg" "$partial"
  final="$final.gpg"
else
  mv "$partial" "$final"
  echo "⚠️  Sauvegarde NON chiffrée (définir BACKUP_GPG_RECIPIENT pour la chiffrer)." >&2
fi

echo "OK : $final ($(du -h "$final" | cut -f1), $tables tables)"

if [[ "$retention" -gt 0 ]]; then
  # Ne supprime que les fichiers de CETTE base, jamais le fichier qu'on vient de créer.
  deleted="$(find "$dir" -maxdepth 1 -type f -name "${PGDATABASE}_*.dump*" -mtime +"$retention" \
             ! -path "$final" -print -delete | wc -l)"
  [[ "$deleted" -gt 0 ]] && echo "Rétention ${retention} j : $deleted ancienne(s) sauvegarde(s) supprimée(s)."
fi
exit 0
