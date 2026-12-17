#!/usr/bin/env bash
# Fetches the game engine (XenoORIGIN/aqualis-engine, private) for CI with the read-only ENGINE_READ_TOKEN.
# The token is sent only to the engine repo's URL and is masked in the log.
set -euo pipefail
if [ -z "${ENGINE_READ_TOKEN:-}" ]; then
  echo "::error::Add the ENGINE_READ_TOKEN secret (fine-grained token: aqualis-engine only, Contents read-only) in Settings > Secrets and variables > Actions."
  exit 1
fi
echo "::add-mask::${ENGINE_READ_TOKEN}"
auth="$(printf 'x-access-token:%s' "${ENGINE_READ_TOKEN}" | base64 -w0)"
echo "::add-mask::${auth}"
git -c "http.https://github.com/XenoORIGIN/aqualis-engine.extraheader=AUTHORIZATION: basic ${auth}" \
  submodule update --init --depth 1 third_party/amethyst
# the engine's own submodule is public
git -C third_party/amethyst submodule update --init --depth 1 androidnsbypass
