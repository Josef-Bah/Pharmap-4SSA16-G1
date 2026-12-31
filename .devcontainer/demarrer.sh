#!/usr/bin/env bash
# Démarre Pharmap dans GitHub Codespaces. Relançable à volonté : bash .devcontainer/demarrer.sh [--build]
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -n "${CODESPACE_NAME:-}" ] && [ ! -f .env ]; then
  domaine="${GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN:-app.github.dev}"
  front="https://${CODESPACE_NAME}-4200.${domaine}"
  # Keycloak passe par le nginx du front : une seule adresse, les ports restent privés
  cat > .env <<FIN
PUBLIC_FRONT_URL=${front}
PUBLIC_KEYCLOAK_URL=${front}
PUBLIC_GATEWAY_URL=https://${CODESPACE_NAME}-8085.${domaine}
FIN
fi

docker compose up -d --wait --wait-timeout 1200 "$@"

echo
echo "Pharmap est prêt : $(grep -s '^PUBLIC_FRONT_URL=' .env | cut -d= -f2- || true)"
echo "Vérification : docker compose --profile verification run --rm verification"
