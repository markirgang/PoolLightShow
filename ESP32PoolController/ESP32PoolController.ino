/*
 * ESP32-S3 Pool Fountain & Fire Controller with Waveshare 7.0" Touch Display (Version 7B)
 * Integrated MCP23017 16-Channel I2C I/O Expander & MAX98357A I2S Mono Audio Engine
 * 
 * Hardware: Waveshare ESP32-S3-Touch-LCD-7B (1024x600 RGB IPS Display + GT911 Touch + CH422G IO Expander)
 * I/O Expander: MCP23017 16-Bit I2C Module (Address 0x20 on shared I2C: GPIO 8 SDA, GPIO 9 SCL)
 * Audio Amplifier: MAX98357A I2S Mono Class-D Amp (GPIO 19 BCLK, GPIO 20 LRC, GPIO 13 DOUT)
 * Microcontroller: ESP32-S3-WROOM-1-N16R8 (16MB Flash, 8MB Octal PSRAM)
 * Connectivity: Bluetooth Low Energy 5.0 (Nordic UART Service - NUS)
 * Device Name: "GrandviewWaterfall"
 * 
 * 6 Relay Channels via MCP23017 Port A (Active-HIGH logic):
 * - GPA0 (Pin 21): Relay 1 - Fire Pit (starts OFF)
 * - GPA1 (Pin 22): Relay 2 - Fire Pit Spillway (starts OFF)
 * - GPA2 (Pin 23): Relay 3 - Fire Pit Light (starts OFF)
 * - GPA3 (Pin 24): Relay 4 - Fountain (starts ON)
 * - GPA4 (Pin 25): Relay 5 - South Gusher (starts ON)
 * - GPA5 (Pin 26): Relay 6 - North Gusher (starts ON)
 * - GPA6, GPA7, GPB0..GPB7: 10 Spare Expansion GPIOs
 * 
 * Audio Engine:
 * - Real-time procedural waterfall cascade, fountain spray jet & gusher splash synthesis
 * - Lightshow-reactive dynamic acoustic surge
 * - Interactive UI tactile touch clicks, harmonic scene chimes & lightshow fanfares
 * - Software digital volume (0-30) and master mute toggle
 */

#include <Arduino.h>
#include <Wire.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>
#include <driver/i2s.h>
#include <math.h>

// ==========================================
// 1. CONFIGURATION & PIN DEFINITIONS
// ==========================================

// Enable or disable onboard GUI display (Set to 1 for Waveshare 7.0" 7B Display)
#define ENABLE_DISPLAY 1

// Enable MAX98357A I2S Audio Engine
#define ENABLE_I2S_AUDIO 1

// Enable MCP23017 I2C I/O Expander for Relays
#define ENABLE_MCP23017 1

// Screen Resolution Constants for Waveshare Version 7B
#define LCD_WIDTH   1024
#define LCD_HEIGHT  600

// Waveshare ESP32-S3-Touch-LCD-7B I2C Bus & Touch Pins
#define I2C_SDA_PIN      8
#define I2C_SCL_PIN      9
#define TOUCH_INT_PIN    4
#define GT911_I2C_ADDR_1 0x5D
#define GT911_I2C_ADDR_2 0x14
#define CH422G_I2C_SYS   0x24
#define CH422G_I2C_EXIO  0x38

// ==========================================
// MCP23017 16-BIT I/O EXPANDER REGISTERS
// ==========================================
#define MCP23017_DEFAULT_ADDR 0x20  // A0=GND, A1=GND, A2=GND
#define MCP23017_IODIRA       0x00  // Port A Direction: 0=Output, 1=Input
#define MCP23017_IODIRB       0x01  // Port B Direction: 0=Output, 1=Input
#define MCP23017_GPIOA        0x12  // Port A GPIO Register
#define MCP23017_GPIOB        0x13  // Port B GPIO Register
#define MCP23017_OLATA        0x14  // Port A Output Latch
#define MCP23017_OLATB        0x15  // Port B Output Latch

uint8_t mcp23017_addr = MCP23017_DEFAULT_ADDR;
bool mcp23017_detected = false;

// Fallback Direct Relay GPIO Pin Definitions (if MCP23017 is not connected)
#define PIN_FIRE_PIT          11  // Relay 1
#define PIN_FIRE_PIT_SPILLWAY 12  // Relay 2
#define PIN_FIRE_PIT_LIGHT    13  // Relay 3 (or Audio DOUT)
#define PIN_FOUNTAIN          15  // Relay 4
#define PIN_SOUTH_GUSHER      16  // Relay 5
#define PIN_NORTH_GUSHER      6   // Relay 6

const int FALLBACK_FOUNTAIN_PINS[6] = {
  PIN_FIRE_PIT, 
  PIN_FIRE_PIT_SPILLWAY, 
  PIN_FIRE_PIT_LIGHT, 
  PIN_FOUNTAIN, 
  PIN_SOUTH_GUSHER, 
  PIN_NORTH_GUSHER
};

// State of MCP23017 Port A & Port B
// Default: GPA0..GPA2=OFF (Fire elements), GPA3..GPA5=ON (Fountain & Gushers) -> 0b00111000 = 0x38
uint8_t portA_state = 0x38;
uint8_t portB_state = 0x00;

// Relay States Cache (Indices 0..5)
bool relayStates[6] = {false, false, false, true, true, true};

// MAX98357A I2S Mono Audio Amplifier Pins
#define I2S_BCLK_PIN     19  // Bit Clock (CAN RX / Header)
#define I2S_LRC_PIN      20  // Left-Right Word Select (CAN TX / Header)
#define I2S_DOUT_PIN     13  // Serial Data (DIN) (SPI MISO / Header)
#define I2S_SAMPLE_RATE  22050
#define I2S_PORT         I2S_NUM_0
#define AUDIO_BUF_SIZE   256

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
// 3. STATE VARIABLES & AUDIO DEFINITIONS
// ==========================================
bool originalFountainStates[6] = {false, false, false, true, true, true};

// Water Lightshow State Variables
bool showActive = false;
int activeShow = 0;
unsigned long showStartTime = 0;
unsigned long lastStepTime = 0;
int showStep = 0;
bool showLoop = true;   // default to true

// Audio Engine State Variables
int audioVolume = 20;   // 0 to 30 (default ~66%)
bool audioMuted = false;

enum SoundEffectType {
  SOUND_NONE = 0,
  SOUND_CLICK,      // Short haptic touch click
  SOUND_CHIME,      // 3-tone harmonic chime (C5 -> E5 -> G5)
  SOUND_FANFARE,    // Ascending melody for lightshow start
  SOUND_OFF,        // Descending standby tone
  SOUND_SPLASH_BURST// Energetic water surge burst
};

volatile SoundEffectType currentSfx = SOUND_NONE;
volatile int sfxSampleIdx = 0;
volatile int sfxDurationSamples = 0;

// Forward Declarations
void sendStatus();
void sendBleMessage(String msg);
void handleCommand(String cmd);
void initDisplayAndTouch();
void updateDisplay();
void updateAnimations();
void handleTouch();
void initI2SAudio();
void playUiSound(SoundEffectType sound);
void initMCP23017();
void setRelayState(int index, bool state);
bool getRelayState(int index);
void writeMCP23017Register(uint8_t reg, uint8_t value);

// ==========================================
// 4. MCP23017 I/O EXPANDER DRIVER
// ==========================================
void writeMCP23017Register(uint8_t reg, uint8_t value) {
  Wire.beginTransmission(mcp23017_addr);
  Wire.write(reg);
  Wire.write(value);
  Wire.endTransmission();
}

void initMCP23017() {
  Wire.begin(I2C_SDA_PIN, I2C_SCL_PIN, 400000);
  delay(20);

  // Auto-scan for MCP23017 across possible addresses 0x20 to 0x27
  mcp23017_detected = false;
  for (uint8_t addr = 0x20; addr <= 0x27; addr++) {
    Wire.beginTransmission(addr);
    if (Wire.endTransmission() == 0) {
      mcp23017_addr = addr;
      mcp23017_detected = true;
      Serial.printf("MCP23017 16-Bit I/O Expander detected at I2C address 0x%02X!\n", mcp23017_addr);
      break;
    }
  }

  if (mcp23017_detected) {
    // Configure all 8 Port A pins (GPA0-GPA7) as OUTPUTS
    writeMCP23017Register(MCP23017_IODIRA, 0x00);
    // Configure all 8 Port B pins (GPB0-GPB7) as OUTPUTS
    writeMCP23017Register(MCP23017_IODIRB, 0x00);

    // Write initial boot states to Port A (GPA0..GPA2=OFF, GPA3..GPA5=ON)
    portA_state = 0x38;
    writeMCP23017Register(MCP23017_GPIOA, portA_state);
    writeMCP23017Register(MCP23017_GPIOB, 0x00);
    Serial.println("MCP23017 initialized: GPA0-5 configured for 6 Relays (Active HIGH).");
  } else {
    Serial.println("Warning: MCP23017 not detected on I2C bus. Falling back to direct GPIO pins.");
    // Fallback: Configure direct microcontroller GPIOs
    for (int i = 0; i < 6; i++) {
      pinMode(FALLBACK_FOUNTAIN_PINS[i], OUTPUT);
      digitalWrite(FALLBACK_FOUNTAIN_PINS[i], (i >= 3) ? RELAY_ON : RELAY_OFF);
    }
  }
}

void setRelayState(int index, bool state) {
  if (index < 0 || index >= 6) return;
  relayStates[index] = state;

  if (mcp23017_detected) {
    if (state) {
      portA_state |= (1 << index);
    } else {
      portA_state &= ~(1 << index);
    }
    writeMCP23017Register(MCP23017_GPIOA, portA_state);
  } else {
    // Fallback direct GPIO
    digitalWrite(FALLBACK_FOUNTAIN_PINS[index], state ? RELAY_ON : RELAY_OFF);
  }
}

bool getRelayState(int index) {
  if (index < 0 || index >= 6) return false;
  return relayStates[index];
}

// ==========================================
// 5. MAX98357A I2S AUDIO ENGINE & SYNTHESIS
// ==========================================
#if ENABLE_I2S_AUDIO

TaskHandle_t audioTaskHandle = NULL;

// Pink / Brownian noise state variables
static uint32_t noiseRandSeed = 22222;
static float b0 = 0.0f, b1 = 0.0f, b2 = 0.0f;
static float lpFilter1 = 0.0f, lpFilter2 = 0.0f;
static float lpGusher = 0.0f;
static float flameNoise = 0.0f;

// Fast uniform random float (-1.0 to 1.0)
inline float fastRandom() {
  noiseRandSeed = (noiseRandSeed * 1664525u + 1013904223u);
  return ((float)(noiseRandSeed & 0x00FFFFFF) / 8388608.0f) - 1.0f;
}

void playUiSound(SoundEffectType sound) {
  currentSfx = sound;
  sfxSampleIdx = 0;
  switch (sound) {
    case SOUND_CLICK:
      sfxDurationSamples = I2S_SAMPLE_RATE / 25; // ~40ms click
      break;
    case SOUND_CHIME:
      sfxDurationSamples = I2S_SAMPLE_RATE * 3 / 4; // ~750ms 3-tone chime
      break;
    case SOUND_FANFARE:
      sfxDurationSamples = I2S_SAMPLE_RATE; // ~1000ms fanfare
      break;
    case SOUND_OFF:
      sfxDurationSamples = I2S_SAMPLE_RATE / 2; // ~500ms shutdown tone
      break;
    case SOUND_SPLASH_BURST:
      sfxDurationSamples = I2S_SAMPLE_RATE / 3; // ~330ms splash burst
      break;
    default:
      sfxDurationSamples = 0;
      break;
  }
}

// Procedural Audio Synthesizer Task
void audioSynthesizerTask(void *param) {
  int16_t sampleBuffer[AUDIO_BUF_SIZE * 2]; // 16-bit Stereo
  size_t bytesWritten = 0;

  while (true) {
    bool firePitOn = getRelayState(0);
    bool spillwayOn = getRelayState(1);
    bool fountainOn = getRelayState(3);
    bool southGusherOn = getRelayState(4);
    bool northGusherOn = getRelayState(5);

    // Calculate total water feature intensity
    int activeWaterCount = (spillwayOn ? 1 : 0) + (fountainOn ? 2 : 0) + (southGusherOn ? 2 : 0) + (northGusherOn ? 2 : 0);
    float targetWaterGain = (activeWaterCount > 0 && !audioMuted) ? (0.25f + 0.12f * activeWaterCount) : 0.0f;
    if (showActive) targetWaterGain *= 1.35f;

    float digitalVol = (audioMuted || audioVolume == 0) ? 0.0f : ((float)audioVolume / 30.0f);

    for (int i = 0; i < AUDIO_BUF_SIZE; i++) {
      float white = fastRandom();

      // Pink noise filter (Paul Kellet's algorithm)
      b0 = 0.99886f * b0 + white * 0.0555179f;
      b1 = 0.99332f * b1 + white * 0.0750759f;
      b2 = 0.96900f * b2 + white * 0.1538520f;
      float pink = b0 + b1 + b2 + white * 0.5362f;

      // 1. Waterfall & Cascade Low-Pass Rumble
      lpFilter1 += 0.08f * (pink - lpFilter1);
      float cascadeSound = lpFilter1;

      // 2. Fountain Spray High-Pass / Band-Pass Droplets
      float spraySound = (white - lpFilter1) * 0.45f;

      // 3. Gusher Geyser Resonant Bubbling Churn
      lpGusher += 0.035f * (pink - lpGusher);
      float gusherSound = lpGusher * 1.6f;

      // Combine water components based on active relays
      float waterMix = 0.0f;
      if (spillwayOn)   waterMix += cascadeSound * 0.8f;
      if (fountainOn)   waterMix += (spraySound * 0.9f + cascadeSound * 0.5f);
      if (southGusherOn || northGusherOn) waterMix += (gusherSound * 1.1f + spraySound * 0.6f);

      // Lightshow sync pulses
      if (showActive) {
        float lfo = sinf((float)millis() * 0.008f) * 0.35f + 0.65f;
        waterMix *= lfo;
      }

      float totalSample = waterMix * targetWaterGain;

      // Optional subtle Fire Pit Crackle
      if (firePitOn && !audioMuted) {
        if (fabsf(fastRandom()) > 0.988f) {
          flameNoise = fastRandom() * 0.6f;
        } else {
          flameNoise *= 0.85f;
        }
        totalSample += flameNoise * 0.35f;
      }

      // 4. UI Sound Effects Generation
      if (currentSfx != SOUND_NONE && sfxSampleIdx < sfxDurationSamples) {
        float sfxSample = 0.0f;
        float progress = (float)sfxSampleIdx / (float)sfxDurationSamples;

        switch (currentSfx) {
          case SOUND_CLICK: {
            float env = 1.0f - progress;
            sfxSample = sinf(2.0f * (float)M_PI * 1200.0f * ((float)sfxSampleIdx / (float)I2S_SAMPLE_RATE)) * env * 0.9f;
            break;
          }
          case SOUND_CHIME: {
            float t = (float)sfxSampleIdx / (float)I2S_SAMPLE_RATE;
            float env = expf(-progress * 3.8f);
            float note1 = sinf(2.0f * (float)M_PI * 523.25f * t);
            float note2 = (progress > 0.25f) ? sinf(2.0f * (float)M_PI * 659.25f * t) : 0.0f;
            float note3 = (progress > 0.50f) ? sinf(2.0f * (float)M_PI * 783.99f * t) : 0.0f;
            sfxSample = (note1 + note2 * 0.9f + note3 * 1.1f) * env * 0.4f;
            break;
          }
          case SOUND_FANFARE: {
            float t = (float)sfxSampleIdx / (float)I2S_SAMPLE_RATE;
            float freq = 523.25f;
            if (progress > 0.75f) freq = 1046.50f;
            else if (progress > 0.50f) freq = 783.99f;
            else if (progress > 0.25f) freq = 659.25f;
            float env = expf(-fmodf(progress * 4.0f, 1.0f) * 2.5f);
            sfxSample = sinf(2.0f * (float)M_PI * freq * t) * env * 0.5f;
            break;
          }
          case SOUND_OFF: {
            float t = (float)sfxSampleIdx / (float)I2S_SAMPLE_RATE;
            float freq = (progress < 0.5f) ? 659.25f : 392.0f;
            float env = expf(-fmodf(progress * 2.0f, 1.0f) * 3.0f);
            sfxSample = sinf(2.0f * (float)M_PI * freq * t) * env * 0.45f;
            break;
          }
          case SOUND_SPLASH_BURST: {
            float env = 1.0f - progress;
            sfxSample = (pink * 0.8f + white * 0.6f) * env * 0.85f;
            break;
          }
          default:
            break;
        }

        totalSample += sfxSample;
        sfxSampleIdx++;
        if (sfxSampleIdx >= sfxDurationSamples) {
          currentSfx = SOUND_NONE;
        }
      }

      // Master Volume & Soft Clipping Limiter
      totalSample *= digitalVol;
      if (totalSample > 0.95f) totalSample = 0.95f;
      if (totalSample < -0.95f) totalSample = -0.95f;

      int16_t pcmVal = (int16_t)(totalSample * 32767.0f);

      // Stereo duplicate (MAX98357A decodes Left or Right channel)
      sampleBuffer[i * 2] = pcmVal;
      sampleBuffer[i * 2 + 1] = pcmVal;
    }

    i2s_write(I2S_PORT, sampleBuffer, sizeof(sampleBuffer), &bytesWritten, portMAX_DELAY);
  }
}

void initI2SAudio() {
  i2s_config_t i2s_config = {
    .mode = (i2s_mode_t)(I2S_MODE_MASTER | I2S_MODE_TX),
    .sample_rate = I2S_SAMPLE_RATE,
    .bits_per_sample = I2S_BITS_PER_SAMPLE_16BIT,
    .channel_format = I2S_CHANNEL_FMT_RIGHT_LEFT,
    .communication_format = I2S_COMM_FORMAT_STAND_I2S,
    .intr_alloc_flags = ESP_INTR_FLAG_LEVEL1,
    .dma_buf_count = 6,
    .dma_buf_len = AUDIO_BUF_SIZE,
    .use_apll = false,
    .tx_desc_auto_clear = true,
    .fixed_mclk = 0
  };

  i2s_pin_config_t pin_config = {
    .bck_io_num = I2S_BCLK_PIN,
    .ws_io_num = I2S_LRC_PIN,
    .data_out_num = I2S_DOUT_PIN,
    .data_in_num = I2S_PIN_NO_CHANGE
  };

  esp_err_t err = i2s_driver_install(I2S_PORT, &i2s_config, 0, NULL);
  if (err != ESP_OK) {
    Serial.printf("Failed to install I2S driver: %d\n", err);
    return;
  }

  err = i2s_set_pin(I2S_PORT, &pin_config);
  if (err != ESP_OK) {
    Serial.printf("Failed to set I2S pins: %d\n", err);
    return;
  }

  i2s_zero_dma_buffer(I2S_PORT);

  // Spawn non-blocking audio synthesizer task on Core 0
  xTaskCreatePinnedToCore(
    audioSynthesizerTask,
    "AudioSynthTask",
    4096,
    NULL,
    2,
    &audioTaskHandle,
    0
  );

  Serial.println("MAX98357A I2S Mono Audio Engine Initialized.");
}
#endif

// ==========================================
// 6. DISPLAY DRIVER SETUP (Arduino_GFX for 1024x600 7B)
// ==========================================
#if ENABLE_DISPLAY
#if __has_include(<Arduino_GFX_Library.h>)
#include <Arduino_GFX_Library.h>

// Waveshare ESP32-S3-Touch-LCD-7B ST7262 1024x600 RGB Interface Pin Mapping & Timings
Arduino_ESP32RGBPanel *rgbpanel = new Arduino_ESP32RGBPanel(
    5 /* DE */, 3 /* VSYNC */, 46 /* HSYNC */, 7 /* PCLK */,
    1 /* R3 */, 2 /* R4 */, 42 /* R5 */, 41 /* R6 */, 40 /* R7 */,
    39 /* G2 */, 0 /* G3 */, 45 /* G4 */, 48 /* G5 */, 47 /* G6 */, 21 /* G7 */,
    14 /* B3 */, 38 /* B4 */, 18 /* B5 */, 17 /* B6 */, 10 /* B7 */,
    1 /* hsync_polarity */, 48 /* hsync_front_porch */, 162 /* hsync_pulse_width */, 152 /* hsync_back_porch */,
    1 /* vsync_polarity */, 3 /* vsync_front_porch */, 45 /* vsync_pulse_width */, 13 /* vsync_back_porch */,
    1 /* pclk_active_neg */, 16000000 /* prefer_speed */
);

Arduino_RGB_Display *gfx = new Arduino_RGB_Display(
    LCD_WIDTH /* 1024 */, LCD_HEIGHT /* 600 */, rgbpanel, 0 /* rotation */, true /* auto_flush */
);

bool gfxAvailable = true;
#else
bool gfxAvailable = false;
#endif
#endif

// ==========================================
// 7. STATUS & BLE TRANSMISSION
// ==========================================
void sendBleMessage(String msg) {
  if (deviceConnected && pTxCharacteristic != NULL) {
    String payload = msg + "\n";
    pTxCharacteristic->setValue((uint8_t*)payload.c_str(), payload.length());
    pTxCharacteristic->notify();
  }
}

void sendStatus() {
  // Format: STATUS:f1,f2,f3,f4,f5,f6,showActive,showSong,audioVolume,showLoop,audioMuted,0,0
  String status = "STATUS:";
  status += String(getRelayState(0) ? "1" : "0") + ",";
  status += String(getRelayState(1) ? "1" : "0") + ",";
  status += String(getRelayState(2) ? "1" : "0") + ",";
  status += String(getRelayState(3) ? "1" : "0") + ",";
  status += String(getRelayState(4) ? "1" : "0") + ",";
  status += String(getRelayState(5) ? "1" : "0") + ",";
  status += String(showActive ? "1" : "0") + ",";
  status += String(activeShow) + ",";
  status += String(audioVolume) + ",";
  status += String(showLoop ? "1" : "0") + ",";
  status += String(audioMuted ? "1" : "0") + ",";
  status += "0,";
  status += "0";
  
  sendBleMessage(status);
  
  Serial.print("Sent status: ");
  Serial.println(status);
  
  #if ENABLE_DISPLAY
  updateDisplay();
  #endif
}

// ==========================================
// 8. LIGHTSHOW PATTERNS
// ==========================================
void stopLightshow() {
  showActive = false;
  activeShow = 0;
  
  // Restore individual fountain & gusher relay states (indices 3, 4, 5)
  for (int i = 3; i < 6; i++) {
    setRelayState(i, originalFountainStates[i]);
  }
  
  #if ENABLE_I2S_AUDIO
  playUiSound(SOUND_OFF);
  #endif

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
      setRelayState(3, false);
      setRelayState(4, !leftOff);
      setRelayState(5, leftOff);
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
        setRelayState(3, false);
        setRelayState(4, true);
        setRelayState(5, true);
      } else if (step == 1) {
        setRelayState(3, true);
        setRelayState(4, false);
        setRelayState(5, true);
      } else if (step == 2) {
        setRelayState(3, true);
        setRelayState(4, true);
        setRelayState(5, false);
      } else {
        setRelayState(3, false);
        setRelayState(4, false);
        setRelayState(5, false);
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
        setRelayState(3, false);
        setRelayState(4, true);
        setRelayState(5, true);
      } else if (step == 1) {
        setRelayState(3, true);
        setRelayState(4, false);
        setRelayState(5, false);
      } else if (step == 2 || step == 4) {
        setRelayState(3, true);
        setRelayState(4, true);
        setRelayState(5, true);
      } else {
        setRelayState(3, false);
        setRelayState(4, false);
        setRelayState(5, false);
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
          setRelayState(3, false);
          setRelayState(4, true);
          setRelayState(5, true);
        } else if (step == 1) {
          setRelayState(3, true);
          setRelayState(4, false);
          setRelayState(5, true);
        } else if (step == 2) {
          setRelayState(3, true);
          setRelayState(4, true);
          setRelayState(5, false);
        } else {
          setRelayState(3, false);
          setRelayState(4, false);
          setRelayState(5, false);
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
          setRelayState(3, false);
          setRelayState(4, true);
          setRelayState(5, true);
        } else if (step == 1) {
          setRelayState(3, true);
          setRelayState(4, false);
          setRelayState(5, false);
        } else if (step == 2 || step == 4) {
          setRelayState(3, true);
          setRelayState(4, true);
          setRelayState(5, true);
        } else {
          setRelayState(3, false);
          setRelayState(4, false);
          setRelayState(5, false);
        }
      }
    } 
    else {
      unsigned long interval = 500;
      if (now - lastStepTime >= interval) {
        lastStepTime = now;
        showStep++;
        bool leftOff = (showStep % 2 == 0);
        setRelayState(3, false);
        setRelayState(4, !leftOff);
        setRelayState(5, leftOff);
      }
    }
  }
}

// ==========================================
// 9. COMMAND PROCESSOR
// ==========================================
void handleCommand(String cmd) {
  cmd.trim();
  if (cmd.length() == 0) return;
  
  Serial.print("Received command: ");
  Serial.println(cmd);
  
  if (cmd == "F1_ON") {
    setRelayState(0, true);
    Serial.println("Fire Pit -> ON");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F1_STATE:1");
    sendStatus();
  } else if (cmd == "F1_OFF") {
    setRelayState(0, false);
    Serial.println("Fire Pit -> OFF");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F1_STATE:0");
    sendStatus();
  } 
  else if (cmd == "F2_ON") {
    setRelayState(1, true);
    Serial.println("Fire Pit Spillway -> ON");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_SPLASH_BURST);
    #endif
    sendBleMessage("F2_STATE:1");
    sendStatus();
  } else if (cmd == "F2_OFF") {
    setRelayState(1, false);
    Serial.println("Fire Pit Spillway -> OFF");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F2_STATE:0");
    sendStatus();
  }
  else if (cmd == "F3_ON") {
    setRelayState(2, true);
    Serial.println("Fire Pit Light -> ON");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F3_STATE:1");
    sendStatus();
  } else if (cmd == "F3_OFF") {
    setRelayState(2, false);
    Serial.println("Fire Pit Light -> OFF");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F3_STATE:0");
    sendStatus();
  }
  else if (cmd == "F4_ON") {
    if (showActive) stopLightshow();
    setRelayState(3, true);
    Serial.println("Fountain -> ON");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_SPLASH_BURST);
    #endif
    sendBleMessage("F4_STATE:1");
    sendStatus();
  } else if (cmd == "F4_OFF") {
    if (showActive) stopLightshow();
    setRelayState(3, false);
    Serial.println("Fountain -> OFF");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F4_STATE:0");
    sendStatus();
  } 
  else if (cmd == "F5_ON") {
    if (showActive) stopLightshow();
    setRelayState(4, true);
    Serial.println("South Gusher -> ON");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_SPLASH_BURST);
    #endif
    sendBleMessage("F5_STATE:1");
    sendStatus();
  } else if (cmd == "F5_OFF") {
    if (showActive) stopLightshow();
    setRelayState(4, false);
    Serial.println("South Gusher -> OFF");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F5_STATE:0");
    sendStatus();
  } 
  else if (cmd == "F6_ON") {
    if (showActive) stopLightshow();
    setRelayState(5, true);
    Serial.println("North Gusher -> ON");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_SPLASH_BURST);
    #endif
    sendBleMessage("F6_STATE:1");
    sendStatus();
  } else if (cmd == "F6_OFF") {
    if (showActive) stopLightshow();
    setRelayState(5, false);
    Serial.println("North Gusher -> OFF");
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendBleMessage("F6_STATE:0");
    sendStatus();
  }
  else if (cmd == "SCENE_FOUNTAINS_ON") {
    if (showActive) stopLightshow();
    setRelayState(3, true);
    setRelayState(4, true);
    setRelayState(5, true);
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CHIME);
    #endif
    Serial.println("Scene: All Fountains ON");
    sendStatus();
  }
  else if (cmd == "SCENE_FIRE_ON") {
    setRelayState(0, true);
    setRelayState(1, true);
    setRelayState(2, true);
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CHIME);
    #endif
    Serial.println("Scene: Fire Pit Scene ON");
    sendStatus();
  }
  else if (cmd == "SCENE_ALL_ON") {
    for (int i = 0; i < 6; i++) {
      setRelayState(i, true);
    }
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_FANFARE);
    #endif
    Serial.println("Scene: All Relays ON");
    sendStatus();
  }
  else if (cmd == "SCENE_ALL_OFF") {
    if (showActive) stopLightshow();
    for (int i = 0; i < 6; i++) {
      setRelayState(i, false);
    }
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_OFF);
    #endif
    Serial.println("Scene: All Relays OFF");
    sendStatus();
  }
  else if (cmd.startsWith("PLAY_SHOW:")) {
    int songIndex = cmd.substring(10).toInt();
    if (songIndex >= 1 && songIndex <= 4) {
      for (int i = 0; i < 6; i++) {
        originalFountainStates[i] = getRelayState(i);
      }
      
      showActive = true;
      activeShow = songIndex;
      showStartTime = millis();
      lastStepTime = 0;
      showStep = 0;
      
      #if ENABLE_I2S_AUDIO
      playUiSound(SOUND_FANFARE);
      #endif
      
      Serial.print("Started Water Lightshow Pattern: ");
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
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    Serial.print("Loop playback -> ");
    Serial.println(showLoop ? "ON" : "OFF");
    sendStatus();
  }
  else if (cmd.startsWith("SET_AUDIO_VOL:")) {
    int v = cmd.substring(14).toInt();
    if (v >= 0 && v <= 30) {
      audioVolume = v;
      if (audioVolume > 0) audioMuted = false;
      #if ENABLE_I2S_AUDIO
      playUiSound(SOUND_CLICK);
      #endif
      sendStatus();
    }
  }
  else if (cmd == "AUDIO_MUTE_TOGGLE") {
    audioMuted = !audioMuted;
    #if ENABLE_I2S_AUDIO
    playUiSound(SOUND_CLICK);
    #endif
    sendStatus();
  }
  else if (cmd == "QUERY_STATUS") {
    sendStatus();
  }
}

// ==========================================
// 10. BLE SERVER CALLBACKS
// ==========================================
class MyServerCallbacks: public BLEServerCallbacks {
    void onConnect(BLEServer* pServer) {
      deviceConnected = true;
      Serial.println("BLE Client Connected.");
      #if ENABLE_I2S_AUDIO
      playUiSound(SOUND_CHIME);
      #endif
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
// 11. DISPLAY GUI & TOUCH CONTROLLER (1024x600 Widescreen 7B)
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

// Initialize Waveshare CH422G IO Expander (LCD Power VDD, Backlight & Touch Reset)
void initCH422G() {
  Wire.begin(I2C_SDA_PIN, I2C_SCL_PIN, 400000);
  delay(50);

  // Set CH422G to EXIO output mode
  Wire.beginTransmission(CH422G_I2C_SYS);
  Wire.write(0x01);
  Wire.endTransmission();
  delay(10);

  // Waveshare 7B:
  // EXIO1 (TP_RST) = 1 (release touch reset)
  // EXIO2 (LCD_BL / DISP) = 1 (backlight ON)
  // EXIO3 (LCD_RST) = 1 (release LCD reset)
  // EXIO4 (SD_CS) = 1
  // EXIO5 (USB_SEL) = 0
  // EXIO6 (LCD_VDD_EN) = 1 (VCOM/LCD VDD power enable - CRITICAL for 7B!)
  // Bitmask: 0x5E (0b01011110)
  Wire.beginTransmission(CH422G_I2C_EXIO);
  Wire.write(0x5E);
  Wire.endTransmission();
  delay(50);

  Serial.println("CH422G IO Expander: 7B LCD VDD (EXIO6) & Backlight (EXIO2) enabled.");
}

void initDisplayAndTouch() {
  initCH422G();
  
  #if __has_include(<Arduino_GFX_Library.h>)
  if (gfxAvailable) {
    gfx->begin();
    gfx->fillScreen(COLOR_BG);
    Serial.println("Waveshare 7.0\" 1024x600 7B RGB IPS Display Initialized.");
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
  
  int charW = (textSize == 1) ? 6 : (textSize == 2 ? 12 : 18);
  int charH = (textSize == 1) ? 8 : (textSize == 2 ? 16 : 24);
  int len = strlen(label);
  int textX = x + (w - len * charW) / 2;
  int textY = y + (h - charH) / 2;
  gfx->setCursor(max(x + 4, textX), textY);
  gfx->print(label);
  #endif
}

/**
 * Animated Micro-Visualizer inside each Relay Card (Scaled for 1024x600 layout)
 */
void drawMicroVisualizer(int index, bool isOn, int x, int y, int w, int h, int tick) {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;

  uint16_t boxBg = isOn ? 0x0821 : 0x1082;
  gfx->fillRoundRect(x, y, w, h, 4, boxBg);

  if (!isOn) {
    gfx->drawFastHLine(x + w / 2 - 12, y + h / 2, 24, COLOR_CARD_BORDER);
    return;
  }

  int cx = x + w / 2;
  int baseY = y + h - 3;

  switch (index) {
    case 0: {
      // 1. Fire Pit: Procedural Dancing Flame Tongues + Floating Embers
      int flameH = 20 + ((tick * 2) % 8);
      int fWander = ((tick % 5) - 2) * 2;
      
      // Outer Red Flame
      gfx->fillTriangle(cx - 18, baseY, cx + 18, baseY, cx + fWander, baseY - flameH, COLOR_RED);
      // Middle Orange Flame
      gfx->fillTriangle(cx - 12, baseY, cx + 12, baseY, cx - fWander, baseY - (flameH - 5), COLOR_FIRE_ON);
      // Inner Yellow Flame Core
      gfx->fillTriangle(cx - 6, baseY, cx + 6, baseY, cx, baseY - (flameH - 10), COLOR_YELLOW);
      
      // Floating Embers
      int spark1Y = y + 2 + ((tick * 4) % (h - 4));
      int spark2Y = y + 2 + (((tick + 5) * 3) % (h - 4));
      gfx->drawPixel(cx - 10 + ((tick * 2) % 20), spark1Y, COLOR_GOLD);
      gfx->drawPixel(cx + 8 - ((tick * 3) % 16), spark2Y, COLOR_YELLOW);
      break;
    }
    case 1: {
      // 2. Spillway: Cascading Streaming Waterfall Lines
      int streamPhase = tick % 6;
      for (int i = 0; i < 5; i++) {
        int lineX = x + 20 + i * 20;
        int streamY = y + 2 + ((streamPhase * 5 + i * 6) % (h - 8));
        gfx->drawFastVLine(lineX, streamY, 8, (i % 2 == 0) ? COLOR_ACCENT : COLOR_SPILLWAY_ON);
      }
      gfx->drawFastHLine(cx - 24, baseY, 48, COLOR_ACCENT);
      break;
    }
    case 2: {
      // 3. Fire Pit Light: Concentric Expanding Radiant Halo Rings
      int r1 = 4 + (tick % 12);
      int r2 = (r1 + 6) % 16;
      gfx->drawCircle(cx, y + h / 2, r1, COLOR_GOLD);
      if (r2 > 3) gfx->drawCircle(cx, y + h / 2, r2, COLOR_YELLOW);
      gfx->fillCircle(cx, y + h / 2, 3, COLOR_TEXT);
      break;
    }
    case 3: {
      // 4. Main Fountain: High-Arc Spray Jet with Droplet Particles
      gfx->drawFastVLine(cx, y + 4, h - 7, COLOR_TEXT);
      gfx->drawLine(cx, y + 5, cx - 20, baseY, COLOR_ACCENT);
      gfx->drawLine(cx, y + 5, cx + 20, baseY, COLOR_ACCENT);
      
      int dropY = y + 5 + ((tick * 4) % (h - 8));
      gfx->drawPixel(cx - 10, dropY, COLOR_TEXT);
      gfx->drawPixel(cx + 10, dropY, COLOR_TEXT);
      gfx->drawFastHLine(cx - 18, baseY, 36, COLOR_FOUNTAIN_ON);
      break;
    }
    case 4:
    case 5: {
      // 5 & 6. Gushers: Bubbling Geyser Column with Frothy Crown
      int geyserH = 14 + (((tick + (index * 4)) % 7) * 3);
      gfx->fillRoundRect(cx - 8, baseY - geyserH, 16, geyserH, 4, (index == 4) ? COLOR_GUSHER_S_ON : COLOR_GUSHER_N_ON);
      gfx->fillCircle(cx, baseY - geyserH, 5, COLOR_TEXT);
      int bubY = baseY - ((tick * 4) % geyserH);
      gfx->drawPixel(cx, bubY, COLOR_TEXT);
      gfx->drawFastHLine(cx - 14, baseY, 28, COLOR_ACCENT);
      break;
    }
  }
  #endif
}

/**
 * Animated Choreography Wave Meter in Lightshow Panel (1024x600 Widescreen)
 */
void drawChoreographyVisualizer(int x, int y, int w, int h, int tick) {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;

  gfx->fillRoundRect(x, y, w, h, 6, 0x0821);
  gfx->drawRoundRect(x, y, w, h, 6, showActive ? COLOR_PURPLE : COLOR_CARD_BORDER);

  const char* labels[3] = {"SOUTH GUSHER", "MAIN FOUNTAIN", "NORTH GUSHER"};
  const uint16_t cols[3] = {COLOR_GUSHER_S_ON, COLOR_FOUNTAIN_ON, COLOR_GUSHER_N_ON};

  for (int i = 0; i < 3; i++) {
    int colX = x + 16 + i * 150;
    int barW = 124;
    int barMaxH = h - 22;

    int curH = 6;
    if (showActive) {
      if (activeShow == 1) {
        bool leftHigh = ((tick / 6) % 2 == 0);
        curH = (i == 0) ? (leftHigh ? barMaxH : 6) : ((i == 2) ? (!leftHigh ? barMaxH : 6) : (barMaxH / 3));
      } else if (activeShow == 2) {
        int step = (tick / 5 + i) % 4;
        curH = 6 + (step * (barMaxH / 3));
      } else if (activeShow == 3) {
        bool pulseOn = ((tick / 4) % 2 == 0);
        curH = pulseOn ? barMaxH : 6;
      } else {
        curH = 6 + (((tick + i * 4) % 8) * (barMaxH / 8));
      }
    } else {
      curH = 6;
    }

    gfx->fillRoundRect(colX, y + 6, barW, barMaxH, 4, 0x10A2);
    if (curH > 4) {
      gfx->fillRoundRect(colX, y + 6 + (barMaxH - curH), barW, curH, 4, showActive ? cols[i] : COLOR_TEXT_MUTED);
    }

    gfx->setTextColor(showActive ? cols[i] : COLOR_TEXT_MUTED);
    gfx->setTextSize(1);
    gfx->setCursor(colX + 10, y + h - 12);
    gfx->print(labels[i]);
  }
  #endif
}

/**
 * Full Display Redraw for 1024x600 Waveshare 7B
 */
void updateDisplay() {
  #if __has_include(<Arduino_GFX_Library.h>)
  if (!gfxAvailable) return;
  
  // ==========================================================
  // 1. TOP HEADER BAR (y: 0 - 60, W: 1024)
  // ==========================================================
  gfx->fillRect(0, 0, LCD_WIDTH, 60, COLOR_HEADER_BG);
  gfx->drawFastHLine(0, 60, LCD_WIDTH, COLOR_ACCENT);
  
  // System Title & Subtitle
  gfx->setTextColor(COLOR_ACCENT);
  gfx->setTextSize(2);
  gfx->setCursor(20, 14);
  gfx->print("GRANDVIEW POOL & WATERFALL CONTROLLER");
  
  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(20, 40);
  if (mcp23017_detected) {
    gfx->printf("WAVESHARE 7B | MCP23017 (0x%02X) | MAX98357A I2S", mcp23017_addr);
  } else {
    gfx->print("WAVESHARE 7.0\" ESP32-S3 | MAX98357A I2S AUDIO");
  }

  // Show Active Badge
  if (showActive) {
    gfx->fillRoundRect(620, 12, 175, 36, 6, COLOR_PURPLE);
    gfx->setTextColor(COLOR_TEXT);
    gfx->setTextSize(1);
    gfx->setCursor(640, 24);
    gfx->print("LIGHTSHOW ACTIVE");
  } else {
    gfx->fillRoundRect(620, 12, 175, 36, 6, 0x18C3);
    gfx->drawRoundRect(620, 12, 175, 36, 6, COLOR_CARD_BORDER);
    gfx->setTextColor(COLOR_TEXT_MUTED);
    gfx->setTextSize(1);
    gfx->setCursor(650, 24);
    gfx->print("LIGHTSHOW IDLE");
  }
  
  // BLE Connection Badge
  if (deviceConnected) {
    gfx->fillRoundRect(815, 12, 185, 36, 6, COLOR_GREEN);
    gfx->setTextColor(0x0000);
    gfx->setTextSize(1);
    gfx->setCursor(835, 24);
    gfx->print("BLE: CONNECTED");
  } else {
    gfx->fillRoundRect(815, 12, 185, 36, 6, 0x2125);
    gfx->drawRoundRect(815, 12, 185, 36, 6, COLOR_CARD_BORDER);
    gfx->setTextColor(COLOR_TEXT_MUTED);
    gfx->setTextSize(1);
    gfx->setCursor(830, 24);
    gfx->print("BLE: ADVERTISING");
  }

  // ==========================================================
  // 2. LEFT PANEL: RELAY CONTROLS (x: 16, y: 72, W: 486, H: 512)
  // ==========================================================
  gfx->fillRoundRect(16, 72, 486, 512, 8, 0x0C42);
  gfx->drawRoundRect(16, 72, 486, 512, 8, COLOR_CARD_BORDER);

  // Section Header
  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(30, 86);
  gfx->print(mcp23017_detected ? "MCP23017 RELAY CONTROLS (GPA0 - GPA5)" : "RELAY CONTROLS (6 CHANNELS)");

  // Active Relays Count Badge
  int activeRelayCount = 0;
  for (int i = 0; i < 6; i++) {
    if (getRelayState(i)) activeRelayCount++;
  }
  gfx->fillRoundRect(385, 80, 100, 24, 4, 0x18C3);
  gfx->drawRoundRect(385, 80, 100, 24, 4, COLOR_CARD_BORDER);
  gfx->setTextColor(COLOR_ACCENT);
  gfx->setCursor(400, 87);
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
    int rx = 28 + col * 236;
    int ry = 112 + row * 152;
    int rw = 224;
    int rh = 138;

    bool isOn = getRelayState(i);
    uint16_t btnBg = isOn ? relayColors[i] : COLOR_CARD_BG;
    uint16_t btnBorder = isOn ? COLOR_TEXT : COLOR_CARD_BORDER;

    gfx->fillRoundRect(rx, ry, rw, rh, 8, btnBg);
    gfx->drawRoundRect(rx, ry, rw, rh, 8, btnBorder);

    // Relay Name
    gfx->setTextColor(isOn ? 0x0000 : COLOR_TEXT);
    gfx->setTextSize(2);
    gfx->setCursor(rx + 14, ry + 12);
    gfx->print(relayNames[i]);

    // Micro-Visualizer Canvas Area (Middle of button)
    drawMicroVisualizer(i, isOn, rx + 14, ry + 36, rw - 28, 36, animTick);

    // Status Pill
    int pillY = ry + 80;
    if (isOn) {
      gfx->fillRoundRect(rx + 14, pillY, rw - 28, 44, 6, 0x0000);
      gfx->setTextColor(relayColors[i]);
      gfx->setTextSize(2);
      gfx->setCursor(rx + (rw / 2) - 14, pillY + 14);
      gfx->print("ON");
    } else {
      gfx->fillRoundRect(rx + 14, pillY, rw - 28, 44, 6, 0x1082);
      gfx->setTextColor(COLOR_TEXT_MUTED);
      gfx->setTextSize(2);
      gfx->setCursor(rx + (rw / 2) - 18, pillY + 14);
      gfx->print("OFF");
    }
  }

  // ==========================================================
  // 3. RIGHT PANEL TOP: WATER LIGHTSHOW PATTERNS (x: 518, y: 72, W: 490, H: 270)
  // ==========================================================
  gfx->fillRoundRect(518, 72, 490, 270, 8, 0x0C42);
  gfx->drawRoundRect(518, 72, 490, 270, 8, COLOR_CARD_BORDER);

  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(532, 86);
  gfx->print("WATER LIGHTSHOW CHOREOGRAPHY");

  // 4 Patterns (2 cols x 2 rows)
  const char* patternNames[4] = {"1. Alternating", "2. Fountain Wave", "3. Sync Pulse", "4. Loop All"};
  for (int p = 0; p < 4; p++) {
    int col = p % 2;
    int row = p / 2;
    int px = 530 + col * 236;
    int py = 104 + row * 38;
    bool isSelected = (showActive && activeShow == (p + 1));
    drawButton(px, py, 224, 32, patternNames[p], isSelected, COLOR_FOUNTAIN_ON, 1);
  }

  // Live Choreography Wave Visualizer
  drawChoreographyVisualizer(530, 184, 466, 50, animTick);

  // Action Buttons: [START / STOP LIGHTSHOW] & [PATTERN LOOP TOGGLE]
  drawButton(530, 240, 224, 88, showActive ? "STOP SHOW" : "START SHOW", showActive, COLOR_RED, 2);
  drawButton(766, 240, 230, 88, showLoop ? "LOOP: ON" : "LOOP: OFF", showLoop, 0x4215, 2);

  // ==========================================================
  // 4. RIGHT PANEL BOTTOM: MASTER SCENES & AUDIO CONTROLS (x: 518, y: 350, W: 490, H: 234)
  // ==========================================================
  gfx->fillRoundRect(518, 350, 490, 234, 8, 0x0C42);
  gfx->drawRoundRect(518, 350, 490, 234, 8, COLOR_CARD_BORDER);

  gfx->setTextColor(COLOR_TEXT_MUTED);
  gfx->setTextSize(1);
  gfx->setCursor(532, 362);
  gfx->print("QUICK SCENE PRESETS & MASTER CONTROLS");

  // Master Scene Buttons (2 cols x 2 rows)
  drawButton(530, 378, 224, 44, "FOUNTAINS ON", false, COLOR_FOUNTAIN_ON, 1);
  drawButton(766, 378, 230, 44, "FIRE PIT SCENE", false, COLOR_FIRE_ON, 1);
  drawButton(530, 428, 224, 44, "FULL PARADISE", false, COLOR_ACCENT, 1);
  drawButton(766, 428, 230, 44, "ALL RELAYS OFF", false, COLOR_RED, 1);

  // MAX98357A Audio & Volume Control Section (y: 480 to 574)
  gfx->fillRoundRect(530, 480, 466, 94, 6, COLOR_CARD_BG);
  gfx->drawRoundRect(530, 480, 466, 94, 6, COLOR_CARD_BORDER);

  // Audio Status Header
  gfx->setTextColor(COLOR_TEXT);
  gfx->setTextSize(1);
  gfx->setCursor(542, 490);
  if (audioMuted) {
    gfx->print("AUDIO: MUTED (WATER SPLASH & SFX OFF)");
  } else {
    gfx->print("AUDIO: MAX98357A WATER SOUND & SFX ACTIVE");
  }

  // Volume Bar Track
  int barX = 542;
  int barY = 506;
  int barW = 442;
  int barH = 10;
  gfx->fillRoundRect(barX, barY, barW, barH, 4, COLOR_BAR_BG);
  int fillW = (audioMuted || audioVolume == 0) ? 0 : (audioVolume * barW) / 30;
  if (fillW > 0) {
    gfx->fillRoundRect(barX, barY, fillW, barH, 4, COLOR_ACCENT);
  }

  // Audio Buttons: [VOL -], [VOL +], [MUTE TOGGLE]
  drawButton(542, 524, 136, 40, "VOL -", false, COLOR_CARD_BG, 1);
  drawButton(690, 524, 136, 40, "VOL +", false, COLOR_CARD_BG, 1);
  drawButton(838, 524, 146, 40, audioMuted ? "UNMUTE" : "MUTE", audioMuted, COLOR_RED, 1);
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
    bool isOn = getRelayState(i);
    if (isOn) {
      int col = i % 2;
      int row = i / 2;
      int rx = 28 + col * 236;
      int ry = 112 + row * 152;
      int rw = 224;
      drawMicroVisualizer(i, true, rx + 14, ry + 36, rw - 28, 36, animTick);
    }
  }

  // 2. Update Choreography Wave Visualizer in Lightshow Panel
  if (showActive) {
    drawChoreographyVisualizer(530, 184, 466, 50, animTick);
  }
  #endif
}

// ==========================================
// 12. GT911 CAPACITIVE TOUCH SCREEN DRIVER (1024x600)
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
    int rx = 28 + col * 236;
    int ry = 112 + row * 152;
    int rw = 224;
    int rh = 138;

    if (x >= rx && x <= (rx + rw) && y >= ry && y <= (ry + rh)) {
      bool cur = getRelayState(i);
      handleCommand(String("F") + (i + 1) + (cur ? "_OFF" : "_ON"));
      return;
    }
  }

  // 2. Lightshow Patterns Check (4 buttons, 2 cols x 2 rows)
  for (int p = 0; p < 4; p++) {
    int col = p % 2;
    int row = p / 2;
    int px = 530 + col * 236;
    int py = 104 + row * 38;
    int pw = 224;
    int ph = 32;

    if (x >= px && x <= (px + pw) && y >= py && y <= (py + ph)) {
      handleCommand(String("PLAY_SHOW:") + (p + 1));
      return;
    }
  }

  // 3. Show Start / Stop Button (530, 240, 224, 88)
  if (x >= 530 && x <= (530 + 224) && y >= 240 && y <= (240 + 88)) {
    if (showActive) handleCommand("STOP_SHOW");
    else handleCommand("PLAY_SHOW:1");
    return;
  }

  // Show Loop Toggle Button (766, 240, 230, 88)
  if (x >= 766 && x <= (766 + 230) && y >= 240 && y <= (240 + 88)) {
    handleCommand(String("SET_LOOP:") + (showLoop ? "0" : "1"));
    return;
  }

  // 4. Quick Scene Presets
  // Fountains ON: (530, 378, 224, 44)
  if (x >= 530 && x <= (530 + 224) && y >= 378 && y <= (378 + 44)) {
    handleCommand("SCENE_FOUNTAINS_ON");
    return;
  }
  // Fire Pit Scene: (766, 378, 230, 44)
  if (x >= 766 && x <= (766 + 230) && y >= 378 && y <= (378 + 44)) {
    handleCommand("SCENE_FIRE_ON");
    return;
  }
  // Full Paradise: (530, 428, 224, 44)
  if (x >= 530 && x <= (530 + 224) && y >= 428 && y <= (428 + 44)) {
    handleCommand("SCENE_ALL_ON");
    return;
  }
  // All Relays OFF: (766, 428, 230, 44)
  if (x >= 766 && x <= (766 + 230) && y >= 428 && y <= (428 + 44)) {
    handleCommand("SCENE_ALL_OFF");
    return;
  }

  // 5. MAX98357A Audio Controls (y: 524 to 564)
  if (y >= 524 && y <= 564) {
    // Vol -: (542, 524, 136, 40)
    if (x >= 542 && x <= (542 + 136)) {
      if (audioVolume > 0) handleCommand(String("SET_AUDIO_VOL:") + (audioVolume - 2));
      return;
    }
    // Vol +: (690, 524, 136, 40)
    if (x >= 690 && x <= (690 + 136)) {
      if (audioVolume < 30) handleCommand(String("SET_AUDIO_VOL:") + (audioVolume + 2));
      return;
    }
    // Mute / Unmute: (838, 524, 146, 40)
    if (x >= 838 && x <= (838 + 146)) {
      handleCommand("AUDIO_MUTE_TOGGLE");
      return;
    }
  }
  #endif
}
#endif

// ==========================================
// 13. SETUP & MAIN LOOP
// ==========================================
void setup() {
  Serial.begin(115200);
  delay(500);
  Serial.println("\n--- Starting Grandview Waterfall Waveshare 7B (1024x600) + MCP23017 + MAX98357A ---");

  // Initialize I2C Bus & MCP23017 16-Bit I/O Expander
  #if ENABLE_MCP23017
  initMCP23017();
  #endif

  // Initialize MAX98357A I2S Audio Synthesizer
  #if ENABLE_I2S_AUDIO
  initI2SAudio();
  #endif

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
  pAdvertising->setMinPreferred(0x06);
  pAdvertising->setMinPreferred(0x12);
  BLEDevice::startAdvertising();
  Serial.println("BLE Nordic UART Service Started. Advertising as 'GrandviewWaterfall'");

  #if ENABLE_DISPLAY
  initDisplayAndTouch();
  #endif

  #if ENABLE_I2S_AUDIO
  playUiSound(SOUND_CHIME); // Boot startup chime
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

  // Update ongoing water lightshow choreography patterns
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
