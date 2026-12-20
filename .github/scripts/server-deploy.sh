#!/usr/bin/env bash
set -euo pipefail

fail() { echo "::error::$*" >&2; exit 1; }

cd -P -- "${SERVER_DEPLOY_DIR:?}"
file="$PWD/docker-compose.yml"
cmp -s "$file" "$GITHUB_WORKSPACE/server/docker-compose.yml" ||
  fail "Live Compose file differs from the reviewed server definition."
for secret in db_pw db_tester_pw db_root_pw; do
  [[ -s "secrets/$secret" ]] || fail "Missing or empty secrets/$secret."
done

# up.sh starts a single-file project. Match its recorded location before
# trusting a project name (which the administrator may have customized).
labels=com.docker.compose
app=$(docker ps -q --filter "label=$labels.service=app" \
  --filter "label=$labels.project.working_dir=$PWD" \
  --filter "label=$labels.project.config_files=$file")
[[ -n "$app" && "$app" != *$'\n'* ]] || fail "Expected one running app from $file."
project=$(docker inspect -f "{{ index .Config.Labels \"$labels.project\" }}" "$app")
[[ -n "$project" ]] || fail "Missing Compose project name."
compose=(docker compose --project-directory "$PWD" -p "$project" -f "$file")
for service in app db proxy; do
  id=$("${compose[@]}" ps --status running -q "$service")
  [[ -n "$id" && "$id" != *$'\n'* ]] || fail "Expected one running $service in $project."
  source=$(docker inspect -f "{{ index .Config.Labels \"$labels.project.config_files\" }}" "$id")
  [[ "$source" == "$file" ]] || fail "$service was started with a different Compose configuration."
done
db=$("${compose[@]}" ps -q db)
[[ $(docker inspect -f '{{.State.Health.Status}}' "$db") == healthy ]] || fail "Database is unhealthy."

# Override only the build context and label. Compose tags the result for
# the live project. Recreate app using the original file and secret paths.
"${compose[@]}" -f - build app <<'YAML'
services:
  app:
    build:
      context: "${GITHUB_WORKSPACE:?}/server/app"
      labels:
        org.opencontainers.image.revision: "${GITHUB_SHA:?}"
YAML
"${compose[@]}" up -d --no-deps --no-build --pull never app
id=$("${compose[@]}" ps --status running -q app)
revision=$(docker inspect -f '{{ index .Config.Labels "org.opencontainers.image.revision" }}' "$id")
[[ "$revision" == "$GITHUB_SHA" ]] || fail "Running app does not match $GITHUB_SHA."

# Exercise this host's Caddy and upstream with normal TLS validation.
host=the-last-semester.twohouseholds.com
for ((attempt=1; attempt<=20; attempt++)); do
  if curl -q --fail --silent --max-time 5 --noproxy '*' --resolve "$host:443:127.0.0.1" \
      "https://$host/protocol-version" | python3 -c \
      'import json, sys; sys.exit(not bool(json.load(sys.stdin).get("protocolVersion")))' 2>/dev/null; then
    echo "Deployed and verified $revision in Compose project $project."
    exit 0
  fi
  sleep 3
done
fail "Deployed $revision but the HTTPS protocol-version check failed."
