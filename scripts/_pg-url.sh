#!/usr/bin/env bash
# Utilitaire partagé (à « sourcer ») : décompose une URL PostgreSQL en variables PG*.
#
# Pourquoi : passer l'URL entière à pg_dump/pg_restore exposerait le mot de passe dans la liste des
# processus. Les variables d'environnement PG* ne sont, elles, pas visibles des autres utilisateurs.
#
# Accepte postgres://utilisateur:motdepasse@hôte[:port]/base[?sslmode=require]
# (format fourni par Render). Le mot de passe peut être encodé en pourcentage.

pg_export_from_url() {
  local url="$1"
  local re='^postgres(ql)?://([^:@/]+)(:([^@]*))?@([^:/?]+)(:([0-9]+))?/([^?]+)(\?(.*))?$'
  if [[ ! "$url" =~ $re ]]; then
    echo "URL PostgreSQL invalide (attendu : postgres://utilisateur:motdepasse@hôte[:port]/base)." >&2
    return 1
  fi
  PGUSER="$(_pg_urldecode "${BASH_REMATCH[2]}")"
  PGPASSWORD="$(_pg_urldecode "${BASH_REMATCH[4]}")"
  PGHOST="${BASH_REMATCH[5]}"
  PGPORT="${BASH_REMATCH[7]:-5432}"
  PGDATABASE="${BASH_REMATCH[8]}"
  export PGUSER PGPASSWORD PGHOST PGPORT PGDATABASE
  if [[ "${BASH_REMATCH[10]:-}" =~ sslmode=([a-z-]+) ]]; then
    export PGSSLMODE="${BASH_REMATCH[1]}"
  fi
}

_pg_urldecode() {
  local data="${1//+/ }"
  printf '%b' "${data//%/\\x}"
}

# Affiche la cible sans le mot de passe.
pg_describe_target() {
  echo "${PGUSER}@${PGHOST}:${PGPORT}/${PGDATABASE}"
}
