package com.hotaro.mascot.ui

import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hotaro.mascot.StrictClockApplication
import com.hotaro.mascot.service.AlarmService
import com.hotaro.mascot.ui.component.BrikFloatingNavBar
import com.hotaro.mascot.ui.component.FloatingNavItem
import com.hotaro.mascot.ui.glass.BrikGlassNavBar
import com.hotaro.mascot.ui.glass.GlassEffectConfig
import com.hotaro.mascot.ui.glass.LocalAppBackdrop
import com.hotaro.mascot.ui.glass.LocalGlassEffectConfig
import com.hotaro.mascot.ui.glass.backdrop.backdrops.layerBackdrop
import com.hotaro.mascot.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import com.hotaro.mascot.ui.glass.isGlassAllowed
import com.hotaro.mascot.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun StrictClockApp(
    isWakeUp: Boolean = false,
    challengeType: String = "None",
    qrCodeData: String = "",
    qrCodeName: String = "",
    cameraObject: String = "",
    mathOperations: String = "",
    mathDifficulty: String = ""
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        ThemeManager.initNavBarStyle(context)
    }

    val hasAllPermissions = remember {
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else true
        val hasCam = ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() == true
        } else true
        hasNotif && hasCam && hasExact
    }

    val settingsScrollState = androidx.compose.foundation.rememberScrollState()
    var showWakeUpScreen by remember { mutableStateOf(isWakeUp) }
    var currentTab by remember { mutableStateOf(if (!hasAllPermissions) "Permissions" else "Clock") }
    var currentSubScreen by remember { mutableStateOf<String?>(null) }
    var selectedAlarm by remember { mutableStateOf<com.hotaro.mascot.data.AlarmEntity?>(null) }

    var activeChallengeType by remember { mutableStateOf(challengeType) }
    var activeQrCodeData by remember { mutableStateOf(qrCodeData) }
    var activeQrCodeName by remember { mutableStateOf(qrCodeName) }
    var activeCameraObject by remember { mutableStateOf(cameraObject) }
    var activeMathOperations by remember { mutableStateOf(mathOperations) }
    var activeMathDifficulty by remember { mutableStateOf(mathDifficulty) }
    var activeSoundUri by remember { mutableStateOf("") }
    var activeVibrationEnabled by remember { mutableStateOf(true) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (AlarmService.isRinging) {
                    showWakeUpScreen = true
                    activeChallengeType = AlarmService.currentChallengeType
                    activeQrCodeData = AlarmService.currentQrCodeData
                    activeQrCodeName = AlarmService.currentQrCodeName
                    activeCameraObject = AlarmService.currentCameraObject
                    activeMathOperations = AlarmService.currentMathOperations
                    activeMathDifficulty = AlarmService.currentMathDifficulty
                    activeSoundUri = AlarmService.currentSoundUri
                    activeVibrationEnabled = AlarmService.currentVibrationEnabled
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val prefs = context.getSharedPreferences("strict_clock_prefs", android.content.Context.MODE_PRIVATE)
    val predictiveBackEnabled = prefs.getBoolean("predictive_back_enabled", true)
    val navBarStyle by ThemeManager.navBarStyle.collectAsState()
    val isAmoled by ThemeManager.isAmoled.collectAsState()

    val animatedBackProgress = remember { Animatable(0f) }
    var isPredictiveBackActive by remember { mutableStateOf(false) }

    val onNavigateToSubScreen: (String) -> Unit = { screen ->
        coroutineScope.launch {
            animatedBackProgress.snapTo(1f)
            currentSubScreen = screen
            animatedBackProgress.animateTo(0f, tween(durationMillis = 260))
        }
    }

    val onBackFromSubScreen: () -> Unit = {
        coroutineScope.launch {
            animatedBackProgress.animateTo(1f, tween(durationMillis = 200))
            currentSubScreen = null
            animatedBackProgress.snapTo(0f)
        }
    }

    // Predictive Back Gesture throughout the app (same as Brik)
    PredictiveBackHandler(enabled = !showWakeUpScreen && currentSubScreen != null && predictiveBackEnabled) { progress: Flow<BackEventCompat> ->
        isPredictiveBackActive = true
        try {
            progress.collect { backEvent ->
                animatedBackProgress.snapTo(backEvent.progress)
            }
            animatedBackProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180)
            )
            currentSubScreen = null
        } catch (e: CancellationException) {
            animatedBackProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            )
        } finally {
            isPredictiveBackActive = false
            animatedBackProgress.snapTo(0f)
        }
    }

    if (!showWakeUpScreen && currentSubScreen != null && !predictiveBackEnabled) {
        BackHandler(enabled = true) {
            onBackFromSubScreen()
        }
    }

    if (!showWakeUpScreen && currentSubScreen == null && !predictiveBackEnabled) {
        val activity = context as? android.app.Activity
        BackHandler(enabled = true) {
            activity?.finish()
        }
    }

    if (showWakeUpScreen) {
        val activity = context as android.app.Activity
        val soundUri = if (activeSoundUri.isNotEmpty()) activeSoundUri else activity.intent.getStringExtra("SOUND_URI") ?: ""
        val vibrationEnabled = if (AlarmService.isRinging) activeVibrationEnabled else activity.intent.getBooleanExtra("VIBRATION_ENABLED", true)

        WakeUpScreen(
            challengeType = activeChallengeType,
            qrCodeData = activeQrCodeData,
            qrCodeName = activeQrCodeName,
            cameraObject = activeCameraObject,
            mathOperations = activeMathOperations,
            mathDifficulty = activeMathDifficulty,
            onStopAlarm = {
                val serviceIntent = android.content.Intent(context, AlarmService::class.java)
                context.stopService(serviceIntent)

                val activeAlarmId = if (AlarmService.isRinging) AlarmService.currentAlarmId else activity.intent.getIntExtra("ALARM_ID", -1)
                if (activeAlarmId != -1) {
                    Thread {
                        kotlinx.coroutines.runBlocking {
                            val repo = com.hotaro.mascot.data.AlarmRepository(com.hotaro.mascot.data.AppDatabase.getDatabase(context).alarmDao())
                            val alarm = repo.getAlarmById(activeAlarmId)
                            if (alarm != null && alarm.daysOfWeek == "Never") {
                                val sp = context.getSharedPreferences("strict_clock_prefs", android.content.Context.MODE_PRIVATE)
                                if (sp.getBoolean("auto_delete_one_time", false)) {
                                    repo.delete(alarm)
                                } else {
                                    repo.update(alarm.copy(isActive = false))
                                }
                            }
                        }
                    }.start()
                }

                val sp = context.getSharedPreferences("strict_clock_prefs", android.content.Context.MODE_PRIVATE)
                val currentStreak = sp.getInt("wake_up_streak", 0)
                val lastDate = sp.getString("last_streak_date", "")
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())

                if (lastDate != today) {
                    val calendar = java.util.Calendar.getInstance()
                    calendar.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    val yesterday = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(calendar.time)

                    val newStreak = if (lastDate == yesterday) currentStreak + 1 else 1

                    val historySet = sp.getStringSet("wake_up_history", setOf())?.toMutableSet() ?: mutableSetOf()
                    val nowStr = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                    historySet.add(nowStr)

                    sp.edit()
                        .putInt("wake_up_streak", newStreak)
                        .putString("last_streak_date", today)
                        .putStringSet("wake_up_history", historySet)
                        .apply()
                }

                showWakeUpScreen = false
                activity.finish()
            },
            onSnoozeAlarm = {
                val serviceIntent = android.content.Intent(context, AlarmService::class.java)
                context.stopService(serviceIntent)

                val alarmId = if (AlarmService.isRinging) AlarmService.currentAlarmId else activity.intent.getIntExtra("ALARM_ID", -1)
                val intent = android.content.Intent(context, com.hotaro.mascot.service.AlarmReceiver::class.java).apply {
                    putExtra("ALARM_ID", alarmId)
                    putExtra("CHALLENGE_TYPE", activeChallengeType)
                    putExtra("SOUND_URI", soundUri)
                    putExtra("VIBRATION_ENABLED", vibrationEnabled)
                    putExtra("QR_CODE_DATA", activeQrCodeData)
                    putExtra("QR_CODE_NAME", activeQrCodeName)
                    putExtra("CAMERA_OBJECT", activeCameraObject)
                    putExtra("MATH_OPERATIONS", activeMathOperations)
                    putExtra("MATH_DIFFICULTY", activeMathDifficulty)
                }

                val pendingIntent = android.app.PendingIntent.getBroadcast(
                    context,
                    alarmId,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )

                val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
                val triggerTime = System.currentTimeMillis() + 5 * 60 * 1000
                alarmManager.setAlarmClock(android.app.AlarmManager.AlarmClockInfo(triggerTime, pendingIntent), pendingIntent)

                showWakeUpScreen = false
                activity.finish()
            }
        )
        return
    }

    val app = context.applicationContext as StrictClockApplication
    val alarmViewModel: AlarmViewModel = viewModel(
        factory = AlarmViewModelFactory(app.repository, app.scheduler)
    )

    val density = LocalDensity.current
    var bottomNavOffset by remember { mutableStateOf(0f) }
    val maxBottomNavOffset = with(density) { 120.dp.toPx() }

    LaunchedEffect(currentTab) {
        if (currentTab != "Settings") {
            bottomNavOffset = 0f
        }
    }

    val nestedScrollConnection = remember(currentTab) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (currentTab == "Settings") {
                    val delta = available.y
                    val newOffset = bottomNavOffset - delta
                    bottomNavOffset = newOffset.coerceIn(0f, maxBottomNavOffset)
                }
                return Offset.Zero
            }
        }
    }

    val tabDestinations = listOf("Clock", "Alarms", "Timer", "Settings")
    val navItems = listOf(
        FloatingNavItem(
            label = "Clock",
            selectedIcon = rememberVectorPainter(Icons.Filled.Schedule),
            unselectedIcon = rememberVectorPainter(Icons.Outlined.Schedule)
        ),
        FloatingNavItem(
            label = "Alarms",
            selectedIcon = rememberVectorPainter(Icons.Filled.Alarm),
            unselectedIcon = rememberVectorPainter(Icons.Outlined.Alarm)
        ),
        FloatingNavItem(
            label = "Timer",
            selectedIcon = rememberVectorPainter(Icons.Filled.Timer),
            unselectedIcon = rememberVectorPainter(Icons.Outlined.Timer)
        ),
        FloatingNavItem(
            label = "Settings",
            selectedIcon = rememberVectorPainter(Icons.Filled.Settings),
            unselectedIcon = rememberVectorPainter(Icons.Outlined.Settings)
        )
    )

    val appBackdrop = rememberLayerBackdrop()
    val glassConfig = remember { GlassEffectConfig() }

    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val isSubScreenVisible = currentSubScreen != null
    val p = animatedBackProgress.value

    CompositionLocalProvider(
        LocalAppBackdrop provides appBackdrop,
        LocalGlassEffectConfig provides glassConfig
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTablet = maxWidth >= 600.dp
            val availableWidth = maxWidth
            val showNavigation = currentTab != "Permissions"

            Box(modifier = Modifier.fillMaxSize()) {
                // Root layer (with subtle parallax when a sub-screen is open or dragging back)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isSubScreenVisible) {
                                Modifier.graphicsLayer {
                                    translationX = (-screenWidthPx / 4f) * (1f - p)
                                    alpha = 0.75f + (p * 0.25f)
                                }
                            } else Modifier
                        )
                ) {
                    if (isTablet && showNavigation) {
                        MainNavigationRail(currentScreen = currentTab, onNavigate = { currentTab = it })
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                        containerColor = backgroundDark
                    ) { innerPadding ->
                        val horizontalMargin = if (isTablet) availableWidth * 0.1f else 0.dp
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(horizontal = horizontalMargin)
                                .nestedScroll(nestedScrollConnection)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (navBarStyle == NavBarStyle.GLASS && isGlassAllowed()) {
                                            Modifier.layerBackdrop(appBackdrop)
                                        } else Modifier
                                    )
                            ) {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        (scaleIn(
                                            initialScale = 0.94f,
                                            animationSpec = tween(150)
                                        ) + fadeIn(animationSpec = tween(150))) togetherWith (scaleOut(
                                            targetScale = 0.94f,
                                            animationSpec = tween(150)
                                        ) + fadeOut(animationSpec = tween(150)))
                                    },
                                    label = "TabTransition"
                                ) { targetTab ->
                                    when (targetTab) {
                                        "Permissions" -> PermissionsScreen(onComplete = { currentTab = "Clock" })
                                        "Clock" -> ClockOnlyScreen(viewModel = alarmViewModel)
                                        "Alarms" -> ClockDashboard(
                                            viewModel = alarmViewModel,
                                            onNavigateToSetup = {
                                                selectedAlarm = null
                                                onNavigateToSubScreen("Setup")
                                            },
                                            onEditAlarm = { alarm ->
                                                selectedAlarm = alarm
                                                onNavigateToSubScreen("Setup")
                                            }
                                        )
                                        "Timer" -> TimerScreen()
                                        "Settings" -> SettingsScreen(
                                            onNavigateToWakeUpStreak = { onNavigateToSubScreen("WakeUpStreak") },
                                            onNavigateToAlarmPreference = { onNavigateToSubScreen("AlarmPreference") },
                                            onNavigateToColorScheme = { onNavigateToSubScreen("ColorScheme") },
                                            onNavigateToThemeMode = { onNavigateToSubScreen("ThemeMode") },
                                            onNavigateToQrManagement = { onNavigateToSubScreen("QrManagement") },
                                            onNavigateToZenMode = { onNavigateToSubScreen("ZenMode") },
                                            onNavigateToCustomisation = { onNavigateToSubScreen("Customisation") },
                                            onNavigateToMathSettings = { onNavigateToSubScreen("MathSettings") },
                                            onNavigateToPuzzles = { onNavigateToSubScreen("PuzzleSettings") },
                                            onNavigateToFlashbang = { onNavigateToSubScreen("FlashbangSettings") },
                                            onNavigateToAiReadiness = { onNavigateToSubScreen("AiReadiness") },
                                            onNavigateToAbout = { onNavigateToSubScreen("About") },
                                            onNavigateToAppIcons = { onNavigateToSubScreen("AppIcons") },
                                            onNavigateToClockFormat = { onNavigateToSubScreen("ClockFormat") },
                                            scrollState = settingsScrollState
                                        )
                                    }
                                }
                            }

                            if (!isTablet && showNavigation) {
                                val selectedIndex = tabDestinations.indexOf(currentTab).coerceAtLeast(0)
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    when (navBarStyle) {
                                        NavBarStyle.DEFAULT -> {
                                            val animatedOffset by animateFloatAsState(
                                                targetValue = bottomNavOffset,
                                                label = "navOffset",
                                                animationSpec = tween(durationMillis = 150)
                                            )
                                            Box(modifier = Modifier.offset { IntOffset(0, animatedOffset.toInt()) }) {
                                                MainNavigationBar(
                                                    currentScreen = currentTab,
                                                    onNavigate = { currentTab = it }
                                                )
                                            }
                                        }
                                        NavBarStyle.GLASS -> {
                                            BrikGlassNavBar(
                                                items = navItems,
                                                selectedIndex = selectedIndex,
                                                onItemSelected = { idx -> currentTab = tabDestinations[idx] },
                                                modifier = Modifier.align(Alignment.BottomCenter)
                                            )
                                        }
                                        NavBarStyle.FLOATING -> {
                                            BrikFloatingNavBar(
                                                items = navItems,
                                                selectedIndex = selectedIndex,
                                                onItemSelected = { idx -> currentTab = tabDestinations[idx] },
                                                modifier = Modifier.align(Alignment.BottomCenter)
                                            )
                                        }
                                        NavBarStyle.CLASSIC -> {
                                            NavigationBar(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .align(Alignment.BottomCenter),
                                                containerColor = if (isAmoled) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                                tonalElevation = 0.dp
                                            ) {
                                                navItems.forEachIndexed { index, item ->
                                                    val isSelected = selectedIndex == index
                                                    NavigationBarItem(
                                                        selected = isSelected,
                                                        onClick = { currentTab = tabDestinations[index] },
                                                        icon = {
                                                            Icon(
                                                                painter = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                                                contentDescription = item.label,
                                                                modifier = Modifier.size(24.dp)
                                                            )
                                                        },
                                                        label = {
                                                            Text(
                                                                text = item.label,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                            )
                                                        },
                                                        colors = NavigationBarItemDefaults.colors(
                                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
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

                // Touch scrim barrier when sub-screen is open
                if (isSubScreenVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { /* Absorb touches */ }
                    )
                }

                // Top Sub-screen layer with Brik's Predictive Back slide/scale transition
                if (isSubScreenVisible && currentSubScreen != null) {
                    val offsetX = screenWidthPx * p
                    val scale = 1f - (p * 0.05f)
                    val corners = (p * 24).dp
                    val alphaVal = 1f - (p * 0.15f)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = offsetX
                                scaleX = scale
                                scaleY = scale
                                shape = RoundedCornerShape(corners)
                                clip = p > 0.001f
                                alpha = alphaVal
                            }
                            .background(backgroundDark)
                    ) {
                        when (currentSubScreen) {
                            "Setup" -> SetupAlarmScreen(
                                viewModel = alarmViewModel,
                                alarm = selectedAlarm,
                                onBack = onBackFromSubScreen
                            )
                            "AppIcons" -> AppIconsScreen(onBack = onBackFromSubScreen)
                            "AlarmPreference" -> AlarmPreferenceScreen(onBack = onBackFromSubScreen)
                            "WakeUpStreak" -> WakeUpStreakScreen(onBack = onBackFromSubScreen)
                            "MathSettings" -> MathSettingsScreen(onBack = onBackFromSubScreen)
                            "PuzzleSettings" -> PuzzleSettingsScreen(onBack = onBackFromSubScreen)
                            "FlashbangSettings" -> FlashbangSettingsScreen(onBack = onBackFromSubScreen)
                            "ColorScheme" -> ColorSchemeScreen(onBack = onBackFromSubScreen)
                            "ThemeMode" -> ThemeModeScreen(onBack = onBackFromSubScreen)
                            "QrManagement" -> QrManagementScreen(onBack = onBackFromSubScreen)
                            "ZenMode" -> ZenModeScreen(onBack = onBackFromSubScreen)
                            "Customisation" -> CustomisationScreen(onBack = onBackFromSubScreen)
                            "AiReadiness" -> AiReadinessScreen(onBack = onBackFromSubScreen)
                            "About" -> AboutScreen(onBack = onBackFromSubScreen)
                            "ClockFormat" -> ClockFormatScreen(onBack = onBackFromSubScreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainNavigationBar(currentScreen: String, onNavigate: (String) -> Unit) {
    val destinations = listOf("Clock", "Alarms", "Timer", "Settings")
    val selectedIndex = destinations.indexOf(currentScreen).takeIf { it >= 0 } ?: 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val buttonBounds = remember { mutableStateMapOf<Int, Rect>() }
        val targetRect = buttonBounds[selectedIndex]
        val button0Rect = buttonBounds[0]
        val pillRelativeX = (targetRect?.left ?: 0f) - (button0Rect?.left ?: 0f)

        val pillAnimatedX by animateFloatAsState(
            targetValue = pillRelativeX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow,
            ),
            label = "pillX",
        )
        val pillAnimatedWidth by animateFloatAsState(
            targetValue = targetRect?.width ?: 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow,
            ),
            label = "pillWidth",
        )
        val pillColor = MaterialTheme.colorScheme.primary

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .padding(8.dp)
                    .height(56.dp)
                    .drawBehind {
                        if (pillAnimatedWidth > 0f) {
                            drawRoundRect(
                                color = pillColor,
                                topLeft = Offset(pillAnimatedX, 0f),
                                size = Size(pillAnimatedWidth, size.height),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
                        }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, destination ->
                    val selected = currentScreen == destination

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onNavigate(destination) }
                            )
                            .onGloballyPositioned { coords ->
                                buttonBounds[index] = coords.boundsInParent()
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val icon = when (destination) {
                                "Clock" -> if (selected) Icons.Filled.Schedule else Icons.Outlined.Schedule
                                "Alarms" -> if (selected) Icons.Filled.Alarm else Icons.Outlined.Alarm
                                "Timer" -> if (selected) Icons.Filled.Timer else Icons.Outlined.Timer
                                "Settings" -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
                                else -> Icons.Filled.Schedule
                            }

                            val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer

                            Icon(
                                imageVector = icon,
                                contentDescription = destination,
                                modifier = Modifier.size(24.dp),
                                tint = contentColor
                            )

                            AnimatedVisibility(
                                visible = selected,
                                enter = expandHorizontally(
                                    animationSpec = tween(300, easing = LinearOutSlowInEasing)
                                ),
                                exit = shrinkHorizontally(
                                    animationSpec = tween(300, easing = FastOutLinearInEasing)
                                ),
                            ) {
                                Text(
                                    text = destination,
                                    modifier = Modifier.padding(start = 8.dp),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = contentColor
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
fun MainNavigationRail(currentScreen: String, onNavigate: (String) -> Unit) {
    NavigationRail(
        containerColor = surfaceContainerLowDark
    ) {
        Spacer(modifier = Modifier.weight(1f))
        NavigationRailItem(
            selected = currentScreen == "Clock",
            onClick = { onNavigate("Clock") },
            icon = {
                val rotation by animateFloatAsState(
                    targetValue = if (currentScreen == "Clock") 180f else 0f,
                    animationSpec = tween(300),
                    label = "ClockRotation"
                )
                Crossfade(targetState = currentScreen == "Clock", label = "ClockIcon") { isSelected ->
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.Schedule else Icons.Outlined.Schedule,
                        contentDescription = "Clock",
                        modifier = Modifier.graphicsLayer(rotationZ = rotation)
                    )
                }
            },
            label = { Text("Clock") },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = onPrimaryContainerDark,
                selectedTextColor = onSurfaceDark,
                indicatorColor = primaryContainerDark,
                unselectedIconColor = onSurfaceVariantDark,
                unselectedTextColor = onSurfaceVariantDark
            )
        )
        NavigationRailItem(
            selected = currentScreen == "Alarms",
            onClick = { onNavigate("Alarms") },
            icon = {
                Crossfade(targetState = currentScreen == "Alarms", label = "AlarmsIcon") { isSelected ->
                    Icon(if (isSelected) Icons.Filled.Alarm else Icons.Outlined.Alarm, contentDescription = "Alarms")
                }
            },
            label = { Text("Alarms") },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = onPrimaryContainerDark,
                selectedTextColor = onSurfaceDark,
                indicatorColor = primaryContainerDark,
                unselectedIconColor = onSurfaceVariantDark,
                unselectedTextColor = onSurfaceVariantDark
            )
        )
        NavigationRailItem(
            selected = currentScreen == "Timer",
            onClick = { onNavigate("Timer") },
            icon = {
                Crossfade(targetState = currentScreen == "Timer", label = "TimerIcon") { isSelected ->
                    Icon(if (isSelected) Icons.Filled.Timer else Icons.Outlined.Timer, contentDescription = "Timer")
                }
            },
            label = { Text("Timer") },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = onPrimaryContainerDark,
                selectedTextColor = onSurfaceDark,
                indicatorColor = primaryContainerDark,
                unselectedIconColor = onSurfaceVariantDark,
                unselectedTextColor = onSurfaceVariantDark
            )
        )
        NavigationRailItem(
            selected = currentScreen == "Settings",
            onClick = { onNavigate("Settings") },
            icon = {
                val rotation by animateFloatAsState(
                    targetValue = if (currentScreen == "Settings") 180f else 0f,
                    animationSpec = tween(300),
                    label = "SettingsRotation"
                )
                Crossfade(targetState = currentScreen == "Settings", label = "SettingsIcon") { isSelected ->
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        modifier = Modifier.graphicsLayer(rotationZ = rotation)
                    )
                }
            },
            label = { Text("Settings") },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = onPrimaryContainerDark,
                selectedTextColor = onSurfaceDark,
                indicatorColor = primaryContainerDark,
                unselectedIconColor = onSurfaceVariantDark,
                unselectedTextColor = onSurfaceVariantDark
            )
        )
        Spacer(modifier = Modifier.weight(1f))
    }
}
