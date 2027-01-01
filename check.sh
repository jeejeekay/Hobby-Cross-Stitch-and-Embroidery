chmod +x gradlew
./gradlew build --console=plain > build.log 2>&1; code=$?
[ $code = 0 ] && { ./gradlew classes -Pcheck --console=plain > build.log 2>&1; code=$?; }
if [ $code != 0 ]; then echo "@@BEGIN"; grep -vE "^> Task|^Download|^$" build.log | tail -400; echo "@@END"; exit 1; fi
sudo apt-get update -qq >/dev/null 2>&1; sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 libgles2 libvulkan1 mesa-vulkan-drivers libopenal1 >/dev/null 2>&1
G=run/check; mkdir -p $G
printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\nnarrator:0\nsoundCategory_master:0.0\nguiScale:2\npauseOnLostFocus:false\nrenderDistance:4\nsimulationDistance:5\nmaxFps:60\nenableVsync:false\nfullscreen:false\n' > $G/options.txt
export SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1 SDL_VIDEODRIVER=x11 LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450
timeout 720 xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX +render" ./gradlew runCheck -Pcheck --console=plain > run.log 2>&1; echo "client exit $?"
echo "@@BEGIN"; grep -q "^done" $G/check.log 2>/dev/null && ! grep -q "^FAIL" $G/check.log && echo OK
cat $G/check.log 2>/dev/null
echo "@@NOTES"; grep -nE "ERROR|Exception|Caused by|FATAL|hobbycrossstitch" run.log | grep -vE "\[CHECK\]|arrator|ealms|uthlib|yggdrasil|ALSA|OpenAL|ound" | cut -c1-330 | head -60
grep -q "^done" $G/check.log || { echo "@@TAIL"; tail -60 run.log | cut -c1-300; }
echo "@@END"
pip install -q pillow >/dev/null 2>&1
python3 - <<'P'
import glob,base64,io
from PIL import Image
fs=sorted(glob.glob('run/check/screenshots/*.png'))
ims=[Image.open(f).convert('RGB').resize((640,360)) for f in fs]
if ims:
    w=4; h=(len(ims)+w-1)//w; s=Image.new('RGB',(640*w,360*h))
    for i,im in enumerate(ims): s.paste(im,(640*(i%w),360*(i//w)))
    b=io.BytesIO(); s.save(b,'JPEG',quality=80); d=base64.b64encode(b.getvalue()).decode()
    for i in range(0,len(d),4000): print('@@SHOT',d[i:i+4000])
P
grep -q "^done" $G/check.log && ! grep -q "^FAIL" $G/check.log
