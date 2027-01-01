#!/usr/bin/env bash
# Fails if a jar that is going to be given out holds the in-game test (it would take over the player's game) or a pattern.
# usage: no-test-inside.sh <jar...>
bad=0
for jar in "$@"; do
  if unzip -l "$jar" | grep -E "hobbycrossstitch/check/|(Forge|Fabric)Check\.class|\.oxs$"; then echo "::error::$jar holds things that must not be given out"; bad=1; fi
  if unzip -p "$jar" fabric.mod.json 2>/dev/null | grep FabricCheck; then echo "::error::$jar starts the in-game test"; bad=1; fi
done
[ $bad = 0 ] && echo "clean: $*"
exit $bad
