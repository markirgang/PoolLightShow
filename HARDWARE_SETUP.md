# Waveshare ESP32-S3 7.0" Touch LCD (Version 7B) + MCP23017 + MAX98357A - Hardware Setup Guide

This guide details the hardware specifications, pinout mapping, wiring connections, and Arduino IDE configuration for the **Waveshare ESP32-S3 7.0" Capacitive Touch IPS Display (Version 7B: 1024×600 RGB / GT911 / CH422G)** with the **MCP23017 16-Bit I2C I/O Expander** and **MAX98357A I2S Mono Class-D Audio Amplifier**.

---

## 📌 Architecture & Dual-Bus Overview

The system uses two completely separate hardware buses to avoid pin conflicts and ensure maximum audio fidelity:

```
+---------------------------------------------------------------------------------------------------+
|                                 WAVESHARE ESP32-S3-TOUCH-LCD-7B                                   |
+---------------------------------------------------------------------------------------------------+
|                                                                                                   |
|  [ 1. I2S DIGITAL AUDIO BUS (Inter-IC Sound) ] ---> Uses Hardware I2S DMA peripheral             |
|       - GPIO 19 : I2S_BCLK (Bit Clock)                                                            |
|       - GPIO 20 : I2S_LRC  (Word Select / Left-Right Frame Clock)                                 |
|       - GPIO 13 : I2S_DIN  (Serial PCM Audio Data Stream)                                         |
|       ===> Connected EXCLUSIVELY to MAX98357A I2S Mono Class-D Amplifier                          |
|                                                                                                   |
|  [ 2. I2C SERIAL CONTROL BUS (Inter-Integrated Circuit) ] ---> Uses Hardware Wire interface       |
|       - GPIO 8  : I2C_SDA (Serial Data)                                                           |
|       - GPIO 9  : I2C_SCL (Serial Clock)                                                          |
|       ===> Shared by:                                                                             |
|            ├── GT911 Touch Controller (I2C: 0x5D / 0x14)                                          |
|            ├── CH422G Display Power/Backlight Expander (I2C: 0x24 / 0x38)                         |
|            └── MCP23017 16-Channel Relay I/O Expander (I2C: 0x20)                                 |
|                                                                                                   |
|  [ 3. PARALLEL RGB DISPLAY BUS ] ---> 16-Bit RGB565 + 4 Sync Pins (GPIO 0 - 48 internal)          |
|       ===> ST7262 1024x600 High-Definition IPS Panel                                              |
|                                                                                                   |
+---------------------------------------------------------------------------------------------------+
```

---

## 📌 Hardware Specifications

| Component | Specification |
| :--- | :--- |
| **Microcontroller** | ESP32-S3-WROOM-1-N16R8 (Dual-Core LX7 @ 240 MHz) |
| **Memory** | 16 MB Flash, 8 MB Octal (OPI) PSRAM |
| **Display Panel** | 7.0-inch IPS LCD (**1024 × 600 pixels**, 65K colors, 170° viewing angle) |
| **Display Controller** | ST7262 / ST7701 (Parallel RGB interface) |
| **Touch Controller** | GT911 Capacitive Touch (5-point multi-touch, 1024×600, **I2C** @ `0x5D` / `0x14`) |
| **I/O Expander (Display)** | CH422G (**I2C** @ `0x24` / `0x38` - LCD VDD, Backlight, Touch Reset) |
| **I/O Expander (Relays)** | **MCP23017 16-Bit I2C Module** (**I2C** @ `0x20` on shared I2C bus: `GPIO 8` SDA, `GPIO 9` SCL) |
| **Audio Amplifier** | **MAX98357A I2S Mono Class-D Amp** (**I2S Bus**: `GPIO 19` BCLK, `GPIO 20` LRC, `GPIO 13` DIN) |
| **Wireless** | Wi-Fi (802.11 b/g/n) & Bluetooth 5.0 LE (BLE) |
| **Power Input** | 5V via USB-C (UART / USB) or PH2.0 3.7V Lithium Battery interface |

---

## 🔌 Pinout & Wiring Tables

### 1. MAX98357A I2S Mono Audio Amplifier Wiring (I2S Digital Audio Bus)
> [!NOTE]
> The MAX98357A is an **I2S DAC & Amplifier** (Inter-IC Sound). It uses the ESP32-S3 hardware **I2S peripheral** (`driver/i2s.h`) for high-speed digital audio streaming, **NOT** the I2C control bus.

| MAX98357A Pin | Signal | ESP32-S3 Pin / Terminal | Notes |
| :--- | :--- | :--- | :--- |
| **VIN** | Power (3.3V – 5V) | `5V` (or `3.3V`) Terminal | 5V recommended for max volume / 3.2W output |
| **GND** | Ground | `GND` Terminal | Common system ground |
| **BCLK** | I2S Bit Clock | `GPIO 19` (CAN RX Terminal) | I2S Bit Clock (22.05 kHz audio stream) |
| **LRC** / **WS** | I2S Word Select / Frame Clock | `GPIO 20` (CAN TX Terminal) | I2S Left-Right Frame Clock |
| **DIN** | I2S Serial Audio Data | `GPIO 13` (SPI MISO Header) | I2S Digital PCM Data stream |
| **GAIN** | Gain Setting | *Leave Floating (Unconnected)* | Default: 9dB gain (GND = 12dB, VDD = 3dB) |
| **SD** | Shutdown / Channel Select | *Leave Floating (Unconnected)* | Default: Downmixes (L + R)/2 to Mono |
| **+ / -** | Speaker Outputs | 4Ω–8Ω Speaker (up to 3.2W) | Connect directly to 4Ω–8Ω speaker |

---

### 2. MCP23017 16-Bit I/O Expander Module Wiring (I2C Serial Control Bus)
> [!NOTE]
> The MCP23017 connects to the shared **I2C Bus** (`GPIO 8` SDA, `GPIO 9` SCL) alongside the onboard GT911 touch controller and CH422G power expander.

| MCP23017 Pin | Signal | Connection / Destination | Notes |
| :--- | :--- | :--- | :--- |
| **VDD / VCC** | Power (3.3V – 5V) | `5V` (or `3.3V`) Terminal | 5V recommended when driving 5V relay coils |
| **VSS / GND** | Ground | `GND` Terminal | Common ground |
| **SDA** | I2C Serial Data | `GPIO 8` (Header P4 SDA) | Shared with GT911 & CH422G |
| **SCL** | I2C Serial Clock | `GPIO 9` (Header P4 SCL) | Shared with GT911 & CH422G |
| **RESET** | Hardware Reset | `VCC` (Pull High) | Keep connected to VCC |
| **A0, A1, A2** | I2C Address Pins | `GND` (All 3 connected to GND) | Sets I2C base address to **`0x20`** |
| **GPA0** (Pin 21) | Output Channel 1 | Relay 1: **Fire Pit** | Starts **OFF** (`LOW`) |
| **GPA1** (Pin 22) | Output Channel 2 | Relay 2: **Fire Pit Spillway** | Starts **OFF** (`LOW`) |
| **GPA2** (Pin 23) | Output Channel 3 | Relay 3: **Fire Pit Light** | Starts **OFF** (`LOW`) |
| **GPA3** (Pin 24) | Output Channel 4 | Relay 4: **Fountain** | Starts **ON** (`HIGH`) |
| **GPA4** (Pin 25) | Output Channel 5 | Relay 5: **South Gusher** | Starts **ON** (`HIGH`) |
| **GPA5** (Pin 26) | Output Channel 6 | Relay 6: **North Gusher** | Starts **ON** (`HIGH`) |
| **GPA6, GPA7** | Output Channels 7 & 8 | *Spare / Expansion Channels* | Ready for future features |
| **GPB0 – GPB7** | Port B Channels 1–8 | *Spare / Expansion Channels* | Ready for future features / digital inputs |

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
- **I2C Bus (Shared for GT911 Touch, CH422G Expander & MCP23017 Expander)**:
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

*(Note: MCP23017 and MAX98357A use built-in hardware I2C `Wire` and ESP32 hardware `driver/i2s.h` - no extra third-party libraries required!)*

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
