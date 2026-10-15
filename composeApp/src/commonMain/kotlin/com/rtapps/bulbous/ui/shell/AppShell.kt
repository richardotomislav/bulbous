package com.rtapps.bulbous.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.screens.BulbControlScreen
import com.rtapps.bulbous.ui.screens.LucesScreen
import com.rtapps.bulbous.ui.screens.LucesSelectionState
import com.rtapps.bulbous.ui.screens.ManageScreen
import com.rtapps.bulbous.ui.screens.ScheduleEditorScreen
import com.rtapps.bulbous.ui.screens.SchedulesScreen
import com.rtapps.bulbous.ui.screens.SettingsScreen
import com.rtapps.bulbous.ui.theme.LocalReduceMotion
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.AppBackHandler
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.nav_lights
import bulbous.composeapp.generated.resources.nav_settings
import bulbous.composeapp.generated.resources.quick_actions
import org.jetbrains.compose.resources.stringResource

/** Bottom-bar height plus breathing room: scrollable tab content reserves this. */
val ShellBarClearance: Dp = 96.dp

/** What the shell is showing right now: a root tab, or a pushed route on top of one. */
private sealed interface ShellDestination {
    data class Tab(val tab: ShellTab) : ShellDestination
    data class Pushed(val route: ShellRoute) : ShellDestination
}

/**
 * The app shell: 2 tabs (Luces | Ajustes) with a center quick-actions button, Control and
 * Manage as pushed routes, and a bottom bar that leaves the screen while a pushed route is
 * showing (prototype finding: a live bar under a pushed screen reads as a second nav layer).
 * Onboarding/scanning stay outside — see `App`.
 *
 * It is also the app's one [SharedTransitionLayout]: the Luces row glow and the Control hero are
 * the two ends of the hero morph (ADR-0001), and shared elements only resolve inside one scope.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun AppShell(
    viewModel: BulbViewModel,
    themeViewModel: ThemeViewModel,
    modifier: Modifier = Modifier,
    // Hoisted so a language switch (which re-keys the content below `App`) does not drop the
    // user back to the Luces tab; the default keeps the shell self-contained for other callers.
    nav: ShellNavState = remember { ShellNavState() }
) {
    SharedTransitionLayout(modifier = modifier) {
        AppShellContent(viewModel, themeViewModel, nav)
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
private fun SharedTransitionScope.AppShellContent(
    viewModel: BulbViewModel,
    themeViewModel: ThemeViewModel,
    nav: ShellNavState
) {
    val selection = remember { LucesSelectionState() }
    var quickActionsOpen by remember { mutableStateOf(false) }

    val destination: ShellDestination =
        nav.current?.let(ShellDestination::Pushed) ?: ShellDestination.Tab(nav.tab)

    // Android back: pushed route -> pop; other tab -> Luces; selection -> leave selection;
    // Luces root -> system default (exit).
    val popRoute: () -> Unit = {
        nav.current?.let { route ->
            if (route is ShellRoute.Control) viewModel.selectBulb(null)
            nav.popIfCurrent(route)
        }
    }
    AppBackHandler(enabled = nav.current != null) { popRoute() }
    AppBackHandler(enabled = nav.current == null && !selection.isActive && nav.tab != ShellTab.Luces) {
        nav.selectTab(ShellTab.Luces)
    }
    AppBackHandler(enabled = nav.current == null && selection.isActive) { selection.clear() }

    val reduceMotion = LocalReduceMotion.current
    val motionScheme = MaterialTheme.motionScheme
    // Screen-level swaps use the scheme's SLOW specs. Measured on the S25 at a 10x animator scale:
    // with the default specs a whole-screen change finishes in about 60-90ms, which the eye reads
    // as a snap (the outgoing frame is gone before it registers). Micro-interactions inside a
    // screen keep the default/fast specs — only a destination change pays the longer one.
    val slide: FiniteAnimationSpec<IntOffset> = motionScheme.slowSpatialSpec()
    val scale: FiniteAnimationSpec<Float> = motionScheme.slowSpatialSpec()
    val fade: FiniteAnimationSpec<Float> = motionScheme.slowEffectsSpec()

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = destination,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val pushing = initialState is ShellDestination.Tab && targetState is ShellDestination.Pushed
                val popping = initialState is ShellDestination.Pushed && targetState is ShellDestination.Tab
                val tabSwap = initialState is ShellDestination.Tab && targetState is ShellDestination.Tab
                when {
                    reduceMotion -> fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    // M3 shared-axis X: both tabs travel together, so a tab change reads as
                    // movement. A cross-fade in place was reported as "no animation" — nothing
                    // moves, so there is nothing for the eye to follow.
                    tabSwap -> {
                        val forward = (targetState as ShellDestination.Tab).tab.ordinal >
                            (initialState as ShellDestination.Tab).tab.ordinal
                        val shift = if (forward) 1 else -1
                        (
                            slideInHorizontally(slide) { shift * it / 3 } + fadeIn(fade)
                            ) togetherWith (
                            slideOutHorizontally(slide) { -shift * it / 3 } + fadeOut(fade)
                            )
                    }
                    pushing -> (
                        slideInHorizontally(slide) { it / 4 } +
                            fadeIn(fade) +
                            scaleIn(initialScale = 0.94f, animationSpec = scale)
                        ) togetherWith (
                        fadeOut(fade) +
                            scaleOut(targetScale = 0.98f, animationSpec = scale)
                        )
                    popping -> (
                        slideInHorizontally(slide) { -it / 4 } +
                            fadeIn(fade) +
                            scaleIn(initialScale = 0.98f, animationSpec = scale)
                        ) togetherWith (
                        slideOutHorizontally(slide) { it } +
                            fadeOut(fade)
                        )
                    else -> (
                        fadeIn(fade) + scaleIn(initialScale = 0.96f, animationSpec = scale)
                        ) togetherWith (
                        fadeOut(fade) + scaleOut(targetScale = 0.96f, animationSpec = scale)
                        )
                }
            },
            label = "shellDestination"
        ) { shown ->
            // The screen transition itself: each screen also receives this scope so a shared
            // element can follow the row it was opened from.
            val screenVisibility = this
            when (shown) {
                is ShellDestination.Tab -> when (shown.tab) {
                    ShellTab.Luces -> LucesScreen(
                        viewModel = viewModel,
                        selection = selection,
                        animatedVisibilityScope = screenVisibility,
                        onEntityClick = { entity ->
                            viewModel.selectBulb(entity)
                            nav.push(ShellRoute.Control(entity.mac))
                        },
                        onSelectionControl = { macs -> nav.push(ShellRoute.Control(macs)) },
                        onSetupClick = { nav.push(ShellRoute.Manage(ManageSection.AddBulbs)) },
                        onManageClick = { nav.push(ShellRoute.Manage()) },
                        bottomContentPadding = ShellBarClearance
                    )

                    ShellTab.Ajustes -> SettingsScreen(
                        viewModel = viewModel,
                        themeViewModel = themeViewModel,
                        bottomContentPadding = ShellBarClearance,
                        onOpenSchedules = { nav.push(ShellRoute.Schedules) }
                    )
                }

                is ShellDestination.Pushed -> when (val route = shown.route) {
                    is ShellRoute.Control -> BulbControlScreen(
                        viewModel = viewModel,
                        targetMacs = route.macs,
                        animatedVisibilityScope = screenVisibility,
                        onBack = {
                            viewModel.selectBulb(null)
                            nav.popIfCurrent(route)
                        },
                        onSchedule = { target ->
                            nav.push(ShellRoute.ScheduleEditor(schedule = null, target = target))
                        }
                    )

                    is ShellRoute.Manage -> ManageScreen(
                        viewModel = viewModel,
                        startSection = route.section,
                        onBack = { nav.popIfCurrent(route) }
                    )

                    is ShellRoute.Schedules -> SchedulesScreen(
                        viewModel = viewModel,
                        onBack = { nav.popIfCurrent(route) },
                        onNewSchedule = {
                            nav.push(ShellRoute.ScheduleEditor(schedule = null, target = null))
                        },
                        onEditSchedule = { schedule ->
                            nav.push(ShellRoute.ScheduleEditor(schedule = schedule, target = null))
                        }
                    )

                    is ShellRoute.ScheduleEditor -> ScheduleEditorScreen(
                        viewModel = viewModel,
                        schedule = route.schedule,
                        initialTarget = route.target,
                        onBack = { nav.popIfCurrent(route) }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !nav.isPushed,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            ShellBottomBar(
                selected = nav.tab,
                onSelect = { nav.selectTab(it) },
                onQuickActions = { quickActionsOpen = true }
            )
        }
    }

    if (quickActionsOpen) {
        QuickActionsSheet(
            viewModel = viewModel,
            onDismiss = { quickActionsOpen = false }
        )
    }
}

/** Luces | center quick-actions | Ajustes. */
@Composable
private fun ShellBottomBar(
    selected: ShellTab,
    onSelect: (ShellTab) -> Unit,
    onQuickActions: () -> Unit
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        ShellTabItem(
            selected = selected == ShellTab.Luces,
            label = stringResource(Res.string.nav_lights),
            icon = { tabIcon(Icons.Filled.Lightbulb, selected == ShellTab.Luces) },
            onClick = { onSelect(ShellTab.Luces) }
        )
        QuickActionsButton(onClick = onQuickActions)
        ShellTabItem(
            selected = selected == ShellTab.Ajustes,
            label = stringResource(Res.string.nav_settings),
            icon = { tabIcon(Icons.Filled.Settings, selected == ShellTab.Ajustes) },
            onClick = { onSelect(ShellTab.Ajustes) }
        )
    }
}

@Composable
private fun RowScope.ShellTabItem(
    selected: Boolean,
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick = {
            haptic.clickFeedback()
            onClick()
        },
        icon = icon,
        label = { Text(label) }
    )
}

@Composable
private fun tabIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean
) {
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "shellTabTint"
    )
    Icon(icon, contentDescription = null, tint = tint)
}

/** Center slot: opens the quick-actions sheet, with an expressive spring on press. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.QuickActionsButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "quickActionsPress"
    )

    FilledIconButton(
        onClick = {
            haptic.mediumFeedback()
            onClick()
        },
        modifier = Modifier
            .align(Alignment.CenterVertically)
            .padding(horizontal = Spacing.XS)
            .size(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = CircleShape,
        interactionSource = interactionSource,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Icon(Icons.Filled.Bolt, contentDescription = stringResource(Res.string.quick_actions))
    }
}
