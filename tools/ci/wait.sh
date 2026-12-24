#!/usr/bin/env bash
# Pushes, waits for the CI film (at most $1 x 12 s), fetches it to /tmp/film.
cd "$(dirname "$0")/../.."; git push -q origin HEAD:cursed-flow 2>&1 | grep -iE 'error|rejected|fatal'
SHA=$(git rev-parse HEAD)
for i in $(seq 1 ${1:-46}); do sleep 12; git fetch -q origin flow-film 2>/dev/null && [[ "$(git log -1 --format=%s FETCH_HEAD)" == *"$SHA"* ]] && break; done
[[ "$(git log -1 --format=%s FETCH_HEAD 2>/dev/null)" == *"$SHA"* ]] || { gh run list -R TylerMessick/gatebound -b cursed-flow -L 1; exit 1; }
rm -rf /tmp/film; mkdir -p /tmp/film; git archive FETCH_HEAD | tar x -C /tmp/film
grep -v 'PASS clip' /tmp/film/film.log; grep -E 'Caused by|Exception|error:|hader|FAILED' /tmp/film/client.log /tmp/film/build.log | grep -vE 'flite|OpenAL|ConnectException|narrator|Narrator' | cut -c1-260 | head -20; ls -la /tmp/film
