chmod +x gradlew
./gradlew build --console=plain > build.log 2>&1; code=$?
echo "@@BEGIN"; [ $code = 0 ] && { echo OK; ls -la build/libs; } || grep -vE "^> Task|^Download|^$" build.log | tail -400
echo "@@END"; exit $code
