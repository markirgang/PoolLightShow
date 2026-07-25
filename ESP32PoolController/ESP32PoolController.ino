/*
 * ESP32 Pool Fountain & Fire Controller
 * 
 * Controls 6 relays over Bluetooth:
 * 1. Fire Pit (Pin 18)
 * 2. Fire Pit Spillway (Pin 23)
 * 3. Fire Pit Light (Pin 25)
 * 4. Fountain (Pin 19)
 * 5. South Gusher (Pin 21)
 * 6. North Gusher (Pin 22)
 * 
 * Relays are configured as NORMALLY-ON at bootup (HIGH = Relay On / Energized).
 * Fountain and gusher patterns pulse relays OFF to create rhythmic water cuts.
 * Bluetooth Device Name: "GrandviewWaterfall"
 */

#include "BluetoothSerial.h"
#include <Preferences.h>

// Check if Bluetooth is enabled
#if !defined(CONFIG_BT_ENABLED) || !defined(CONFIG_BLUEDROID_ENABLED)
#error Bluetooth is not enabled! Please run `make menuconfig` to enable it
#endif

BluetoothSerial SerialBT;
Preferences preferences;

// GPIO Pin Definitions (6 Control Relays)
// 0: Fire Pit (Pin 18)
// 1: Fire Pit Spillway (Pin 23)
// 2: Fire Pit Light (Pin 25)
// 3: Fountain (Pin 19)
// 4: South Gusher (Pin 21)
// 5: North Gusher (Pin 22)
const int FOUNTAIN_PINS[6] = {18, 23, 25, 19, 21, 22};

// Active High Relay Logic Definitions
const int RELAY_ON = HIGH;
const int RELAY_OFF = LOW;

// State Variables (Default ON for all relays)
bool originalFountainStates[6] = {true, true, true, true, true, true};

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
  
  // Initialize Control Pins (Normally ON immediately after bootup)
  for (int i = 0; i < 6; i++) {
    pinMode(FOUNTAIN_PINS[i], OUTPUT);
    digitalWrite(FOUNTAIN_PINS[i], RELAY_ON);
  }
  
  // Initialize DFPlayer: Set Volume to default (15)
  sendDFPlayerCommand(0x06, 0, dfplayerVolume);
  
  // Initialize Bluetooth Classic
  SerialBT.begin("GrandviewWaterfall");
  Serial.println("Bluetooth started. Device name is 'GrandviewWaterfall'");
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
  
  // Auto-stop after 180 seconds (3 minutes) to prevent infinite running (except if showLoop is enabled)
  if (!showLoop && (now - showStartTime >= 180000)) {
    stopLightshow();
    return;
  }
  
  // Define fountain and gusher patterns (Fountain: index 3, South Gusher: index 4, North Gusher: index 5)
  // Patterns pulse normally-ON relays OFF to create visual effects, returning to default ON state
  if (activeShow == 1) { 
    // Pattern 1: Alternating Gushers (Energetic)
    unsigned long interval = 500; // 500ms steps
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      bool leftOff = (showStep % 2 == 0);
      digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF); // Fountain turned off during gusher pattern
      digitalWrite(FOUNTAIN_PINS[4], leftOff ? RELAY_OFF : RELAY_ON); // South Gusher pulsed off
      digitalWrite(FOUNTAIN_PINS[5], !leftOff ? RELAY_OFF : RELAY_ON); // North Gusher pulsed off
    }
  } 
  else if (activeShow == 2) {
    // Pattern 2: Fountain Wave (Ambient)
    unsigned long interval = 1200; // Slow 1.2s steps
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int step = showStep % 4;
      if (step == 0) {
        // Fountain pulsed OFF, Gushers default ON
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else if (step == 1) {
        // South Gusher pulsed OFF, others default ON
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else if (step == 2) {
        // North Gusher pulsed OFF, others default ON
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      } else {
        // All pulsed OFF
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      }
    }
  }
  else if (activeShow == 3) {
    // Pattern 3: Syncopated Pulse (Vibrant)
    unsigned long interval = 600; // Mid 600ms steps
    if (now - lastStepTime >= interval) {
      lastStepTime = now;
      showStep++;
      
      int step = showStep % 6;
      if (step == 0) {
        // Fountain pulsed OFF, Gushers default ON
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else if (step == 1) {
        // Fountain default ON, Gushers pulsed OFF
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      } else if (step == 2 || step == 4) {
        // All default ON (resting state)
        digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
      } else {
        // All pulsed OFF
        digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
        digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
      }
    }
  }
  else if (activeShow == 4) {
    // Loop All Patterns: Cycle through pattern 1, 2, and 3 every 30 seconds
    unsigned long elapsed = (now - showStartTime) / 30000;
    int patternGroup = elapsed % 3;
    
    if (patternGroup == 0) {
      // Pattern 2 (Fountain Wave)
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
      // Pattern 3 (Syncopated Pulse)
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
      // Pattern 1 (Alternating Gushers)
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

void stopLightshow() {
  showActive = false;
  activeShow = 0;
  isMusicPlaying = false;
  sendDFPlayerCommand(0x16, 0, 0); // Send stop command to DFPlayer
  
  // Restore individual fountain & gusher relay states (indices 3, 4, 5)
  for (int i = 3; i < 6; i++) {
    digitalWrite(FOUNTAIN_PINS[i], originalFountainStates[i] ? RELAY_ON : RELAY_OFF);
  }
  
  Serial.println("Fountain & Gusher pattern stopped. Restored fountain states.");
  sendStatus();
}

void handleCommand(String cmd) {
  Serial.print("Received command: ");
  Serial.println(cmd);
  
  // Parse Relay commands
  if (cmd == "F1_ON") {
    digitalWrite(FOUNTAIN_PINS[0], RELAY_ON);
    Serial.println("Fire Pit -> ON");
    SerialBT.println("F1_STATE:1");
  } else if (cmd == "F1_OFF") {
    digitalWrite(FOUNTAIN_PINS[0], RELAY_OFF);
    Serial.println("Fire Pit -> OFF");
    SerialBT.println("F1_STATE:0");
  } 
  else if (cmd == "F2_ON") {
    digitalWrite(FOUNTAIN_PINS[1], RELAY_ON);
    Serial.println("Fire Pit Spillway -> ON");
    SerialBT.println("F2_STATE:1");
  } else if (cmd == "F2_OFF") {
    digitalWrite(FOUNTAIN_PINS[1], RELAY_OFF);
    Serial.println("Fire Pit Spillway -> OFF");
    SerialBT.println("F2_STATE:0");
  }
  else if (cmd == "F3_ON") {
    digitalWrite(FOUNTAIN_PINS[2], RELAY_ON);
    Serial.println("Fire Pit Light -> ON");
    SerialBT.println("F3_STATE:1");
  } else if (cmd == "F3_OFF") {
    digitalWrite(FOUNTAIN_PINS[2], RELAY_OFF);
    Serial.println("Fire Pit Light -> OFF");
    SerialBT.println("F3_STATE:0");
  }
  else if (cmd == "F4_ON") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[3], RELAY_ON);
    Serial.println("Fountain -> ON");
    SerialBT.println("F4_STATE:1");
  } else if (cmd == "F4_OFF") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[3], RELAY_OFF);
    Serial.println("Fountain -> OFF");
    SerialBT.println("F4_STATE:0");
  } 
  else if (cmd == "F5_ON") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[4], RELAY_ON);
    Serial.println("South Gusher -> ON");
    SerialBT.println("F5_STATE:1");
  } else if (cmd == "F5_OFF") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[4], RELAY_OFF);
    Serial.println("F5_STATE:0");
  } 
  else if (cmd == "F6_ON") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[5], RELAY_ON);
    Serial.println("North Gusher -> ON");
    SerialBT.println("F6_STATE:1");
  } else if (cmd == "F6_OFF") {
    if (showActive) stopLightshow();
    digitalWrite(FOUNTAIN_PINS[5], RELAY_OFF);
    Serial.println("North Gusher -> OFF");
    SerialBT.println("F6_STATE:0");
  }
  
  // Parse Musical Lightshow commands
  else if (cmd.startsWith("PLAY_SHOW:")) {
    int songIndex = cmd.substring(10).toInt();
    if (songIndex >= 1 && songIndex <= 4) {
      // If a show is already active, stop it first
      if (showActive) {
        sendDFPlayerCommand(0x16, 0, 0);
        delay(100);
      }
      
      // Store original fountain states so we can restore them when the pattern stops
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
      
      // Start track on DFPlayer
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

  // Parse Direct DFPlayer Music SD Card Player commands
  else if (cmd.startsWith("MUSIC_PLAY:")) {
    int track = cmd.substring(11).toInt();
    if (track >= 1) {
      activeMusicTrack = track;
      isMusicPlaying = true;
      musicLoopAll = false;
      sendDFPlayerCommand(0x12, 0, track); // Play track by index
      Serial.print("DFPlayer Playing Track: ");
      Serial.println(track);
      sendStatus();
    }
  }
  else if (cmd == "MUSIC_PLAY_ALL_LOOP") {
    isMusicPlaying = true;
    musicLoopAll = true;
    activeMusicTrack = 0; // 0 indicates Loop All Songs
    sendDFPlayerCommand(0x11, 0, 1); // Loop all playback
    Serial.println("DFPlayer Looping All Songs");
    sendStatus();
  }
  else if (cmd == "MUSIC_PAUSE") {
    isMusicPlaying = false;
    sendDFPlayerCommand(0x0E, 0, 0); // Pause
    Serial.println("DFPlayer Paused");
    sendStatus();
  }
  else if (cmd == "MUSIC_RESUME") {
    isMusicPlaying = true;
    sendDFPlayerCommand(0x0D, 0, 0); // Resume
    Serial.println("DFPlayer Resumed");
    sendStatus();
  }
  else if (cmd == "MUSIC_STOP") {
    isMusicPlaying = false;
    sendDFPlayerCommand(0x16, 0, 0); // Stop
    Serial.println("DFPlayer Stopped");
    sendStatus();
  }
  else if (cmd == "MUSIC_NEXT") {
    isMusicPlaying = true;
    sendDFPlayerCommand(0x01, 0, 0); // Next Track
    if (activeMusicTrack > 0) activeMusicTrack++;
    Serial.println("DFPlayer Next Track");
    sendStatus();
  }
  else if (cmd == "MUSIC_PREV") {
    isMusicPlaying = true;
    sendDFPlayerCommand(0x02, 0, 0); // Prev Track
    if (activeMusicTrack > 1) activeMusicTrack--;
    Serial.println("DFPlayer Previous Track");
    sendStatus();
  }
  
  // Query status command
  else if (cmd == "QUERY_STATUS") {
    sendStatus();
  }
}

void sendStatus() {
  // Sends current state of all controls to app
  String status = "STATUS:";
  // Controls f1,f2,f3,f4,f5,f6
  status += String(digitalRead(FOUNTAIN_PINS[0]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[1]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[2]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[3]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[4]) == RELAY_ON ? "1" : "0") + ",";
  status += String(digitalRead(FOUNTAIN_PINS[5]) == RELAY_ON ? "1" : "0") + ",";
  // Pattern states
  status += String(showActive ? "1" : "0") + ",";
  status += String(activeShow) + ",";
  status += String(dfplayerVolume) + ",";
  status += String(showLoop ? "1" : "0") + ",";
  // Music Player Standalone states
  status += String(isMusicPlaying ? "1" : "0") + ",";
  status += String(activeMusicTrack) + ",";
  status += String(musicLoopAll ? "1" : "0");
  
  SerialBT.println(status);
  Serial.print("Sent status: ");
  Serial.println(status);
}
