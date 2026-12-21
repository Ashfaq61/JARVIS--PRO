# JARVIS PRO

A standalone Android AI assistant project inspired by the supplied JARVIS PRO concept.

## Current build status
This repository is being initialized as a native Kotlin + Jetpack Compose Android app. The first milestone provides the app shell, dark neon dashboard, chat UI, Android speech input/output, and a GitHub Actions debug APK build.

## Planned modules
- Voice & AI: speech input, text-to-speech, chat, Urdu/English-ready interface.
- Automation: permission-gated app intents, reminders and notification helpers.
- Power tools: QR/camera, alarms, timers, translation and local utilities.
- Tools & Studio: coding workspace and safe command/terminal information panel.
- Themes & UI: dark, red, white, neon, emerald and rose-gold theme presets.
- Memory: user-controlled local conversation preferences and history.

## Important boundaries
- This is an independent project; it does not unlock or include OpenAI Skydive.
- Joyride is a separate experimental Skydive client. Its access requirements and data-sharing behavior remain applicable.
- Screen reading/control, call logs, microphone, camera, location, notifications and messaging require Android permissions and explicit user consent.
- Financial actions, messages and calls must remain user-confirmed.
- No paid API keys, subscriptions, wallet credits or secrets are included.
- API keys must never be committed to this public repository or embedded as production secrets in an APK.

## Build
Pushes and pull requests run the Android debug build workflow. Download the APK from the successful GitHub Actions run's Artifacts section.

## License
MIT for original project code. Third-party components retain their own licenses.
