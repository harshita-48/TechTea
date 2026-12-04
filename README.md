# TechTea
## Why I built this

A few weeks ago I attended a tech summit, and someone I know asked me what was happening in AI. I went blank. I wanted a simple way to stay updated, so I built TechTea: a personal Android app with one tab for AI news and one for general tech.

I know apps like this already exist. I built it anyway, because building it taught me far more than downloading one would have: Kotlin, Jetpack Compose, Gradle, sideloading, and Git.

A tiny personal Android news reader: one tab for AI news, one for general tech. Public RSS feeds only: no API keys, no backend, no AI summaries.

## Build and run
1. Install Android Studio and open this folder. Accept any Gradle sync prompts.
2. Plug in your phone (USB debugging on) and press Run, or use Build > Build APK(s).
3. For a signed release APK: Build > Generate Signed App Bundle / APK. Keep the keystore out of git.

## Security choices
- Only the INTERNET permission; HTTPS only (network security config).
- Articles open in Chrome Custom Tabs; no WebView, feed HTML is stripped to plain text.
- allowBackup=false, only the launcher activity is exported, no secrets in the repo.

## Customize
Edit the SOURCES list in Feeds.kt. The app name is in res/values/strings.xml.

License: MIT
