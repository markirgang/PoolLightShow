# Waveshare ESP32-S3 7.0" Touch LCD Display - Hardware Setup & Wiring Guide

This guide details the hardware specifications, pinout mapping, wiring connections, and Arduino IDE configuration for the **Waveshare ESP32-S3 7.0" Capacitive Touch IPS Display (800×480 RGB / GT911 / CH422G)**.

---

## 📌 Hardware Overview

| Component | Specification |
| :--- | :--- |
| **Microcontroller** | ESP32-S3-WROOM-1-N16R8 (Dual-Core LX7 @ 240 MHz) |
| **Memory** | 16 MB Flash, 8 MB Octal (OPI) PSRAM |
| **Display Panel** | 7.0-inch IPS LCD (800 × 480 pixels, 65K colors, 170° viewing angle) |
| **Display Controller** | ST7262 (Parallel RGB interface) |
| **Touch Controller** | GT911 Capacitive Touch (5-point multi-touch, I2C @ `0x5D` / `0x14`) |
| **I/O Expander** | CH422G (I2C @ `0x24` / `0x38` - Backlight, Touch Reset, SD CS) |
| **Wireless** | Wi-Fi (802.11 b/g/n) & Bluetooth 5.0 LE (BLE) |
| **Storage / Audio** | MicroSD Card Slot, Onboard Audio / DFPlayer UART interface |
| **Expansion Terminals** | RS485 (PH2.0), CAN (PH2.0), I2C (PH2.0), Sensor AD (PH2.0), TF/SPI Header |
| **Power Input** | 5V via USB-C or PH2.0 3.7V Lithium Battery interface |

---

## 🔌 Pinout & Wiring Table

### 1. Internal Display & Touch Pins (Waveshare Onboard)
*These pins are routed internally on the PCB for the 7.0" RGB panel and touch controller:*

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
- **CH422G Extended I/O Control**:
  - `EXIO1`: Touchscreen Reset (`TP_RST`)
  - `EXIO2`: LCD Backlight Enable (`LCD_BL`)
  - `EXIO3`: LCD Reset (`LCD_RST`)
  - `EXIO4`: TF Card Chip Select (`SD_CS`)

---

### 2. External Relay Module Wiring (6-Channel Relay Board)
Relays use **Active-HIGH** logic (3.3V logic compatible) and connect to the external breakout terminals:

| Relay # | Target Feature | Waveshare Header / Terminal | ESP32-S3 Pin | Boot State |
| :--- | :--- | :--- | :--- | :--- |
| **Relay 1** | Fire Pit | SPI MOSI Header Pin | `GPIO 11` | **OFF** (`LOW`) |
| **Relay 2** | Fire Pit Spillway | SPI SCK Header Pin | `GPIO 12` | **OFF** (`LOW`) |
| **Relay 3** | Fire Pit Light | SPI MISO Header Pin | `GPIO 13` | **OFF** (`LOW`) |
| **Relay 4** | Fountain | RS485 TXD Terminal | `GPIO 15` | **ON** (`HIGH`) |
| **Relay 5** | South Gusher | RS485 RXD Terminal | `GPIO 16` | **ON** (`HIGH`) |
| **Relay 6** | North Gusher | Sensor AD Terminal | `GPIO 6` | **ON** (`HIGH`) |
| **VCC** | Relay Board Power | 5V / VIN Terminal | `5V` | — |
| **GND** | Ground | Ground Terminal | `GND` | — |

*Note: All GPIO pins are configurable via `#define` directives at the top of `ESP32PoolController.ino`.*

---

### 3. DFPlayer Mini SD Music Player Wiring

| DFPlayer Mini Pin | Connection | Waveshare Terminal / ESP32 Pin |
| :--- | :--- | :--- |
| **VCC** | Power | `5V` |
| **GND** | Ground | `GND` |
| **RX** | Data In (via 1kΩ resistor) | `GPIO 20` (CAN TX / UART Header) |
| **TX** | Data Out | `GPIO 19` (CAN RX / UART Header) |
| **SPK_1 / SPK_2** | Speaker Outputs | 4Ω–8Ω Speaker (up to 3W) |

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
1. Connect the Waveshare ESP32-S3 module via the **USB-C** port (labeled *UART* or *USB*).
2. Select the correct **COM Port** under **Tools** $\rightarrow$ **Port**.
3. If the board does not enter bootloader mode automatically:
   - Hold down the **BOOT** button.
   - Press and release the **RESET** button.
   - Release the **BOOT** button.
4. Click **Upload** in Arduino IDE.

---

## 📱 Android App Connection (BLE)

1. Ensure Bluetooth and Location services are enabled on your Android phone.
2. Launch the **Pool Controller App**.
3. Under the **Bluetooth LE / Controller Connection** card, tap **Select Controller (BLE / Classic)**.
4. Tap **Tap to Scan BLE** to refresh discovered peripherals.
5. Select **GrandviewWaterfall** (`[BLE]`) to connect.
6. Once connected, status synchronizes in real time across the physical relays, the 7.0" widescreen display, and your phone!
