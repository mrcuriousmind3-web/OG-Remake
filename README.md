# OG Remake

A modern, open-source, fully customizable Android companion app reverse-engineered from **OG Space** (`com.crrepa.band.og`) for **OG Gravity (`OG-QEQ3-2.0.8`)** and compatible **Crrepa / MoYoung BLE** smartwatches.

Built with **Kotlin**, **Jetpack Compose (Material 3)**, and a **zero-bloat clean-room BLE protocol stack** — with automated cloud APK builds via **GitHub Actions** so you can customize themes, add new features, and download ready-to-install `.apk` releases straight from GitHub.

## Key Features
- **Direct Watch Connection (`OG Gravity` / Crrepa BLE)**:
  - One-tap quick connect preset for **`OG Gravity`** (`OG-QEQ3-2.0.8`, MAC `E4:39:96:52:48:DD`) plus live BLE scanner & custom MAC editor.
  - Full `FE EA` protocol framing (`V1` / `V2` / `V3`), MTU negotiation, packet reassembly, and persistent Foreground Service.
- **Live Theme & UI Customizer**:
  - Switch instantly between curated themes (**Cyber Teal**, **Crimson Neon**, **Solar Amber**, **Royal Violet**, **Monochrome OLED**) + **Dark / Light / Pure AMOLED** surface modes, custom accent colors, and card corner styles — persisted locally on your phone.
- **Dashboard & Activity**:
  - Live Steps, Calories, Distance, Daily Goal progress ring, Battery level, and quick watch sync.
- **Custom Wallpaper & Watch Face Studio**:
  - Pick any photo from your phone gallery, crop/fit to your watch screen (`240x280` / `240x240` auto-detected via `0x39`), choose clock position (Top/Bottom), widget slots (Date, Sleep, HR, Steps), clock text color (RGB565 with `0x0821` transparency-safe guard), and upload via `0xB7` RGB565/RLE + CRC-16, or switch built-in watch faces (`0x19`).
- **Smart Alarms**:
  - Create, edit, toggle, and delete watch alarms with weekday repeat masks or one-shot dates (`0xB9` / `0x11` / `0x21`).
- **Heart Rate Monitor**:
  - Live BPM measurement (`0x68`), 24-hour heart rate chart (`0x35` / `0x36`), resting/average/peak stats, and continuous interval settings (`0x1F`).
- **Sleep & Sleep Ratio Analyzer**:
  - Deep, Light, REM, and Awake durations (`0x32` / `0x33` / `0xB6`) with interactive **Sleep Ratio** bar breakdown and stage timeline.
- **Health, Reminders & Controls**:
  - SpO2 (`0x6B`), Blood Pressure (`0x69`), Live Weather sync (Open-Meteo, no API key required), Notification forwarding (`NotificationListenerService`), Find Watch (`0x61`), Brightness (`0x7F`), Raise-to-Wake (`0x18`), 12h/24h (`0x17`), Metric/Imperial (`0x1A`), Sedentary & Drink Water reminders (`0x73` / `0x77`), Do Not Disturb (`0x71`).
- **Built-in BLE Lab (Protocol Extender)**:
  - Live hex packet log (`TX` / `RX`) and raw `FE EA` command sender so you can experiment with new watch opcodes and extend OG Remake easily.

## Downloading the APK
1. Open the **Releases** tab (or **Actions** -> **Build Signed Android APK**) on GitHub.
2. Download `OG-Remake.apk` directly to your Android phone and install.

## Architecture & Reverse Engineering
See [REVERSE_ENGINEERING.md](./REVERSE_ENGINEERING.md) for the complete Crrepa/MoYoung GATT UUID map, wire framing, CRC-16 algorithm, and decoded command tables.
