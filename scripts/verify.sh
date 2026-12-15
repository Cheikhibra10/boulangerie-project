#!/usr/bin/env bash
# Reproduit la CI en local avant de pousser : tests, vérification de modularité, puis (option) image Docker.
#
# Usage : scripts/verify.sh [--docker]
# Docker doit être lancé (les tests utilisent Testcontainers).
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

if command -v mvn >/dev/null; then mvn_cmd=(mvn); else mvn_cmd=(sh ./mvnw); fi

echo "▶ Tests et vérification de modularité"
"${mvn_cmd[@]}" -B -ntp verify

if [[ "${1:-}" == "--docker" ]]; then
  echo "▶ Construction de l'image Docker"
  docker build -t boulangerie-api:local .
fi
echo "✅ Prêt à pousser."
