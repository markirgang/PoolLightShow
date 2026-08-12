package com.example.poolcontroller.ui.main

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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

// Fountain & Gusher Patterns
val FOUNTAIN_PATTERNS = listOf(
    "Alternating Gushers (Energetic)",
    "Fountain Wave (Ambient)",
    "Syncopated Pulse (Vibrant)",
    "Loop All Patterns"
)

// DF Music Player Track List
val DF_MUSIC_TRACKS = listOf(
    "Loop All Songs",
    "Track 1",
    "Track 2",
    "Track 3",
    "Track 4",
    "Track 5"
)

@Composable
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bounceScale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PoolViewModel = viewModel(factory = PoolViewModel.provideFactory(LocalContext.current))
) {
    val context = LocalContext.current
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val discoveredBleDevices by viewModel.discoveredBleDevices.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val fountainStates by viewModel.fountainStates.collectAsStateWithLifecycle()
    val isBtEnabled by viewModel.isBluetoothEnabled.collectAsStateWithLifecycle()
    val showActive by viewModel.showActive.collectAsStateWithLifecycle()
    val showSong by viewModel.showSong.collectAsStateWithLifecycle()
    val showVolume by viewModel.showVolume.collectAsStateWithLifecycle()
    val showLoop by viewModel.showLoop.collectAsStateWithLifecycle()

    val isMusicPlaying by viewModel.isMusicPlaying.collectAsStateWithLifecycle()
    val musicTrack by viewModel.musicTrack.collectAsStateWithLifecycle()
    val isLoopAllSongs by viewModel.isLoopAllSongs.collectAsStateWithLifecycle()

    var showDeviceDropdown by remember { mutableStateOf(false) }
    var showSongDropdown by remember { mutableStateOf(false) }
    var showMusicDropdown by remember { mutableStateOf(false) }

    // Bluetooth Permissions Setup
    val bluetoothPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsMap ->
        val allGranted = permissionsMap.values.all { it }
        if (allGranted) {
            viewModel.checkBluetoothStatus()
            viewModel.loadPairedDevices()
            viewModel.startBleScan()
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
            viewModel.startBleScan()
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
                        text = "Pool Fountain & Fire Control (ESP32-S3)",
                        fontSize = 14.sp,
                        color = TextMuted
                    )
                }

                if (connectionState is ConnectionState.Connected) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .shadow(6.dp, CircleShape, spotColor = PoolPrimary)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(PoolCardBackground, Color(0xFF1E293B))
                                )
                            )
                            .border(1.5.dp, Brush.linearGradient(listOf(PoolPrimary, PoolSecondary)), CircleShape)
                            .bounceClickable { viewModel.refreshStatus() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Status",
                            tint = PoolPrimary,
                            modifier = Modifier.size(22.dp)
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
                        text = "Bluetooth LE / Controller Connection",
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
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = StatusRed.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .height(36.dp)
                                    .bounceClickable { viewModel.disconnect() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(StatusRed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Power,
                                            contentDescription = "Disconnect",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text("Disconnect", fontSize = 12.sp, color = TextWhite, fontWeight = FontWeight.Bold)
                                }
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
                                    .height(52.dp)
                                    .shadow(4.dp, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                                        )
                                    )
                                    .border(1.5.dp, Brush.horizontalGradient(listOf(PoolPrimary.copy(alpha = 0.5f), Color(0xFF1E293B))), RoundedCornerShape(16.dp))
                                    .bounceClickable {
                                        if (hasPermissions()) {
                                            viewModel.loadPairedDevices()
                                            viewModel.checkBluetoothStatus()
                                            viewModel.startBleScan()
                                            showDeviceDropdown = true
                                        } else {
                                            permissionLauncher.launch(bluetoothPermissions)
                                        }
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(PoolPrimary.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Bluetooth,
                                                contentDescription = "Bluetooth",
                                                tint = PoolPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isScanning) "Scanning for ESP32..." else "Select Controller (BLE / Classic)",
                                            color = TextWhite,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Dropdown",
                                        tint = PoolPrimary
                                    )
                                }

                                DropdownMenu(
                                    expanded = showDeviceDropdown,
                                    onDismissRequest = { showDeviceDropdown = false },
                                    modifier = Modifier
                                        .width(320.dp)
                                        .background(PoolCardBackground)
                                ) {
                                    // Scan Trigger Header
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (isScanning) "Scanning BLE..." else "Tap to Scan BLE",
                                                    color = PoolPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = "Scan",
                                                    tint = PoolPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = { viewModel.startBleScan() }
                                    )

                                    HorizontalDivider(color = Color(0xFF334155))

                                    // 1. Discovered BLE Devices (GrandviewWaterfall ESP32-S3)
                                    if (discoveredBleDevices.isNotEmpty()) {
                                        discoveredBleDevices.forEach { device ->
                                            val name = device.name ?: "GrandviewWaterfall"
                                            val isTarget = name.contains("Grandview", ignoreCase = true) || name.contains("Waterfall", ignoreCase = true)
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = name,
                                                                color = if (isTarget) PoolPrimary else TextWhite,
                                                                fontWeight = if (isTarget) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                            Text(
                                                                text = "${device.address} (BLE)",
                                                                color = TextMuted,
                                                                fontSize = 11.sp
                                                            )
                                                        }
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = PoolPrimary.copy(alpha = 0.2f)
                                                        ) {
                                                            Text(
                                                                text = "BLE",
                                                                color = PoolPrimary,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    showDeviceDropdown = false
                                                    viewModel.connectToDevice(device)
                                                }
                                            )
                                        }
                                        HorizontalDivider(color = Color(0xFF334155))
                                    }

                                    // 2. Paired Devices
                                    if (pairedDevices.isEmpty() && discoveredBleDevices.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("No devices found. Ensure ESP32-S3 is powered on.", color = TextMuted, fontSize = 12.sp) },
                                            onClick = { showDeviceDropdown = false }
                                        )
                                    } else if (pairedDevices.isNotEmpty()) {
                                        pairedDevices.forEach { device ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(device.name ?: "Unknown Device", color = TextWhite)
                                                        Text("${device.address} (Paired)", color = TextMuted, fontSize = 11.sp)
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

            // Live Pool & Fire Interactive Arena Hero Card
            PoolLiveArena(
                fountainStates = fountainStates,
                showActive = showActive,
                activeShow = showSong,
                isMusicPlaying = isMusicPlaying
            )

            // DF Music SD Card Player Card (Prominently at the top)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DF Music SD Card Player",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextWhite
                            )
                            Text(
                                text = "Play specific songs or loop all tracks from SD card",
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BouncingMusicVisualizer(isActive = isMusicPlaying)
                            SpinningVinylRecord(isPlaying = isMusicPlaying)
                        }
                    }

                    // Music Selector Dropdown
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Select Track or Loop Mode",
                            color = TextMuted,
                            fontSize = 12.sp
                        )

                        val selectedMusicName = if (isLoopAllSongs || musicTrack == 0) {
                            "Loop All Songs"
                        } else {
                            "Track $musicTrack"
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                                    )
                                )
                                .border(1.5.dp, Brush.horizontalGradient(listOf(PoolSecondary.copy(alpha = 0.5f), Color(0xFF1E293B))), RoundedCornerShape(16.dp))
                                .bounceClickable { showMusicDropdown = true }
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
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(if (isMusicPlaying) StatusGreen else PoolSecondary)
                                    )
                                    Text(
                                        text = selectedMusicName,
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
                                expanded = showMusicDropdown,
                                onDismissRequest = { showMusicDropdown = false },
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .background(PoolCardBackground)
                            ) {
                                DF_MUSIC_TRACKS.forEachIndexed { index, trackName ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = trackName,
                                                color = if ((index == 0 && isLoopAllSongs) || (index > 0 && musicTrack == index && !isLoopAllSongs)) PoolPrimary else TextWhite,
                                                fontWeight = if ((index == 0 && isLoopAllSongs) || (index > 0 && musicTrack == index && !isLoopAllSongs)) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showMusicDropdown = false
                                            if (index == 0) {
                                                viewModel.loopAllSongs()
                                            } else {
                                                viewModel.playMusicTrack(index)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Transport Control Buttons (Prev, Play/Pause, Stop, Next)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Prev Button - Pill Shape
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .shadow(4.dp, RoundedCornerShape(24.dp))
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
                                )
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(24.dp))
                                .bounceClickable { viewModel.prevMusicTrack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.SkipPrev,
                                    contentDescription = "Previous Track",
                                    tint = PoolPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Prev", fontSize = 13.sp, color = TextWhite, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Play/Pause Floating Circle FAB Button
                        if (isMusicPlaying) {
                            Box(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(54.dp)
                                    .shadow(10.dp, CircleShape, spotColor = PoolSecondary)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(listOf(PoolSecondary, WaterTeal))
                                    )
                                    .border(2.dp, Brush.linearGradient(listOf(Color.White, PoolSecondary)), CircleShape)
                                    .bounceClickable { viewModel.pauseMusic() },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Pause,
                                        contentDescription = "Pause",
                                        tint = Color(0xFF0A0F1D),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause", fontSize = 14.sp, color = Color(0xFF0A0F1D), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(54.dp)
                                    .shadow(10.dp, CircleShape, spotColor = PoolPrimary)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(listOf(PoolPrimary, WaterCyan))
                                    )
                                    .border(2.dp, Brush.linearGradient(listOf(Color.White, PoolPrimary)), CircleShape)
                                    .bounceClickable {
                                        if (isLoopAllSongs || musicTrack == 0) {
                                            viewModel.loopAllSongs()
                                        } else {
                                            viewModel.playMusicTrack(musicTrack)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Play,
                                        contentDescription = "Play",
                                        tint = Color(0xFF0A0F1D),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play", fontSize = 14.sp, color = Color(0xFF0A0F1D), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }

                        // Stop Button - Squircle Shape
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = StatusRed)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(listOf(StatusRed, FireRed))
                                )
                                .bounceClickable { viewModel.stopMusic() },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Stop,
                                    contentDescription = "Stop Track",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Stop", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Next Button - Pill Shape
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .shadow(4.dp, RoundedCornerShape(24.dp))
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
                                )
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(24.dp))
                                .bounceClickable { viewModel.nextMusicTrack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text("Next", fontSize = 13.sp, color = TextWhite, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = AppIcons.SkipNext,
                                    contentDescription = "Next Track",
                                    tint = PoolPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Loop All Songs Quick Action Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .shadow(if (isLoopAllSongs) 8.dp else 2.dp, RoundedCornerShape(24.dp), spotColor = PoolPrimary)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (isLoopAllSongs) Brush.horizontalGradient(listOf(PoolPrimary, PoolSecondary))
                                else Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
                            )
                            .border(
                                1.5.dp,
                                if (isLoopAllSongs) Brush.horizontalGradient(listOf(Color.White, PoolPrimary))
                                else Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B))),
                                RoundedCornerShape(24.dp)
                            )
                            .bounceClickable { viewModel.loopAllSongs() },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isLoopAllSongs) Color(0xFF0A0F1D).copy(alpha = 0.2f)
                                        else PoolPrimary.copy(alpha = 0.15f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Repeat,
                                    contentDescription = "Loop All",
                                    tint = if (isLoopAllSongs) Color(0xFF0A0F1D) else PoolPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isLoopAllSongs) "Looping All Songs Active" else "Loop All Songs Continuous",
                                fontSize = 13.sp,
                                color = if (isLoopAllSongs) Color(0xFF0A0F1D) else TextWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Volume Slider
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("DFPlayer Volume", fontSize = 12.sp, color = TextMuted)
                            Text("$showVolume / 30", fontSize = 12.sp, color = PoolPrimary, fontWeight = FontWeight.Bold)
                        }

                        Slider(
                            value = showVolume.toFloat(),
                            onValueChange = { viewModel.setVolume(it.toInt()) },
                            valueRange = 0f..30f,
                            steps = 29,
                            colors = SliderDefaults.colors(
                                thumbColor = PoolPrimary,
                                activeTrackColor = PoolPrimary,
                                inactiveTrackColor = Color(0xFF1E293B)
                            )
                        )
                    }
                }
            }

            // Fountains & Fire Pits Controls Panel Card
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
                        text = "Fountain & Fire Controls",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextWhite
                    )

                    // 6 Control Buttons Layout
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Row 1: Fire Pit & Fire Pit Spillway
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FountainControlItem(
                                name = "Fire Pit",
                                isON = fountainStates.getOrElse(0) { false },
                                onClick = { viewModel.toggleFountain(0) },
                                index = 0,
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "Fire Pit Spillway",
                                isON = fountainStates.getOrElse(1) { false },
                                onClick = { viewModel.toggleFountain(1) },
                                index = 1,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Row 2: Fire Pit Light & Fountain
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FountainControlItem(
                                name = "Fire Pit Light",
                                isON = fountainStates.getOrElse(2) { false },
                                onClick = { viewModel.toggleFountain(2) },
                                index = 2,
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "Fountain",
                                isON = fountainStates.getOrElse(3) { false },
                                onClick = { viewModel.toggleFountain(3) },
                                index = 3,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Row 3: Gushers (South & North)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FountainControlItem(
                                name = "South Gusher",
                                isON = fountainStates.getOrElse(4) { false },
                                onClick = { viewModel.toggleFountain(4) },
                                index = 4,
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "North Gusher",
                                isON = fountainStates.getOrElse(5) { false },
                                onClick = { viewModel.toggleFountain(5) },
                                index = 5,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Fountain & Gusher Patterns Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Fountain & Gusher Patterns",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextWhite
                            )
                            Text(
                                text = "Select dynamic patterns for fountain & gushers",
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }
                        
                        // Animated visualizer
                        BouncingMusicVisualizer(isActive = showActive)
                    }

                    // Live Pattern Choreography Dynamic Visualizer
                    PatternChoreographyVisualizer(
                        showActive = showActive,
                        activeShow = showSong
                    )

                    // Pattern Selection Dropdown
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Select Pattern",
                            color = TextMuted,
                            fontSize = 12.sp
                        )

                        val selectedPatternName = FOUNTAIN_PATTERNS.getOrNull(showSong - 1) ?: "Choose a Pattern"
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                                    )
                                )
                                .border(1.5.dp, Brush.horizontalGradient(listOf(PoolAccent.copy(alpha = 0.5f), Color(0xFF1E293B))), RoundedCornerShape(16.dp))
                                .bounceClickable { showSongDropdown = true }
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
                                    // Glow dot indicating pattern active
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(if (showActive) PoolSecondary else PoolAccent)
                                    )
                                    Text(
                                        text = selectedPatternName,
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
                                expanded = showSongDropdown,
                                onDismissRequest = { showSongDropdown = false },
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .background(PoolCardBackground)
                            ) {
                                FOUNTAIN_PATTERNS.forEachIndexed { index, patternName ->
                                    val songNum = index + 1
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = patternName,
                                                color = if (showSong == songNum) PoolPrimary else TextWhite,
                                                fontWeight = if (showSong == songNum) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showSongDropdown = false
                                            viewModel.playShow(songNum)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Loop Option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0F172A))
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                            .bounceClickable { viewModel.toggleShowLoop() }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Loop Patterns",
                                color = TextWhite,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Repeat patterns continuously",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }

                        Switch(
                            checked = showLoop,
                            onCheckedChange = { viewModel.toggleShowLoop() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PoolPrimary,
                                checkedTrackColor = PoolPrimary.copy(alpha = 0.4f),
                                uncheckedThumbColor = Color(0xFF94A3B8),
                                uncheckedTrackColor = Color(0xFF334155)
                            )
                        )
                    }

                    // Play/Stop Pattern Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showActive) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .shadow(10.dp, RoundedCornerShape(26.dp), spotColor = StatusRed)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(StatusRed, FireRed))
                                    )
                                    .border(1.5.dp, Brush.horizontalGradient(listOf(Color.White, StatusRed)), RoundedCornerShape(26.dp))
                                    .bounceClickable { viewModel.stopShow() },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Stop,
                                        contentDescription = "Stop Pattern",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Stop Pattern",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .shadow(10.dp, RoundedCornerShape(26.dp), spotColor = PoolPrimary)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(PoolPrimary, PoolAccent))
                                    )
                                    .border(1.5.dp, Brush.horizontalGradient(listOf(Color.White, PoolPrimary)), RoundedCornerShape(26.dp))
                                    .bounceClickable { viewModel.playShow(showSong) },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Sparkles,
                                        contentDescription = "Start Pattern",
                                        tint = Color(0xFF0A0F1D),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Start Pattern",
                                        color = Color(0xFF0A0F1D),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ControlStyleQuad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun FountainControlItem(
    name: String,
    isON: Boolean,
    onClick: () -> Unit,
    index: Int,
    modifier: Modifier = Modifier
) {
    val (shape, primaryColor, accentColor, icon) = remember(index) {
        when (index) {
            0 -> ControlStyleQuad(
                RoundedCornerShape(topStart = 22.dp, bottomEnd = 22.dp, topEnd = 8.dp, bottomStart = 8.dp),
                FireOrange,
                FireAmber,
                AppIcons.Flame
            )
            1 -> ControlStyleQuad(
                RoundedCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 22.dp, bottomStart = 22.dp),
                FireAmber,
                WaterTeal,
                AppIcons.Spillway
            )
            2 -> ControlStyleQuad(
                RoundedCornerShape(topStart = 16.dp, bottomEnd = 16.dp, topEnd = 16.dp, bottomStart = 4.dp),
                LightGold,
                LightYellow,
                AppIcons.Lightbulb
            )
            3 -> ControlStyleQuad(
                RoundedCornerShape(topStart = 24.dp, topEnd = 10.dp, bottomEnd = 24.dp, bottomStart = 10.dp),
                WaterCyan,
                WaterBlue,
                AppIcons.WaterDrop
            )
            4 -> ControlStyleQuad(
                RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 24.dp, bottomStart = 24.dp),
                WaterCyan,
                WaterBlue,
                AppIcons.SouthGusher
            )
            else -> ControlStyleQuad(
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 12.dp, bottomStart = 12.dp),
                WaterCyan,
                WaterBlue,
                AppIcons.NorthGusher
            )
        }
    }

    val activeGradient = Brush.verticalGradient(
        colors = listOf(
            PoolCardBackground,
            primaryColor.copy(alpha = 0.35f)
        )
    )
    val inactiveGradient = Brush.verticalGradient(
        colors = listOf(PoolCardBackground, Color(0xFF0F172A))
    )

    Box(
        modifier = modifier
            .height(110.dp)
            .shadow(
                elevation = if (isON) 12.dp else 2.dp,
                shape = shape,
                ambientColor = if (isON) primaryColor else Color.Black,
                spotColor = if (isON) primaryColor else Color.Black
            )
            .clip(shape)
            .background(if (isON) activeGradient else inactiveGradient)
            .border(
                width = if (isON) 1.5.dp else 1.dp,
                brush = if (isON) Brush.horizontalGradient(listOf(primaryColor, accentColor)) else Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
                shape = shape
            )
            .bounceClickable(onClick = onClick)
            .padding(12.dp)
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
                // Icon Container Badge with Micro-Visualizer
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isON) primaryColor.copy(alpha = 0.22f) else Color(0xFF1E293B)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isON) {
                        MicroVisualizer(
                            index = index,
                            isON = true,
                            primaryColor = primaryColor,
                            accentColor = accentColor,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = name,
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // ON/OFF Pill Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isON) primaryColor.copy(alpha = 0.2f) else Color(0xFF1E293B),
                    modifier = Modifier.height(22.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isON) primaryColor else Color(0xFF64748B))
                        )
                        Text(
                            text = if (isON) "ON" else "OFF",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isON) primaryColor else TextMuted
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isON) TextWhite else TextMuted,
                    maxLines = 1
                )
                Text(
                    text = if (isON) "RUNNING" else "STOPPED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isON) primaryColor else TextMuted.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/**
 * Animated micro-visualizer canvas for individual relay control buttons
 */
@Composable
fun MicroVisualizer(
    index: Int,
    isON: Boolean,
    primaryColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (!isON) return
    val infiniteTransition = rememberInfiniteTransition(label = "MicroVis_$index")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (index == 0) 400 else 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MicroPhase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (index) {
            0 -> {
                // Fire Pit: Mini dancing flame tongues + rising spark
                val flameH = h * 0.75f * (0.8f + 0.2f * sin(phase * 2 * PI.toFloat()))
                val path = Path().apply {
                    moveTo(w * 0.2f, h)
                    cubicTo(w * 0.3f, h - flameH * 0.5f, w * 0.4f, h - flameH * 0.8f, w * 0.5f + sin(phase * 4 * PI.toFloat()) * 2f, h - flameH)
                    cubicTo(w * 0.6f, h - flameH * 0.8f, w * 0.7f, h - flameH * 0.5f, w * 0.8f, h)
                    close()
                }
                drawPath(path, FireOrange)
                val sparkY = h - (phase * h)
                drawCircle(Color(0xFFFFD54F), radius = 1.4.dp.toPx(), center = Offset(w * 0.5f, sparkY))
            }
            1 -> {
                // Spillway: Streaming cascading waterfall lines
                val streamY = (phase * h) % h
                drawLine(
                    color = WaterCyan,
                    start = Offset(w * 0.35f, streamY),
                    end = Offset(w * 0.35f, (streamY + 5.dp.toPx()).coerceAtMost(h)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = FireAmber,
                    start = Offset(w * 0.65f, (streamY + h * 0.5f) % h),
                    end = Offset(w * 0.65f, (((streamY + h * 0.5f) % h) + 5.dp.toPx()).coerceAtMost(h)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            2 -> {
                // Light: Pulsing radiant beacon ring
                val r = (w * 0.35f) * (0.6f + 0.4f * sin(phase * 2 * PI.toFloat()))
                drawCircle(
                    color = LightGold.copy(alpha = 0.5f),
                    radius = r,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.dp.toPx(),
                    center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            3 -> {
                // Main Fountain: Upward jet spray arc
                val sprayH = h * 0.8f
                drawLine(
                    color = WaterCyan,
                    start = Offset(w * 0.5f, h),
                    end = Offset(w * 0.5f, h - sprayH),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val dropY = h - sprayH + (phase * sprayH)
                drawCircle(Color.White, radius = 1.2.dp.toPx(), center = Offset(w * 0.25f, dropY))
                drawCircle(Color.White, radius = 1.2.dp.toPx(), center = Offset(w * 0.75f, dropY))
            }
            else -> {
                // Gushers: Bubbling geyser stream
                val barH = h * (0.5f + 0.4f * sin(phase * 2 * PI.toFloat()))
                drawRoundRect(
                    color = WaterCyan.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.35f, h - barH),
                    size = Size(w * 0.3f, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawCircle(Color.White, radius = 1.5.dp.toPx(), center = Offset(w * 0.5f, h - barH))
            }
        }
    }
}

/**
 * Animated Bouncing Equalizer Spectrum Visualizer (7-band dynamic audio wave)
 */
@Composable
fun BouncingMusicVisualizer(isActive: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(28.dp)
    ) {
        val barCount = 7
        val infiniteTransition = rememberInfiniteTransition(label = "MusicVisualizer")
        
        for (i in 0 until barCount) {
            val duration = 240 + (i * 80)
            val heightFraction by if (isActive) {
                infiniteTransition.animateFloat(
                    initialValue = 0.15f,
                    targetValue = 0.95f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(duration, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "bar_$i"
                )
            } else {
                remember { mutableStateOf(0.12f) }
            }
            
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight(heightFraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                if (i % 2 == 0) PoolSecondary else PoolPrimary,
                                if (i % 3 == 0) PoolAccent else WaterCyan
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Animated Spinning Vinyl Record Disc for Music Playback
 */
@Composable
fun SpinningVinylRecord(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "VinylSpin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "RecordAngle"
    )

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFF111827))
            .border(1.5.dp, if (isPlaying) PoolSecondary else Color(0xFF334155), CircleShape)
            .graphicsLayer {
                rotationZ = if (isPlaying) rotation else 0f
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            // Grooves
            drawCircle(
                color = Color(0xFF1F2937),
                radius = size.width * 0.42f,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF374151),
                radius = size.width * 0.28f,
                style = Stroke(width = 1.dp.toPx())
            )
            // Center label
            drawCircle(
                color = if (isPlaying) PoolPrimary else PoolAccent,
                radius = size.width * 0.16f
            )
            // Spindle hole
            drawCircle(
                color = Color.Black,
                radius = size.width * 0.05f
            )
        }
    }
}

/**
 * Real-Time Lightshow Pattern Choreography Visualizer
 */
@Composable
fun PatternChoreographyVisualizer(
    showActive: Boolean,
    activeShow: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ChoreographyTransition")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ChoreographyPhase"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, if (showActive) PoolAccent.copy(alpha = 0.6f) else Color(0xFF1E293B), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val elements = listOf(
                "South Gusher" to WaterTeal,
                "Center Fountain" to WaterCyan,
                "North Gusher" to WaterBlue
            )

            elements.forEachIndexed { i, (label, color) ->
                val heightScale = if (showActive) {
                    when (activeShow) {
                        1 -> if ((i == 0 && sin(phase) > 0) || (i == 2 && sin(phase) <= 0)) 1f else 0.25f
                        2 -> (sin(phase + i * 1.2).toFloat() * 0.4f + 0.6f)
                        3 -> if (sin(phase * 2) > 0) 1f else 0.2f
                        else -> (sin(phase + i * 0.8).toFloat() * 0.4f + 0.6f)
                    }
                } else 0.2f

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(24.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .fillMaxHeight(heightScale)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (showActive) Brush.verticalGradient(listOf(Color.White, color))
                                    else Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
                                )
                        )
                    }
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = if (showActive) FontWeight.Bold else FontWeight.Normal,
                        color = if (showActive) color else TextMuted
                    )
                }
            }
        }
    }
}

