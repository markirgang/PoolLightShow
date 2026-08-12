# Grandview Waterfall - Pool Fountain & Fire Controller

A smart pool controller project consisting of **ESP32-S3 microcontroller firmware** with an integrated **Waveshare 7.0" Capacitive Touch IPS Display (800×480 RGB / ST7262 / GT911 / CH422G)** and a companion **Android Client App** connecting over **Bluetooth Low Energy (BLE 5.0)**.

---

## 🌟 Key Features

- **Waveshare ESP32-S3 7.0" Widescreen IPS Touch Dashboard (800×480)**:
  - High-resolution (800×480) widescreen dashboard with dedicated control panes.
  - Direct on-board control of all 6 relays with real-time color-coded toggle feedback and active status pills.
  - Interactive musical lightshow pattern selection with Start/Stop controls and loop mode toggle.
  - Full DFPlayer Mini SD audio transport controls with track info and visual volume level bar.
  - Live BLE connection status badge and full synchronization between touchscreen, physical relays, and Android app.
- **Bluetooth Low Energy (BLE 5.0) Nordic UART Service**:
  - High-efficiency wireless communication broadcasting as `"GrandviewWaterfall"`.
  - Automatic scanning, discovery, and instant pairing in the Android app.
- **6 Relay Controls (Active-HIGH logic)**:
  1. Fire Pit (Pin 11) — Default: OFF at boot
  2. Fire Pit Spillway (Pin 12) — Default: OFF at boot
  3. Fire Pit Light (Pin 13) — Default: OFF at boot
  4. Fountain (Pin 15) — Default: ON at boot
  5. South Gusher (Pin 16) — Default: ON at boot
  6. North Gusher (Pin 6) — Default: ON at boot
- **Pulsed-OFF Lightshow Patterns**:
  - *Pattern 1*: Alternating Gushers (Energetic)
  - *Pattern 2*: Fountain Wave (Ambient)
  - *Pattern 3*: Syncopated Pulse (Vibrant)
  - *Pattern 4*: Loop All Patterns (30-second cycles)
- **DF Music SD Card Player**:
  - Standalone and pattern-integrated audio playback.
  - Track selection (Track 1–5), Continuous Loop-All mode, Next/Prev transport, and Volume control (0–30).

---

## 📁 Repository Structure

```
├── ESP32PoolController/
│   └── ESP32PoolController.ino   # ESP32-S3 Firmware with BLE & Waveshare 7.0" Touch UI
├── PoolControllerApp/            # Android Client App (Jetpack Compose & BLE)
│   ├── app/
│   └── ...
├── HARDWARE_SETUP.md             # Complete wiring, pinout & Arduino IDE guide
└── README.md                     # Project overview
```

---

## 🚀 Getting Started

1. **Hardware & Firmware Setup**: Follow the detailed guide in [HARDWARE_SETUP.md](HARDWARE_SETUP.md) for Arduino IDE board settings and wiring.
2. **Android App**: Open `PoolControllerApp` in Android Studio or compile via Gradle (`./gradlew assembleDebug`).
