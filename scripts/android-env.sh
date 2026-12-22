# Sourced: the Android SDK where the environment, local.properties or the usual folders hold it, and its newest NDK.
if [ -z "${ANDROID_HOME:-}" ]; then
    for sdk in "$(sed -n 's/^sdk\.dir=//p' "$here/android/local.properties" 2>/dev/null)" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" /opt/android; do
        if [ -n "$sdk" ] && [ -d "$sdk/platforms" ]; then export ANDROID_HOME=$sdk; break; fi
    done
fi
if [ -z "${ANDROID_NDK_HOME:-}" ] && [ -d "${ANDROID_HOME:-}/ndk" ]; then
    ANDROID_NDK_HOME=$ANDROID_HOME/ndk/$(ls "$ANDROID_HOME/ndk" | sort -V | tail -1)
    export ANDROID_NDK_HOME
fi
