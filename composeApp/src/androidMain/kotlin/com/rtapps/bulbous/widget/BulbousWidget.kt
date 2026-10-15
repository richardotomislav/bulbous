@file:SuppressLint("RestrictedApi")
package com.rtapps.bulbous.widget

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rtapps.bulbous.R
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.widget.RefreshAction
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

import androidx.compose.ui.unit.Dp
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.lazy.GridCells
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.LazyVerticalGrid
import androidx.glance.appwidget.lazy.items

import androidx.glance.action.actionStartActivity
import com.rtapps.bulbous.MainActivity
import com.rtapps.bulbous.ui.theme.Spacing
import androidx.glance.layout.Alignment.Companion.CenterVertically
import androidx.glance.layout.Alignment.Companion.CenterHorizontally
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics

// ── Colors (dark-only for widget, matching app theme) ──────────────────
// We use ColorProvider which can handle light/dark, but for now we match the app's dark aesthetic
private val BgColor = ColorProvider(Color(0xFF161622))
private val CardBgActive = ColorProvider(Color(0xFF33334D))
private val CardBgInactive = ColorProvider(Color(0xFF1E1E2E))
private val TextPrimary = ColorProvider(Color.White)
private val TextSecondary = ColorProvider(Color(0xFF9999AA))
private val AmberColor = ColorProvider(Color(0xFFFFC107))

/**
 * Glance-based home screen widget for the active home's bulbs and rooms (visible set from
 * [BulbActionsFacade]).
 * Adaptive layout: Switches between List and Grid based on size.
 * Every tappable element carries an explicit content description for TalkBack.
 */
class BulbousWidget : GlanceAppWidget(), KoinComponent {

    override val sizeMode: SizeMode = SizeMode.Exact

    private val facade: BulbActionsFacade by inject()
    // isScanning isn't part of the facade's toggle/filter surface.
    private val repository: BulbRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bulbs = facade.visibleEntitiesNow()
        provideContent {
            val isScanning = repository.isScanning.value
            val size = LocalSize.current

            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(BgColor)
                        .cornerRadius(20.dp)
                ) {
                    when {
                        isScanning -> {
                            ScanningWidgetContent(context)
                        }
                        bulbs.isEmpty() -> {
                            ErrorWidgetContent(context)
                        }
                        else -> {
                            BulbousWidgetContent(context, bulbs, size.width, size.height)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanningWidgetContent(context: Context) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_bulb),
            contentDescription = null,
            modifier = GlanceModifier.size(32.dp),
            colorFilter = androidx.glance.ColorFilter.tint(AmberColor)
        )
        Spacer(modifier = GlanceModifier.height(Spacing.XS))
        Text(
            text = context.getString(R.string.scanning),
            style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        )
    }
}

@Composable
private fun BulbousWidgetContent(
    context: Context,
    bulbs: List<WizBulb>,
    width: Dp,
    height: Dp
) {
    val isNarrow = width < 120.dp
    val isShort = height < 120.dp
    
    val sortedBulbs = bulbs.sortedWith(
        compareBy<WizBulb> { !it.isRoom }
            .thenBy { it.displayName }
    )

    Column(modifier = GlanceModifier.fillMaxSize().padding(if (isNarrow) Spacing.XXS else Spacing.XS)) {
        // Compact Header - Clickable to open app
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Tight, vertical = Spacing.XXS)
                .clickable(actionStartActivity<MainActivity>())
                .semantics { contentDescription = context.getString(R.string.widget_a11y_open_app) },
            verticalAlignment = CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_bulb),
                contentDescription = null,
                modifier = GlanceModifier.size(if (isNarrow) 14.dp else 18.dp),
                colorFilter = androidx.glance.ColorFilter.tint(AmberColor)
            )
            Spacer(modifier = GlanceModifier.width(Spacing.XXS))
            Text(
                text = context.getString(R.string.app_name),
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = if (isNarrow) 12.sp else 14.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (!isNarrow) {
                val physicalBulbs = bulbs.physical()
                val onCount = physicalBulbs.count { it.state }
                Text(
                    text = context.getString(R.string.bulbs_on_off, onCount, physicalBulbs.size),
                    style = TextStyle(
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(Spacing.XXS))

        // Adaptive Content
        val isWide = width > 220.dp
        val isTall = height > 160.dp

        Box(modifier = GlanceModifier.fillMaxSize()) {
            if (isWide && !isTall) {
                BulbGridContent(context, sortedBulbs, cells = 3)
            } else if (isWide && isTall) {
                BulbGridContent(context, sortedBulbs, cells = 2)
            } else if (isNarrow && isShort) {
                BulbListContent(context, sortedBulbs, isCompact = true)
            } else {
                BulbListContent(context, sortedBulbs, isCompact = false)
            }
        }
    }
}

@Composable
private fun BulbListContent(context: Context, bulbs: List<WizBulb>, isCompact: Boolean) {
    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        items(bulbs) { bulb ->
            BulbRow(context, bulb, isCompact)
            Spacer(modifier = GlanceModifier.height(Spacing.XXS)) // Tight gaps
        }
    }
}

@Composable
private fun BulbGridContent(context: Context, bulbs: List<WizBulb>, cells: Int) {
    LazyVerticalGrid(
        gridCells = GridCells.Fixed(cells),
        modifier = GlanceModifier.fillMaxSize()
    ) {
        items(bulbs) { bulb ->
            BulbTile(context, bulb)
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
            style = TextStyle(color = AmberColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = context.getString(R.string.tap_to_scan),
            style = TextStyle(color = TextSecondary, fontSize = 11.sp)
        )
    }
}

@Composable
private fun BulbRow(context: Context, bulb: WizBulb, isCompact: Boolean) {
    val rowBg = if (bulb.state) CardBgActive else CardBgInactive
    val isRoom = bulb.isRoom
    val displayName = if (isRoom && isCompact) {
        context.getString(R.string.widget_room_suffix, bulb.displayName)
    } else {
        bulb.displayName
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(rowBg)
            .cornerRadius(12.dp)
            .padding(horizontal = if (isCompact) Spacing.XS else Spacing.SM, vertical = if (isCompact) Spacing.Tight else Spacing.Snug)
            .clickable(
                actionRunCallback<ToggleBulbAction>(
                    actionParametersOf(ToggleBulbAction.MAC_KEY to bulb.mac)
                )
            )
            .semantics { contentDescription = toggleDescription(context, bulb, displayName) },
        verticalAlignment = CenterVertically
    ) {
        Image(
            provider = ImageProvider(if (bulb.state) R.drawable.ic_bulb else R.drawable.ic_bulb_outline),
            contentDescription = null, // decorative: the row itself carries the accessible label
            modifier = GlanceModifier.size(if (isCompact) 18.dp else 24.dp),
            colorFilter = androidx.glance.ColorFilter.tint(if (bulb.state) AmberColor else TextSecondary)
        )

        Spacer(modifier = GlanceModifier.width(if (isCompact) Spacing.XS else Spacing.SM))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = displayName,
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = if (isCompact) 13.sp else 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            if (!isCompact) {
                val subtitleText = if (isRoom) {
                    context.getString(
                        if (bulb.state) R.string.widget_room_state_on else R.string.widget_room_state_off
                    )
                } else {
                    if (bulb.state) "${bulb.dimming}%" else context.getString(R.string.bulb_off)
                }
                Text(
                    text = subtitleText,
                    style = TextStyle(color = TextSecondary, fontSize = 11.sp)
                )
            }
        }

        if (!isCompact) {
            Box(
                modifier = GlanceModifier
                    .background(if (bulb.state) ColorProvider(Color(0x33FFC107)) else CardBgInactive)
                    .cornerRadius(8.dp)
                    .padding(horizontal = Spacing.XS, vertical = Spacing.XXS)
            ) {
                Text(
                    text = context.getString(if (bulb.state) R.string.state_on else R.string.state_off),
                    style = TextStyle(
                        color = if (bulb.state) AmberColor else TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

/**
 * TalkBack label for a tappable bulb/room: the name as shown in this layout (rooms carry the
 * "Room" suffix in the compact layouts) plus the state the row shows.
 */
private fun toggleDescription(context: Context, bulb: WizBulb, name: String): String =
    if (bulb.state) {
        context.getString(R.string.widget_a11y_entity_on, name, bulb.dimming)
    } else {
        context.getString(R.string.widget_a11y_entity_off, name)
    }

@Composable
private fun BulbTile(context: Context, bulb: WizBulb) {
    val tileBg = if (bulb.state) CardBgActive else CardBgInactive
    val isRoom = bulb.isRoom
    val displayName = if (isRoom) {
        context.getString(R.string.widget_room_suffix, bulb.displayName)
    } else {
        bulb.displayName
    }

    Box(
        modifier = GlanceModifier
            .padding(Spacing.XXS)
            .background(tileBg)
            .cornerRadius(16.dp)
            .clickable(
                actionRunCallback<ToggleBulbAction>(
                    actionParametersOf(ToggleBulbAction.MAC_KEY to bulb.mac)
                )
            )
            .semantics { contentDescription = toggleDescription(context, bulb, displayName) },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = GlanceModifier.padding(Spacing.XS),
            horizontalAlignment = CenterHorizontally,
            verticalAlignment = CenterVertically
        ) {
            Image(
                provider = ImageProvider(if (bulb.state) R.drawable.ic_bulb else R.drawable.ic_bulb_outline),
                contentDescription = null, // decorative: the tile itself carries the accessible label
                modifier = GlanceModifier.size(24.dp),
                colorFilter = androidx.glance.ColorFilter.tint(if (bulb.state) AmberColor else TextSecondary)
            )
            Spacer(modifier = GlanceModifier.height(Spacing.Tight))
            Text(
                text = displayName,
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
            val subtitleText = if (isRoom) {
                context.getString(if (bulb.state) R.string.state_on else R.string.state_off)
            } else {
                if (bulb.state) "${bulb.dimming}%" else context.getString(R.string.state_off)
            }
            Text(
                text = subtitleText,
                style = TextStyle(color = TextSecondary, fontSize = 10.sp)
            )
        }
    }
}





