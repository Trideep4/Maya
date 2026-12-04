# MAYA - Phase 1+2

## Build (recommended: GitHub Actions, works from Termux via git)
    pkg install git
    git init && git add . && git commit -m "maya"
    git remote add origin <your repo> && git push -u origin main
Repo > Actions > Build APK > download `maya-debug-apk`.

## Build directly in Termux (heavy, needs ~4GB free RAM)
    pkg install openjdk-17 gradle aapt2 git
    # install Android SDK platform 34 + build-tools 34 (community SDK for Termux)
    export ANDROID_HOME=$HOME/android-sdk
    # uncomment android.aapt2FromMavenOverride in gradle.properties
    gradle assembleDebug --no-daemon
APK: app/build/outputs/apk/debug/

## Try
- "YouTube kholo", "open WhatsApp"
- "kal subah 6 baje alarm laga do"

## Calling & contacts (v3)
- "Rahul ko call karo" / "राहुल को कॉल करो" -> asks haan/nahi, then calls
- "dobara call karo" / "redial" -> last number MAYA called
- "Rahul ka number batao", "Rahul ka contact kholo"
- "Rahul ko message bhejo ki main late hoon" -> SMS draft opens, you tap Send
