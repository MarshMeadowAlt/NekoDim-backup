> **Backup/clone of [MarshMeadow/NekoDim](https://github.com/MarshMeadow/NekoDim) — fork of [giraffine/Android-Project](https://github.com/giraffine/Android-Project)** — mirrored copy for archival; development happens on the upstream repo.

---

> **Backup/clone of [MarshMeadow/NekoDim](https://github.com/MarshMeadow/NekoDim)** — mirrored copy for archival; development happens on the original repo.

---

# 🌙 NekoDim

A modern, open-source screen dimmer for **Android phones, tablets, and Android TV** — rebuilt from the ground up in Kotlin.

Fork of [`giraffine/Android-Project`](https://github.com/giraffine/Android-Project) (Dimmer v3.3.1, 2014) — completely rewritten for modern Android.

## Features

- 🌚 **Dim overlay** — adjustable opacity (0–100%) and tint color, works over any app
- 🔆 **Hardware brightness** — optionally lowers system brightness alongside the overlay
- 💡 **Auto-dim** — ambient-light-sensor-driven dim level
- ✋ **Proximity pause** — dim pauses when the proximity sensor is covered
- ⏰ **Scheduling** — automatic on/off times (e.g. 22:00 → 07:00)
- 📱 **Per-app dimming** — dim only when selected apps are in the foreground
- 🧩 **Home-screen widget** — one-tap toggle
- 🤖 **Automation** — Tasker/MacroDroid-compatible broadcast actions
- 📺 **Android TV / Google TV** — leanback launcher entry, D-pad-friendly controls
- 🔒 **Fully offline** — the app holds **no INTERNET permission**

## Requirements

- Android 7.0 (API 24) or newer — works on phones, tablets, Android TV / Google TV
- Runtime-granted permissions (the app walks you through each):
  - **Display over other apps** — required for the dim overlay
  - **Modify system settings** — for hardware-brightness dimming
  - **Usage access** — only if you use per-app dimming
  - **Exact alarms + notifications** — for scheduling

## Download & build

Debug and release APKs build automatically in [GitHub Actions](../../actions) — grab the `nekodim-apks` artifact from the latest run.

```bash
./gradlew assembleDebug    # signed debug build (installable)
./gradlew assembleRelease  # unsigned release (needs your signing config)
```

## Automation API

Send any of these broadcasts to control NekoDim from Tasker, MacroDroid, etc.:

```
dev.nekomo.nekodim.TOGGLE
dev.nekomo.nekodim.ON
dev.nekomo.nekodim.OFF
dev.nekomo.nekodim.PAUSE
dev.nekomo.nekodim.RESUME
dev.nekomo.nekodim.STEP_UP      # dim +10%
dev.nekomo.nekodim.STEP_DOWN    # dim −10%
```

## Security notes

- The old upstream repo shipped a **committed keystore and prebuilt APK** — both removed; releases are now built by CI only.
- No network permission, no telemetry, no third-party SDKs.
- Dependencies: AndroidX + Material Components + Kotlin coroutines. That's it.

## License

Apache-2.0 — matching the upstream project it was forked from.