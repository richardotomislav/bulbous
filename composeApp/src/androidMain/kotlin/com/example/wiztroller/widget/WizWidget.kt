package com.example.wiztroller.widget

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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.wiztroller.WizApplication
import com.example.wiztroller.model.WizBulb

// ── Colors (dark-only for widget, matching app theme) ──────────────────
private val BgColor = ColorProvider(Color(0xFF1E1E2E))
private val CardBgActive = ColorProvider(Color(0xFF2A2A3E))
private val CardBgInactive = ColorProvider(Color(0xFF1A1A2A))
private val TextPrimary = ColorProvider(Color.White)
private val TextSecondary = ColorProvider(Color(0xFFA0A0A0))
private val AmberColor = ColorProvider(Color(0xFFFFC107))

/**
 * Glance-based home screen widget for WiZ bulb control.
 * Shows a list of discovered bulbs with tap-to-toggle.
 * Composable UI powered by Jetpack Glance (not standard Compose).
 */
class WizWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bulbs = try {
            WizApplication.instance.repository.bulbs.value
        } catch (e: Exception) {
            emptyList()
        }

        provideContent {
            GlanceTheme {
                WizWidgetContent(bulbs)
            }
        }
    }
}

@Composable
private fun WizWidgetContent(bulbs: List<WizBulb>) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(BgColor)
            .cornerRadius(16.dp)
            .padding(12.dp)
    ) {
        // Header
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "\uD83D\uDCA1 WiZ",
                style = TextStyle(
                    color = AmberColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "${bulbs.size} bulb${if (bulbs.size != 1) "s" else ""}",
                style = TextStyle(
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Bulb list
        if (bulbs.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No bulbs discovered",
                    style = TextStyle(
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                )
            }
        } else {
            bulbs.forEach { bulb ->
                BulbRow(bulb)
                Spacer(modifier = GlanceModifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun BulbRow(bulb: WizBulb) {
    val rowBg = if (bulb.state) CardBgActive else CardBgInactive

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(rowBg)
            .cornerRadius(12.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(
                actionRunCallback<ToggleBulbAction>(
                    actionParametersOf(ToggleBulbAction.MAC_KEY to bulb.mac)
                )
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Status indicator
        Text(
            text = if (bulb.state) "●" else "○",
            style = TextStyle(
                color = if (bulb.state) AmberColor else TextSecondary,
                fontSize = 14.sp
            )
        )

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Bulb name
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = bulb.displayName,
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = if (bulb.state) "${bulb.dimming}%" else "Off",
                style = TextStyle(
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            )
        }

        // Toggle label
        Text(
            text = if (bulb.state) "ON" else "OFF",
            style = TextStyle(
                color = if (bulb.state) AmberColor else TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
