/*
 * ESP32-S3 Pool Fountain & Fire Controller with Waveshare 7.0" Touch Display
 * 
 * Hardware: Waveshare ESP32-S3-Touch-LCD-7 (800x480 RGB IPS Display + GT911 Touch + CH422G IO Expander)
 * Connectivity: Bluetooth Low Energy 5.0 (Nordic UART Service - NUS)
 * Device Name: "GrandviewWaterfall"
 * 
 * Controls 6 relays:
 * 1. Fire Pit (Pin 11 / Configurable) - starts OFF
 * 2. Fire Pit Spillway (Pin 12 / Configurable) - starts OFF
 * 3. Fire Pit Light (Pin 13 / Configurable) - starts OFF
 * 4. Fountain (Pin 15 / Configurable) - starts ON
 * 5. South Gusher (Pin 16 / Configurable) - starts ON
 * 6. North Gusher (Pin 6 / Configurable) - starts ON
 * 
 * DFPlayer Mini: Serial2 (RX = Pin 19, TX = Pin 20 / Configurable) @ 9600 baud
 * 
 * Display: 7.0" 800x480 RGB IPS LCD (ST7262 Parallel RGB) + GT911 Capacitive Touch (I2C)
 * Backlight & Peripherals: CH422G I/O Expander on I2C (Address 0x24 / 0x38)
 */

#include <Arduino.h>
#include <HardwareSerial.h>
#include <Wire.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

// ==========================================
// 1. CONFIGURATION & PIN DEFINITIONS
// ==========================================

// Enable or disable onboard GUI display (Set to 1 for Waveshare 7.0" Display)
#define ENABLE_DISPLAY 1

// Relay GPIO Pin Definitions (Mapped to external breakout terminals on Waveshare board)
// Note: Internal LCD RGB occupies GPIO 0-3, 5, 7, 10, 14, 17, 18, 21, 38-42, 45-48
#define PIN_FIRE_PIT          11  // SPI MOSI header pin / Relay 1
#define PIN_FIRE_PIT_SPILLWAY 12  // SPI SCK header pin  / Relay 2
#define PIN_FIRE_PIT_LIGHT    13  // SPI MISO header pin / Relay 3
#define PIN_FOUNTAIN          15  // RS485 TXD terminal  / Relay 4
#define PIN_SOUTH_GUSHER      16  // RS485 RXD terminal  / Relay 5
#define PIN_NORTH_GUSHER      6   // Sensor AD terminal  / Relay 6

const int FOUNTAIN_PINS[6] = {
  PIN_FIRE_PIT, 
  PIN_FIRE_PIT_SPILLWAY, 
  PIN_FIRE_PIT_LIGHT, 
  PIN_FOUNTAIN, 
  PIN_SOUTH_GUSHER, 
  PIN_NORTH_GUSHER
};

// DFPlayer Mini UART Pins (ESP32-S3 CAN/UART Breakout Header)
#define DFPLAYER_RX_PIN 19
#define DFPLAYER_TX_PIN 20

// Waveshare ESP32-S3-Touch-LCD-7 I2C Bus & Touch Pins
#define TOUCH_SDA_PIN    8
#define TOUCH_SCL_PIN    9
#define TOUCH_INT_PIN    4
#define GT911_I2C_ADDR_1 0x5D
#define GT911_I2C_ADDR_2 0x14
#define CH422G_I2C_SYS   0x24
#define CH422G_I2C_EXIO  0x38

// Active High Relay Logic Definitions (HIGH = ON, LOW = OFF)
const int RELAY_ON = HIGH;
const int RELAY_OFF = LOW;

// ==========================================
// 2. BLE DEFINITIONS (Nordic UART Service)
// ==========================================
#define SERVICE_UUID           "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
#define CHARACTERISTIC_UUID_RX "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
#define CHARACTERISTIC_UUID_TX "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"

BLEServer *pServer = NULL;
BLECharacteristic *pTxCharacteristic = NULL;
bool deviceConnected = false;
bool oldDeviceConnected = false;
String bleRxBuffer = "";

// ==========================================
// 3. STATE VARIABLES
// ==========================================
// Fountain & Gushers default ON at bootup (Pins 15, 16, 6), Fire Pit elements default OFF (Pins 11, 12, 13)
bool originalFountainStates[6] = {false, false, false, true, true, true};

// Musical Lightshow State Variables
bool showActive = false;
int activeShow = 0;
unsigned long showStartTime = 0;
unsigned long lastStepTime = 0;
int showStep = 0;
int dfplayerVolume = 15; // default 0-30
bool showLoop = true;   // default to true

// DF Music Player Standalone State Variables
bool isMusicPlaying = false;
int activeMusicTrack = 1; // 1..N or 0 for Loop All
bool musicLoopAll = false;

// Forward Declarations
void sendStatus();
void sendBleMessage(String msg);
void handleCommand(String cmd);
void initDisplayAndTouch();
void updateDisplay();
void updateAnimations();
void handleTouch();

// ==========================================
// 4. DISPLAY DRIVER SETUP (Arduino_GFX)
// ==========================================
#if ENABLE_DISPLAY
#if __has_include(<Arduino_GFX_Library.h>)
#include <Arduino_GFX_Library.h>

// Waveshare ESP32-S3-Touch-LCD-7 ST7262 800x480 RGB Interface Pin Mapping
Arduino_ESP32RGBPanel *rgbpanel = new Arduino_ESP32RGBPanel(
    5 /* DE */, 3 /* VSYNC */, 46 /* HSYNC */, 7 /* PCLK */,
    1 /* R3 */, 2 /* R4 */, 42 /* R5 */, 41 /* R6 */, 40 /* R7 */,
    39 /* G2 */, 0 /* G3 */, 45 /* G4 */, 48 /* G5 */, 47 /* G6 */, 21 /* G7 */,
    14 /* B3 */, 38 /* B4 */, 18 /* B5 */, 17 /* B6 */, 10 /* B7 */,
    1 /* hsync_polarity */, 40 /* hsync_front_porch */, 48 /* hsync_pulse_width */, 88 /* hsync_back_porch */,
    1 /* vsync_polarity */, 13 /* vsync_front_porch */, 3 /* vsync_pulse_width */, 32 /* vsync_back_porch */,
    1 /* pclk_active_neg */, 16000000 /* prefer_speed */
);

Arduino_RGB_Display *gfx = new Arduino_RGB_Display(
    800 /* width */, 480 /* height */, rgbpanel, 0 /* rotation */, true /* auto_flush */
);

bool gfxAvailable = true;
#else
// Fallback if Arduino_GFX_Library is not installed
bool gfxAvailable = false;
#endif
#endif

// ==========================================
// 5. DFPLAYER MINI SERIAL HELPERS
// ==========================================
HardwareSerial DFSerial(2);

void sendDFPlayerCommand(uint8_t cmd, uint8_t para1, uint8_t para2) {
  uint16_t checksum = 0xFFFF - (0xFF + 0x06 + cmd + 0x00 + para1 + para2) + 1;
  uint8_t packet[10] = {
    0x7E, // Start byte
    0xFF, // Version
    0x06, // Length
    cmd,  // Command
    0x00, // Feedback
    para1,// Parameter High
    para2,// Parameter Low
    (uint8_t)(checksum >> 8),
    (uint8_t)(checksum & 0xFF),
    0xEF  // End byte
  };
  DFSerial.write(packet, 10);
  
  Serial.print("DFPlayer Command Sent: Cmd=0x");
  Serial.print(cmd, HEX);
  Serial.print(" Para1=0x");
  Serial.print(para1, HEX);
  Serial.print(" Para2=0x");
  Serial.println(para2, HEX);
}

// ==========================================
// 6. STATUS & BLE TRANSMISSION
// ==========================================
void sendBleMessage(String msg) {
  if (deviceConnected && pTxCharacteristic != NULL) {
    String payload = msg + "\n";
    pTxCharacteristic->setValue((uint8_t*)payload.c_str(), payload.length());
    pTxCharacteristic->notify();
  }
}

void sendStatus() {
  String status = "STATUS:";
  status += String(digitalRead(FOUNTAIN_PINS[0]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[1]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[2]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[3]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[4]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[5]) == RELAY_ON ? "1" : "0") + ",";
  status += String(showActive ? "1" : "0") + ",";
  status += String(activeShow) + ",";
  status += String(dfplayerVolume) + ",";
  status += String(showLoop ? "1" : "0") + ",";
  status += String(isMusicPlaying ? "1" : "0") + ",";
  status += String(activeMusicTrack) + ",";
  status += String(musicLoopAll ? "1" : "0");
  
  sendBleMessage(status);
  
  Serial.print("Sent status: ");
  Serial.println(status);
  
  #if ENABLE_DISPLAY
  updateDisplay();
  #endif
}

// ==========================================
// 7. LIGHTSHOW PATTERNS
// ==========================================
void stopLightshow() {
  showActive = false;
  activeShow = 0;
  isMusicPlaying = false;
  sendDFPlayerCommand(0x16, 0, 0); // Stop DFPlayer
  
  // Restore individual fountain & gusher relay states (indices 3, 4, 5)
  for (int i = 3; i < 6; i++) {
    digitalWrite(FOUNTAIN_PINS[i], originalFountainStates[i] ? RELAY_ON : RELAY_OFF);
  }
  
  Serial.println("Fountain & Gusher pattern stopped. Restored fountain states.");
  sendStatus();
}

void updateLightshow() {
  if (!showActive) return;

  unsigned long now = millis();
  
  // Auto-stop after 180 seconds (3 minutes) if showLoop is disabled
  if (!showLoop && (now - showStartTime >= 180000)) {
    stopLightshow();
    return;
  }
  
  if (activeShow == 1) { 
    // Pattern 1: Alternating Gushers
    unsigned long interval = 500;
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      bool leftOff = (showStep % 2 == 0);
      digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
      digitalWrite(FOUNTAIN_PINS[4], leftOff ? RELAY_OFF : RELAY_ON);
      digitalWrite(FOUNTAIN_PINS[5], !leftOff ? RELAY_OFF : RELAY_ON);
    }
  } 
  else if (activeShow == 2) {
    // Pattern 2: Fountain Wave
    unsigned long interval = 1200;
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int step = showStep % 4;
      if (step == 0) {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else if (step == 1) {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else if (step == 2) {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      } else {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      }
    }
  }
  else if (activeShow == 3) {
    // Pattern 3: Syncopated Pulse
    unsigned long interval = 600;
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int step = showStep % 6;
      if (step == 0) {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else if (step == 1) {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      } else if (step == 2 || step == 4) {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else {
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      }
    }
  }
  else if (activeShow == 4) {
    // Pattern 4: Loop All Patterns
    unsigned long elapsed = (now - showStartTime) / 30000;
    int patternGroup = elapsed % 3;
    
    if (patternGroup == 0) {
      unsigned long interval = 1200;
      if (now - lastStepTime >= interval) {
        lastStepTime = now;
        showStep++;
        int step = showStep % 4;
        if (step == 0) {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
        } else if (step == 1) {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
        } else if (step == 2) {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
        } else {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
        }
      }
    } 
    else if (patternGroup == 1) {
      unsigned long interval = 600;
      if (now - lastStepTime >= interval) {
        lastStepTime = now;
        showStep++;
        int step = showStep % 6;
        if (step == 0) {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
        } else if (step == 1) {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
        } else if (step == 2 || step == 4) {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
        } else {
          digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
          digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
        }
      }
    } 
    else {
      unsigned long interval = 500;
      if (now - lastStepTime >= interval) {
        lastStepTime = now;
        showStep++;
        bool leftOff = (showStep % 2 == 0);
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], leftOff ? RELAY_OFF : RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], !leftOff ? RELAY_OFF : RELAY_ON);
      }
    }
  }
}

// ==========================================
// 8. COMMAND PROCESSOR
// ==========================================
void handleCommand(String cmd) {
  cmd.trim();
  if (cmd.length() == 0) return;
  
  Serial.print("Received command: ");
  Serial.println(cmd);
  
  if (cmd == "F1_ON") {
    digitalWrite(FOUNTAIN_PINS[0], RELAY_ON);
    Serial.println("Fire Pit -> ON");
    sendBleMessage("F1_STATE:1");
    sendStatus();
  } else if (cmd == "F1_OFF") {
    digitalWrite(FOUNTAIN_PINS[0], RELAY_OFF);
    Serial.println("Fire Pit -> OFF");
    sendBleMessage("F1_STATE:0");
    sendStatus();
  } 
  else if (cmd == "F2_ON") {
    digitalWrite(FOUNTAIN_PINS[1], RELAY_ON);
    Serial.println("Fire Pit Spillway -> ON");
    sendBleMessage("F2_STATE:1");
    sendStatus();
  } else if (cmd == "F2_OFF") {
    digitalWrite(FOUNTAIN_PINS[1], RELAY_OFF);
    Serial.println("Fire Pit Spillway -> OFF");
    sendBleMessage("F2_STATE:0");
    sendStatus();
  }
  else if (cmd == "F3_ON") {
    digitalWrite(FOUNTAIN_PINS[2], RELAY_ON);
    Serial.println("Fire Pit Light -> ON");
    sendBleMessage("F3_STATE:1");
    sendStatus();
  } else if (cmd == "F3_OFF") {
    digitalWrite(FOUNTAIN_PINS[2], RELAY_OFF);
    Serial.println("Fire Pit Light -> OFF");
    sendBleMessage("F3_STATE:0");
    sendStatus();
  }
  else if (cmd == "F4_ON") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
    Serial.println("Fountain -> ON");
    sendBleMessage("F4_STATE:1");
    sendStatus();
  } else if (cmd == "F4_OFF") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
    Serial.println("Fountain -> OFF");
    sendBleMessage("F4_STATE:0");
    sendStatus();
  } 
  else if (cmd == "F5_ON") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
    Serial.println("South Gusher -> ON");
    sendBleMessage("F5_STATE:1");
    sendStatus();
  } else if (cmd == "F5_OFF") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
    Serial.println("South Gusher -> OFF");
    sendBleMessage("F5_STATE:0");
    sendStatus();
  } 
  else if (cmd == "F6_ON") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
    Serial.println("North Gusher -> ON");
    sendBleMessage("F6_STATE:1");
    sendStatus();
  } else if (cmd == "F6_OFF") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
    Serial.println("North Gusher -> OFF");
    sendBleMessage("F6_STATE:0");
    sendStatus();
  }
  else if (cmd.startsWith("PLAY_SHOW:")) {
    int songIndex = cmd.substring(10).toInt();
    if (songIndex >= 1 && songIndex <= 4) {
      if (showActive) {
        sendDFPlayerCommand(0x16, 0, 0);
        delay(100);
      }
      
      for (int i = 0; i < 6; i++) {
        originalFountainStates[i] = (digitalRead(FOUNTAIN_PINS[i]) == RELAY_ON);
      }
      
      showActive = true;
      activeShow = songIndex;
      isMusicPlaying = true;
      activeMusicTrack = songIndex;
      showStartTime = millis();
      lastStepTime = 0;
      showStep = 0;
      
      if (songIndex == 4) {
        musicLoopAll = true;
        sendDFPlayerCommand(0x11, 0, 1);
      } else {
        musicLoopAll = false;
        if (showLoop) {
          sendDFPlayerCommand(0x08, 0, 2);
          delay(100);
          sendDFPlayerCommand(0x12, 0, songIndex);
        } else {
          sendDFPlayerCommand(0x11, 0, 0);
          delay(100);
          sendDFPlayerCommand(0x12, 0, songIndex);
        }
      }
      
      Serial.print("Started Fountain Pattern for mode: ");
      Serial.println(songIndex);
      sendStatus();
    }
  }
  else if (cmd == "STOP_SHOW") {
    stopLightshow();
  }
  else if (cmd.startsWith("SET_LOOP:")) {
    int val = cmd.substring(9).toInt();
    showLoop = (val == 1);
    Serial.print("Loop playback -> ");
    Serial.println(showLoop ? "ON" : "OFF");
    
    if (showActive) {
      if (activeShow == 4) {
        sendDFPlayerCommand(0x11, 0, showLoop ? 1 : 0);
      } else {
        if (showLoop) {
          sendDFPlayerCommand(0x08, 0, 2);
        } else {
          sendDFPlayerCommand(0x11, 0, 0);
        }
      }
    }
    sendStatus();
  }
  else if (cmd.startsWith("SET_VOLUME:")) {
    int vol = cmd.substring(11).toInt();
    if (vol >= 0 && vol <= 30) {
      dfplayerVolume = vol;
      sendDFPlayerCommand(0x06, 0, dfplayerVolume);
      sendStatus();
    }
  }
  else if (cmd.startsWith("MUSIC_PLAY:")) {
    int track = cmd.substring(11).toInt();
    if (track >= 1) {
      activeMusicTrack = track;
      isMusicPlaying = true;
      musicLoopAll = false;
      sendDFPlayerCommand(0x12, 0, track);
      Serial.print("DFPlayer Playing Track: ");
      Serial.println(track);
      sendStatus();
    }
  }
  else if (cmd == "MUSIC_PLAY_ALL_LOOP") {
    isMusicPlaying = true;
    musicLoopAll = true;
    activeMusicTrack = 0;
    sendDFPlayerCommand(0x11, 0, 1);
    Serial.println("DFPlayer Looping All Songs");
    sendStatus();
  }
  else if (cmd == "MUSIC_PAUSE") {
    isMusicPlaying = false;
    sendDFPlayerCommand(0x0E, 0, 0);
    Serial.println("DFPlayer Paused");
    sendStatus();
  }
  else if (cmd == "MUSIC_RESUME") {
    isMusicPlaying = true;
    sendDFPlayerCommand(0x0D, 0, 0);
    Serial.println("DFPlayer Resumed");
    sendStatus();
  }
  else if (cmd == "MUSIC_STOP") {
    isMusicPlaying = false;
    sendDFPlayerCommand(0x16, 0, 0);
    Serial.println("DFPlayer Stopped");
    sendStatus();
  }
  else if (cmd == "MUSIC_NEXT") {
    isMusicPlaying = true;
    sendDFPlayerCommand(0x01, 0, 0);
    if (activeMusicTrack > 0) activeMusicTrack++;
    Serial.println("DFPlayer Next Track");
    sendStatus();
  }
  else if (cmd == "MUSIC_PREV") {
    isMusicPlaying = true;
    sendDFPlayerCommand(0x02, 0, 0);
    if (activeMusicTrack > 1) activeMusicTrack--;
    Serial.println("DFPlayer Previous Track");
    sendStatus();
  }
  else if (cmd == "QUERY_STATUS") {
    sendStatus();
  }
}

// ==========================================
// 9. BLE SERVER CALLBACKS
// ==========================================
class MyServerCallbacks: public BLEServerCallbacks {
    void onConnect(BLEServer* pServer) {
      deviceConnected = true;
      Serial.println("BLE Client Connected.");
      #if ENABLE_DISPLAY
      updateDisplay();
      #endif
    };

    void onDisconnect(BLEServer* pServer) {
      deviceConnected = false;
      Serial.println("BLE Client Disconnected.");
      #if ENABLE_DISPLAY
      updateDisplay();
      #endif
      // Restart advertising so other clients can reconnect
      BLEDevice::startAdvertising();
    }
};

class MyCallbacks: public BLECharacteristicCallbacks {
    void onWrite(BLECharacteristic *pCharacteristic) {
      String rxValue = pCharacteristic->getValue();
      if (rxValue.length() > 0) {
        bleRxBuffer += rxValue;
        int newlineIdx;
        while ((newlineIdx = bleRxBuffer.indexOf('\n')) >= 0) {
          String command = bleRxBuffer.substring(0, newlineIdx);
          bleRxBuffer = bleRxBuffer.substring(newlineIdx + 1);
          command.trim();
          if (command.length() > 0) {
            handleCommand(command);
          }
        }
      }
    }
};

// ==========================================
// 10. DISPLAY GUI & TOUCH CONTROLLER (800x480 Widescreen)
// ==========================================

#if ENABLE_DISPLAY
// Rich UI Colors (RGB565)
#define COLOR_BG          0x0821  // Dark Midnight Navy (#0b1021)
#define COLOR_HEADER_BG   0x0010  // Deep Header (#000418)
#define COLOR_CARD_BG     0x18C3  // Deep Slate Charcoal (#181f33)
#define COLOR_CARD_BORDER 0x2965  // Subtle Border (#2a354c)
#define COLOR_TEXT        0xFFFF  // Pure White
#define COLOR_TEXT_MUTED  0x9492  // Muted Blue-Gray (#949494)
#define COLOR_ACCENT      0x07FF  // Vibrant Cyan (#00ffff)
#define COLOR_GREEN       0x2E68  // Emerald Green (#2ed640)
#define COLOR_RED         0xF9A7  // Coral Red (#f3353b)
#define COLOR_BAR_BG      0x10A2  // Dark Track Bar (#101420)
#define COLOR_PURPLE      0x9A7F  // Vibrant Purple (#9d4edd)
#define COLOR_GOLD        0xFDE0  // Bright Gold (#ffe066)
#define COLOR_YELLOW      0xFFE0  // Bright Yellow
#define COLOR_DARK_SLATE  0x0C42  // Dark Slate Card (#0c1322)

// Relay Themed Active Colors (RGB565)
#define COLOR_FIRE_ON     0xFD20  // Vivid Orange Flame
#define COLOR_SPILLWAY_ON 0xFA40  // Warm Amber Spillway
#define COLOR_LIGHT_ON    0xFFE0  // Radiant Gold Light
#define COLOR_FOUNTAIN_ON 0x05BF  // Ocean Cyan Water
#define COLOR_GUSHER_S_ON 0x2D7F  // Vibrant Sky Blue
#define COLOR_GUSHER_N_ON 0x341F  // Royal Aqua Blue

unsigned long lastAnimTime = 0;
int animTick = 0;

// Initialize Waveshare CH422G IO Expander (Backlight & Touch Reset)
void initCH422G() {
  Wire.begin(TOUCH_SDA_PIN, TOUCH_SCL_PIN, 400000);
  delay(50);

  // Set CH422G to EXIO output mode
  Wire.beginTransmission(CH422G_I2C_SYS);
  Wire.write(0x01);
  Wire.endTransmission();
  delay(10);

  // EXIO1 (TP_RST) = 1, EXIO2 (LCD_BL) = 1 (Backlight ON), EXIO3 (LCD_RST) = 1, EXIO4 (SD_CS) = 1, EXIO5 (USB_SEL) = 0
  Wire.beginTransmission(CH422G_I2C_EXIO);
  Wire.write(0x1E);
  Wire.endTransmission();
  delay(50);

  Serial.println("CH422G IO Expander: Backlight enabled and peripheral reset released.");
}

void initDisplayAndTouch() {
  initCH422G();
  
  #if __has_include(<Arduino_GFX_Library.h>)
  if (gfxAvailable) {
    gfx->begin();
    gfx->fillScreen(COLOR_BG);
    Serial.println("Waveshare 7.0\" 800x480 RGB IPS Display Initialized with Animation Engine.");
  }
  #endif
  
  updateDisplay();
}

void drawButton(int x, int y, int w, int h, const char* label, bool active, uint16_t activeColor = COLOR_ACCENT, uint8_t textSize = 1) {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;
  
  uint16_t bg = active ? activeColor : COLOR_CARD_BG;
  uint16_t border = active ? COLOR_TEXT : COLOR_CARD_BORDER;
  
  gfx->fillRoundRect(x, y, w, h, 6, bg);
  gfx->drawRoundRect(x, y, w, h, 6, border);
  
  gfx->setTextColor(active ? 0x0000 : COLOR_TEXT);
  gfx->setTextSize(textSize);
  
  int charW = (textSize == 1) ? 6 : 12;
  int charH = (textSize == 1) ? 8 : 16;
  int len = strlen(label);
  int textX = x + (w - len * charW) / 2;
  int textY = y + (h - charH) / 2;
  gfx->setCursor(max(x + 4, textX), textY);
  gfx->print(label);
  #endif
}

/**
 * Animated Micro-Visualizer inside each Relay Card
 */
void drawMicroVisualizer(int index, bool isOn, int x, int y, int w, int h, int tick) {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;

  uint16_t boxBg = isOn ? 0x0821 : 0x1082;
  gfx->fillRoundRect(x, y, w, h, 4, boxBg);

  if (!isOn) {
    // Subtle idle icon
    gfx->drawFastHLine(x + w / 2 - 8, y + h / 2, 16, COLOR_CARD_BORDER);
    return;
  }

  int cx = x + w / 2;
  int baseY = y + h - 2;

  switch (index) {
    case 0: {
      // 1. Fire Pit: Procedural Dancing Flame Tongues + Floating Embers
      int flameH = 14 + ((tick * 2) % 6);
      int fWander = ((tick % 5) - 2);
      
      // Outer Red Flame
      gfx->fillTriangle(cx - 12, baseY, cx + 12, baseY, cx + fWander, baseY - flameH, COLOR_RED);
      // Middle Orange Flame
      gfx->fillTriangle(cx - 8, baseY, cx + 8, baseY, cx - fWander, baseY - (flameH - 3), COLOR_FIRE_ON);
      // Inner Yellow Flame Core
      gfx->fillTriangle(cx - 4, baseY, cx + 4, baseY, cx, baseY - (flameH - 7), COLOR_YELLOW);
      
      // Floating Embers
      int spark1Y = y + 2 + ((tick * 4) % (h - 4));
      int spark2Y = y + 2 + (((tick + 5) * 3) % (h - 4));
      gfx->drawPixel(cx - 6 + ((tick * 2) % 12), spark1Y, COLOR_GOLD);
      gfx->drawPixel(cx + 4 - ((tick * 3) % 10), spark2Y, COLOR_YELLOW);
      break;
    }
    case 1: {
      // 2. Spillway: Cascading Streaming Waterfall Lines
      int streamPhase = tick % 6;
      for (int i = 0; i < 4; i++) {
        int lineX = x + 16 + i * 18;
        int streamY = y + 2 + ((streamPhase * 4 + i * 5) % (h - 6));
        gfx->drawFastVLine(lineX, streamY, 6, (i % 2 == 0) ? COLOR_ACCENT : COLOR_SPILLWAY_ON);
      }
      // Base splash pool
      gfx->drawFastHLine(cx - 16, baseY, 32, COLOR_ACCENT);
      break;
    }
    case 2: {
      // 3. Fire Pit Light: Concentric Expanding Radiant Halo Rings
      int r1 = 3 + (tick % 8);
      int r2 = (r1 + 5) % 11;
      gfx->drawCircle(cx, y + h / 2, r1, COLOR_GOLD);
      if (r2 > 2) gfx->drawCircle(cx, y + h / 2, r2, COLOR_YELLOW);
      gfx->fillCircle(cx, y + h / 2, 2, COLOR_TEXT);
      break;
    }
    case 3: {
      // 4. Main Fountain: High-Arc Spray Jet with Droplet Particles
      gfx->drawFastVLine(cx, y + 3, h - 5, COLOR_TEXT);
      gfx->drawLine(cx, y + 4, cx - 14, baseY, COLOR_ACCENT);
      gfx->drawLine(cx, y + 4, cx + 14, baseY, COLOR_ACCENT);
      
      // Animated falling droplet
      int dropY = y + 4 + ((tick * 3) % (h - 6));
      gfx->drawPixel(cx - 7, dropY, COLOR_TEXT);
      gfx->drawPixel(cx + 7, dropY, COLOR_TEXT);
      gfx->drawFastHLine(cx - 12, baseY, 24, COLOR_FOUNTAIN_ON);
      break;
    }
    case 4:
    case 5: {
      // 5 & 6. Gushers: Bubbling Geyser Column with Frothy Crown
      int geyserH = 10 + (((tick + (index * 4)) % 7) * 2);
      gfx->fillRoundRect(cx - 6, baseY - geyserH, 12, geyserH, 3, (index == 4) ? COLOR_GUSHER_S_ON : COLOR_GUSHER_N_ON);
      gfx->fillCircle(cx, baseY - geyserH, 4, COLOR_TEXT);
      // Rising bubble
      int bubY = baseY - ((tick * 3) % geyserH);
      gfx->drawPixel(cx, bubY, COLOR_TEXT);
      gfx->drawFastHLine(cx - 10, baseY, 20, COLOR_ACCENT);
      break;
    }
  }
  #endif
}

/**
 * Animated Choreography Wave Meter in Lightshow Panel
 */
void drawChoreographyVisualizer(int x, int y, int w, int h, int tick) {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;

  gfx->fillRoundRect(x, y, w, h, 6, 0x0821);
  gfx->drawRoundRect(x, y, w, h, 6, showActive ? COLOR_PURPLE : COLOR_CARD_BORDER);

  const char* labels[3] = {"S. GUSHER", "FOUNTAIN", "N. GUSHER"};
  const uint16_t cols[3] = {COLOR_GUSHER_S_ON, COLOR_FOUNTAIN_ON, COLOR_GUSHER_N_ON};

  for (int i = 0; i < 3; i++) {
    int colX = x + 16 + i * 114;
    int barW = 86;
    int barMaxH = h - 18;

    int curH = 4;
    if (showActive) {
      if (activeShow == 1) {
        // Alternating
        bool leftHigh = ((tick / 6) % 2 == 0);
        curH = (i == 0) ? (leftHigh ? barMaxH : 4) : ((i == 2) ? (!leftHigh ? barMaxH : 4) : (barMaxH / 3));
      } else if (activeShow == 2) {
        // Wave
        int step = (tick / 5 + i) % 4;
        curH = 4 + (step * (barMaxH / 3));
      } else if (activeShow == 3) {
        // Sync Pulse
        bool pulseOn = ((tick / 4) % 2 == 0);
        curH = pulseOn ? barMaxH : 4;
      } else {
        // Loop All
        curH = 4 + (((tick + i * 4) % 8) * (barMaxH / 8));
      }
    } else {
      curH = 4;
    }

    // Bar background track
    gfx->fillRoundRect(colX, y + 4, barW, barMaxH, 3, 0x10A2);
    // Dynamic animated fill
    if (curH > 2) {
      gfx->fillRoundRect(colX, y + 4 + (barMaxH - curH), barW, curH, 3, showActive ? cols[i] : COLOR_TEXT_MUTED);
    }

    // Label
    gfx->setTextColor(showActive ? cols[i] : COLOR_TEXT_MUTED);
    gfx->setTextSize(1);
    gfx->setCursor(colX + 8, y + h - 10);
    gfx->print(labels[i]);
  }
  #endif
}

/**
 * Animated Bouncing Equalizer Spectrum Visualizer in Music Panel
 */
void drawEqualizerVisualizer(int x, int y, int w, int h, int tick) {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;

  int numBars = 6;
  int barW = 10;
  int gap = 6;
  int startX = x;

  const uint16_t eqColors[6] = {COLOR_ACCENT, COLOR_FOUNTAIN_ON, COLOR_GUSHER_S_ON, COLOR_PURPLE, COLOR_GOLD, COLOR_GREEN};

  for (int b = 0; b < numBars; b++) {
    int bx = startX + b * (barW + gap);
    int maxH = h;
    int bH = 3;

    if (isMusicPlaying) {
      // Dynamic spectrum bounce based on tick and bar index
      int wave = ((tick * 3 + b * 5) % 10);
      bH = 4 + (wave * maxH) / 10;
    } else {
      bH = 3;
    }

    // Clear bar column
    gfx->fillRect(bx, y, barW, maxH, COLOR_CARD_BG);
    // Draw animated bar
    gfx->fillRoundRect(bx, y + (maxH - bH), barW, bH, 2, isMusicPlaying ? eqColors[b] : COLOR_TEXT_MUTED);
  }
}

/**
 * Full Display Redraw (Called on boot, mode switch, or touch action)
 */
void updateDisplay() {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;
  
  // ==========================================================
  // 1. TOP HEADER BAR (y: 0 - 50, W: 800)
  // ==========================================================
  gfx->fillRect(0, 0, 800, 50, COLOR_HEADER_BG);
  gfx->drawFastHLine(0, 50, 800, COLOR_ACCENT);
  
  // System Title & Subtitle
  gfx->setTextColor(COLOR_ACCENT);
  gfx->setTextSize(2);
  gfx->setCursor(16, 10);
  gfx->print("GRANDVIEW POOL & WATERFALL");
  
  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(16, 32);
  gfx->print("WAVESHARE 7.0\" ESP32-S3 CONTROLLER");

  // Show Active Badge
  if (showActive) {
    gfx->fillRoundRect(480, 10, 140, 30, 5, COLOR_PURPLE);
    gfx->setTextColor(COLOR_TEXT);
    gfx->setTextSize(1);
    gfx->setCursor(492, 21);
    gfx->print("LIGHTSHOW ACTIVE");
  } else {
    gfx->fillRoundRect(480, 10, 140, 30, 5, 0x18C3);
    gfx->drawRoundRect(480, 10, 140, 30, 5, COLOR_CARD_BORDER);
    gfx->setTextColor(COLOR_TEXT_MUTED);
    gfx->setTextSize(1);
    gfx->setCursor(500, 21);
    gfx->print("LIGHTSHOW IDLE");
  }
  
  // BLE Connection Badge
  if (deviceConnected) {
    gfx->fillRoundRect(634, 10, 150, 30, 5, COLOR_GREEN);
    gfx->setTextColor(0x0000);
    gfx->setTextSize(1);
    gfx->setCursor(650, 21);
    gfx->print("BLE: CONNECTED");
  } else {
    gfx->fillRoundRect(634, 10, 150, 30, 5, 0x2125);
    gfx->drawRoundRect(634, 10, 150, 30, 5, COLOR_CARD_BORDER);
    gfx->setTextColor(COLOR_TEXT_MUTED);
    gfx->setTextSize(1);
    gfx->setCursor(644, 21);
    gfx->print("BLE: ADVERTISING");
  }

  // ==========================================================
  // 2. LEFT PANEL: RELAY CONTROLS (x: 12, y: 58, W: 382, H: 412)
  // ==========================================================
  gfx->fillRoundRect(12, 58, 382, 412, 8, 0x0C42);
  gfx->drawRoundRect(12, 58, 382, 412, 8, COLOR_CARD_BORDER);

  // Section Header
  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(24, 70);
  gfx->print("RELAY CONTROLS (6 CHANNELS)");

  // Active Relays Count Badge
  int activeRelayCount = 0;
  for (int i = 0; i < 6; i++) {
    if (digitalRead(FOUNTAIN_PINS[i]) == RELAY_ON) activeRelayCount++;
  }
  gfx->fillRoundRect(300, 65, 82, 20, 4, 0x18C3);
  gfx->drawRoundRect(300, 65, 82, 20, 4, COLOR_CARD_BORDER);
  gfx->setTextColor(COLOR_ACCENT);
  gfx->setCursor(312, 71);
  gfx->print(String(activeRelayCount) + " / 6 ON");

  // 6 Relay Buttons (2 cols x 3 rows)
  const char* relayNames[6] = {
    "1. Fire Pit", 
    "2. Spillway", 
    "3. Fire Light", 
    "4. Fountain", 
    "5. S. Gusher", 
    "6. N. Gusher"
  };
  const uint16_t relayColors[6] = {
    COLOR_FIRE_ON,
    COLOR_SPILLWAY_ON,
    COLOR_LIGHT_ON,
    COLOR_FOUNTAIN_ON,
    COLOR_GUSHER_S_ON,
    COLOR_GUSHER_N_ON
  };

  for (int i = 0; i < 6; i++) {
    int col = i % 2;
    int row = i / 2;
    int rx = 24 + col * 180;
    int ry = 94 + row * 120;
    int rw = 168;
    int rh = 108;

    bool isOn = (digitalRead(FOUNTAIN_PINS[i]) == RELAY_ON);
    uint16_t btnBg = isOn ? relayColors[i] : COLOR_CARD_BG;
    uint16_t btnBorder = isOn ? COLOR_TEXT : COLOR_CARD_BORDER;

    gfx->fillRoundRect(rx, ry, rw, rh, 8, btnBg);
    gfx->drawRoundRect(rx, ry, rw, rh, 8, btnBorder);

    // Relay Name
    gfx->setTextColor(isOn ? 0x0000 : COLOR_TEXT);
    gfx->setTextSize(2);
    gfx->setCursor(rx + 10, ry + 12);
    gfx->print(relayNames[i]);

    // Micro-Visualizer Canvas Area (Middle of button)
    drawMicroVisualizer(i, isOn, rx + 10, ry + 32, rw - 20, 24, animTick);

    // Status Pill
    int pillY = ry + 62;
    if (isOn) {
      gfx->fillRoundRect(rx + 10, pillY, 148, 36, 6, 0x0000);
      gfx->setTextColor(relayColors[i]);
      gfx->setTextSize(2);
      gfx->setCursor(rx + 48, pillY + 10);
      gfx->print("ON");
    } else {
      gfx->fillRoundRect(rx + 10, pillY, 148, 36, 6, 0x1082);
      gfx->setTextColor(COLOR_TEXT_MUTED);
      gfx->setTextSize(2);
      gfx->setCursor(rx + 44, pillY + 10);
      gfx->print("OFF");
    }
  }

  // ==========================================================
  // 3. RIGHT PANEL TOP: LIGHTSHOW PATTERNS (x: 406, y: 58, W: 382, H: 200)
  // ==========================================================
  gfx->fillRoundRect(406, 58, 382, 200, 8, 0x0C42);
  gfx->drawRoundRect(406, 58, 382, 200, 8, COLOR_CARD_BORDER);

  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(418, 68);
  gfx->print("WATER LIGHTSHOW PATTERNS");

  // 4 Patterns (2 cols x 2 rows)
  const char* patternNames[4] = {"1. Alternating", "2. Fountain Wave", "3. Sync Pulse", "4. Loop All"};
  for (int p = 0; p < 4; p++) {
    int col = p % 2;
    int row = p / 2;
    int px = 418 + col * 182;
    int py = 84 + row * 28;
    bool isSelected = (showActive && activeShow == (p + 1));
    drawButton(px, py, 174, 24, patternNames[p], isSelected, COLOR_FOUNTAIN_ON, 1);
  }

  // Live Choreography Wave Visualizer
  drawChoreographyVisualizer(418, 142, 356, 44, animTick);

  // Action Buttons: [START / STOP LIGHTSHOW] & [PATTERN LOOP TOGGLE]
  drawButton(418, 192, 174, 54, showActive ? "STOP SHOW" : "START SHOW", showActive, COLOR_RED, 2);
  drawButton(600, 192, 174, 54, showLoop ? "LOOP: ON" : "LOOP: OFF", showLoop, 0x4215, 2);

  // ==========================================================
  // 4. RIGHT PANEL BOTTOM: DF MUSIC PLAYER (x: 406, y: 266, W: 382, H: 204)
  // ==========================================================
  gfx->fillRoundRect(406, 266, 382, 204, 8, 0x0C42);
  gfx->drawRoundRect(406, 266, 382, 204, 8, COLOR_CARD_BORDER);

  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(418, 276);
  gfx->print("DF MUSIC SD PLAYER");

  // Transport Controls: [<< PREV] [PLAY/PAUSE] [NEXT >>] [LOOP]
  drawButton(418, 294, 82, 42, "<< PREV", false);
  drawButton(508, 294, 98, 42, isMusicPlaying ? "PAUSE" : "PLAY", isMusicPlaying, COLOR_GREEN, 2);
  drawButton(614, 294, 82, 42, "NEXT >>", false);
  drawButton(704, 294, 70, 42, musicLoopAll ? "ALL" : "SINGLE", musicLoopAll, 0x51D8);

  // Track & Volume Status Bar
  gfx->fillRoundRect(418, 344, 356, 58, 6, COLOR_CARD_BG);
  gfx->drawRoundRect(418, 344, 356, 58, 6, COLOR_CARD_BORDER);
  
  gfx->setTextColor(COLOR_TEXT);
  gfx->setTextSize(1);
  gfx->setCursor(430, 354);
  gfx->print("TRACK: ");
  if (musicLoopAll || activeMusicTrack == 0) gfx->print("ALL (Continuous Loop)");
  else gfx->print(String(activeMusicTrack));

  gfx->setCursor(670, 354);
  gfx->print("VOL: ");
  gfx->print(String(dfplayerVolume));
  gfx->print(" / 30");

  // Dynamic Animated Equalizer
  drawEqualizerVisualizer(430, 376, 120, 18, animTick);

  // Visual Volume Bar (0 to 30)
  int barX = 560;
  int barY = 380;
  int barW = 202;
  int barH = 10;
  gfx->fillRoundRect(barX, barY, barW, barH, 4, COLOR_BAR_BG);
  int fillW = (dfplayerVolume * barW) / 30;
  if (fillW > 0) {
    gfx->fillRoundRect(barX, barY, fillW, barH, 4, COLOR_ACCENT);
  }

  // Volume Buttons: [VOL -] [VOL +]
  drawButton(418, 410, 174, 48, "VOL -", false, COLOR_CARD_BG, 2);
  drawButton(600, 410, 174, 48, "VOL +", false, COLOR_CARD_BG, 2);
  #endif
}

/**
 * Fast Real-Time Animation Refresh (Runs ~25 FPS without full screen redraws)
 */
void updateAnimations() {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;

  unsigned long now = millis();
  if (now - lastAnimTime < 40) return; // 25 FPS
  lastAnimTime = now;
  animTick++;

  // 1. Update active Relay Micro-Visualizers (Only for ON relays to save CPU)
  for (int i = 0; i < 6; i++) {
    bool isOn = (digitalRead(FOUNTAIN_PINS[i]) == RELAY_ON);
    if (isOn) {
      int col = i % 2;
      int row = i / 2;
      int rx = 24 + col * 180;
      int ry = 94 + row * 120;
      int rw = 168;
      drawMicroVisualizer(i, true, rx + 10, ry + 32, rw - 20, 24, animTick);
    }
  }

  // 2. Update Choreography Wave Visualizer in Lightshow Panel
  if (showActive) {
    drawChoreographyVisualizer(418, 142, 356, 44, animTick);
  }

  // 3. Update Equalizer in Music Panel
  if (isMusicPlaying) {
    drawEqualizerVisualizer(430, 376, 120, 18, animTick);
  }
  #endif
}

// ==========================================
// 11. GT911 CAPACITIVE TOUCH SCREEN DRIVER
// ==========================================
unsigned long lastTouchTime = 0;

bool readGT911(int &touchX, int &touchY) {
  uint8_t addr = GT911_I2C_ADDR_1;
  
  Wire.beginTransmission(addr);
  Wire.write(0x81);
  Wire.write(0x4E);
  if (Wire.endTransmission() != 0) {
    addr = GT911_I2C_ADDR_2;
    Wire.beginTransmission(addr);
    Wire.write(0x81);
    Wire.write(0x4E);
    if (Wire.endTransmission() != 0) {
      return false;
    }
  }

  Wire.requestFrom((int)addr, 1);
  if (!Wire.available()) return false;
  uint8_t status = Wire.read();

  bool pointFound = false;
  if ((status & 0x80) && (status & 0x0F) > 0) {
    Wire.beginTransmission(addr);
    Wire.write(0x81);
    Wire.write(0x50);
    Wire.endTransmission();

    Wire.requestFrom((int)addr, 4);
    if (Wire.available() >= 4) {
      uint8_t x_l = Wire.read();
      uint8_t x_h = Wire.read();
      uint8_t y_l = Wire.read();
      uint8_t y_h = Wire.read();

      touchX = (x_h << 8) | x_l;
      touchY = (y_h << 8) | y_l;
      pointFound = true;
    }
  }

  // Clear GT911 touch buffer status
  if (status & 0x80) {
    Wire.beginTransmission(addr);
    Wire.write(0x81);
    Wire.write(0x4E);
    Wire.write(0x00);
    Wire.endTransmission();
  }

  return pointFound;
}

void handleTouch() {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;
  
  int x = 0, y = 0;
  if (!readGT911(x, y)) return;

  if (millis() - lastTouchTime < 250) return; // Debounce 250ms
  lastTouchTime = millis();

  Serial.printf("Touch detected at X: %d, Y: %d\n", x, y);

  // 1. Relays Grid Check (6 buttons, 2 cols x 3 rows)
  for (int i = 0; i < 6; i++) {
    int col = i % 2;
    int row = i / 2;
    int rx = 24 + col * 180;
    int ry = 94 + row * 120;
    int rw = 168;
    int rh = 108;

    if (x >= rx && x <= (rx + rw) && y >= ry && y <= (ry + rh)) {
      bool cur = (digitalRead(FOUNTAIN_PINS[i]) == RELAY_ON);
      handleCommand(String("F") + (i + 1) + (cur ? "_OFF" : "_ON"));
      return;
    }
  }

  // 2. Lightshow Patterns Check (4 buttons, 2 cols x 2 rows)
  for (int p = 0; p < 4; p++) {
    int col = p % 2;
    int row = p / 2;
    int px = 418 + col * 182;
    int py = 84 + row * 28;
    int pw = 174;
    int ph = 24;

    if (x >= px && x <= (px + pw) && y >= py && y <= (py + ph)) {
      handleCommand(String("PLAY_SHOW:") + (p + 1));
      return;
    }
  }

  // 3. Show Start / Stop Button (418, 192, 174, 54)
  if (x >= 418 && x <= (418 + 174) && y >= 192 && y <= (192 + 54)) {
    if (showActive) handleCommand("STOP_SHOW");
    else handleCommand("PLAY_SHOW:1");
    return;
  }

  // Show Loop Toggle Button (600, 192, 174, 54)
  if (x >= 600 && x <= (600 + 174) && y >= 192 && y <= (192 + 54)) {
    handleCommand(String("SET_LOOP:") + (showLoop ? "0" : "1"));
    return;
  }

  // 4. Music Transport Controls (y: 294 - 336)
  if (y >= 294 && y <= 336) {
    if (x >= 418 && x <= (418 + 82)) handleCommand("MUSIC_PREV");
    else if (x >= 508 && x <= (508 + 98)) handleCommand(isMusicPlaying ? "MUSIC_PAUSE" : "MUSIC_RESUME");
    else if (x >= 614 && x <= (614 + 82)) handleCommand("MUSIC_NEXT");
    else if (x >= 704 && x <= (704 + 70)) handleCommand(musicLoopAll ? "MUSIC_PLAY:1" : "MUSIC_PLAY_ALL_LOOP");
    return;
  }

  // 5. Volume Buttons (y: 410 - 458)
  if (y >= 410 && y <= 458) {
    if (x >= 418 && x <= (418 + 174)) {
      if (dfplayerVolume > 0) handleCommand(String("SET_VOLUME:") + (dfplayerVolume - 1));
    } else if (x >= 600 && x <= (600 + 174)) {
      if (dfplayerVolume < 30) handleCommand(String("SET_VOLUME:") + (dfplayerVolume + 1));
    }
  }
  #endif
}
#endif

// ==========================================
// 12. SETUP & MAIN LOOP
// ==========================================
void setup() {
  Serial.begin(115200);
  delay(500);
  Serial.println("\n--- Starting Grandview Waterfall Waveshare 7\" ESP32-S3 Controller ---");

  // Initialize Control Pins: Fountain & Gushers ON (HIGH), Fire Pit elements OFF (LOW) at startup
  for (int i = 0; i < 6; i++) {
    pinMode(FOUNTAIN_PINS[i], OUTPUT);
    digitalWrite(FOUNTAIN_PINS[i], (i >= 3) ? RELAY_ON : RELAY_OFF);
  }

  // Initialize DFPlayer Mini UART
  DFSerial.begin(9600, SERIAL_8N1, DFPLAYER_RX_PIN, DFPLAYER_TX_PIN);
  delay(200);
  sendDFPlayerCommand(0x06, 0, dfplayerVolume); // Set default volume

  // Initialize BLE Server (Nordic UART Service)
  BLEDevice::init("GrandviewWaterfall");
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());

  BLEService *pService = pServer->createService(SERVICE_UUID);

  pTxCharacteristic = pService->createCharacteristic(
                        CHARACTERISTIC_UUID_TX,
                        BLECharacteristic::PROPERTY_NOTIFY
                      );
  pTxCharacteristic->addDescriptor(new BLE2902());

  BLECharacteristic *pRxCharacteristic = pService->createCharacteristic(
                                           CHARACTERISTIC_UUID_RX,
                                           BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_WRITE_NR
                                         );
  pRxCharacteristic->setCallbacks(new MyCallbacks());

  pService->start();

  BLEAdvertising *pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->setScanResponse(true);
  pAdvertising->setMinPreferred(0x06); // functions that help with iPhone connections
  pAdvertising->setMinPreferred(0x12);
  BLEDevice::startAdvertising();
  Serial.println("BLE Nordic UART Service Started. Advertising as 'GrandviewWaterfall'");

  #if ENABLE_DISPLAY
  initDisplayAndTouch();
  #endif

  Serial.println("Initialization complete.");
}

void loop() {
  // Check for USB Serial commands
  if (Serial.available()) {
    String command = Serial.readStringUntil('\n');
    command.trim();
    if (command.length() > 0) {
      handleCommand(command);
    }
  }

  // Update ongoing lightshow patterns
  updateLightshow();

  // Fast real-time display animations (~25 FPS)
  #if ENABLE_DISPLAY
  updateAnimations();
  #endif

  // Poll capacitive touchscreen
  #if ENABLE_DISPLAY
  handleTouch();
  #endif

  delay(10);
}
