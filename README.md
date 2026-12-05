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

## AI brain (v4)
1. Deploy `backend/worker.js` as a Cloudflare Worker (see chat steps). Set secrets APP_TOKEN and ANTHROPIC_API_KEY (or PROVIDER=gemini + GEMINI_API_KEY).
2. In the app tap the gear icon, enter the Worker URL and the same APP_TOKEN.
3. Anything the local rules do not understand goes to the AI. Simple commands (open app, alarm, call) stay instant and offline.

## Hey Maya + calls (v5)
- Settings (gear) -> switch "Hey Maya (background)" starts a foreground service with a notification.
- The wake-word model (Vosk small English) is downloaded by the GitHub Actions build into assets; first start unpacks it.
- Incoming call: MAYA asks "Uthaun ya kaat doon?" - say "uthao" or "kaat do".
- Also allow "display over other apps" and disable battery optimization for MAYA, otherwise some phones kill the service or block app launching.

## Music & Maps (v7)
- "Arijit Singh ke gaane chalao", "pause", "next", "volume badhao", "volume 50"
- "Guwahati le chalo" -> asks haan/nahi, then starts navigation; "nearest hospital" goes through the AI brain -> Maps search
- Redeploy backend/worker.js to Cloudflare so the AI knows the new actions.
