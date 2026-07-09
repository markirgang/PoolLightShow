# Grandview Waterfall - Pool & Fountain Controller

A smart pool controller project consisting of an ESP32 microcontroller firmware and an Android client app. The app connects to the ESP32 controller over Bluetooth Classic to control pool lights (using power-toggling pulsing) and multiple fountain relays.

## Project Structure

Here is the Git directory tree of the repository:

```
PoolLightShow/
├── .gitignore
├── README.md
├── ESP32PoolController/
│   └── ESP32PoolController.ino             # ESP32 Arduino firmware for relays & Bluetooth communication
└── PoolControllerApp/
    ├── .gitignore
    ├── build.gradle.kts
    ├── gradle.properties
    ├── gradlew
    ├── gradlew.bat
    ├── settings.gradle.kts
    ├── app/
    │   ├── .gitignore
    │   ├── build.gradle.kts
    │   └── src/
    │       ├── androidTest/                # UI tests for the main application
    │       ├── main/
    │       │   ├── AndroidManifest.xml
    │       │   ├── java/com/example/poolcontroller/
    │       │   │   ├── BluetoothManager.kt     # Bluetooth Classic socket communication helper
    │       │   │   ├── MainActivity.kt         # Launcher activity with Compose setContent
    │       │   │   ├── Navigation.kt           # Jetpack Compose navigation implementation
    │       │   │   ├── NavigationKeys.kt       # Navigation routes and keys
    │       │   │   ├── PoolViewModel.kt        # Shares and persists controller states
    │       │   │   ├── data/
    │       │   │   │   └── DataRepository.kt
    │       │   │   ├── theme/                  # Theme definition with custom color palettes
    │       │   │   │   ├── Color.kt
    │       │   │   │   ├── Theme.kt
    │       │   │   │   └── Type.kt
    │       │   │   └── ui/main/
    │       │   │       ├── MainScreen.kt       # Premium dashboard control UI (Compose)
    │       │   │       └── MainScreenViewModel.kt
    │       │   └── res/                        # Layout XML files, strings, drawables, assets
    │       └── test/                       # Local unit tests
    └── gradle/
        ├── libs.versions.toml
        └── wrapper/
            ├── gradle-wrapper.jar
            └── gradle-wrapper.properties
```

## Features

- **Bluetooth Classic Connection**: Fast pairing and status synchronisation.
- **Relay Controls**: Controls up to 4 fountain relays (Waterfall, Fountain, Gusher Left, Gusher Right) and 1 Pentair-compatible pool light relay.
- **Pentair light modes**: Pulse-based command transmission for cycling and setting colors on compatible pool lights.
