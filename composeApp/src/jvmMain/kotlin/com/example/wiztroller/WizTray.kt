package com.example.wiztroller

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.window.*
import com.example.wiztroller.viewmodel.BulbViewModel
import kotlinx.coroutines.launch
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * System tray integration for the WiZ Controller.
 * Shows a tray icon with a context menu containing per-bulb toggle items,
 * all-on/all-off controls, and discovery trigger.
 */
@Composable
fun ApplicationScope.WizTray(
    viewModel: BulbViewModel,
    trayState: TrayState,
    onShowWindow: () -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val scope = rememberCoroutineScope()

    // Generate tray icon programmatically (amber lightbulb)
    val trayIcon = remember { generateTrayIcon() }

    Tray(
        state = trayState,
        icon = trayIcon,
        tooltip = "WiZ Controller — ${bulbs.size} bulb(s)",
        onAction = onShowWindow, // Double-click opens window
        menu = {
            // Per-bulb toggle items
            if (bulbs.isNotEmpty()) {
                bulbs.forEach { bulb ->
                    CheckboxItem(
                        text = "${bulb.displayName} — ${if (bulb.state) "${bulb.dimming}%" else "Off"}",
                        checked = bulb.state,
                        onCheckedChange = {
                            scope.launch { viewModel.toggle(bulb.mac) }
                        }
                    )
                }
                Separator()
            }

            // Discovery
            Item(
                text = "Discover Bulbs",
                onClick = { viewModel.discover() }
            )

            Separator()

            // All On / All Off
            if (bulbs.isNotEmpty()) {
                Item(
                    text = "All On",
                    onClick = {
                        scope.launch {
                            bulbs.filter { !it.state }.forEach { viewModel.toggle(it.mac) }
                        }
                    }
                )
                Item(
                    text = "All Off",
                    onClick = {
                        scope.launch {
                            bulbs.filter { it.state }.forEach { viewModel.toggle(it.mac) }
                        }
                    }
                )
                Separator()
            }

            // Show/Exit
            Item(
                text = "Show Window",
                onClick = onShowWindow
            )
            Item(
                text = "Exit",
                onClick = ::exitApplication
            )
        }
    )
}

/**
 * Generates a simple 32x32 lightbulb tray icon programmatically.
 * Uses an amber/gold color scheme to match the app theme.
 */
private fun generateTrayIcon(): BitmapPainter {
    val size = 32
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()

    // Enable anti-aliasing
    g.setRenderingHint(
        java.awt.RenderingHints.KEY_ANTIALIASING,
        java.awt.RenderingHints.VALUE_ANTIALIAS_ON
    )

    val amber = java.awt.Color(0xFF, 0xC1, 0x07)
    val amberDark = java.awt.Color(0xFF, 0xA0, 0x00)

    // Bulb body (circle)
    g.color = amber
    g.fillOval(6, 2, 20, 20)

    // Bulb highlight
    g.color = java.awt.Color(0xFF, 0xE0, 0x82, 0x80)
    g.fillOval(10, 4, 10, 10)

    // Screw base (bottom)
    g.color = amberDark
    g.fillRoundRect(10, 20, 12, 8, 3, 3)

    // Base lines
    g.color = java.awt.Color(0xE0, 0x90, 0x00)
    g.drawLine(10, 22, 22, 22)
    g.drawLine(10, 25, 22, 25)

    g.dispose()

    // Convert BufferedImage → PNG bytes → Compose ImageBitmap
    val baos = ByteArrayOutputStream()
    ImageIO.write(image, "PNG", baos)
    val bitmap = baos.toByteArray().decodeToImageBitmap()

    return BitmapPainter(bitmap)
}
