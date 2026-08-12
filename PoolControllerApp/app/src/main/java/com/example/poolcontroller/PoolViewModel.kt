package com.example.poolcontroller

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PoolViewModel(context: Context) : ViewModel() {
    private val TAG = "PoolViewModel"
    val bluetoothManager = BluetoothManager(context.applicationContext)

    // Bluetooth & BLE States
    val connectionState = bluetoothManager.connectionState
    val discoveredBleDevices = bluetoothManager.discoveredBleDevices
    val isScanning = bluetoothManager.isScanning
    
    private val _pairedDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothDevice>> = _pairedDevices.asStateFlow()

    // Control States (Fire Pit, Fire Pit Spillway, Fire Pit Light, Fountain, South Gusher, North Gusher)
    private val _fountainStates = MutableStateFlow(booleanArrayOf(false, false, false, true, true, true))
    val fountainStates: StateFlow<BooleanArray> = _fountainStates.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(false)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    // Musical Lightshow States
    private val _showActive = MutableStateFlow(false)
    val showActive: StateFlow<Boolean> = _showActive.asStateFlow()

    private val _showSong = MutableStateFlow(1)
    val showSong: StateFlow<Int> = _showSong.asStateFlow()

    private val _showVolume = MutableStateFlow(15)
    val showVolume: StateFlow<Int> = _showVolume.asStateFlow()

    private val _showLoop = MutableStateFlow(true)
    val showLoop: StateFlow<Boolean> = _showLoop.asStateFlow()

    // Standalone Music Player States
    private val _isMusicPlaying = MutableStateFlow(false)
    val isMusicPlaying: StateFlow<Boolean> = _isMusicPlaying.asStateFlow()

    private val _musicTrack = MutableStateFlow(1)
    val musicTrack: StateFlow<Int> = _musicTrack.asStateFlow()

    private val _isLoopAllSongs = MutableStateFlow(false)
    val isLoopAllSongs: StateFlow<Boolean> = _isLoopAllSongs.asStateFlow()

    init {
        checkBluetoothStatus()
        loadPairedDevices()
        
        // Listen to incoming messages from the ESP32
        viewModelScope.launch {
            bluetoothManager.incomingMessages.collect { message ->
                parseIncomingMessage(message)
            }
        }
    }

    fun checkBluetoothStatus() {
        _isBluetoothEnabled.value = bluetoothManager.isBluetoothEnabled()
    }

    fun loadPairedDevices() {
        _pairedDevices.value = bluetoothManager.getPairedDevices()
    }

    fun startBleScan() {
        bluetoothManager.startBleScan()
    }

    fun stopBleScan() {
        bluetoothManager.stopBleScan()
    }

    fun connectToDevice(device: BluetoothDevice) {
        viewModelScope.launch {
            bluetoothManager.connect(device)
        }
    }

    fun disconnect() {
        bluetoothManager.disconnect()
    }

    fun toggleFountain(index: Int) {
        val currentStates = _fountainStates.value.clone()
        if (index in currentStates.indices) {
            val newState = !currentStates[index]
            val command = "F${index + 1}_${if (newState) "ON" else "OFF"}"
            
            // Optimistically update the UI state
            currentStates[index] = newState
            _fountainStates.value = currentStates
            
            // Send command to ESP32
            bluetoothManager.send(command)
        }
    }

    fun playShow(songIndex: Int) {
        _showActive.value = true
        _showSong.value = songIndex
        _isMusicPlaying.value = true
        _musicTrack.value = songIndex
        bluetoothManager.send("PLAY_SHOW:$songIndex")
    }

    fun stopShow() {
        _showActive.value = false
        _isMusicPlaying.value = false
        bluetoothManager.send("STOP_SHOW")
    }

    fun setVolume(volume: Int) {
        if (volume in 0..30) {
            _showVolume.value = volume
            bluetoothManager.send("SET_VOLUME:$volume")
        }
    }

    fun toggleShowLoop() {
        val newState = !_showLoop.value
        _showLoop.value = newState
        bluetoothManager.send("SET_LOOP:${if (newState) "1" else "0"}")
    }

    // DF Music Player Direct Controls
    fun playMusicTrack(track: Int) {
        _isMusicPlaying.value = true
        _musicTrack.value = track
        _isLoopAllSongs.value = false
        bluetoothManager.send("MUSIC_PLAY:$track")
    }

    fun loopAllSongs() {
        _isMusicPlaying.value = true
        _musicTrack.value = 0
        _isLoopAllSongs.value = true
        bluetoothManager.send("MUSIC_PLAY_ALL_LOOP")
    }

    fun pauseMusic() {
        _isMusicPlaying.value = false
        bluetoothManager.send("MUSIC_PAUSE")
    }

    fun resumeMusic() {
        _isMusicPlaying.value = true
        bluetoothManager.send("MUSIC_RESUME")
    }

    fun stopMusic() {
        _isMusicPlaying.value = false
        bluetoothManager.send("MUSIC_STOP")
    }

    fun nextMusicTrack() {
        _isMusicPlaying.value = true
        if (_musicTrack.value > 0) _musicTrack.value += 1
        bluetoothManager.send("MUSIC_NEXT")
    }

    fun prevMusicTrack() {
        _isMusicPlaying.value = true
        if (_musicTrack.value > 1) _musicTrack.value -= 1
        bluetoothManager.send("MUSIC_PREV")
    }

    fun refreshStatus() {
        bluetoothManager.send("QUERY_STATUS")
    }

    private fun parseIncomingMessage(msg: String) {
        try {
            Log.d(TAG, "Parsing message: $msg")
            when {
                msg.startsWith("STATUS:") -> {
                    // Format: STATUS:f1,f2,f3,f4,f5,f6,showActive,showSong,showVolume,showLoop,isMusicPlaying,musicTrack,isLoopAllSongs
                    val parts = msg.substring(7).split(",")
                    if (parts.size >= 10) {
                        val fStates = booleanArrayOf(
                            parts[0] == "1",
                            parts[1] == "1",
                            parts[2] == "1",
                            parts[3] == "1",
                            parts[4] == "1",
                            parts[5] == "1"
                        )
                        _fountainStates.value = fStates
                        _showActive.value = parts[6] == "1"
                        _showSong.value = parts[7].toIntOrNull() ?: 1
                        _showVolume.value = parts[8].toIntOrNull() ?: 15
                        _showLoop.value = parts[9] == "1"
                        
                        if (parts.size >= 13) {
                            _isMusicPlaying.value = parts[10] == "1"
                            _musicTrack.value = parts[11].toIntOrNull() ?: 1
                            _isLoopAllSongs.value = parts[12] == "1"
                        }
                    } else if (parts.size >= 6) {
                        val fStates = booleanArrayOf(
                            parts[0] == "1",
                            parts[1] == "1",
                            parts[2] == "1",
                            parts[3] == "1",
                            parts[4] == "1",
                            if (parts.size > 5) parts[5] == "1" else false
                        )
                        _fountainStates.value = fStates
                    } else if (parts.size >= 5) {
                        val fStates = booleanArrayOf(
                            parts[0] == "1",
                            parts[1] == "1",
                            parts[2] == "1",
                            parts[3] == "1",
                            if (parts.size > 4) parts[4] == "1" else false,
                            false
                        )
                        _fountainStates.value = fStates
                    }
                }
                msg.startsWith("F1_STATE:") -> {
                    updateFountainState(0, msg.substring(9) == "1")
                }
                msg.startsWith("F2_STATE:") -> {
                    updateFountainState(1, msg.substring(9) == "1")
                }
                msg.startsWith("F3_STATE:") -> {
                    updateFountainState(2, msg.substring(9) == "1")
                }
                msg.startsWith("F4_STATE:") -> {
                    updateFountainState(3, msg.substring(9) == "1")
                }
                msg.startsWith("F5_STATE:") -> {
                    updateFountainState(4, msg.substring(9) == "1")
                }
                msg.startsWith("F6_STATE:") -> {
                    updateFountainState(5, msg.substring(9) == "1")
                }
                msg.startsWith("SHOW_ACTIVE:") -> {
                    _showActive.value = msg.substring(12) == "1"
                }
                msg.startsWith("SHOW_SONG:") -> {
                    _showSong.value = msg.substring(10).toIntOrNull() ?: 1
                }
                msg.startsWith("SHOW_VOLUME:") -> {
                    _showVolume.value = msg.substring(12).toIntOrNull() ?: 15
                }
                msg.startsWith("SHOW_LOOP:") -> {
                    _showLoop.value = msg.substring(10) == "1"
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing message: ${e.message}", e)
        }
    }

    private fun updateFountainState(index: Int, state: Boolean) {
        val currentStates = _fountainStates.value.clone()
        if (index in currentStates.indices && currentStates[index] != state) {
            currentStates[index] = state
            _fountainStates.value = currentStates
        }
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothManager.disconnect()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PoolViewModel(context.applicationContext) as T
            }
        }
    }
}
