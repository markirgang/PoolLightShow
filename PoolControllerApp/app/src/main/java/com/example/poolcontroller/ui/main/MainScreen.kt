package com.example.poolcontroller.ui.main

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.example.poolcontroller.ConnectionState
import com.example.poolcontroller.PoolViewModel
import com.example.poolcontroller.theme.*

// Modes labels and corresponding visual indicator colors
val LIGHT_MODES = listOf(
    LightModeItem("SAm Mode (Color Cycle)", Color(0xFF00E5FF), isShow = true),
    LightModeItem("Party Mode (Rapid Cycle)", Color(0xFFD946EF), isShow = true),
    LightModeItem("Romance Mode (Slow Cycle)", Color(0xFFF43F5E), isShow = true),
    LightModeItem("Caribbean Mode (Blue/Green)", Color(0xFF0D9488), isShow = true),
    LightModeItem("American Mode (Red/White/Blue)", Color(0xFF3B82F6), isShow = true),
    LightModeItem("California Sunset Mode", Color(0xFFF97316), isShow = true),
    LightModeItem("Royal Mode (Deep Blue/Purple)", Color(0xFF6366F1), isShow = true),
    LightModeItem("Fixed Color: Blue", PentairBlue, isShow = false),
    LightModeItem("Fixed Color: Green", PentairGreen, isShow = false),
    LightModeItem("Fixed Color: Red", PentairRed, isShow = false),
    LightModeItem("Fixed Color: White", PentairWhite, isShow = false),
    LightModeItem("Fixed Color: Magenta", PentairMagenta, isShow = false),
    LightModeItem("Hold (Save Current Color)", Color(0xFF64748B), isShow = false),
    LightModeItem("Recall (Restore Saved Color)", Color(0xFF475569), isShow = false)
)

data class LightModeItem(val name: String, val color: Color, val isShow: Boolean)

@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PoolViewModel = viewModel(factory = PoolViewModel.provideFactory(LocalContext.current))
) {
    val context = LocalContext.current
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val fountainStates by viewModel.fountainStates.collectAsStateWithLifecycle()
    val lightPowerState by viewModel.lightPowerState.collectAsStateWithLifecycle()
    val lightMode by viewModel.lightMode.collectAsStateWithLifecycle()
    val isBtEnabled by viewModel.isBluetoothEnabled.collectAsStateWithLifecycle()

    var showDeviceDropdown by remember { mutableStateOf(false) }
    var showModeDropdown by remember { mutableStateOf(false) }

    // Bluetooth Permissions Setup
    val bluetoothPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsMap ->
        val allGranted = permissionsMap.values.all { it }
        if (allGranted) {
            viewModel.checkBluetoothStatus()
            viewModel.loadPairedDevices()
            Toast.makeText(context, "Permissions granted", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Bluetooth permissions are required to connect", Toast.LENGTH_LONG).show()
        }
    }

    // Check permissions helper
    fun hasPermissions(): Boolean {
        return bluetoothPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    // Auto-check permissions and status on launch
    LaunchedEffect(Unit) {
        if (hasPermissions()) {
            viewModel.checkBluetoothStatus()
            viewModel.loadPairedDevices()
        } else {
            permissionLauncher.launch(bluetoothPermissions)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PoolDarkBackground, Color(0xFF0F172A))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Grandview Waterfall",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = PoolPrimary
                    )
                    Text(
                        text = "Pool Light & Fountain Control",
                        fontSize = 14.sp,
                        color = TextMuted
                    )
                }

                if (connectionState is ConnectionState.Connected) {
                    IconButton(
                        onClick = { viewModel.refreshStatus() },
                        modifier = Modifier.background(PoolCardBackground, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Status",
                            tint = PoolPrimary
                        )
                    }
                }
            }

            // Connection Panel Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PoolCardBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Bluetooth Connection",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextWhite
                    )

                    // Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (connectionState) {
                                            is ConnectionState.Connected -> StatusGreen
                                            is ConnectionState.Connecting -> PoolPrimary
                                            else -> StatusRed
                                        }
                                    )
                            )
                            Text(
                                text = when (connectionState) {
                                    is ConnectionState.Connected -> "Connected to ${(connectionState as ConnectionState.Connected).deviceName}"
                                    is ConnectionState.Connecting -> "Connecting..."
                                    is ConnectionState.Disconnected -> "Disconnected"
                                    is ConnectionState.Error -> "Connection Error"
                                },
                                color = TextWhite,
                                fontSize = 14.sp
                            )
                        }

                        if (connectionState is ConnectionState.Connected) {
                            Button(
                                onClick = { viewModel.disconnect() },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Disconnect", fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }

                    // Connection controls when disconnected
                    if (connectionState !is ConnectionState.Connected) {
                        if (!isBtEnabled) {
                            Text(
                                text = "Please enable Bluetooth on your phone.",
                                color = StatusRed,
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Select Device Box
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0F172A))
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (hasPermissions()) {
                                            viewModel.loadPairedDevices()
                                            viewModel.checkBluetoothStatus()
                                            showDeviceDropdown = true
                                        } else {
                                            permissionLauncher.launch(bluetoothPermissions)
                                        }
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Select Controller Device",
                                        color = TextMuted,
                                        fontSize = 14.sp
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Dropdown",
                                        tint = TextMuted
                                    )
                                }

                                DropdownMenu(
                                    expanded = showDeviceDropdown,
                                    onDismissRequest = { showDeviceDropdown = false },
                                    modifier = Modifier.background(PoolCardBackground)
                                ) {
                                    if (pairedDevices.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("No paired devices found", color = TextMuted) },
                                            onClick = { showDeviceDropdown = false }
                                        )
                                    } else {
                                        pairedDevices.forEach { device ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(device.name ?: "Unknown Device", color = TextWhite)
                                                        Text(device.address, color = TextMuted, fontSize = 11.sp)
                                                    }
                                                },
                                                onClick = {
                                                    showDeviceDropdown = false
                                                    viewModel.connectToDevice(device)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (connectionState is ConnectionState.Error) {
                        Text(
                            text = (connectionState as ConnectionState.Error).message,
                            color = StatusRed,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Fountains Panel Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PoolCardBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Fountain Controls",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextWhite
                    )

                    // 2x2 Grid of Fountain controls
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FountainControlItem(
                                name = "Waterfall",
                                isON = fountainStates[0],
                                onClick = { viewModel.toggleFountain(0) },
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "Fountain",
                                isON = fountainStates[1],
                                onClick = { viewModel.toggleFountain(1) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FountainControlItem(
                                name = "Gusher Left",
                                isON = fountainStates[2],
                                onClick = { viewModel.toggleFountain(2) },
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "Gusher Right",
                                isON = fountainStates[3],
                                onClick = { viewModel.toggleFountain(3) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Lights Panel Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PoolCardBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Pentair Color Lights",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextWhite
                    )

                    // Light Power Switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0F172A))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Main Light Power", color = TextWhite, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (lightPowerState) "Power ON" else "Power OFF",
                                color = if (lightPowerState) PoolSecondary else TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = lightPowerState,
                            onCheckedChange = { viewModel.toggleLightPower() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PoolPrimary,
                                checkedTrackColor = PoolPrimary.copy(alpha = 0.5f)
                            )
                        )
                    }

                    // Light Show Selection Dropdown
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Light Show / Fixed Color",
                            color = TextMuted,
                            fontSize = 12.sp
                        )

                        // Mode Selector Button Box
                        val selectedModeItem = LIGHT_MODES.getOrNull(lightMode - 1)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                .clickable { showModeDropdown = true }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Visual color indicator dot
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(selectedModeItem?.color ?: PoolPrimary)
                                    )
                                    Text(
                                        text = selectedModeItem?.name ?: "SAm Mode",
                                        color = TextWhite,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Dropdown",
                                    tint = TextWhite
                                )
                            }

                            DropdownMenu(
                                expanded = showModeDropdown,
                                onDismissRequest = { showModeDropdown = false },
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .background(PoolCardBackground)
                            ) {
                                LIGHT_MODES.forEachIndexed { index, modeItem ->
                                    val modeNum = index + 1
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(modeItem.color)
                                            )
                                        },
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = modeItem.name,
                                                    color = if (lightMode == modeNum) PoolPrimary else TextWhite,
                                                    fontWeight = if (lightMode == modeNum) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (modeItem.isShow) {
                                                    Text(
                                                        text = "SHOW",
                                                        fontSize = 9.sp,
                                                        color = PoolAccent,
                                                        modifier = Modifier
                                                            .border(0.5.dp, PoolAccent, RoundedCornerShape(4.dp))
                                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            showModeDropdown = false
                                            viewModel.setLightMode(modeNum)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Resync and Note Info Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { viewModel.syncLights() },
                            colors = ButtonDefaults.buttonColors(containerColor = PoolCardBackground),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .border(1.dp, PoolAccent, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "Sync Color Lights",
                                color = PoolAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Info",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sync will cycle lights 14 times to reset alignment to SAm mode.",
                            color = TextMuted,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FountainControlItem(
    name: String,
    isON: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = PoolPrimary
    val activeGradient = Brush.verticalGradient(
        colors = listOf(PoolCardBackground, Color(0xFF0F2D4E))
    )
    val inactiveGradient = Brush.verticalGradient(
        colors = listOf(PoolCardBackground, Color(0xFF0C1322))
    )

    Box(
        modifier = modifier
            .height(90.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isON) activeGradient else inactiveGradient)
            .border(
                1.dp,
                if (isON) activeColor else Color(0xFF1E293B),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isON) TextWhite else TextMuted
                )
                
                // Status light dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isON) activeColor else Color(0xFF475569))
                        .shadow(if (isON) 6.dp else 0.dp, CircleShape)
                )
            }

            Text(
                text = if (isON) "RUNNING" else "STOPPED",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (isON) activeColor else TextMuted
            )
        }
    }
}
