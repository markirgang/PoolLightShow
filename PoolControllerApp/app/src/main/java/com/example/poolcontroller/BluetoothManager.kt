package com.example.poolcontroller

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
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
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    object Connecting : ConnectionState()
    data class Connected(val deviceName: String, val deviceAddress: String, val isBle: Boolean = true) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

@SuppressLint("MissingPermission")
class BluetoothManager(private val context: Context) {
    private val TAG = "BluetoothManager"

    // Nordic UART Service (NUS) UUIDs for BLE
    private val NUS_SERVICE_UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val NUS_RX_CHAR_UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    private val NUS_TX_CHAR_UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    // Classic Bluetooth SPP UUID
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

    private val _discoveredBleDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val discoveredBleDevices: StateFlow<List<BluetoothDevice>> = _discoveredBleDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Classic Socket Handles
    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    // BLE GATT Handles
    private var bluetoothGatt: BluetoothGatt? = null
    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var isBleConnected = false
    private val bleRxBuffer = StringBuilder()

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

    fun startBleScan() {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return
        val scanner = adapter.bluetoothLeScanner ?: return

        _discoveredBleDevices.value = emptyList()
        _isScanning.value = true

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(NUS_SERVICE_UUID))
                .build(),
            ScanFilter.Builder()
                .setDeviceName("GrandviewWaterfall")
                .build()
        )

        try {
            scanner.startScan(filters, settings, scanCallback)
            Log.d(TAG, "Started BLE Scan for GrandviewWaterfall...")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting BLE Scan with filters, trying open scan: ${e.message}")
            try {
                scanner.startScan(scanCallback)
            } catch (e2: Exception) {
                Log.e(TAG, "Error starting open scan: ${e2.message}")
                _isScanning.value = false
            }
        }
    }

    fun stopBleScan() {
        if (!_isScanning.value) return
        _isScanning.value = false
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
            Log.d(TAG, "Stopped BLE Scan.")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping BLE Scan: ${e.message}")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            result?.device?.let { device ->
                val current = _discoveredBleDevices.value.toMutableList()
                if (current.none { it.address == device.address }) {
                    current.add(device)
                    _discoveredBleDevices.value = current
                    Log.d(TAG, "Found BLE Device: ${device.name ?: "Unknown"} (${device.address})")
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE Scan Failed with error code: $errorCode")
            _isScanning.value = false
        }
    }

    suspend fun connect(device: BluetoothDevice) {
        if (_connectionState.value is ConnectionState.Connecting) {
            Log.d(TAG, "Already attempting to connect.")
            return
        }

        stopBleScan()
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
            // Disconnect any existing connection
            disconnect()

            val deviceType = try {
                device.type
            } catch (e: Exception) {
                BluetoothDevice.DEVICE_TYPE_UNKNOWN
            }

            // Prefer BLE connection for Dual Mode or LE devices (such as ESP32-S3)
            if (deviceType == BluetoothDevice.DEVICE_TYPE_LE || 
                deviceType == BluetoothDevice.DEVICE_TYPE_DUAL || 
                deviceType == BluetoothDevice.DEVICE_TYPE_UNKNOWN) {
                connectGatt(device, initialDeviceName)
            } else {
                connectClassic(device, initialDeviceName)
            }
        }
    }

    private fun connectGatt(device: BluetoothDevice, deviceName: String) {
        Log.d(TAG, "Connecting via BLE GATT to ${device.address}...")
        try {
            bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context, false, gattCallback)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed connectGatt: ${e.message}", e)
            _connectionState.value = ConnectionState.Error("BLE connection failed: ${e.message}")
        }
    }

    private fun connectClassic(device: BluetoothDevice, deviceName: String) {
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            bluetoothAdapter?.cancelDiscovery()
            socket?.connect()

            inputStream = socket?.inputStream
            outputStream = socket?.outputStream

            isBleConnected = false
            _connectionState.value = ConnectionState.Connected(deviceName, device.address, isBle = false)
            Log.d(TAG, "Classic Bluetooth connected successfully.")

            startListeningClassic()
            send("QUERY_STATUS")
        } catch (e: Exception) {
            Log.e(TAG, "Classic connection failed: ${e.message}", e)
            _connectionState.value = ConnectionState.Error("Classic Bluetooth connection failed: ${e.localizedMessage}")
            disconnect()
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            val device = gatt?.device
            val name = device?.name ?: "GrandviewWaterfall"
            val addr = device?.address ?: ""

            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d(TAG, "GATT connected. Requesting MTU & discovering services...")
                isBleConnected = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    gatt?.requestMtu(512)
                }
                gatt?.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.d(TAG, "GATT disconnected.")
                isBleConnected = false
                _connectionState.value = ConnectionState.Disconnected
                disconnect()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && gatt != null) {
                val service = gatt.getService(NUS_SERVICE_UUID)
                if (service != null) {
                    txCharacteristic = service.getCharacteristic(NUS_TX_CHAR_UUID)
                    rxCharacteristic = service.getCharacteristic(NUS_RX_CHAR_UUID)

                    if (txCharacteristic != null) {
                        gatt.setCharacteristicNotification(txCharacteristic, true)
                        val descriptor = txCharacteristic?.getDescriptor(CCCD_UUID)
                        if (descriptor != null) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                            } else {
                                @Suppress("DEPRECATION")
                                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(descriptor)
                            }
                        }
                    }

                    val name = gatt.device?.name ?: "GrandviewWaterfall"
                    _connectionState.value = ConnectionState.Connected(name, gatt.device.address, isBle = true)
                    Log.d(TAG, "NUS Service discovered & configured on BLE device.")

                    scope.launch {
                        send("QUERY_STATUS")
                    }
                } else {
                    Log.e(TAG, "Nordic UART Service not found on device!")
                    _connectionState.value = ConnectionState.Error("Incompatible device: NUS not supported")
                }
            } else {
                Log.e(TAG, "Service discovery failed with status: $status")
                _connectionState.value = ConnectionState.Error("Service discovery failed")
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt?, descriptor: BluetoothGattDescriptor?, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "CCCD descriptor written successfully. Ready for notifications.")
                scope.launch {
                    send("QUERY_STATUS")
                }
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            processIncomingBytes(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                val data = characteristic?.value
                if (data != null) {
                    processIncomingBytes(data)
                }
            }
        }
    }

    private fun processIncomingBytes(data: ByteArray) {
        val text = String(data, Charsets.UTF_8)
        synchronized(bleRxBuffer) {
            bleRxBuffer.append(text)
            var newlineIdx: Int
            while (bleRxBuffer.indexOf("\n").also { newlineIdx = it } >= 0) {
                val line = bleRxBuffer.substring(0, newlineIdx).trim()
                bleRxBuffer.delete(0, newlineIdx + 1)
                if (line.isNotEmpty()) {
                    Log.d(TAG, "BLE Received line: $line")
                    scope.launch {
                        _incomingMessages.emit(line)
                    }
                }
            }
        }
    }

    fun disconnect() {
        Log.d(TAG, "Disconnecting...")
        isListening = false
        stopBleScan()

        try {
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing GATT: ${e.message}")
        }
        bluetoothGatt = null
        txCharacteristic = null
        rxCharacteristic = null
        isBleConnected = false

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
        val state = _connectionState.value
        if (state !is ConnectionState.Connected) {
            Log.e(TAG, "Cannot send message. Not connected.")
            return
        }

        scope.launch {
            try {
                val payload = (message + "\n").toByteArray(Charsets.UTF_8)
                if (isBleConnected && bluetoothGatt != null && rxCharacteristic != null) {
                    val gatt = bluetoothGatt!!
                    val rx = rxCharacteristic!!
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeCharacteristic(rx, payload, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                    } else {
                        @Suppress("DEPRECATION")
                        rx.value = payload
                        @Suppress("DEPRECATION")
                        rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        @Suppress("DEPRECATION")
                        gatt.writeCharacteristic(rx)
                    }
                    Log.d(TAG, "Sent BLE command: $message")
                } else {
                    val out = outputStream
                    if (out != null) {
                        out.write(payload)
                        out.flush()
                        Log.d(TAG, "Sent Classic command: $message")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sending command '$message': ${e.message}", e)
                _connectionState.value = ConnectionState.Error("Failed to send command: ${e.message}")
                disconnect()
            }
        }
    }

    private fun startListeningClassic() {
        if (isListening) return
        isListening = true
        scope.launch {
            val reader = inputStream?.bufferedReader(Charsets.UTF_8) ?: return@launch
            while (isListening) {
                try {
                    val line = reader.readLine() ?: break
                    Log.d(TAG, "Classic Received message: $line")
                    _incomingMessages.emit(line)
                } catch (e: Exception) {
                    if (isListening) {
                        Log.e(TAG, "Error reading from Classic input stream: ${e.message}")
                        _connectionState.value = ConnectionState.Error("Disconnected from device")
                        disconnect()
                    }
                    break
                }
            }
        }
    }
}
