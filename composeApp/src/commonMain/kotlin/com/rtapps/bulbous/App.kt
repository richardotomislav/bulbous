package com.rtapps.bulbous

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rtapps.bulbous.ui.components.DialogHost
import com.rtapps.bulbous.ui.components.LocalHazeState
import com.rtapps.bulbous.ui.screens.OnboardingScreen
import com.rtapps.bulbous.ui.screens.ScanningScreen
import com.rtapps.bulbous.ui.shell.AppShell
import com.rtapps.bulbous.ui.shell.ErrorSurface
import com.rtapps.bulbous.ui.shell.ShellNavState
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.LocalReduceMotion
import com.rtapps.bulbous.util.AppBackHandler
import com.rtapps.bulbous.util.LocalAppLocale
import com.rtapps.bulbous.util.SystemBarAppearance
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Root composable. Three layers, in order:
 *
 * 1. the pre-nav onboarding/scanning flow (until onboarding completes) or the post-onboarding
 *    [AppShell] (2 tabs + center quick actions + pushed routes),
 * 2. ONE root-level [ErrorSurface] below the content, so every failure is visible from every
 *    screen and it takes space instead of covering buttons,
 * 3. ONE app-level [DialogHost] above it all (screens submit through `HostedDialog`, so two
 *    dialogs can never stack).
 *
 * Everything language-dependent sits under the Ajustes language selection: Compose resources
 * read their language from the platform locale (see [LocalAppLocale]), so applying the tag and
 * re-keying the content is what makes every string re-read. Shell navigation state is created
 * here, above the key, so switching language does not throw the user back to the Luces tab.
 */
@Composable
fun App(
    viewModel: BulbViewModel,
    themeViewModel: ThemeViewModel
) {
    val darkThemeSetting by themeViewModel.darkTheme.collectAsState()
    val followSystem by themeViewModel.followSystem.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()
    val error by viewModel.lastError.collectAsState()

    LaunchedEffect(settings.isHapticFeedbackEnabled) {
        haptic.isEnabled = settings.isHapticFeedbackEnabled
    }

    val isDarkTheme = if (followSystem) {
        isSystemInDarkTheme()
    } else {
        darkThemeSetting
    }

    // The system bars follow the app's theme, not the device's: with the two disagreeing, the
    // status icons were drawn in the device's colour over the app's opposite background.
    SystemBarAppearance(darkTheme = isDarkTheme)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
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

    val shellNav = remember { ShellNavState() }

    BulbousTheme(darkTheme = isDarkTheme) {
        CompositionLocalProvider(LocalAppLocale provides settings.languageTag) {
            key(settings.languageTag) {
                val isInitializing by viewModel.isInitializing.collectAsState()
                val reduceMotion = LocalReduceMotion.current

                // Internal onboarding flow state. Keyed on the persisted flag so a restart re-derives the
                // step from the LOADED settings instead of freezing the pre-load default (which sent every
                // restart back into onboarding).
                var onboardingStep by remember(settings.isOnboardingCompleted) {
                    mutableStateOf(if (settings.isOnboardingCompleted) "none" else "onboarding")
                }

                // Set onboarding flag when entering setup flow to prevent auto-discovery conflicts.
                // LaunchedEffect (not a bare call in composition): fires once per state transition
                // instead of on every recomposition until the async settings write lands. Guarded on
                // initialization: a write from the pre-load default state would overwrite the stored
                // settings (rooms, homes, activeHomeId) before they are ever read back.
                LaunchedEffect(onboardingStep, settings.isInOnboarding, isInitializing) {
                    if (!isInitializing && onboardingStep == "onboarding" && !settings.isInOnboarding) {
                        viewModel.updateSettings { it.copy(isInOnboarding = true) }
                    }
                }

                // Main content is a plain flat background — no ambient gradient wash. Glass stays
                // scoped to dialogs (the `isGlassmorphismEnabled` setting controls blur intensity via
                // [LocalHazeState]); this root is the blur SOURCE and `OneUiDialog` the only consumer.
                val hazeState = rememberHazeState(blurEnabled = settings.isGlassmorphismEnabled)

                CompositionLocalProvider(LocalHazeState provides hazeState) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .hazeSource(state = hazeState)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                // The app's ONE inset authority: every screen below gets status bar +
                                // navigation bar clearance here, so no screen may pad those bars again
                                // (zero on desktop, which is why the layout there is unchanged).
                                .windowInsetsPadding(WindowInsets.systemBars)
                        ) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when {
                                    isInitializing -> {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator()
                                        }
                                    }

                                    !settings.isOnboardingCompleted -> {
                                        // Pre-nav linear flow: no shell until onboarding completes.
                                        AnimatedContent(
                                            targetState = onboardingStep,
                                            modifier = Modifier.fillMaxSize(),
                                            transitionSpec = {
                                                when {
                                                    reduceMotion -> fadeIn() togetherWith fadeOut()
                                                    targetState == "scanning" && initialState == "onboarding" ->
                                                        (slideInHorizontally { it } + fadeIn()) togetherWith
                                                            (slideOutHorizontally { -it } + fadeOut())
                                                    else ->
                                                        (fadeIn() + slideInHorizontally { it }) togetherWith
                                                            (fadeOut() + slideOutHorizontally { -it })
                                                }
                                            },
                                            label = "onboarding",
                                            contentAlignment = Alignment.Center
                                        ) { step ->
                                            when (step) {
                                                "scanning" -> {
                                                    AppBackHandler { onboardingStep = "onboarding" }
                                                    ScanningScreen(
                                                        viewModel = viewModel,
                                                        onComplete = {
                                                            viewModel.completeOnboarding()
                                                            onboardingStep = "none"
                                                        }
                                                    )
                                                }
                                                else -> {
                                                    OnboardingScreen(
                                                        onStartDiscovery = { onboardingStep = "scanning" },
                                                        onSkip = {
                                                            viewModel.completeOnboarding()
                                                            onboardingStep = "none"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    else -> AppShell(
                                        viewModel = viewModel,
                                        themeViewModel = themeViewModel,
                                        nav = shellNav
                                    )
                                }
                            }

                            ErrorSurface(
                                error = error,
                                onDismiss = { viewModel.clearError() }
                            )
                        }

                        // ONE dialog host for the whole app (onboarding included), inside the haze
                        // provider so glass dialogs can still blur the content behind them.
                        DialogHost()
                    }
                }
            }
        }
    }
}
