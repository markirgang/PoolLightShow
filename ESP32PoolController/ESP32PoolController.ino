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
const int LIGHT_PIN = 23;

// Active High Relay Logic Definitions
const int RELAY_ON = HIGH;
const int RELAY_OFF = LOW;

// Pentair Pulsing Timing (in milliseconds)
const int PULSE_OFF_TIME = 350; // Delay for power off during pulse
const int PULSE_ON_TIME = 350;  // Delay for power on during pulse
const int BOOT_DELAY = 2000;    // Delay to let light stabilize after powering on

// Non-Volatile Storage keys
const char* PREF_NAMESPACE = "pool_ctrl";
const char* KEY_LIGHT_STATE = "light_state"; // bool: true = ON, false = OFF
const char* KEY_LIGHT_MODE = "light_mode";   // int: 1 to 14

// State Variables
bool lightPowerOn = false;
int currentLightMode = 1; // Default to Mode 1 (SAm)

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

void setup() {
  Serial.begin(115200);
  
  // Initialize Fountain Pins
  for (int i = 0; i < 4; i++) {
    pinMode(FOUNTAIN_PINS[i], OUTPUT);
    digitalWrite(FOUNTAIN_PINS[i], RELAY_OFF);
  }
  
  // Initialize Light Pin
  pinMode(LIGHT_PIN, OUTPUT);
  digitalWrite(LIGHT_PIN, RELAY_OFF);
  
  // Initialize Preferences (NVS)
  preferences.begin(PREF_NAMESPACE, false);
  lightPowerOn = preferences.getBool(KEY_LIGHT_STATE, false);
  currentLightMode = preferences.getInt(KEY_LIGHT_MODE, 1);
  
  // Ensure light mode is bounded
  if (currentLightMode < 1 || currentLightMode > 14) {
    currentLightMode = 1;
  }
  
  // Restore Light Relay State
  if (lightPowerOn) {
    digitalWrite(LIGHT_PIN, RELAY_ON);
    Serial.println("Restored Light: ON");
  } else {
    digitalWrite(LIGHT_PIN, RELAY_OFF);
    Serial.println("Restored Light: OFF");
  }
  Serial.print("Last Saved Light Mode: ");
  Serial.println(MODE_NAMES[currentLightMode]);
  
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
  delay(10);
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
  
  // Parse Light commands
  else if (cmd == "L_ON") {
    setLightPower(true);
    SerialBT.println("L_STATE:1");
  } else if (cmd == "L_OFF") {
    setLightPower(false);
    SerialBT.println("L_STATE:0");
  } 
  else if (cmd.startsWith("L_MODE_")) {
    int targetMode = cmd.substring(7).toInt();
    if (targetMode >= 1 && targetMode <= 14) {
      setLightMode(targetMode);
      SerialBT.print("L_MODE_STATE:");
      SerialBT.println(targetMode);
    } else {
      Serial.println("Error: Invalid Light Mode");
    }
  } 
  else if (cmd == "L_SYNC") {
    syncLights();
    SerialBT.println("L_MODE_STATE:1"); // Synced state defaults to Mode 1 (SAm)
  }
  
  // Query status command (for app initialization)
  else if (cmd == "QUERY_STATUS") {
    sendStatus();
  }
}

void setLightPower(bool turnOn) {
  if (turnOn) {
    digitalWrite(LIGHT_PIN, RELAY_ON);
    lightPowerOn = true;
    Serial.println("Lights Powered -> ON");
  } else {
    digitalWrite(LIGHT_PIN, RELAY_OFF);
    lightPowerOn = false;
    Serial.println("Lights Powered -> OFF");
  }
  preferences.putBool(KEY_LIGHT_STATE, lightPowerOn);
}

void pulseRelay(int count) {
  if (count <= 0) return;
  
  Serial.print("Pulsing light relay ");
  Serial.print(count);
  Serial.println(" times...");
  
  // If lights were off, power them on first and wait to boot up
  if (!lightPowerOn) {
    setLightPower(true);
    delay(BOOT_DELAY);
  }
  
  for (int i = 0; i < count; i++) {
    Serial.print("Pulse ");
    Serial.print(i + 1);
    Serial.println("...");
    
    // Interrupt power
    digitalWrite(LIGHT_PIN, RELAY_OFF);
    delay(PULSE_OFF_TIME);
    
    // Re-apply power
    digitalWrite(LIGHT_PIN, RELAY_ON);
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
    if (!lightPowerOn) {
      setLightPower(true); // If power was off but mode is the same, just power on
    }
  }
  
  currentLightMode = targetMode;
  preferences.putInt(KEY_LIGHT_MODE, currentLightMode);
  if (!lightPowerOn) {
    lightPowerOn = true;
    preferences.putBool(KEY_LIGHT_STATE, lightPowerOn);
  }
}

void syncLights() {
  Serial.println("Executing 14-pulse Synchronization sequence...");
  // 14 pulses resets Pentair compatible lights to Mode 1 (SAm Mode)
  pulseRelay(14);
  
  currentLightMode = 1;
  preferences.putInt(KEY_LIGHT_MODE, currentLightMode);
  
  lightPowerOn = true;
  preferences.putBool(KEY_LIGHT_STATE, lightPowerOn);
  
  Serial.println("Lights synchronized to Mode 1 (SAm Mode).");
}

void sendStatus() {
  // Sends current state of all controls to app
  String status = "STATUS:";
  status += String(digitalRead(FOUNTAIN_PINS[0]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[1]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[2]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[3]) == RELAY_ON ? "1" : "0") + ",";
  status += String(lightPowerOn ? "1" : "0") + ",";
  status += String(currentLightMode);
  
  SerialBT.println(status);
  Serial.print("Sent status: ");
  Serial.println(status);
}
