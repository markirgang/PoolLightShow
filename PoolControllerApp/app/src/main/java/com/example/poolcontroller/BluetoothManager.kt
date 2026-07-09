package com.example.poolcontroller

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    object Connecting : ConnectionState()
    data class Connected(val deviceName: String, val deviceAddress: String) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

@SuppressLint("MissingPermission")
class BluetoothManager(private val context: Context) {
    private val TAG = "BluetoothManager"
    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
            manager?.adapter
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get BluetoothManager service: ${e.message}", e)
            null
        }
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<String> = _incomingMessages.asSharedFlow()

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private var isListening = false

    fun getPairedDevices(): List<BluetoothDevice> {
        val adapter = bluetoothAdapter ?: return emptyList()
        return try {
            if (adapter.isEnabled) {
                adapter.bondedDevices?.toList() ?: emptyList()
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception in getPairedDevices: ${e.message}", e)
            emptyList()
        }
    }

    fun isBluetoothEnabled(): Boolean {
        return try {
            bluetoothAdapter?.isEnabled == true
        } catch (e: Exception) {
            Log.e(TAG, "Exception in isBluetoothEnabled: ${e.message}", e)
            false
        }
    }

    suspend fun connect(device: BluetoothDevice) {
        if (_connectionState.value is ConnectionState.Connecting) {
            Log.d(TAG, "Already attempting to connect.")
            return
        }

        _connectionState.value = ConnectionState.Connecting
        
        val deviceAddress = device.address
        var initialDeviceName = "Unknown Device"
        try {
            initialDeviceName = device.name ?: "Unknown Device"
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException reading device name: ${e.message}")
        }
        Log.d(TAG, "Connecting to device: $initialDeviceName ($deviceAddress)")

        withContext(Dispatchers.IO) {
            try {
                // Close existing connection if any
                disconnect()

                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                try {
                    bluetoothAdapter?.cancelDiscovery() // Always cancel discovery before connecting
                } catch (e: SecurityException) {
                    Log.e(TAG, "SecurityException calling cancelDiscovery: ${e.message}")
                }

                socket?.connect()
                
                inputStream = socket?.inputStream
                outputStream = socket?.outputStream

                var deviceName = initialDeviceName
                try {
                    deviceName = device.name ?: initialDeviceName
                } catch (e: SecurityException) {
                    Log.e(TAG, "SecurityException reading device name post-connect: ${e.message}")
                }
                
                _connectionState.value = ConnectionState.Connected(deviceName, device.address)
                Log.d(TAG, "Connected successfully")

                startListening()
                
                // Query status upon successful connection
                send("QUERY_STATUS")
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException during connection: ${e.message}", e)
                _connectionState.value = ConnectionState.Error("Bluetooth permission required")
                disconnect()
            } catch (e: IOException) {
                Log.e(TAG, "Connection failed: ${e.message}", e)
                _connectionState.value = ConnectionState.Error("Connection failed: ${e.localizedMessage}")
                disconnect()
            }
        }
    }

    fun disconnect() {
        Log.d(TAG, "Disconnecting...")
        isListening = false
        try {
            inputStream?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing input stream: ${e.message}")
        }
        try {
            outputStream?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing output stream: ${e.message}")
        }
        try {
            socket?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing socket: ${e.message}")
        }
        
        inputStream = null
        outputStream = null
        socket = null
        
        if (_connectionState.value !is ConnectionState.Error) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    fun send(message: String) {
        val out = outputStream
        if (_connectionState.value !is ConnectionState.Connected || out == null) {
            Log.e(TAG, "Cannot send message. Not connected.")
            return
        }

        scope.launch {
            try {
                val bytes = (message + "\n").toByteArray(Charsets.UTF_8)
                out.write(bytes)
                out.flush()
                Log.d(TAG, "Sent message: $message")
            } catch (e: IOException) {
                Log.e(TAG, "Error sending message: ${e.message}", e)
                _connectionState.value = ConnectionState.Error("Failed to send command")
                disconnect()
            }
        }
    }

    private fun startListening() {
        if (isListening) return
        isListening = true
        scope.launch {
            val reader = inputStream?.bufferedReader(Charsets.UTF_8) ?: return@launch
            while (isListening) {
                try {
                    val line = reader.readLine() ?: break
                    Log.d(TAG, "Received message: $line")
                    _incomingMessages.emit(line)
                } catch (e: IOException) {
                    if (isListening) {
                        Log.e(TAG, "Error reading from input stream: ${e.message}")
                        _connectionState.value = ConnectionState.Error("Disconnected from device")
                        disconnect()
                    }
                    break
                }
            }
        }
    }
}
