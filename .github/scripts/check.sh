#!/usr/bin/env bash
# Starts a real Minecraft 1.20.1 with the built jar, plays through Check.java, then opens the saved world again without the tester.
set -u
GAME=$HOME/game; mkdir -p "$GAME/mods"; cp forge/build/libs/*.jar "$GAME/mods/"; ls "$GAME/mods"
printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\nnarrator:0\nsoundCategory_master:0.0\nguiScale:2\npauseOnLostFocus:false\nrenderDistance:5\nmaxFps:260\nenableVsync:false\n' > "$GAME/options.txt"
sudo apt-get update -qq >/dev/null 2>&1; sudo apt-get install -y -qq xvfb imagemagick libgl1-mesa-dri libglx-mesa0 libopenal1 >/dev/null 2>&1; pip install -q portablemc nbtlib
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.6 MESA_GLSL_VERSION_OVERRIDE=460
Xvfb :77 -screen 0 1280x720x24 +extension GLX +render -nolisten tcp >/dev/null 2>&1 & sleep 2; export DISPLAY=:77
run() { timeout $1 portablemc --main-dir "$HOME/mc" start --mc-dir "$GAME" --username Stitcher --resolution 1280x720 --jvm-arg=-Xmx4G "${@:2}" forge::1.20.1-47.4.10; }
run 600 --jvm-arg=-Dphoto.set=check > /tmp/game.log 2>&1; cat "$GAME/photo.log"; tail -15 /tmp/game.log | cut -c1-300
echo "==== the same world with the names of the two old items in it, and no tester"
rm "$GAME"/mods/*photo*.jar; ls "$GAME/mods"
python3 - "$GAME/saves/check/level.dat" <<'P'
import nbtlib, sys
d = nbtlib.load(sys.argv[1]); ids = d['fml']['Registries']['minecraft:item']['ids']; top = max(int(e['V']) for e in ids)
for i, n in enumerate(('cross_stitch', 'frame')): ids.append(nbtlib.Compound({'K': nbtlib.String('hobbycrossstitch:' + n), 'V': nbtlib.Int(top + 1 + i)}))
inv = d['Data']['Player']['Inventory']
inv.append(nbtlib.Compound({'Slot': nbtlib.Byte(8), 'id': nbtlib.String('hobbycrossstitch:cross_stitch'), 'Count': nbtlib.Byte(3)}))
mods = d['fml']['LoadingModList']; [mods.remove(m) for m in list(mods) if m['ModId'] == 'hcsphoto']
d.save(); print('names added after', top)
P
( sleep 150; import -window root /tmp/reopen.png ) & run 170 --join-world check > /tmp/game2.log 2>&1
grep -nE "joined the game|hobbycrossstitch|issing|remap" "$GAME/logs/latest.log" | cut -c1-300 | head -40
convert /tmp/reopen.png -resize 640x -quality 60 /tmp/r.jpg; echo "@@SHOT $(base64 -w0 /tmp/r.jpg)"
! grep -q FAIL "$GAME/photo.log"
