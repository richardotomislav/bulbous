@file:SuppressLint("RestrictedApi")
package com.rtapps.bulbous.widget

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Alignment.Companion.CenterHorizontally
import androidx.glance.layout.Alignment.Companion.CenterVertically
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rtapps.bulbous.MainActivity
import com.rtapps.bulbous.R
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.ui.theme.BulbousCardRadius
import com.rtapps.bulbous.ui.theme.BulbousCompactRadius
import com.rtapps.bulbous.ui.theme.BulbousLargeRadius
import com.rtapps.bulbous.ui.theme.Spacing
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

// ── Colors ────────────────────────────────────────────────────────────────
// The widget is an app surface on the home screen, so it paints the same M3 baseline schemes
// BulbousTheme() installs instead of a private dark-only palette (the retired amber included).
// Glance composes outside MaterialTheme, so both schemes are read as plain functions and paired
// per mode: DayNightColorProvider picks the day or night role from the host's own configuration.
private val LightScheme = lightColorScheme()
private val DarkScheme = darkColorScheme()

private fun themeColor(role: (ColorScheme) -> Color): ColorProvider =
    DayNightColorProvider(day = role(LightScheme), night = role(DarkScheme))

private val BgColor = themeColor { it.surface }
private val CardBgOn = themeColor { it.primaryContainer }
private val CardBgOff = themeColor { it.surfaceVariant }
private val TextPrimary = themeColor { it.onSurface }
private val TextSecondary = themeColor { it.onSurfaceVariant }
private val AccentColor = themeColor { it.primary }

/** Below this the widget is too narrow for the count and for full-size rows. */
private val NarrowWidth = 120.dp

/** Below this the widget is a single row of cells, so rows tighten up. */
private val ShortHeight = 120.dp

/**
 * Glance-based home screen widget for the active home's bulbs and rooms (visible set from
 * [BulbActionsFacade], in the active home's custom order like the Luces screen).
 *
 * The layout is planned from the size the launcher actually provided ([widgetLayoutPlan]), so it
 * only ever renders whole rows - a half-visible row at the bottom edge was the device-confirmed
 * bug. Every tappable element carries an explicit content description for TalkBack, and the name
 * of every row and tile ellipsizes (Glance's own `Glance.AppWidget.Text` style).
 */
class BulbousWidget : GlanceAppWidget(), KoinComponent {

    override val sizeMode: SizeMode = SizeMode.Exact

    private val facade: BulbActionsFacade by inject()
    // isScanning/isInitialized and the active home's custom order aren't part of the facade's
    // toggle/filter surface.
    private val repository: BulbRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Cold start: until the repository has loaded the persisted bulbs the visible set is
        // empty, which used to paint "No bulbs found / Tap to scan" over a home full of bulbs.
        facade.awaitReady()
        val settings = repository.settings.value
        val customOrder = settings.homes
            .find { it.id == settings.activeHomeId }
            ?.customOrder
            .orEmpty()
        val bulbs = facade.visibleEntitiesNow()

        provideContent {
            val size = LocalSize.current
            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(BgColor)
                        .cornerRadius(BulbousCardRadius)
                ) {
                    when {
                        !repository.isInitialized.value ->
                            StatusWidgetContent(context, R.string.widget_loading)
                        repository.isScanning.value ->
                            StatusWidgetContent(context, R.string.scanning)
                        bulbs.isEmpty() ->
                            ErrorWidgetContent(context)
                        else ->
                            BulbousWidgetContent(context, bulbs, customOrder, size.width, size.height)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusWidgetContent(context: Context, textRes: Int) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_bulb),
            contentDescription = null,
            modifier = GlanceModifier.size(32.dp),
            colorFilter = androidx.glance.ColorFilter.tint(AccentColor)
        )
        Spacer(modifier = GlanceModifier.height(Spacing.XS))
        Text(
            text = context.getString(textRes),
            style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        )
    }
}

@Composable
private fun BulbousWidgetContent(
    context: Context,
    bulbs: List<WizBulb>,
    customOrder: List<String>,
    width: Dp,
    height: Dp
) {
    val isNarrow = width < NarrowWidth
    val isCompact = isNarrow || height < ShortHeight
    val outerPadding = if (isNarrow) Spacing.XXS else Spacing.XS
    val gap = Spacing.XXS
    val plan = widgetLayoutPlan(width, height, outerPadding, gap)
    // Only whole rows: everything past them would be cut off at the widget's edge.
    val shown = bulbs.inUserOrder(customOrder).take(plan.rows * plan.columns)

    Column(modifier = GlanceModifier.fillMaxSize().padding(outerPadding)) {
        if (plan.showHeader) {
            WidgetHeader(context, bulbs, showCount = !isNarrow)
            Spacer(modifier = GlanceModifier.height(gap))
        }
        if (plan.columns > 1) {
            TileRows(context, shown, plan.columns)
        } else {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = CenterVertically
            ) {
                shown.forEachIndexed { index, bulb ->
                    if (index > 0) Spacer(modifier = GlanceModifier.height(gap))
                    BulbRow(context, bulb, isCompact)
                }
            }
        }
    }
}

/**
 * The active home's order, as the app's own screens apply it: entities the user never ordered sink
 * to the bottom (reachable first), so the widget matches the Luces list instead of sorting rooms
 * first on its own.
 */
private fun List<WizBulb>.inUserOrder(customOrder: List<String>): List<WizBulb> =
    if (customOrder.isEmpty()) {
        sortedByDescending { it.isOnline }
    } else {
        val order = customOrder.withIndex().associate { it.value to it.index }
        sortedWith(
            compareBy<WizBulb> { order[it.mac] ?: Int.MAX_VALUE }
                .thenByDescending { it.isOnline }
                .thenBy { it.displayName }
        )
    }

@Composable
private fun WidgetHeader(context: Context, bulbs: List<WizBulb>, showCount: Boolean) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(horizontal = Spacing.Tight)
            .clickable(actionStartActivity<MainActivity>())
            .semantics { contentDescription = context.getString(R.string.widget_a11y_open_app) },
        verticalAlignment = CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_bulb),
            contentDescription = null,
            modifier = GlanceModifier.size(18.dp),
            colorFilter = androidx.glance.ColorFilter.tint(AccentColor)
        )
        Spacer(modifier = GlanceModifier.width(Spacing.XXS))
        Text(
            text = context.getString(R.string.app_name),
            style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        if (showCount) {
            Text(
                text = headerCount(context, bulbs),
                style = TextStyle(color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            )
        }
    }
}

/**
 * "<on> of <total> on" over the reachable physical bulbs: an unreachable bulb's cached state is
 * not a state, and counting it as "off" is what made a working home read "0/4 on".
 */
private fun headerCount(context: Context, bulbs: List<WizBulb>): String {
    val physical = bulbs.physical()
    val reachable = physical.filter { it.isOnline }
    return if (physical.isNotEmpty() && reachable.isEmpty()) {
        context.getString(R.string.bulb_offline)
    } else {
        context.getString(R.string.bulbs_on_off, reachable.count { it.state }, reachable.size)
    }
}

@Composable
private fun TileRows(context: Context, bulbs: List<WizBulb>, columns: Int) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = CenterVertically
    ) {
        bulbs.chunked(columns).forEach { row ->
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                row.forEach { bulb ->
                    Box(modifier = GlanceModifier.defaultWeight()) { BulbTile(context, bulb) }
                }
                // Keep a short last row's tiles from stretching across the widget.
                repeat(columns - row.size) { Spacer(modifier = GlanceModifier.defaultWeight()) }
            }
        }
    }
}

@Composable
private fun ErrorWidgetContent(context: Context) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionRunCallback<RefreshAction>())
            .semantics { contentDescription = context.getString(R.string.widget_a11y_scan_now) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = CenterHorizontally
    ) {
        Text(
            text = context.getString(R.string.no_bulbs_found),
            style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = context.getString(R.string.tap_to_scan),
            style = TextStyle(color = TextSecondary, fontSize = 11.sp)
        )
    }
}

@Composable
private fun BulbRow(context: Context, bulb: WizBulb, isCompact: Boolean) {
    val isOn = bulb.state && bulb.isOnline
    val displayName = if (bulb.isRoom && isCompact) {
        context.getString(R.string.widget_room_suffix, bulb.displayName)
    } else {
        bulb.displayName
    }
    val stateText = stateLine(context, bulb, markRoom = !isCompact)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(RowHeight)
            .background(if (isOn) CardBgOn else CardBgOff)
            .cornerRadius(BulbousCompactRadius)
            .padding(horizontal = if (isCompact) Spacing.XS else Spacing.SM)
            .clickable(
                actionRunCallback<ToggleBulbAction>(
                    actionParametersOf(ToggleBulbAction.MAC_KEY to bulb.mac)
                )
            )
            .semantics { contentDescription = toggleDescription(context, bulb, displayName, stateText) },
        verticalAlignment = CenterVertically
    ) {
        Image(
            provider = ImageProvider(if (isOn) R.drawable.ic_bulb else R.drawable.ic_bulb_outline),
            contentDescription = null, // decorative: the row itself carries the accessible label
            modifier = GlanceModifier.size(if (isCompact) 18.dp else 24.dp),
            colorFilter = androidx.glance.ColorFilter.tint(if (isOn) AccentColor else TextSecondary)
        )

        Spacer(modifier = GlanceModifier.width(if (isCompact) Spacing.XS else Spacing.SM))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = displayName,
                style = TextStyle(
                    color = if (bulb.isOnline) TextPrimary else TextSecondary,
                    fontSize = if (isCompact) 13.sp else 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = stateText,
                style = TextStyle(color = TextSecondary, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

/**
 * The state line under a bulb/room name - and what [toggleDescription] repeats, so the spoken
 * state cannot drift from the printed one (the room dimming % it used to announce is never shown).
 *
 * @param markRoom the name does not say "(Room)" itself, so the state line has to.
 */
private fun stateLine(context: Context, bulb: WizBulb, markRoom: Boolean): String = when {
    !bulb.isOnline ->
        context.getString(R.string.bulb_offline)
    bulb.isRoom && markRoom ->
        context.getString(if (bulb.state) R.string.widget_room_state_on else R.string.widget_room_state_off)
    bulb.isRoom ->
        context.getString(if (bulb.state) R.string.state_on else R.string.state_off)
    bulb.state ->
        "${bulb.dimming}%"
    else ->
        context.getString(R.string.bulb_off)
}

/** TalkBack label for a tappable bulb/room: the name and state the surface shows, plus the action. */
private fun toggleDescription(context: Context, bulb: WizBulb, name: String, state: String): String =
    context.getString(
        R.string.widget_a11y_entity,
        name,
        state,
        context.getString(
            if (bulb.state && bulb.isOnline) R.string.action_turn_off else R.string.action_turn_on
        )
    )

@Composable
private fun BulbTile(context: Context, bulb: WizBulb) {
    val isOn = bulb.state && bulb.isOnline
    val displayName = if (bulb.isRoom) {
        context.getString(R.string.widget_room_suffix, bulb.displayName)
    } else {
        bulb.displayName
    }
    val stateText = stateLine(context, bulb, markRoom = false)

    Box(
        modifier = GlanceModifier
            .height(TileHeight)
            .padding(Spacing.XXS)
            .background(if (isOn) CardBgOn else CardBgOff)
            .cornerRadius(BulbousLargeRadius)
            .clickable(
                actionRunCallback<ToggleBulbAction>(
                    actionParametersOf(ToggleBulbAction.MAC_KEY to bulb.mac)
                )
            )
            .semantics { contentDescription = toggleDescription(context, bulb, displayName, stateText) },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = GlanceModifier.padding(Spacing.XS),
            horizontalAlignment = CenterHorizontally,
            verticalAlignment = CenterVertically
        ) {
            Image(
                provider = ImageProvider(if (isOn) R.drawable.ic_bulb else R.drawable.ic_bulb_outline),
                contentDescription = null, // decorative: the tile itself carries the accessible label
                modifier = GlanceModifier.size(24.dp),
                colorFilter = androidx.glance.ColorFilter.tint(if (isOn) AccentColor else TextSecondary)
            )
            Spacer(modifier = GlanceModifier.height(Spacing.Tight))
            Text(
                text = displayName,
                style = TextStyle(
                    color = if (bulb.isOnline) TextPrimary else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
            Text(
                text = stateText,
                style = TextStyle(color = TextSecondary, fontSize = 10.sp),
                maxLines = 1
            )
        }
    }
}
