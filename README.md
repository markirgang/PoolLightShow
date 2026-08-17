# Grandview Waterfall - Pool Fountain & Fire Controller

A smart pool controller project consisting of **ESP32-S3 microcontroller firmware** with an integrated **Waveshare 7.0" Capacitive Touch IPS Display (Version 7B: 1024×600 RGB / ST7262 / GT911 / CH422G)**, **MAX98357A I2S Mono Audio Engine**, and a companion **Android Client App** connecting over **Bluetooth Low Energy (BLE 5.0)**.

---

## 🌟 Key Features

- **Waveshare ESP32-S3 7.0" 7B High-Definition Touch Dashboard (1024×600)**:
  - High-resolution (1024×600) widescreen dashboard with dedicated control panes.
  - Direct on-board control of all 6 relays with real-time color-coded toggle feedback and active status pills.
  - Real-time animated micro-visualizers (dancing flames, cascading spillway waterfall, radiant light halo, spray fountain jet, and bubbling geysers).
  - Interactive water lightshow choreography selection with Start/Stop controls and loop mode toggle.
  - Quick Scene Presets (Fountains On, Fire Pit Scene, Full Paradise, All Relays Off).
  - Live BLE connection status badge and full synchronization between touchscreen, physical relays, and Android app.
- **MAX98357A I2S Mono Audio Engine**:
  - Real-time procedural **waterfall cascade, fountain spray jet & gusher splash acoustic synthesis** (multi-pole resonant filtered pink/brown noise).
  - Dynamic acoustic scaling: water sound volume automatically ramps with the number of active water features.
  - Lightshow-reactive dynamic acoustic pulse synced with active fountain rhythms.
  - Interactive tactile UI touch clicks, harmonic scene chimes, lightshow fanfares, and standby cues.
  - Master digital volume (0–30) and one-tap Mute/Unmute control directly on-screen and via BLE.
- **Bluetooth Low Energy (BLE 5.0) Nordic UART Service**:
  - High-efficiency wireless communication broadcasting as `"GrandviewWaterfall"`.
  - Automatic scanning, discovery, and instant pairing in the Android app.
- **6 Relay Controls (Active-HIGH logic)**:
  1. Fire Pit (Pin 11) — Default: OFF at boot
  2. Fire Pit Spillway (Pin 12) — Default: OFF at boot
  3. Fire Pit Light (Pin 13) — Default: OFF at boot (or Audio DOUT)
  4. Fountain (Pin 15) — Default: ON at boot
  5. South Gusher (Pin 16) — Default: ON at boot
  6. North Gusher (Pin 6) — Default: ON at boot
- **Water Lightshow Choreography Patterns**:
  - *Pattern 1*: Alternating Gushers (Energetic)
  - *Pattern 2*: Fountain Wave (Ambient)
  - *Pattern 3*: Syncopated Pulse (Vibrant)
  - *Pattern 4*: Loop All Patterns (30-second cycles)

---

## 📁 Repository Structure

```
├── ESP32PoolController/
│   └── ESP32PoolController.ino   # ESP32-S3 Firmware with BLE, 1024x600 Touch UI & I2S Audio Synth
├── PoolControllerApp/            # Android Client App (Jetpack Compose & BLE)
│   ├── app/
│   └── ...
├── HARDWARE_SETUP.md             # Complete wiring, MAX98357A I2S pinout & Arduino IDE guide
└── README.md                     # Project overview
```

---

## 🚀 Getting Started

1. **Hardware & Firmware Setup**: Follow the detailed guide in [HARDWARE_SETUP.md](HARDWARE_SETUP.md) for Arduino IDE board settings, relay wiring, and MAX98357A I2S audio connections.
2. **Android App**: Open `PoolControllerApp` in Android Studio or compile via Gradle (`./gradlew assembleDebug`).
