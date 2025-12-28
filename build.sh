#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR=$(cd "$(dirname "$0")" && pwd)

cd "$ROOT_DIR/backend"
if [ ! -f "mvnw" ]; then
  mvn clean test package
else
  ./mvnw clean test package
fi

cd "$ROOT_DIR/frontend"
if [ ! -d "node_modules" ]; then
  npm install
else
  npm install
fi
npm run build

cd "$ROOT_DIR"
if [ -f docker-compose.yml ]; then
  docker-compose down || true
  docker-compose up -d
else
  echo "docker-compose.yml not found"
  exit 1
fi
