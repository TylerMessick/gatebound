#!/usr/bin/env bash
# Pushes, waits for the CI film, fetches it to /tmp/film.
cd "$(dirname "$0")/../.."; git push -q origin HEAD:drowned-moon 2>&1 | grep -iE 'error|rejected'
SHA=$(git rev-parse HEAD)
for i in $(seq 1 ${1:-46}); do sleep 12; S=$(gh run list -R TylerMessick/gatebound -b drowned-moon -L 1 --json status,conclusion,headSha -q '.[0]|.headSha+" "+.status+" "+.conclusion'); case "$S" in "$SHA completed"*) break;; esac; done
echo "$S"; git fetch -q origin moon-film 2>/dev/null; mkdir -p /tmp/film; git archive FETCH_HEAD | tar x -C /tmp/film; git log -1 --format=%s FETCH_HEAD
cat /tmp/film/film.log; grep -E 'Caused by|Exception|error:|hader' /tmp/film/client.log | grep -vE 'flite|OpenAL|ConnectException|narrator|Narrator' | cut -c1-260 | head -20; ls -la /tmp/film
