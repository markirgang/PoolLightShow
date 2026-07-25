# Grandview Waterfall - Pool Fountain & Fire Controller

A smart pool controller project consisting of an ESP32 microcontroller firmware and an Android client app. The app connects to the ESP32 controller over Bluetooth Classic to control fire pits, fountain, and gushers.

## Features

- **Bluetooth Classic Connection**: Fast pairing and status synchronisation.
- **Normally-ON Relay Control**: Controls 6 relays (Fire Pit, Fire Pit Spillway, Fire Pit Light, Fountain, South Gusher, North Gusher), starting default ON immediately after bootup.
- **Pulsed-OFF Lightshow Patterns**: Dynamic pattern show modes for fountain and gushers that pulse normally-ON relays OFF to create rhythmic water effects.
- **DF Music SD Card Player**: Standalone and pattern-integrated audio playback, with support for specific song selection, continuous loop-all tracks mode, transport controls, and volume adjustment.
