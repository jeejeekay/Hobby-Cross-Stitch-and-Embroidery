# The jar as players get it (plus the test classes), in a real installation of the game; and a dedicated server with the plain jar's code.
# Run by .github/workflows/test.yml inside one loader folder of one generated version.
chmod +x gradlew; L=$(basename "$PWD"); V=$(basename "$(dirname "$PWD")")
p() { grep "^$1=" gradle.properties | cut -d= -f2-; }
fail() { echo "@@BEGIN"; grep -vE "^> Task|^Download|^$" $1 | tail -400; echo "@@END"; exit 1; }
./gradlew build --console=plain > build.log 2>&1 || fail build.log
mkdir -p /tmp/real && cp build/libs/*.jar /tmp/real/; ls -la /tmp/real; unzip -l /tmp/real/$(ls /tmp/real | grep -v -- -sources | head -1) | grep -iE "check|jarjar|META-INF/jars|accesswidener"
bash "$GITHUB_WORKSPACE/.github/scripts/no-test-inside.sh" /tmp/real/*.jar || exit 1
./gradlew build -PingameTest --console=plain > build.log 2>&1 || fail build.log
G=$HOME/game; mkdir -p $G/mods; cp build/libs/*.jar $G/mods/; rm -f $G/mods/*-sources.jar $G/mods/*-dev*.jar
echo "== dedicated server"
mkdir -p run; echo "eula=true" > run/eula.txt; printf 'online-mode=false\nlevel-type=minecraft\\:flat\nserver-port=25570\nenforce-secure-profile=false\nspawn-protection=0\n' > run/server.properties
python3 -c "import hashlib,uuid,json; h=bytearray(hashlib.md5(b'OfflinePlayer:Stitcher').digest()); h[6]=h[6]&15|48; h[8]=h[8]&63|128; json.dump([dict(uuid=str(uuid.UUID(bytes=bytes(h))),name='Stitcher',level=4,bypassesPlayerLimit=False)],open('run/ops.json','w'))"
( timeout 1500 ./gradlew runServer --console=plain < <(sleep 1480) > server.log 2>&1 ) & 
for i in $(seq 1 75); do sleep 5; grep -qE 'Done \([0-9.,]+s\)|BUILD FAILED|FAILURE:' server.log && break; done
S="FAIL the dedicated server did not start"; grep -qE 'Done \([0-9.,]+s\)' server.log && S="PASS the dedicated server starts"
SP=$(grep -iE "ERROR|Exception|Couldn't parse" server.log | grep -iE "hobby|igobyjake" | head -5); [ -n "$SP" ] && S="FAIL server: $SP"
echo "== client"
printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\nnarrator:0\nsoundCategory_master:0.0\nguiScale:2\npauseOnLostFocus:false\nrenderDistance:4\nsimulationDistance:5\nmaxFps:60\nenableVsync:false\nfullscreen:false\n' > $G/options.txt
sudo apt-get update -qq >/dev/null 2>&1; sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 libgles2 libvulkan1 mesa-vulkan-drivers libopenal1 >/dev/null 2>&1; pip install -q portablemc pillow >/dev/null 2>&1
case $L in
  fabric) A=$(p fabric_api_version); curl -sfL -o "$G/mods/fabric-api.jar" "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/${A/+/%2B}/fabric-api-${A/+/%2B}.jar"; W="fabric:$(p minecraft_version):$(p loader_version)";;
  neoforge) W="neoforge::$(p neo_version)";;
  forge) W="forge::1.20.1-47.4.10";;
esac
ls -la $G/mods; echo "starting $W"
export SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1 SDL_VIDEODRIVER=x11 LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450
play() { timeout 700 xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX +render" portablemc --main-dir "$HOME/mc" start --mc-dir "$G" --username Stitcher --resolution 1280x720 --jvm-arg=-Xmx3G "$@" "$W" > run.log 2>&1; echo "client exit $?"; }
play; cp $G/logs/latest.log /tmp/first.log
play --jvm-arg=-Dcheck.server=127.0.0.1:25570; cat $G/logs/latest.log >> /tmp/first.log; cp /tmp/first.log $G/logs/latest.log
echo "$S" >> $G/check.log
ok() { [ "$(grep -c "^done" $G/check.log)" = 2 ] && ! grep -q "^FAIL" $G/check.log; }
echo "@@BEGIN"; ok && echo OK; cat $G/check.log
echo "@@NOTES"; cat $G/logs/latest.log 2>/dev/null | grep -nE "ERROR|Exception|Caused by|FATAL|hobbycrossstitch" | grep -vE "\[CHECK\]|arrator|ealms|uthlib|yggdrasil|ALSA|OpenAL|ound|flite" | cut -c1-330 | head -60
[ "$(grep -c "^done" $G/check.log)" = 2 ] || { echo "@@TAIL"; tail -60 run.log | cut -c1-300; }
echo "@@SERVER"; ok || tail -50 server.log | cut -c1-300
echo "@@END"
python3 - "$G" <<'P'
import glob,base64,io,sys
from PIL import Image
fs=sorted(glob.glob(sys.argv[1]+'/screenshots/*.png'))
ims=[Image.open(f).convert('RGB').resize((640,360)) for f in fs]
if ims:
    w=4; h=(len(ims)+w-1)//w; s=Image.new('RGB',(640*w,360*h))
    for i,im in enumerate(ims): s.paste(im,(640*(i%w),360*(i//w)))
    b=io.BytesIO(); s.save(b,'JPEG',quality=80); d=base64.b64encode(b.getvalue()).decode()
    for i in range(0,len(d),4000): print('@@SHOT',d[i:i+4000])
P
ok
