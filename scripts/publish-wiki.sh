#!/usr/bin/env bash
#
# Publish docs/wiki/*.md to the GitHub wiki.
#
#   scripts/publish-wiki.sh
#   WIKI_URL=git@github.com:owner/repo.wiki.git scripts/publish-wiki.sh
#
# One-time setup: GitHub creates the wiki git repository lazily. If the clone
# below fails with "Repository not found", open
#
#   https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki
#
# click "Create the first page", save anything, then re-run this script. The
# first page is replaced by Home.md on the next successful publish.
#
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SOURCE_DIR="${REPO_ROOT}/docs/wiki"
WIKI_URL="${WIKI_URL:-https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE.wiki.git}"

if [[ ! -d "${SOURCE_DIR}" ]]; then
  echo "error: ${SOURCE_DIR} does not exist" >&2
  exit 1
fi

if ! compgen -G "${SOURCE_DIR}/*.md" >/dev/null; then
  echo "error: no markdown pages found in ${SOURCE_DIR}" >&2
  exit 1
fi

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "${WORK_DIR}"' EXIT

if ! git clone --quiet "${WIKI_URL}" "${WORK_DIR}/wiki" 2>"${WORK_DIR}/clone.log"; then
  echo "error: could not clone ${WIKI_URL}" >&2
  sed -n '1,5p' "${WORK_DIR}/clone.log" >&2 || true
  cat >&2 <<EOF

GitHub creates the wiki repository only after the first page exists.
Open the wiki in a browser, click "Create the first page", save it, and re-run:

  https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki

Alternatively set WIKI_URL to the correct wiki clone URL.
EOF
  exit 1
fi

cp "${SOURCE_DIR}"/*.md "${WORK_DIR}/wiki"/

cd "${WORK_DIR}/wiki"
git add -A

if git diff --cached --quiet; then
  echo "Wiki is already up to date."
  exit 0
fi

SOURCE_SHA="$(git -C "${REPO_ROOT}" rev-parse --short HEAD 2>/dev/null || echo unknown)"
GIT_NAME="${WIKI_GIT_NAME:-$(git -C "${REPO_ROOT}" config user.name || true)}"
GIT_EMAIL="${WIKI_GIT_EMAIL:-$(git -C "${REPO_ROOT}" config user.email || true)}"
GIT_NAME="${GIT_NAME:-wiki publisher}"
GIT_EMAIL="${GIT_EMAIL:-wiki@localhost}"

git -c user.name="${GIT_NAME}" -c user.email="${GIT_EMAIL}" \
  commit --quiet -m "docs: sync wiki from ${SOURCE_SHA}"

git push --quiet origin HEAD

echo "Published $(ls -1 "${SOURCE_DIR}"/*.md | wc -l | tr -d ' ') pages to ${WIKI_URL}"
