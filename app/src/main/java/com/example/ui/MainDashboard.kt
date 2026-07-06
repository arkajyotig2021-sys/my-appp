package com.example.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppSettings
import com.example.data.FpsSession
import com.example.service.FloatingFpsService
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(viewModel: FpsViewModel) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    val currentFps by viewModel.currentFps.collectAsStateWithLifecycle()
    val frameTimes by viewModel.frameTimesMs.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val sessions by viewModel.sessionsState.collectAsStateWithLifecycle()
    val isBenchmarking by viewModel.isBenchmarking.collectAsStateWithLifecycle()
    val benchmarkSecs by viewModel.benchmarkSeconds.collectAsStateWithLifecycle()
    val stressIntensity by viewModel.stressIntensity.collectAsStateWithLifecycle()

    var benchmarkNameInput by remember { mutableStateOf("") }
    var showBenchmarkSaveDialog by remember { mutableStateOf(false) }

    // Floating overlay activation logic
    var isOverlayActive by remember { mutableStateOf(false) }
    
    // Check overlay status on launch/resume and request permission if not granted
    LaunchedEffect(Unit) {
        val hasOverlayPermission = Settings.canDrawOverlays(context)
        isOverlayActive = isServiceRunning(context) && hasOverlayPermission
        if (!hasOverlayPermission) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
                Toast.makeText(context, "Please grant 'Draw over other apps' permission to allow the live FPS counter.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                // Fallback for devices that don't support Uri package mapping directly
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                context.startActivity(intent)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Authentic FPS Meter",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        if (isLandscape) {
            // LANDSCAPE LAYOUT: Side-by-side HUD display and customization panels
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Left Pane: HUD view simulation
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                        .padding(12.dp)
                ) {
                    HudSimulationPanel(
                        currentFps = currentFps,
                        settings = settings,
                        isLandscape = true,
                        stressIntensity = stressIntensity
                    )
                }

                // Right Pane: Control Panels
                LazyColumn(
                    modifier = Modifier
                        .weight(1.8f)
                        .fillMaxHeight()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        OverlayControlCard(
                            context = context,
                            settings = settings,
                            isOverlayActive = isOverlayActive,
                            onToggle = { enable ->
                                if (enable) {
                                    if (!Settings.canDrawOverlays(context)) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                        Toast.makeText(context, "Please allow 'Draw over other apps' first", Toast.LENGTH_LONG).show()
                                    } else {
                                        viewModel.toggleOverlay(true)
                                        isOverlayActive = true
                                        context.startService(Intent(context, FloatingFpsService::class.java))
                                    }
                                } else {
                                    viewModel.toggleOverlay(false)
                                    isOverlayActive = false
                                    context.stopService(Intent(context, FloatingFpsService::class.java))
                                }
                            }
                        )
                    }
                    item {
                        CustomizationCard(
                            settings = settings,
                            onColorChange = { viewModel.updateTextColor(it) },
                            onSizeChange = { viewModel.updateTextSize(it) },
                            onFormatChange = { viewModel.updateTextFormat(it) }
                        )
                    }
                    item {
                        StressTestCard(
                            intensity = stressIntensity,
                            onIntensityChange = { viewModel.setStressIntensity(it) }
                        )
                    }
                    item {
                        RealTimeStatsCard(
                            currentFps = currentFps,
                            frameTimes = frameTimes,
                            isBenchmarking = isBenchmarking,
                            benchmarkSecs = benchmarkSecs,
                            onStartBenchmark = { viewModel.startBenchmark() },
                            onStopBenchmark = { showBenchmarkSaveDialog = true }
                        )
                    }
                    item {
                        HistoricalSessionsCard(
                            sessions = sessions,
                            onDelete = { viewModel.deleteSession(it) },
                            onClearAll = { viewModel.clearAllSessions() }
                        )
                    }
                }
            }
        } else {
            // PORTRAIT LAYOUT: Stacked HUD display and scrollable customizations
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // 1. Interactive HUD Simulator Card
                item {
                    Text(
                        text = "Real-Time Simulator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    HudSimulationPanel(
                        currentFps = currentFps,
                        settings = settings,
                        isLandscape = false,
                        stressIntensity = stressIntensity
                    )
                }

                // 2. Floating Service Drawer Overlay trigger
                item {
                    OverlayControlCard(
                        context = context,
                        settings = settings,
                        isOverlayActive = isOverlayActive,
                        onToggle = { enable ->
                            if (enable) {
                                if (!Settings.canDrawOverlays(context)) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                    Toast.makeText(context, "Please allow 'Draw over other apps' first", Toast.LENGTH_LONG).show()
                                } else {
                                    viewModel.toggleOverlay(true)
                                    isOverlayActive = true
                                    context.startService(Intent(context, FloatingFpsService::class.java))
                                }
                            } else {
                                viewModel.toggleOverlay(false)
                                isOverlayActive = false
                                context.stopService(Intent(context, FloatingFpsService::class.java))
                            }
                        }
                    )
                }

                // 3. Customize Font Size and Color Card
                item {
                    CustomizationCard(
                        settings = settings,
                        onColorChange = { viewModel.updateTextColor(it) },
                        onSizeChange = { viewModel.updateTextSize(it) },
                        onFormatChange = { viewModel.updateTextFormat(it) }
                    )
                }

                // 4. Authenticity Stress Test Simulator
                item {
                    StressTestCard(
                        intensity = stressIntensity,
                        onIntensityChange = { viewModel.setStressIntensity(it) }
                    )
                }

                // 5. Authentic Real-Time Graph and Benchmarking Controls
                item {
                    RealTimeStatsCard(
                        currentFps = currentFps,
                        frameTimes = frameTimes,
                        isBenchmarking = isBenchmarking,
                        benchmarkSecs = benchmarkSecs,
                        onStartBenchmark = { viewModel.startBenchmark() },
                        onStopBenchmark = { showBenchmarkSaveDialog = true }
                    )
                }

                // 6. History of Saved Benchmarks
                item {
                    HistoricalSessionsCard(
                        sessions = sessions,
                        onDelete = { viewModel.deleteSession(it) },
                        onClearAll = { viewModel.clearAllSessions() }
                    )
                }
            }
        }

        // Benchmark Save Dialog
        if (showBenchmarkSaveDialog) {
            AlertDialog(
                onDismissRequest = { 
                    showBenchmarkSaveDialog = false
                    viewModel.cancelBenchmark()
                },
                title = { Text("Save Benchmark Session") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Give a unique name to this logging run:")
                        OutlinedTextField(
                            value = benchmarkNameInput,
                            onValueChange = { benchmarkNameInput = it },
                            placeholder = { Text("e.g. PubG Play, UI Scroll, idle") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("benchmark_name_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        modifier = Modifier.testTag("save_benchmark_confirm"),
                        onClick = {
                            viewModel.stopAndSaveBenchmark(benchmarkNameInput)
                            benchmarkNameInput = ""
                            showBenchmarkSaveDialog = false
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { 
                            showBenchmarkSaveDialog = false
                            viewModel.cancelBenchmark()
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun HudSimulationPanel(
    currentFps: Int,
    settings: AppSettings,
    isLandscape: Boolean,
    stressIntensity: Float
) {
    val simulatedWidth = if (isLandscape) 180.dp else 120.dp
    val nativeRefreshRate = getNativeRefreshRate(LocalContext.current)

    // Build particles list for stress test visualization
    val particles = remember { mutableStateListOf<Particle>() }
    
    // Manage particles based on stress intensity
    LaunchedEffect(stressIntensity) {
        val count = (stressIntensity * 150).toInt() + 5
        while (particles.size < count) {
            particles.add(
                Particle(
                    x = Random.nextFloat(),
                    y = Random.nextFloat(),
                    vx = (Random.nextFloat() - 0.5f) * 0.02f,
                    vy = (Random.nextFloat() - 0.5f) * 0.02f,
                    size = Random.nextFloat() * 10f + 5f,
                    color = Color(
                        red = Random.nextFloat() * 0.5f + 0.5f,
                        green = Random.nextFloat() * 0.2f,
                        blue = Random.nextFloat() * 0.8f + 0.2f,
                        alpha = 0.8f
                    )
                )
            )
        }
        while (particles.size > count && particles.isNotEmpty()) {
            particles.removeAt(particles.size - 1)
        }
    }

    // Trigger dummy math loops dynamically on the Compose thread to simulate an authentic FPS drop
    if (stressIntensity > 0.05f) {
        val loopCount = (stressIntensity * stressIntensity * 12000).toInt()
        SideEffect {
            var sum = 0.0
            for (i in 0..loopCount) {
                sum += sin(cos(Random.nextDouble()))
            }
        }
    }

    // Standard game loop representation
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis {
                // Frame update tick
                tick++
                // Update particles
                for (p in particles) {
                    p.x += p.vx
                    p.y += p.vy
                    if (p.x < 0 || p.x > 1) p.vx = -p.vx
                    if (p.y < 0 || p.y > 1) p.vy = -p.vy
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isLandscape) 200.dp else 240.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C0C12)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Simulated game background with custom canvas elements
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Background grid
                val gridSpace = 40.dp.toPx()
                for (x in 0..size.width.toInt() step gridSpace.toInt()) {
                    drawLine(
                        color = Color(0xFF1E1E2E),
                        start = Offset(x.toFloat(), 0f),
                        end = Offset(x.toFloat(), size.height),
                        strokeWidth = 1f
                    )
                }
                for (y in 0..size.height.toInt() step gridSpace.toInt()) {
                    drawLine(
                        color = Color(0xFF1E1E2E),
                        start = Offset(0f, y.toFloat()),
                        end = Offset(size.width, y.toFloat()),
                        strokeWidth = 1f
                    )
                }

                // Draw floating heavy load particles
                for (p in particles) {
                    drawCircle(
                        color = p.color,
                        radius = p.size,
                        center = Offset(p.x * size.width, p.y * size.height)
                    )
                }
            }

            // Central Game Graphic / Overlay
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (stressIntensity > 0.5f) "UNDER HEAVY STRESS" else "NATIVE 3D GAMEPLAY",
                    color = if (stressIntensity > 0.5f) Color.Red else Color.Cyan,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Vsync Rate: ${nativeRefreshRate.toInt()}Hz",
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // THE FPS OVERLAY: PLACED STRICTLY IN TOP LEFT CORNER (portrait or landscape representation)
            val colorParsed = remember(settings.textColorHex) {
                try {
                    Color(android.graphics.Color.parseColor(settings.textColorHex))
                } catch (e: Exception) {
                    Color.Green
                }
            }

            Text(
                text = String.format(settings.textFormat, currentFps),
                color = colorParsed,
                fontSize = settings.textSizeSp.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .shadow(elevation = 2.dp, shape = RoundedCornerShape(4.dp), ambientColor = Color.Black)
                    .testTag("simulated_fps_text")
            )
        }
    }
}

@Composable
fun OverlayControlCard(
    context: Context,
    settings: AppSettings,
    isOverlayActive: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(0.8f)) {
                Text(
                    text = "System Overlay Monitor",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Draws customizable FPS meter globally over all other apps and games.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isOverlayActive,
                onCheckedChange = { onToggle(it) },
                modifier = Modifier.testTag("floating_overlay_switch")
            )
        }
    }
}

@Composable
fun CustomizationCard(
    settings: AppSettings,
    onColorChange: (String) -> Unit,
    onSizeChange: (Int) -> Unit,
    onFormatChange: (String) -> Unit
) {
    val predefinedColors = listOf(
        "#39FF14" to "Neon Green",
        "#00F0FF" to "Cyber Cyan",
        "#FF007F" to "Hot Pink",
        "#FFD700" to "Gold",
        "#FFFFFF" to "White",
        "#FF3B30" to "Crimson"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Text & Style Customizer",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            // Text Size Control
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Text Font Size",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${settings.textSizeSp} SP",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.textSizeSp.toFloat(),
                    onValueChange = { onSizeChange(it.toInt()) },
                    valueRange = 12f..72f,
                    steps = 60,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_size_slider")
                )
            }

            // Color Customization
            Column {
                Text(
                    text = "HUD Color Palette",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    predefinedColors.forEach { (hex, name) ->
                        val isSelected = settings.textColorHex.uppercase() == hex.uppercase()
                        val colorVal = Color(android.graphics.Color.parseColor(hex))
                        
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .shadow(if (isSelected) 4.dp else 1.dp, CircleShape)
                                .clip(CircleShape)
                                .background(colorVal)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onColorChange(hex) }
                                .testTag("color_pill_$hex")
                        )
                    }
                }
            }

            // Custom Text Format Input
            Column {
                Text(
                    text = "FPS Text Format Suffix",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onFormatChange("%d FPS") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (settings.textFormat == "%d FPS") MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        )
                    ) {
                        Text("FPS Suffix")
                    }
                    OutlinedButton(
                        onClick = { onFormatChange("%d") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (settings.textFormat == "%d") MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        )
                    ) {
                        Text("Just Number")
                    }
                }
            }
        }
    }
}

@Composable
fun StressTestCard(
    intensity: Float,
    onIntensityChange: (Float) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Filled.TrendingDown,
                        contentDescription = null,
                        tint = if (intensity > 0.5f) Color.Red else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Authenticity Stress Test",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = when {
                        intensity <= 0.05f -> "Off"
                        intensity <= 0.35f -> "Mild"
                        intensity <= 0.75f -> "Medium"
                        else -> "Extreme GPU/CPU"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (intensity > 0.5f) Color.Red else MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Prove the FPS is 100% real. Adjusting this slider draws high quantities of physics vectors and runs calculations on the UI thread to trigger an authentic frame-rate drop.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Slider(
                value = intensity,
                onValueChange = onIntensityChange,
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stress_test_slider"),
                colors = SliderDefaults.colors(
                    activeTrackColor = if (intensity > 0.5f) Color.Red else MaterialTheme.colorScheme.primary,
                    thumbColor = if (intensity > 0.5f) Color.Red else MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@Composable
fun RealTimeStatsCard(
    currentFps: Int,
    frameTimes: List<Float>,
    isBenchmarking: Boolean,
    benchmarkSecs: Int,
    onStartBenchmark: () -> Unit,
    onStopBenchmark: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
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
                Text(
                    text = "Live Vsync Benchmarker",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (isBenchmarking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color.Red)
                        )
                        Text(
                            text = "Rec: ${benchmarkSecs}s",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Red
                        )
                    }
                }
            }

            // Real-Time Frame Interval Graph
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF07070F))
            ) {
                if (frameTimes.isEmpty()) {
                    Text(
                        text = "Calculating Render Metrics...",
                        color = Color.DarkGray,
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val points = frameTimes.takeLast(40)
                        val maxTime = 33.3f // 30fps marker limit, standard frame cap
                        val widthDelta = size.width / 40f
                        val path = Path()

                        points.forEachIndexed { idx, ms ->
                            val x = idx * widthDelta
                            // inverted scale (shorter time is top, longer is bottom)
                            val fraction = (ms / maxTime).coerceIn(0f, 1f)
                            val y = size.height - (fraction * size.height)

                            if (idx == 0) {
                                path.moveTo(x, y)
                            } else {
                                path.lineTo(x, y)
                            }
                        }

                        // Line stroke
                        drawPath(
                            path = path,
                            color = Color(0xFF00FFCC),
                            style = Stroke(width = 4f)
                        )

                        // 60 FPS Limit guide line (16.6ms)
                        val limit60Y = size.height - ((16.6f / maxTime) * size.height)
                        drawLine(
                            color = Color.Red.copy(alpha = 0.4f),
                            start = Offset(0f, limit60Y),
                            end = Offset(size.width, limit60Y),
                            strokeWidth = 2f
                        )
                    }
                    Text(
                        text = "60 FPS Target (16.6ms Limit)",
                        color = Color.Red.copy(alpha = 0.6f),
                        fontSize = 9.sp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    )
                }
            }

            // Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isBenchmarking) {
                    Button(
                        onClick = onStartBenchmark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_benchmark_btn")
                    ) {
                        Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start Test")
                    }
                } else {
                    Button(
                        onClick = onStopBenchmark,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stop_benchmark_btn")
                    ) {
                        Icon(imageVector = Icons.Filled.Stop, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop & Log", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun HistoricalSessionsCard(
    sessions: List<FpsSession>,
    onDelete: (Int) -> Unit,
    onClearAll: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved Benchmark Logs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (sessions.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.Red),
                        modifier = Modifier.testTag("clear_all_logs_btn")
                    ) {
                        Icon(imageVector = Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", fontSize = 12.sp)
                    }
                }
            }

            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No saved benchmark profiles yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sessions.take(5).forEach { session ->
                        BenchmarkRow(session = session, onDelete = { onDelete(session.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun BenchmarkRow(
    session: FpsSession,
    onDelete: () -> Unit
) {
    val date = remember(session.timestamp) {
        val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
        sdf.format(Date(session.timestamp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(0.7f)) {
            Text(
                text = session.sessionName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${session.durationSeconds}s duration",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.weight(1.3f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    text = "Avg: ${String.format("%.1f", session.avgFps)} FPS",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (session.avgFps < 45) Color.Red else Color(0xFF39FF14)
                )
                Text(
                    text = "Min: ${session.minFps} | Max: ${session.maxFps}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(24.dp)
                    .testTag("delete_session_${session.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete log",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

fun getNativeRefreshRate(context: Context): Float {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        try {
            context.display?.refreshRate ?: 60f
        } catch (e: Exception) {
            60f
        }
    } else {
        @Suppress("DEPRECATION")
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        wm.defaultDisplay.refreshRate
    }
}

// Check if Foreground Service is running safely
fun isServiceRunning(context: Context): Boolean {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
    @Suppress("DEPRECATION")
    for (service in manager.getRunningServices(Integer.MAX_VALUE)) {
        if (FloatingFpsService::class.java.name == service.service.className) {
            return true
        }
    }
    return false
}

// Particle class for GPU stress simulation
class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    val color: Color
)
