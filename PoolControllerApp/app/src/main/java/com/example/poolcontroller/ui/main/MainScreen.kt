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
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PoolViewModel = viewModel(factory = PoolViewModel.provideFactory(LocalContext.current))
) {
    val context = LocalContext.current
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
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
                        text = "Pool Fountain & Fire Control",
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
                        
                        BouncingMusicVisualizer(isActive = isMusicPlaying)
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                .clickable { showMusicDropdown = true }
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.prevMusicTrack() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Prev", fontSize = 12.sp, color = TextWhite)
                        }

                        if (isMusicPlaying) {
                            Button(
                                onClick = { viewModel.pauseMusic() },
                                colors = ButtonDefaults.buttonColors(containerColor = PoolSecondary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.2f).height(44.dp)
                            ) {
                                Text("Pause", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    if (isLoopAllSongs || musicTrack == 0) {
                                        viewModel.loopAllSongs()
                                    } else {
                                        viewModel.playMusicTrack(musicTrack)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PoolPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.2f).height(44.dp)
                            ) {
                                Text("Play", fontSize = 12.sp, color = Color(0xFF0A0F1D), fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = { viewModel.stopMusic() },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Stop", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { viewModel.nextMusicTrack() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Next", fontSize = 12.sp, color = TextWhite)
                        }
                    }

                    // Loop All Songs Quick Action Button
                    Button(
                        onClick = { viewModel.loopAllSongs() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLoopAllSongs) PoolPrimary else Color(0xFF0F172A)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .border(1.dp, if (isLoopAllSongs) PoolPrimary else Color(0xFF1E293B), RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = if (isLoopAllSongs) "Looping All Songs Active" else "Loop All Songs Continuous",
                            fontSize = 13.sp,
                            color = if (isLoopAllSongs) Color(0xFF0A0F1D) else TextWhite,
                            fontWeight = FontWeight.SemiBold
                        )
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
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "Fire Pit Spillway",
                                isON = fountainStates.getOrElse(1) { false },
                                onClick = { viewModel.toggleFountain(1) },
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
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "Fountain",
                                isON = fountainStates.getOrElse(3) { false },
                                onClick = { viewModel.toggleFountain(3) },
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
                                modifier = Modifier.weight(1f)
                            )
                            FountainControlItem(
                                name = "North Gusher",
                                isON = fountainStates.getOrElse(5) { false },
                                onClick = { viewModel.toggleFountain(5) },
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                .clickable { showSongDropdown = true }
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
                            .clickable { viewModel.toggleShowLoop() }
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

                    // Play/Stop Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showActive) {
                            Button(
                                onClick = { viewModel.stopShow() },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .shadow(4.dp, RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = "Stop Pattern",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            Button(
                                onClick = { viewModel.playShow(showSong) },
                                colors = ButtonDefaults.buttonColors(containerColor = PoolPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .shadow(4.dp, RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = "Start Pattern",
                                    color = Color(0xFF0A0F1D),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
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

@Composable
fun BouncingMusicVisualizer(isActive: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(30.dp)
    ) {
        val barCount = 5
        val infiniteTransition = rememberInfiniteTransition(label = "Visualizer")
        
        for (i in 0 until barCount) {
            // Each bar has a different anim duration and delay to look organic
            val duration = 300 + (i * 120)
            val heightFraction by if (isActive) {
                infiniteTransition.animateFloat(
                    initialValue = 0.2f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(duration, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "bar_$i"
                )
            } else {
                remember { mutableStateOf(0.15f) }
            }
            
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(heightFraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(PoolPrimary, PoolAccent)
                        )
                    )
            )
        }
    }
}
