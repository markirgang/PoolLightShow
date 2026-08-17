# Waveshare ESP32-S3 7.0" Touch LCD (Version 7B) + MAX98357A I2S Audio - Hardware Setup Guide

This guide details the hardware specifications, pinout mapping, wiring connections, and Arduino IDE configuration for the **Waveshare ESP32-S3 7.0" Capacitive Touch IPS Display (Version 7B: 1024×600 RGB / GT911 / CH422G)** with integrated **MAX98357A I2S Mono Class-D Audio Amplifier**.

---

## 📌 Hardware Overview

| Component | Specification |
| :--- | :--- |
| **Microcontroller** | ESP32-S3-WROOM-1-N16R8 (Dual-Core LX7 @ 240 MHz) |
| **Memory** | 16 MB Flash, 8 MB Octal (OPI) PSRAM |
| **Display Panel** | 7.0-inch IPS LCD (**1024 × 600 pixels**, 65K colors, 170° viewing angle) |
| **Display Controller** | ST7262 / ST7701 (Parallel RGB interface) |
| **Touch Controller** | GT911 Capacitive Touch (5-point multi-touch, 1024×600, I2C @ `0x5D` / `0x14`) |
| **I/O Expander** | CH422G (I2C @ `0x24` / `0x38` - LCD VDD, Backlight, Touch Reset, SD CS) |
| **Audio Amplifier** | **MAX98357A I2S Mono Class-D Amp** (Up to 3.2W into 4Ω / 8Ω speaker) |
| **Wireless** | Wi-Fi (802.11 b/g/n) & Bluetooth 5.0 LE (BLE) |
| **Expansion Terminals** | RS485 (PH2.0), CAN (PH2.0), I2C (PH2.0), Sensor AD (PH2.0), TF/SPI Header |
| **Power Input** | 5V via USB-C (UART / USB) or PH2.0 3.7V Lithium Battery interface |

---

## 🔌 Pinout & Wiring Table

### 1. MAX98357A I2S Mono Audio Amplifier Wiring
The MAX98357A connects to the ESP32-S3 via digital I2S audio interface (utilizing breakout terminals):

| MAX98357A Pin | Function | ESP32-S3 Pin / Terminal | Notes |
| :--- | :--- | :--- | :--- |
| **VIN** | Power Supply (3.3V – 5V) | `5V` (or `3.3V`) Terminal | 5V recommended for max volume / 3.2W output |
| **GND** | Ground | `GND` Terminal | Common system ground |
| **BCLK** | Bit Clock | `GPIO 19` (CAN RX Terminal) | I2S Bit Clock |
| **LRC** / **WS** | Word Select / Left-Right Clock | `GPIO 20` (CAN TX Terminal) | I2S Frame / Sync Clock |
| **DIN** | Serial Audio Data In | `GPIO 13` (SPI MISO Header) | I2S PCM Data stream |
| **GAIN** | Gain Setting | *Leave Floating (Unconnected)* | Default: 9dB gain (GND = 12dB, VDD = 3dB) |
| **SD** | Shutdown / Channel Select | *Leave Floating (Unconnected)* | Default: Downmixes (L + R)/2 to Mono |
| **+ / -** | Speaker Outputs | 4Ω–8Ω Speaker (up to 3.2W) | Connect directly to 4Ω–8Ω waterproof speaker |

---

### 2. External Relay Module Wiring (6-Channel Relay Board)
Relays use **Active-HIGH** logic (3.3V logic compatible) and connect to the external breakout terminals:

| Relay # | Target Feature | Waveshare Header / Terminal | ESP32-S3 Pin | Boot State |
| :--- | :--- | :--- | :--- | :--- |
| **Relay 1** | Fire Pit | SPI MOSI Header Pin | `GPIO 11` | **OFF** (`LOW`) |
| **Relay 2** | Fire Pit Spillway | SPI SCK Header Pin | `GPIO 12` | **OFF** (`LOW`) |
| **Relay 3** | Fire Pit Light | Breakout Header Pin | `GPIO 13` / Configurable | **OFF** (`LOW`) |
| **Relay 4** | Fountain | RS485 TXD Terminal | `GPIO 15` | **ON** (`HIGH`) |
| **Relay 5** | South Gusher | RS485 RXD Terminal | `GPIO 16` | **ON** (`HIGH`) |
| **Relay 6** | North Gusher | Sensor AD Terminal | `GPIO 6` | **ON** (`HIGH`) |
| **VCC** | Relay Board Power | 5V / VIN Terminal | `5V` | — |
| **GND** | Ground | Ground Terminal | `GND` | — |

*Note: All GPIO assignments can be configured at the top of `ESP32PoolController.ino`.*

---

### 3. Internal Display & Touch Pins (Waveshare Onboard)
*These pins are routed internally on the PCB for the 7.0" 1024×600 RGB panel and touch controller:*

- **RGB Data & Clock Bus**:
  - **Data Enable (DE)**: `GPIO 5`
  - **Vertical Sync (VSYNC)**: `GPIO 3`
  - **Horizontal Sync (HSYNC)**: `GPIO 46`
  - **Pixel Clock (PCLK)**: `GPIO 7`
  - **Red Channel (R3–R7)**: `GPIO 1`, `GPIO 2`, `GPIO 42`, `GPIO 41`, `GPIO 40`
  - **Green Channel (G2–G7)**: `GPIO 39`, `GPIO 0`, `GPIO 45`, `GPIO 48`, `GPIO 47`, `GPIO 21`
  - **Blue Channel (B3–B7)**: `GPIO 14`, `GPIO 38`, `GPIO 18`, `GPIO 17`, `GPIO 10`
- **I2C Bus (Shared for GT911 Touch & CH422G I/O Expander)**:
  - **SDA**: `GPIO 8`
  - **SCL**: `GPIO 9`
  - **Touch INT / IRQ**: `GPIO 4`
- **CH422G Extended I/O Control (Version 7B)**:
  - `EXIO1`: Touchscreen Reset (`TP_RST`)
  - `EXIO2`: LCD Backlight Enable (`LCD_BL` / `DISP`)
  - `EXIO3`: LCD Reset (`LCD_RST`)
  - `EXIO4`: TF Card Chip Select (`SD_CS`)
  - `EXIO5`: USB / CAN Mode Selection (`USB_SEL` / `CAN_SEL`)
  - `EXIO6`: LCD VDD Power Enable (`LCD_VDD_EN` - Required for 7B panel power)

---

## 🔊 Audio Engine Features

1. **Procedural Waterfall & Fountain Splash Synthesis**:
   - Filtered pink/brownian noise synthesis with multi-pole resonant filtering simulates the sound of cascading waterfalls, spray droplets, and bubbling geysers.
   - The acoustic splash level automatically scales dynamically based on how many water features are turned ON.
   - During Lightshow patterns, the water sound modulates rhythmically in sync with the active fountain choreography steps.
2. **Interactive UI Animation Sounds**:
   - Haptic touch clicks on screen taps.
   - Harmonic 3-tone chimes on scene changes (*Full Paradise*, *Fountains ON*, *Fire Pit Scene*).
   - Lightshow fanfare and power-down cues.
3. **Volume & Mute**:
   - Software digital volume (0–30) and one-tap Mute/Unmute toggle from the touchscreen or BLE.

---

## 🛠️ Arduino IDE Setup & Configuration

### 1. Install ESP32 Board Core
1. Open **Arduino IDE** $\rightarrow$ **File** $\rightarrow$ **Preferences**.
2. In **Additional Boards Manager URLs**, add:
   ```
   https://raw.githubusercontent.com/espressif/arduino-esp32/gh-pages/package_esp32_index.json
   ```
3. Go to **Tools** $\rightarrow$ **Board** $\rightarrow$ **Boards Manager...**, search for `esp32` by Espressif and click **Install** (v2.0.14+ or v3.0+).

### 2. Required Libraries
Open **Tools** $\rightarrow$ **Manage Libraries...** and install:
- **`GFX Library for Arduino`** by *Moon On Our Nation* (`Arduino_GFX_Library`)

### 3. Board Settings (Tools Menu)
Configure the following settings under the **Tools** menu in Arduino IDE:

| Setting | Value |
| :--- | :--- |
| **Board** | `ESP32S3 Dev Module` |
| **USB CDC On Boot** | `Enabled` |
| **CPU Frequency** | `240MHz (WiFi/BT)` |
| **Flash Mode** | `QIO 80MHz` |
| **Flash Size** | `16MB (128Mb)` |
| **Partition Scheme** | `16M Flash (3MB APP/9.9MB FATFS)` or `Default 4MB with spiffs` |
| **PSRAM** | `OPI PSRAM` |
| **Upload Speed** | `921600` |
| **USB Mode** | `Hardware CDC and JTAG` |

### 4. Uploading Firmware
1. Connect the Waveshare ESP32-S3-Touch-LCD-7B via the **USB-C** port labeled **USB TO UART**.
2. Select the correct **COM Port** under **Tools** $\rightarrow$ **Port**.
3. If the board does not enter bootloader mode automatically:
   - Hold down the **BOOT** button.
   - Press and release the **RESET** button.
   - Release the **BOOT** button.
4. Click **Upload** in Arduino IDE.
