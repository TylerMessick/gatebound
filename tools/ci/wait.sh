#!/usr/bin/env bash
# Pushes HEAD to main, waits for its CI run, prints the play-through result.
git push -q origin HEAD:main 2>&1 | grep -iE 'error|rejected'
SHA=$(git rev-parse HEAD)
for i in $(seq 1 70); do sleep 12; S=$(gh run list -L 1 --json status,conclusion,headSha -q '.[0]|.headSha+" "+.status+" "+.conclusion'); case "$S" in "$SHA completed"*) break;; esac; done
echo "$S"; git fetch -q origin 2>/dev/null
git show origin/smoke-log:smoke.log
git show origin/smoke-log:client.log | grep -E 'Caused by|Exception|slain|error:' | grep -vE 'flite|OpenAL|ConnectException|narrator|Narrator' | cut -c1-250 | head -20
git show origin/smoke-log:montage.jpg > /tmp/m.jpg
