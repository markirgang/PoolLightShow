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

    // Bluetooth States
    val connectionState = bluetoothManager.connectionState
    
    private val _pairedDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothDevice>> = _pairedDevices.asStateFlow()

    // Control States
    private val _fountainStates = MutableStateFlow(booleanArrayOf(false, false, false, false))
    val fountainStates: StateFlow<BooleanArray> = _fountainStates.asStateFlow()

    private val _lightPowerState = MutableStateFlow(false)
    val lightPowerState: StateFlow<Boolean> = _lightPowerState.asStateFlow()

    private val _lightMode = MutableStateFlow(1)
    val lightMode: StateFlow<Int> = _lightMode.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(false)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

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
        val newState = !currentStates[index]
        val command = "F${index + 1}_${if (newState) "ON" else "OFF"}"
        
        // Optimistically update the UI state
        currentStates[index] = newState
        _fountainStates.value = currentStates
        
        // Send command to ESP32
        bluetoothManager.send(command)
    }

    fun toggleLightPower() {
        val newState = !_lightPowerState.value
        val command = if (newState) "L_ON" else "L_OFF"
        
        // Optimistically update UI
        _lightPowerState.value = newState
        
        bluetoothManager.send(command)
    }

    fun setLightMode(mode: Int) {
        if (mode in 1..14) {
            val command = "L_MODE_$mode"
            
            // Optimistically update UI
            _lightMode.value = mode
            // Pentair pulsing also turns light on automatically if it was off
            _lightPowerState.value = true 
            
            bluetoothManager.send(command)
        }
    }

    fun syncLights() {
        // Optimistically set to Mode 1 (SAm) and turn power on
        _lightMode.value = 1
        _lightPowerState.value = true
        
        bluetoothManager.send("L_SYNC")
    }

    fun refreshStatus() {
        bluetoothManager.send("QUERY_STATUS")
    }

    private fun parseIncomingMessage(msg: String) {
        try {
            Log.d(TAG, "Parsing message: $msg")
            when {
                msg.startsWith("STATUS:") -> {
                    // Format: STATUS:f1,f2,f3,f4,lightPower,lightMode
                    val parts = msg.substring(7).split(",")
                    if (parts.size >= 6) {
                        val fStates = booleanArrayOf(
                            parts[0] == "1",
                            parts[1] == "1",
                            parts[2] == "1",
                            parts[3] == "1"
                        )
                        _fountainStates.value = fStates
                        _lightPowerState.value = parts[4] == "1"
                        _lightMode.value = parts[5].toIntOrNull() ?: 1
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
                msg.startsWith("L_STATE:") -> {
                    _lightPowerState.value = msg.substring(8) == "1"
                }
                msg.startsWith("L_MODE_STATE:") -> {
                    _lightMode.value = msg.substring(13).toIntOrNull() ?: 1
                    _lightPowerState.value = true // Changing mode forces light power ON
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing message: ${e.message}", e)
        }
    }

    private fun updateFountainState(index: Int, state: Boolean) {
        val currentStates = _fountainStates.value.clone()
        if (currentStates[index] != state) {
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
