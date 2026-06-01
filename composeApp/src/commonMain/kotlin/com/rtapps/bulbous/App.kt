package com.rtapps.bulbous

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rtapps.bulbous.ui.screens.BulbControlScreen
import com.rtapps.bulbous.ui.screens.BulbListScreen
import com.rtapps.bulbous.ui.screens.OnboardingScreen
import com.rtapps.bulbous.ui.screens.ScanningScreen
import com.rtapps.bulbous.ui.screens.SettingsScreen
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel

/**
 * Root composable for the WiZ Controller app.
 * Manages simple navigation between bulb list, bulb control, and settings screens.
 */
@Composable
fun App(
    viewModel: BulbViewModel,
    themeViewModel: ThemeViewModel = remember { ThemeViewModel(viewModel.repository) }
) {
    val darkThemeSetting by themeViewModel.darkTheme.collectAsState()
    val followSystem by themeViewModel.followSystem.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()

    androidx.compose.runtime.LaunchedEffect(settings.isHapticFeedbackEnabled) {
        com.rtapps.bulbous.util.haptic.isEnabled = settings.isHapticFeedbackEnabled
    }
    
    val isDarkTheme = if (followSystem) {
        isSystemInDarkTheme()
    } else {
        darkThemeSetting
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event: Lifecycle.Event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BulbousTheme(darkTheme = isDarkTheme) {
    val selectedBulb by viewModel.selectedBulb.collectAsState()
        val isInitializing by viewModel.isInitializing.collectAsState()
        var showSettings by remember { mutableStateOf(false) }
        var showManageBulbs by remember { mutableStateOf(false) }
        var startOnAddTab by remember { mutableStateOf(false) }
        
        // Internal onboarding flow state
        var onboardingStep by remember { mutableStateOf(if (settings.isOnboardingCompleted) "none" else "onboarding") }
        
        // Set onboarding flag when entering setup flow to prevent auto-discovery conflicts
        if (onboardingStep == "onboarding" && !settings.isInOnboarding) {
            viewModel.updateSettings(settings.copy(isInOnboarding = true))
        }

        val backgroundModifier = if (settings.isGlassmorphismEnabled) {
            val isDark = isDarkTheme
            // Subtle glowing orb gradients in corners matching the One UI 8.5 organic style
            val primaryAccent = if (isDark) Color(0x1A3478F6) else Color(0x0A3478F6) // Accent Blue (10% in dark, 4% in light)
            val secondaryAccent = if (isDark) Color(0x1500BCD4) else Color(0x0800BCD4) // Accent Teal (8% in dark, 3% in light)
            val baseBg = MaterialTheme.colorScheme.background
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val brush1 = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(primaryAccent, Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.85f, size.height * 0.15f),
                        radius = size.width * 0.9f
                    )
                    val brush2 = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(secondaryAccent, Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.85f),
                        radius = size.width * 0.9f
                    )
                    onDrawBehind {
                        drawRect(baseBg)
                        drawRect(brush = brush1)
                        drawRect(brush = brush2)
                    }
                }
        } else {
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        }

        Box(
            modifier = backgroundModifier
        ) {
            if (isInitializing) {
                // Show a simple loading indicator or splash during initial load
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                AnimatedContent(
                    targetState = when {
                        !settings.isOnboardingCompleted && onboardingStep == "onboarding" -> "onboarding"
                        !settings.isOnboardingCompleted && onboardingStep == "scanning" -> "scanning"
                        showSettings -> "settings"
                        showManageBulbs -> "manage"
                        selectedBulb != null -> "control"
                        else -> "list"
                    },
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if (targetState == "scanning" && initialState == "onboarding") {
                            // Onboarding transition
                            (slideInHorizontally { it } + fadeIn()) togetherWith
                                     (slideOutHorizontally { -it } + fadeOut())
                        } else if (targetState == "list" && (initialState == "scanning" || initialState == "onboarding")) {
                            // Exit onboarding
                            (fadeIn() + slideInHorizontally { it }) togetherWith
                                     (fadeOut() + slideOutHorizontally { -it })
                        } else if (targetState != "list" && initialState == "list") {
                            // Going forward from list
                            (slideInHorizontally { it } + fadeIn()) togetherWith
                                     (slideOutHorizontally { -it / 3 } + fadeOut())
                        } else if (targetState == "list") {
                            // Going back to list
                            (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                                     (slideOutHorizontally { it } + fadeOut())
                        } else {
                            // Switching between non-list screens (e.g. control -> settings if possible)
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "navigation",
                    contentAlignment = Alignment.Center,
                    contentKey = { it }
                ) { target ->
                    when (target) {
                        "onboarding" -> {
                            OnboardingScreen(
                                onStartDiscovery = { onboardingStep = "scanning" },
                                onSkip = { 
                                    viewModel.completeOnboarding()
                                    onboardingStep = "none"
                                }
                            )
                        }
                        "scanning" -> {
                            com.rtapps.bulbous.util.AppBackHandler { onboardingStep = "onboarding" }
                            ScanningScreen(
                                viewModel = viewModel,
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    onboardingStep = "none"
                                }
                            )
                        }
                        "settings" -> {
                            com.rtapps.bulbous.util.AppBackHandler { showSettings = false }
                            SettingsScreen(
                                themeViewModel = themeViewModel,
                                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                                onGlassmorphismEnabledChange = { viewModel.setGlassmorphismEnabled(it) },
                                isHapticFeedbackEnabled = settings.isHapticFeedbackEnabled,
                                onHapticFeedbackEnabledChange = { viewModel.setHapticFeedbackEnabled(it) },
                                onBack = { showSettings = false }
                            )
                        }
                        "manage" -> {
                            com.rtapps.bulbous.util.AppBackHandler { showManageBulbs = false }
                            com.rtapps.bulbous.ui.screens.ManageBulbsScreen(
                                viewModel = viewModel,
                                startOnAddTab = startOnAddTab,
                                onBack = { showManageBulbs = false }
                            )
                        }
                        "control" -> {
                            val mac = selectedBulb?.mac
                            if (mac != null) {
                                com.rtapps.bulbous.util.AppBackHandler { viewModel.selectBulb(null) }
                                BulbControlScreen(
                                    viewModel = viewModel,
                                    bulbMac = mac,
                                    onBack = { viewModel.selectBulb(null) }
                                )
                            }
                        }
                        else -> {
                            BulbListScreen(
                                viewModel = viewModel,
                                onBulbClick = { viewModel.selectBulb(it) },
                                onSettingsClick = { showSettings = true },
                                onSetupClick = {
                                    startOnAddTab = true
                                    showManageBulbs = true
                                },
                                onManageClick = {
                                    startOnAddTab = false
                                    showManageBulbs = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}



