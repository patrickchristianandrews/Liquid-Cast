#!/bin/bash
# Runs the simulator build on one device and takes pictures. Usage: check.sh "iPhone 16" name
D=$(xcrun simctl list devices available -j | python3 -c "
import json,sys
want=sys.argv[1];L=[(r,d) for r,v in json.load(sys.stdin)['devices'].items() if 'iOS' in r for d in v]
m=[d for r,d in sorted(L,key=lambda x:x[0],reverse=True) if d['name'].startswith(want)];print(m[0]['udid'] if m else '')" "$1")
[ -n "$D" ] || { echo "no $1"; xcrun simctl list devices available; exit 1; }
xcrun simctl boot $D; xcrun simctl bootstatus $D -b >/dev/null; xcrun simctl install $D out/Payload/LiquidReader.app; mkdir -p shots
one() { : > run.log; xcrun simctl launch --console-pty --terminate-running-process $D com.patrickandrews.liquidreader $1 > run.log 2>&1 & 
  local n=0 seen=""; while [ $n -lt 150 ]; do sleep 1; n=$((n+1)); s=$(grep -o 'TRIAL SHOT [a-z-]*' run.log | tail -1 | cut -d' ' -f3); if [ -n "$s" ] && [ "$s" != "$seen" ]; then seen=$s; sleep 1; xcrun simctl io $D screenshot shots/$2-$s.png >/dev/null 2>&1; fi; grep -q 'TRIAL END' run.log && break; done; grep TRIAL run.log | sed 's/.*TRIAL/TRIAL/' | grep -v SHOT | while read -r l; do echo "::notice title=$2 $1::$l"; done; grep -q 'TRIAL .* FAILED\|BOOK GONE' run.log && BAD=1; grep -q 'TRIAL END' run.log || { echo "::error::$2 $1 did not finish"; tail -30 run.log; BAD=1; }; xcrun simctl terminate $D com.patrickandrews.liquidreader; }
xcrun simctl list devices | grep $D; one first $2; echo "--- closed and opened again"; one again $2; xcrun simctl shutdown $D; exit ${BAD:-0}
