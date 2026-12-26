# 🔦 TorchUnlock

> ⚡ **Unrestricted Android flashlight utility powered by Shizuku** — silently bypass OEM low-battery torch lockouts with a tactical dark amber interface, 3-tier privileged hardware control, beacons, screen-light backup, and battery-saving field tools.

![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--37)-FFB300?style=flat-square&logo=android&logoColor=111214)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-161A20?style=flat-square&logo=kotlin&logoColor=FFB300)
![Shizuku](https://img.shields.io/badge/Shizuku-13.1.5-34D399?style=flat-square)
![Root](https://img.shields.io/badge/Root-Not%20Required-94A3B8?style=flat-square)

---

## ✨ Why TorchUnlock?

Some Android manufacturers disable the flashlight when your battery drops below **5–15%**. **TorchUnlock** bypasses that software lockout silently (with zero nagging popups or confirmation gates) by routing torch commands directly through **Shizuku** — and automatically falls back to standard `CameraManager` control whenever Shizuku isn't running or authorized.

---

## 🚀 Features

### 🛡️ 3-Tier Shizuku Engine
- **Tier 1 · Direct Binder (`ShizukuBinderWrapper`)** — Invokes `android.hardware.ICameraService` directly on `media.camera`.
- **Tier 2 · Privileged `UserService` (AIDL)** — Runs inside Shizuku's shell/root daemon process for stricter OEM skins (e.g., Samsung One UI, Xiaomi HyperOS).
- **Tier 3 · Standard Camera Fallback** — Seamless `CameraManager` fallback so the flashlight stays usable even before Shizuku is started.
- **Silent Low-Battery Bypass** — Ignites immediately at any battery level with zero warning dialogs.

### 💡 Lighting & Beacon Modes
- **🔦 Steady** — Hardware brightness slider with **Low / Med / Max** quick presets on supported Android 13+ multi-strength devices.
- **⚡ Strobe** — Smooth adjustable **1–15 Hz** pulse rate with live indicator and `2 / 6 / 12 Hz` presets.
- **🆘 SOS Beacon** — International Morse distress beacon (`· · · — — — · · ·`) with synchronized visual pulse bar.
- **📟 Custom Morse Transmitter** — Type up to 40 characters (`A–Z`, `0–9`, spaces) or tap **HELP / OK / STOP** to flash custom messages with optional looping and a live character highlighter.
- **🌅 Full-Screen Light Backup** — Max-brightness **White**, **Amber**, or night-vision **Red** panel with adjustable window brightness (no `WRITE_SETTINGS` permission required).

### 🎮 Instant Triggers & Field Controls
- **⚡ Quick Settings Tile** — Toggle TorchUnlock straight from the shade; long-press to open the app.
- **📌 One-Tap Tile Pinning (Android 13+)** — Add the tile directly from Step 4 of the Setup Guide or Diagnostics using `StatusBarManager.requestAddTileService()`.
- **📲 App Icon Shortcuts** — Long-press the launcher icon to launch straight into **Steady**, **Strobe**, or **SOS**.
- **🔊 Volume-Key Toggle** — Press Volume Up/Down while TorchUnlock is open to toggle the beam instantly.
- **✊ Momentary Hold-to-Light** — Optional tactical trigger where the LED lights only while holding the power dial.
- **🚀 Launch with Torch On** — Optionally ignite the flashlight the moment the app opens.

### 🔋 Critical-Battery & Night Usability
- **🌑 Auto-Dim App UI** — Fades the screen to ultra-dim OLED black after 8 seconds while the LED runs to save remaining charge; tap anywhere to wake.
- **⏱️ Auto-Off Timer** — Quick **Off / 5m / 15m / 30m** chips with live countdown right inside the power dial.
- **🔒 Accidental-Tap Pocket Lock** — One-tap lock icon opens a **Slide to Unlock** guard so pocket brushes can't toggle the torch.
- **💡 Keep Screen On for Beacons** — Automatically keeps the screen awake while Strobe, SOS, or Morse runs.
- **📳 Haptics Toggle** — Turn tactile clicks on or off anytime.

### 🧭 First-Run Setup Guide & Diagnostics
- **👋 4-Step Interactive Onboarding** — Live detection for Shizuku install/service/permission status, expandable Wireless Debugging instructions, copyable ADB command, one-tap QS tile pinning, and persistent **Skip** option.
- **🧪 Live Bypass Self-Test** — Probe Tier 1, Tier 2, and Tier 3 right inside the Diagnostics sheet with pass/fail badges and response latency.
- **📋 Copyable Diagnostic Report** — One-tap formatted report with device info, API level, Shizuku status, brightness steps, and self-test results.

---

## 🛠️ Setup Guide (Shizuku — No Root Needed)

1. **Install [Shizuku](https://shizuku.rikka.app/download/)** on your Android device.
2. **Start Shizuku**:
   - **📱 Wireless Debugging (Android 11+):**
     1. Enable **Developer Options** and **Wireless Debugging**.
     2. Open **Shizuku** → tap **Pairing** and enter the 6-digit notification code.
     3. Return to Shizuku and tap **Start**.
   - **💻 Via ADB (Computer):**
     ```bash
     adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
     ```
3. **Open TorchUnlock** and tap **Request Permission** on Step 3 (or tap the **Shizuku Status Pill** at the top of the main screen anytime).
4. **Optional:** Tap **Pin Quick Settings Tile** on Step 4 (Android 13+) or drag **TorchUnlock** into your Quick Settings shade.

> 💡 **No Shizuku right now?** Tap **Skip** — TorchUnlock immediately works in standard flashlight mode and shows `STANDARD TORCH` at the bottom until Shizuku is ready.

---

## 🏗️ Architecture

```text
┌───────────────────────────────────────────────────────────┐
│                 UI & Android Surfaces                     │
│  MainActivity · Compose Screens · Quick Settings Tile     │
│  App Icon Shortcuts · Screen Light Overlay · Pocket Lock  │
└─────────────────────────────┬─────────────────────────────┘
                              ▼
┌───────────────────────────────────────────────────────────┐
│                 TorchViewModel (StateFlow)                │
│  Combined State · Auto-Off Timer · Bypass Self-Test       │
└──────────────┬─────────────────────────────┬──────────────┘
               ▼                             ▼
┌────────────────────────────┐  ┌───────────────────────────┐
│       TorchController      │  │   PreferencesRepository   │
│  1. ShizukuBinderWrapper   │  │   (DataStore Preferences) │
│  2. TorchUserService AIDL  │  └───────────────────────────┘
│  3. CameraManager Fallback │
│  • Strobe / SOS / Morse    │  ┌───────────────────────────┐
└────────────────────────────┘  │      BatteryMonitor       │
                                │  Sticky Broadcast (0 perm)│
                                └───────────────────────────┘
```

---

## 🔐 Permissions & Privacy

TorchUnlock follows strict least-privilege design:
- ✅ **Zero dangerous runtime permissions** (no Camera preview permission, no Storage, no Location, no Accessibility Services, no `WRITE_SETTINGS`).
- ✅ **Targeted `<queries>`** strictly for `moe.shizuku.privileged.api` instead of `QUERY_ALL_PACKAGES`.
- ✅ **100% offline & local** — preferences are saved only on-device via Jetpack DataStore. No analytics, no ads, no accounts.

---

## 🧑‍💻 Building from Source

```bash
# Clone the repository
git clone https://github.com/your-username/TorchUnlock.git
cd TorchUnlock

# Assemble debug APK
./gradlew assembleDebug
```

**Requirements:**
- Android Studio (latest stable)
- JDK 11+
- `minSdk = 24` · `targetSdk = 37`

---

## 🩺 Troubleshooting

- **🔋 Flashlight still blocked on Samsung / Xiaomi:** Open the **Shizuku Status Pill** → tap **Run Bypass Test** to confirm whether **Tier 1 (Direct Binder)** or **Tier 2 (UserService)** succeeded. Some OEMs enforce battery cutoffs deep inside native camera daemons; if both privileged tiers are blocked by firmware, use the built-in **Screen Light Backup** (☀️ icon in the top bar).
- **🔄 Shizuku stopped after reboot:** Non-root Shizuku must be restarted after a device reboot via Wireless Debugging or ADB. TorchUnlock automatically falls back to standard torch mode until restarted.
- **📷 "Camera flash is currently in use":** Close any open camera app or scanner holding the flash hardware and retry.

---

## 🎨 Visual Identity

- **Palette:** Tactical Obsidian (`#0D0F12`), Graphite (`#161A20`), Tactical Amber (`#FFB300`), Signal Green (`#34D399`).
- **Typography:** Bundled locally with **Space Grotesk** (display/UI) & **JetBrains Mono** (telemetry, timers, Morse, and diagnostics).

---

## 📄 License

Distributed under the **MIT License**. Built for reliable light when you need it most. 🔦⚡
