#!/usr/bin/env bash
# publish.sh <branch> <dir>: force-pushes the directory as that branch's only commit.
set -euo pipefail
REMOTE="https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git"
cd "$2"
rm -rf .git
git init -q -b "$1"
git add -A -f
git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm "$1 ${GITHUB_SHA}"
git push -qf "$REMOTE" "$1"
