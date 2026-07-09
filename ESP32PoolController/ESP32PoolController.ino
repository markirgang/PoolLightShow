/*
 * ESP32 Pool Light & Fountain Controller
 * 
 * Controls 4 fountain relays and 1 pool light relay over Bluetooth.
 * Relays are configured as ACTIVE-HIGH (HIGH = Relay On / Energized).
 * Controls Pentair-compatible lights using power-toggling pulsing.
 * 
 * Bluetooth Device Name: "Grandview Waterfall"
 */

#include "BluetoothSerial.h"
#include <Preferences.h>

// Check if Bluetooth is enabled
#if !defined(CONFIG_BT_ENABLED) || !defined(CONFIG_BLUEDROID_ENABLED)
#error Bluetooth is not enabled! Please run `make menuconfig` to enable it
#endif

BluetoothSerial SerialBT;
Preferences preferences;

// GPIO Pin Definitions
const int FOUNTAIN_PINS[4] = {18, 19, 21, 22};
const int LIGHT_PINS[4] = {23, 25, 26, 27}; // Light Waterfall Top, Light Waterfall Low, Light Gusher Left, Light Gusher Right

// Active High Relay Logic Definitions
const int RELAY_ON = HIGH;
const int RELAY_OFF = LOW;

// Pentair Pulsing Timing (in milliseconds)
const int PULSE_OFF_TIME = 350; // Delay for power off during pulse
const int PULSE_ON_TIME = 350;  // Delay for power on during pulse
const int BOOT_DELAY = 2000;    // Delay to let light stabilize after powering on

// Non-Volatile Storage keys
const char* PREF_NAMESPACE = "pool_ctrl";
const char* KEY_LIGHT_STATE = "light_state";   // bool: true = ON, false = OFF
const char* KEY_LIGHT_MODE = "light_mode";     // int: 1 to 14
const char* KEY_LIGHT_STATE_PREFIX = "l_state_"; // l_state_0 to l_state_3

// State Variables
bool lightPowerOn = false;
bool lightStates[4] = {false, false, false, false};
int currentLightMode = 1; // Default to Mode 1 (SAm)

// Musical Lightshow State Variables
bool showActive = false;
int activeShow = 0;
unsigned long showStartTime = 0;
unsigned long lastStepTime = 0;
int showStep = 0;
int dfplayerVolume = 15; // default 0-30

// Pentair Mode Names (for Serial Debugging)
const char* MODE_NAMES[15] = {
  "None",
  "SAm Mode (Color Cycle)",     // 1
  "Party Mode (Rapid Cycle)",   // 2
  "Romance Mode (Slow Cycle)",  // 3
  "Caribbean Mode",             // 4
  "American Mode",              // 5
  "California Sunset Mode",     // 6
  "Royal Mode",                 // 7
  "Blue (Fixed)",               // 8
  "Green (Fixed)",              // 9
  "Red (Fixed)",                // 10
  "White (Fixed)",              // 11
  "Magenta (Fixed)",            // 12
  "Hold (Save Color)",          // 13
  "Recall (Restore Color)"      // 14
};

// Send command packet to DFPlayer Mini via Serial2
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
  Serial2.write(packet, 10);
  
  Serial.print("DFPlayer Command Sent: Cmd=0x");
  Serial.print(cmd, HEX);
  Serial.print(" Para1=0x");
  Serial.print(para1, HEX);
  Serial.print(" Para2=0x");
  Serial.println(para2, HEX);
}

void setup() {
  Serial.begin(115200);
  
  // Initialize DFPlayer Serial2: 9600 bps, Rx = pin 16, Tx = pin 17
  Serial2.begin(9600, SERIAL_8N1, 16, 17);
  
  // Initialize Fountain Pins
  for (int i = 0; i < 4; i++) {
    pinMode(FOUNTAIN_PINS[i], OUTPUT);
    digitalWrite(FOUNTAIN_PINS[i], RELAY_OFF);
  }
  
  // Initialize Light Pins
  for (int i = 0; i < 4; i++) {
    pinMode(LIGHT_PINS[i], OUTPUT);
    digitalWrite(LIGHT_PINS[i], RELAY_OFF);
  }
  
  // Initialize Preferences (NVS)
  preferences.begin(PREF_NAMESPACE, false);
  lightPowerOn = preferences.getBool(KEY_LIGHT_STATE, false);
  currentLightMode = preferences.getInt(KEY_LIGHT_MODE, 1);
  
  // Load individual light states
  for (int i = 0; i < 4; i++) {
    String key = String(KEY_LIGHT_STATE_PREFIX) + String(i);
    lightStates[i] = preferences.getBool(key.c_str(), false);
  }
  
  // Ensure light mode is bounded
  if (currentLightMode < 1 || currentLightMode > 14) {
    currentLightMode = 1;
  }
  
  // Restore Light Relay States
  for (int i = 0; i < 4; i++) {
    if (lightStates[i]) {
      digitalWrite(LIGHT_PINS[i], RELAY_ON);
      Serial.print("Restored Light ");
      Serial.print(i + 1);
      Serial.println(": ON");
    } else {
      digitalWrite(LIGHT_PINS[i], RELAY_OFF);
      Serial.print("Restored Light ");
      Serial.print(i + 1);
      Serial.println(": OFF");
    }
  }
  Serial.print("Last Saved Light Mode: ");
  Serial.println(MODE_NAMES[currentLightMode]);
  
  // Initialize DFPlayer: Set Volume to default (15)
  sendDFPlayerCommand(0x06, 0, dfplayerVolume);
  
  // Initialize Bluetooth Classic
  SerialBT.begin("Grandview Waterfall");
  Serial.println("Bluetooth started. Device name is 'Grandview Waterfall'");
}

void loop() {
  if (SerialBT.available()) {
    String command = SerialBT.readStringUntil('\n');
    command.trim();
    if (command.length() > 0) {
      handleCommand(command);
    }
  }
  
  // Local Serial commands for debugging
  if (Serial.available()) {
    String command = Serial.readStringUntil('\n');
    command.trim();
    if (command.length() > 0) {
      handleCommand(command);
    }
  }

  // Update musical lightshow if active
  updateLightshow();
  
  delay(10);
}

void updateLightshow() {
  if (!showActive) return;

  unsigned long now = millis();
  
  // Auto-stop after 180 seconds (3 minutes) to prevent infinite running
  if (now - showStartTime >= 180000) {
    stopLightshow();
    return;
  }
  
  // Define patterns for each song
  if (activeShow == 1) { 
    // Song 1: "Electric Beat" (Fast / energetic chase and strobe)
    unsigned long interval = 200; // Fast 200ms steps
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int pattern = showStep % 8;
      if (pattern < 4) {
        // Chase pattern
        for (int i = 0; i < 4; i++) {
          digitalWrite(LIGHT_PINS[i], (i == pattern) ? RELAY_ON : RELAY_OFF);
        }
      } else if (pattern == 4 || pattern == 6) {
        // Alternating pairs
        digitalWrite(LIGHT_PINS[0], RELAY_ON);
        digitalWrite(LIGHT_PINS[1], RELAY_OFF);
        digitalWrite(LIGHT_PINS[2], RELAY_ON);
        digitalWrite(LIGHT_PINS[3], RELAY_OFF);
      } else if (pattern == 5 || pattern == 7) {
        digitalWrite(LIGHT_PINS[0], RELAY_OFF);
        digitalWrite(LIGHT_PINS[1], RELAY_ON);
        digitalWrite(LIGHT_PINS[2], RELAY_OFF);
        digitalWrite(LIGHT_PINS[3], RELAY_ON);
      }
    }
  } 
  else if (activeShow == 2) {
    // Song 2: "Tranquil Oasis" (Slow / breathing wave)
    unsigned long interval = 1200; // Slow 1.2s steps
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int pattern = showStep % 4;
      if (pattern == 0) {
        // Waterfalls on, Gushers off
        digitalWrite(LIGHT_PINS[0], RELAY_ON);
        digitalWrite(LIGHT_PINS[1], RELAY_ON);
        digitalWrite(LIGHT_PINS[2], RELAY_OFF);
        digitalWrite(LIGHT_PINS[3], RELAY_OFF);
      } else if (pattern == 1) {
        // All on
        digitalWrite(LIGHT_PINS[0], RELAY_ON);
        digitalWrite(LIGHT_PINS[1], RELAY_ON);
        digitalWrite(LIGHT_PINS[2], RELAY_ON);
        digitalWrite(LIGHT_PINS[3], RELAY_ON);
      } else if (pattern == 2) {
        // Waterfalls off, Gushers on
        digitalWrite(LIGHT_PINS[0], RELAY_OFF);
        digitalWrite(LIGHT_PINS[1], RELAY_OFF);
        digitalWrite(LIGHT_PINS[2], RELAY_ON);
        digitalWrite(LIGHT_PINS[3], RELAY_ON);
      } else {
        // All off (ambient breathing pause)
        digitalWrite(LIGHT_PINS[0], RELAY_OFF);
        digitalWrite(LIGHT_PINS[1], RELAY_OFF);
        digitalWrite(LIGHT_PINS[2], RELAY_OFF);
        digitalWrite(LIGHT_PINS[3], RELAY_OFF);
      }
    }
  }
  else if (activeShow == 3) {
    // Song 3: "Sunset Rhapsody" (Mid-tempo / rhythmic bounce)
    unsigned long interval = 450; // Mid 450ms steps
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int pattern = showStep % 6;
      if (pattern == 0 || pattern == 3) {
        // Light Waterfall Top & Light Gusher Left
        digitalWrite(LIGHT_PINS[0], RELAY_ON);
        digitalWrite(LIGHT_PINS[1], RELAY_OFF);
        digitalWrite(LIGHT_PINS[2], RELAY_ON);
        digitalWrite(LIGHT_PINS[3], RELAY_OFF);
      } else if (pattern == 1 || pattern == 4) {
        // Light Waterfall Low & Light Gusher Right
        digitalWrite(LIGHT_PINS[0], RELAY_OFF);
        digitalWrite(LIGHT_PINS[1], RELAY_ON);
        digitalWrite(LIGHT_PINS[2], RELAY_OFF);
        digitalWrite(LIGHT_PINS[3], RELAY_ON);
      } else {
        // Inside vs Outside
        digitalWrite(LIGHT_PINS[0], RELAY_OFF);
        digitalWrite(LIGHT_PINS[1], RELAY_ON);
        digitalWrite(LIGHT_PINS[2], RELAY_ON);
        digitalWrite(LIGHT_PINS[3], RELAY_OFF);
      }
    }
  }
}

void stopLightshow() {
  showActive = false;
  activeShow = 0;
  sendDFPlayerCommand(0x16, 0, 0); // Send stop command to DFPlayer
  
  // Restore individual light relay states
  for (int i = 0; i < 4; i++) {
    digitalWrite(LIGHT_PINS[i], lightStates[i] ? RELAY_ON : RELAY_OFF);
  }
  
  Serial.println("Musical Lightshow stopped. Restored light states.");
  sendStatus();
}

void handleCommand(String cmd) {
  Serial.print("Received command: ");
  Serial.println(cmd);
  
  // Parse Fountain commands
  if (cmd == "F1_ON") {
    digitalWrite(FOUNTAIN_PINS[0], RELAY_ON);
    Serial.println("Waterfall -> ON");
    SerialBT.println("F1_STATE:1");
  } else if (cmd == "F1_OFF") {
    digitalWrite(FOUNTAIN_PINS[0], RELAY_OFF);
    Serial.println("Waterfall -> OFF");
    SerialBT.println("F1_STATE:0");
  } 
  else if (cmd == "F2_ON") {
    digitalWrite(FOUNTAIN_PINS[1], RELAY_ON);
    Serial.println("Fountain -> ON");
    SerialBT.println("F2_STATE:1");
  } else if (cmd == "F2_OFF") {
    digitalWrite(FOUNTAIN_PINS[1], RELAY_OFF);
    Serial.println("Fountain -> OFF");
    SerialBT.println("F2_STATE:0");
  } 
  else if (cmd == "F3_ON") {
    digitalWrite(FOUNTAIN_PINS[2], RELAY_ON);
    Serial.println("Gusher Left -> ON");
    SerialBT.println("F3_STATE:1");
  } else if (cmd == "F3_OFF") {
    digitalWrite(FOUNTAIN_PINS[2], RELAY_OFF);
    Serial.println("Gusher Left -> OFF");
    SerialBT.println("F3_STATE:0");
  } 
  else if (cmd == "F4_ON") {
    digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
    Serial.println("Gusher Right -> ON");
    SerialBT.println("F4_STATE:1");
  } else if (cmd == "F4_OFF") {
    digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
    Serial.println("Gusher Right -> OFF");
    SerialBT.println("F4_STATE:0");
  } 
  
  // Parse Individual Light Relay commands
  else if (cmd == "L1_ON") {
    setIndividualLight(0, true);
  } else if (cmd == "L1_OFF") {
    setIndividualLight(0, false);
  }
  else if (cmd == "L2_ON") {
    setIndividualLight(1, true);
  } else if (cmd == "L2_OFF") {
    setIndividualLight(1, false);
  }
  else if (cmd == "L3_ON") {
    setIndividualLight(2, true);
  } else if (cmd == "L3_OFF") {
    setIndividualLight(2, false);
  }
  else if (cmd == "L4_ON") {
    setIndividualLight(3, true);
  } else if (cmd == "L4_OFF") {
    setIndividualLight(3, false);
  }
  
  // Parse Master Light commands
  else if (cmd == "L_ON") {
    setLightPower(true);
    sendStatus();
  } else if (cmd == "L_OFF") {
    setLightPower(false);
    sendStatus();
  } 
  else if (cmd.startsWith("L_MODE_")) {
    int targetMode = cmd.substring(7).toInt();
    if (targetMode >= 1 && targetMode <= 14) {
      setLightMode(targetMode);
      sendStatus();
    } else {
      Serial.println("Error: Invalid Light Mode");
    }
  } 
  else if (cmd == "L_SYNC") {
    syncLights();
    sendStatus();
  }
  
  // Parse Musical Lightshow commands
  else if (cmd.startsWith("PLAY_SHOW:")) {
    int songIndex = cmd.substring(10).toInt();
    if (songIndex >= 1 && songIndex <= 3) {
      // If a show is already active, stop it first
      if (showActive) {
        sendDFPlayerCommand(0x16, 0, 0);
        delay(100);
      }
      
      showActive = true;
      activeShow = songIndex;
      showStartTime = millis();
      lastStepTime = 0;
      showStep = 0;
      
      // Start track on DFPlayer
      sendDFPlayerCommand(0x12, 0, songIndex);
      
      Serial.print("Started Musical Lightshow for song: ");
      Serial.println(songIndex);
      sendStatus();
    }
  }
  else if (cmd == "STOP_SHOW") {
    stopLightshow();
  }
  else if (cmd.startsWith("SET_VOLUME:")) {
    int vol = cmd.substring(11).toInt();
    if (vol >= 0 && vol <= 30) {
      dfplayerVolume = vol;
      sendDFPlayerCommand(0x06, 0, dfplayerVolume);
      sendStatus();
    }
  }
  
  // Query status command (for app initialization)
  else if (cmd == "QUERY_STATUS") {
    sendStatus();
  }
}

void setIndividualLight(int index, bool turnOn) {
  if (index < 0 || index >= 4) return;
  
  lightStates[index] = turnOn;
  digitalWrite(LIGHT_PINS[index], turnOn ? RELAY_ON : RELAY_OFF);
  
  // Save state
  String key = String(KEY_LIGHT_STATE_PREFIX) + String(index);
  preferences.putBool(key.c_str(), turnOn);
  
  // If we turned ON a light, set lightPowerOn to true
  if (turnOn) {
    lightPowerOn = true;
    preferences.putBool(KEY_LIGHT_STATE, true);
  } else {
    // If all lights are off, set lightPowerOn to false
    bool anyOn = false;
    for (int i = 0; i < 4; i++) {
      if (lightStates[i]) anyOn = true;
    }
    if (!anyOn) {
      lightPowerOn = false;
      preferences.putBool(KEY_LIGHT_STATE, false);
    }
  }
  
  Serial.print("Light ");
  Serial.print(index + 1);
  Serial.println(turnOn ? " -> ON" : " -> OFF");
  
  // Send state feedback to BT
  SerialBT.print("L");
  SerialBT.print(index + 1);
  SerialBT.print("_STATE:");
  SerialBT.println(turnOn ? "1" : "0");
}

void setLightPower(bool turnOn) {
  lightPowerOn = turnOn;
  for (int i = 0; i < 4; i++) {
    lightStates[i] = turnOn;
    digitalWrite(LIGHT_PINS[i], turnOn ? RELAY_ON : RELAY_OFF);
    String key = String(KEY_LIGHT_STATE_PREFIX) + String(i);
    preferences.putBool(key.c_str(), turnOn);
  }
  preferences.putBool(KEY_LIGHT_STATE, lightPowerOn);
  Serial.print("Master Lights Powered -> ");
  Serial.println(turnOn ? "ON" : "OFF");
}

void pulseRelay(int count) {
  if (count <= 0) return;
  
  Serial.print("Pulsing light relays ");
  Serial.print(count);
  Serial.println(" times...");
  
  // Check if any light was off. If so, power them all on first and wait
  bool allOn = true;
  for (int i = 0; i < 4; i++) {
    if (!lightStates[i]) allOn = false;
  }
  if (!allOn) {
    setLightPower(true);
    delay(BOOT_DELAY);
  }
  
  for (int i = 0; i < count; i++) {
    Serial.print("Pulse ");
    Serial.print(i + 1);
    Serial.println("...");
    
    // Interrupt power to all 4 relays
    for (int j = 0; j < 4; j++) {
      digitalWrite(LIGHT_PINS[j], RELAY_OFF);
    }
    delay(PULSE_OFF_TIME);
    
    // Re-apply power to all 4 relays
    for (int j = 0; j < 4; j++) {
      digitalWrite(LIGHT_PINS[j], RELAY_ON);
    }
    delay(PULSE_ON_TIME);
  }
  
  Serial.println("Pulsing completed.");
}

void setLightMode(int targetMode) {
  Serial.print("Changing light show from: ");
  Serial.print(MODE_NAMES[currentLightMode]);
  Serial.print(" -> To: ");
  Serial.println(MODE_NAMES[targetMode]);
  
  // Calculate shortest pulse path in 14-mode wrap-around protocol
  int pulsesNeeded = 0;
  if (targetMode >= currentLightMode) {
    pulsesNeeded = targetMode - currentLightMode;
  } else {
    // If wrapping around: e.g. from 5 to 2: 14 - (5 - 2) = 11 pulses
    pulsesNeeded = 14 - (currentLightMode - targetMode);
  }
  
  if (pulsesNeeded > 0) {
    pulseRelay(pulsesNeeded);
  } else {
    Serial.println("Already in target mode.");
    // If power was off but mode is the same, just power on all lights
    bool allOn = true;
    for (int i = 0; i < 4; i++) {
      if (!lightStates[i]) allOn = false;
    }
    if (!allOn) {
      setLightPower(true);
    }
  }
  
  currentLightMode = targetMode;
  preferences.putInt(KEY_LIGHT_MODE, currentLightMode);
  
  // Force all individual light states to true since we powered them on
  for (int i = 0; i < 4; i++) {
    lightStates[i] = true;
    String key = String(KEY_LIGHT_STATE_PREFIX) + String(i);
    preferences.putBool(key.c_str(), true);
  }
  lightPowerOn = true;
  preferences.putBool(KEY_LIGHT_STATE, lightPowerOn);
}

void syncLights() {
  Serial.println("Executing 14-pulse Synchronization sequence...");
  // 14 pulses resets Pentair compatible lights to Mode 1 (SAm Mode)
  pulseRelay(14);
  
  currentLightMode = 1;
  preferences.putInt(KEY_LIGHT_MODE, currentLightMode);
  
  for (int i = 0; i < 4; i++) {
    lightStates[i] = true;
    String key = String(KEY_LIGHT_STATE_PREFIX) + String(i);
    preferences.putBool(key.c_str(), true);
  }
  lightPowerOn = true;
  preferences.putBool(KEY_LIGHT_STATE, lightPowerOn);
  
  Serial.println("Lights synchronized to Mode 1 (SAm Mode).");
}

void sendStatus() {
  // Sends current state of all controls to app
  String status = "STATUS:";
  // Fountains f1,f2,f3,f4
  status += String(digitalRead(FOUNTAIN_PINS[0]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[1]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[2]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[3]) == RELAY_ON ? "1" : "0") + ",";
  // Lights l1,l2,l3,l4
  status += String(lightStates[0] ? "1" : "0") + ",";
  status += String(lightStates[1] ? "1" : "0") + ",";
  status += String(lightStates[2] ? "1" : "0") + ",";
  status += String(lightStates[3] ? "1" : "0") + ",";
  // Master light states
  status += String(lightPowerOn ? "1" : "0") + ",";
  status += String(currentLightMode) + ",";
  // Musical lightshow states
  status += String(showActive ? "1" : "0") + ",";
  status += String(activeShow) + ",";
  status += String(dfplayerVolume);
  
  SerialBT.println(status);
  Serial.print("Sent status: ");
  Serial.println(status);
}
