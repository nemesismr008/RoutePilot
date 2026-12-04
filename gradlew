#!/data/user/0/com.agy/files/usr/bin/bash
export PATH="/data/user/0/com.agy/files/usr/bin:$PATH"
export HOME="/data/user/0/com.agy/files"
export TMPDIR="/data/user/0/com.agy/files/usr/tmp"
mkdir -p "$TMPDIR" "/data/user/0/com.agy/files/.gradle"
export GRADLE_USER_HOME="/data/user/0/com.agy/files/.gradle"
export ANDROID_HOME="/data/user/0/com.agy/files/android-sdk"
export ANDROID_SDK_ROOT="/data/user/0/com.agy/files/android-sdk"
unset GRADLE_OPTS
exec /data/user/0/com.agy/files/usr/bin/bash "/data/user/0/com.agy/files/gradle-8.9/bin/gradle" \
  -Dorg.gradle.native=false \
  -Duser.home=/data/user/0/com.agy/files \
  -Djava.io.tmpdir=/data/user/0/com.agy/files/usr/tmp \
  -Dorg.sqlite.tmpdir=/data/user/0/com.agy/files/usr/tmp \
  -g /data/user/0/com.agy/files/.gradle \
  "$@"
