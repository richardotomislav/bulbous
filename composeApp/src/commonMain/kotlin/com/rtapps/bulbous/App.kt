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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rtapps.bulbous.ui.components.FloatingPillNav
import com.rtapps.bulbous.ui.components.FloatingPillNavClearance
import com.rtapps.bulbous.ui.components.LocalHazeState
import com.rtapps.bulbous.ui.components.PillNavHideTravelPx
import com.rtapps.bulbous.ui.components.PillNavTab
import com.rtapps.bulbous.ui.components.rememberPillNavScrollConnection
import com.rtapps.bulbous.ui.screens.BulbControlScreen
import com.rtapps.bulbous.ui.screens.BulbListScreen
import com.rtapps.bulbous.ui.screens.ManageBulbsScreen
import com.rtapps.bulbous.ui.screens.OnboardingScreen
import com.rtapps.bulbous.ui.screens.ScanningScreen
import com.rtapps.bulbous.ui.screens.SettingsScreen
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.util.AppBackHandler
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.nav_lights
import bulbous.composeapp.generated.resources.nav_manage
import bulbous.composeapp.generated.resources.nav_settings

/**
 * Root composable for the WiZ Controller app.
 *
 * Navigation shape: pre-nav onboarding/scanning flow (linear, no pill) followed by
 * [MainScaffold] — a floating-pill tab host (Lights / Manage / Settings) with a single
 * DETAIL push (BulbControlScreen) layered over the Lights tab. `selectedBulb` in
 * [BulbViewModel] remains the single source of truth for the detail push (unchanged from
 * before this restructure); [PillNavTab] is new local UI state for the 3 tab destinations.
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
        val isInitializing by viewModel.isInitializing.collectAsState()

        // Internal onboarding flow state
        var onboardingStep by remember { mutableStateOf(if (settings.isOnboardingCompleted) "none" else "onboarding") }

        // Set onboarding flag when entering setup flow to prevent auto-discovery conflicts.
        // LaunchedEffect (not a bare call in composition): fires once per state transition
        // instead of on every recomposition until the async settings write lands.
        androidx.compose.runtime.LaunchedEffect(onboardingStep, settings.isInOnboarding) {
            if (onboardingStep == "onboarding" && !settings.isInOnboarding) {
                viewModel.updateSettings(settings.copy(isInOnboarding = true))
            }
        }

        // Main content is a plain flat background — NO ambient gradient wash here.
        // Glassmorphism is scoped to dialogs/contextual floating elements only (design
        // spec: "glass only on dialogs and contextual menus, never on main content
        // containers") — the floating pill nav qualifies as the latter. The
        // `isGlassmorphismEnabled` setting controls blur intensity (on = real backdrop
        // blur, off = flat translucent fallback) via [LocalHazeState] and both
        // `OneUiDialog` and `FloatingPillNav`'s use of it.
        val hazeState = rememberHazeState(blurEnabled = settings.isGlassmorphismEnabled)

        CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .hazeSource(state = hazeState)
        ) {
            if (isInitializing) {
                // Show a simple loading indicator or splash during initial load
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (!settings.isOnboardingCompleted) {
                // Pre-nav linear flow: no floating pill until onboarding completes.
                AnimatedContent(
                    targetState = onboardingStep,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if (targetState == "scanning" && initialState == "onboarding") {
                            (slideInHorizontally { it } + fadeIn()) togetherWith
                                     (slideOutHorizontally { -it } + fadeOut())
                        } else {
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
            } else {
                MainScaffold(viewModel = viewModel, themeViewModel = themeViewModel, settings = settings)
            }
        }
        }
    }
}

/**
 * Post-onboarding shell: hosts the 3 tabs (Lights / Manage / Settings) behind the
 * floating pill nav, plus the single DETAIL push (BulbControlScreen) over the Lights
 * tab. The pill hides whenever a detail screen is showing.
 */
@Composable
private fun MainScaffold(
    viewModel: BulbViewModel,
    themeViewModel: ThemeViewModel,
    settings: com.rtapps.bulbous.model.AppSettings
) {
    val selectedBulb by viewModel.selectedBulb.collectAsState()
    var tab by remember { mutableStateOf(PillNavTab.Lights) }
    var startOnAddTab by remember { mutableStateOf(false) }

    val isDetailShown = selectedBulb != null
    val pillVisible = !isDetailShown

    // Hide-on-scroll-down / reveal-on-scroll-up: each tab screen's own scrollable
    // (LazyColumn / verticalScroll) feeds this connection via `pillNavConnection`,
    // driving the pill's offset+alpha animation in [FloatingPillNav].
    val (pillScrollConnection, pillHideOffsetPx) = rememberPillNavScrollConnection()
    val pillHideProgress = (pillHideOffsetPx() / PillNavHideTravelPx).coerceIn(0f, 1f)

    // Back handling priority (single source of truth): detail -> list; non-Lights tab -> Lights; Lights root -> exit (unhandled, propagates).
    AppBackHandler(enabled = isDetailShown) { viewModel.selectBulb(null) }
    AppBackHandler(enabled = !isDetailShown && tab != PillNavTab.Lights) { tab = PillNavTab.Lights }

    Box(modifier = Modifier.fillMaxSize()) {
        // Tabs stay alive simultaneously (visibility toggled, not composed/disposed on
        // switch) so each tab's internal state — scroll position, dropdown/segmented-tab
        // state, etc. — survives switching away and back. Cheaper than movableContentOf
        // gymnastics and doesn't depend on `rememberSaveable` (unavailable in this KMP
        // module's commonMain — see build notes). The detail push (control screen) is
        // the only screen that still animates in/out via AnimatedContent, since it's a
        // true stack push over the Lights tab rather than a sibling tab switch.
        TabHost(
            visible = !isDetailShown && tab == PillNavTab.Lights,
            zIndex = if (tab == PillNavTab.Lights) 1f else 0f
        ) {
            BulbListScreen(
                viewModel = viewModel,
                onBulbClick = { viewModel.selectBulb(it) },
                onSettingsClick = { tab = PillNavTab.Settings },
                onSetupClick = {
                    startOnAddTab = true
                    tab = PillNavTab.Manage
                },
                onManageClick = {
                    startOnAddTab = false
                    tab = PillNavTab.Manage
                },
                bottomContentPadding = FloatingPillNavClearance,
                pillNavConnection = pillScrollConnection
            )
        }
        TabHost(
            visible = !isDetailShown && tab == PillNavTab.Manage,
            zIndex = if (tab == PillNavTab.Manage) 1f else 0f
        ) {
            ManageBulbsScreen(
                viewModel = viewModel,
                startOnAddTab = startOnAddTab,
                onBack = { tab = PillNavTab.Lights },
                bottomContentPadding = FloatingPillNavClearance,
                pillNavConnection = pillScrollConnection
            )
        }
        TabHost(
            visible = !isDetailShown && tab == PillNavTab.Settings,
            zIndex = if (tab == PillNavTab.Settings) 1f else 0f
        ) {
            SettingsScreen(
                themeViewModel = themeViewModel,
                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                onGlassmorphismEnabledChange = { viewModel.setGlassmorphismEnabled(it) },
                isHapticFeedbackEnabled = settings.isHapticFeedbackEnabled,
                onHapticFeedbackEnabledChange = { viewModel.setHapticFeedbackEnabled(it) },
                onBack = { tab = PillNavTab.Lights },
                bottomContentPadding = FloatingPillNavClearance,
                pillNavConnection = pillScrollConnection
            )
        }

        // Detail push: true stack navigation over the tabs, so it keeps the slide
        // in/out transition and is the only piece still using AnimatedContent.
        AnimatedContent(
            targetState = isDetailShown,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally { it } + fadeIn()) togetherWith
                             (slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                             (slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "detailPush",
            contentAlignment = Alignment.Center
        ) { showDetail ->
            if (showDetail) {
                val mac = selectedBulb?.mac
                if (mac != null) {
                    BulbControlScreen(
                        viewModel = viewModel,
                        bulbMac = mac,
                        onBack = { viewModel.selectBulb(null) }
                    )
                }
            }
        }

        FloatingPillNav(
            selectedTab = tab,
            onTabSelected = { newTab ->
                if (newTab == PillNavTab.Manage) startOnAddTab = false
                tab = newTab
            },
            visible = pillVisible,
            hideProgress = pillHideProgress,
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            labelLights = stringResource(Res.string.nav_lights),
            labelManage = stringResource(Res.string.nav_manage),
            labelSettings = stringResource(Res.string.nav_settings),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * Keeps [content] composed at all times (never disposed on tab switch) so its
 * internal `remember`ed state — scroll position, in-screen segmented-tab index,
 * dropdown menus, etc. — survives switching to another tab and back. Hidden tabs
 * are laid out at zero size (so they neither draw nor receive input) while staying
 * composed; only the currently selected tab is full-size and interactable.
 */
@Composable
private fun TabHost(
    visible: Boolean,
    zIndex: Float,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .zIndex(zIndex)
            .then(if (visible) Modifier.fillMaxSize() else Modifier.size(0.dp))
            .clipToBounds()
    ) {
        content()
    }
}
