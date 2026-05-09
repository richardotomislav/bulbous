package com.rtapps.bulbous

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.window.*
import com.rtapps.bulbous.viewmodel.BulbViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * System tray integration for the WiZ Controller.
 * Shows a tray icon with a context menu containing per-bulb toggle items,
 * all-on/all-off controls, and discovery trigger.
 */
@Composable
fun ApplicationScope.BulbousTray(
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
        tooltip = "${stringResource(Res.string.app_name)} — ${bulbs.size} ${stringResource(Res.string.found_bulbs)}",
        onAction = onShowWindow, // Double-click opens window
        menu = {
            // Per-bulb toggle items
            if (bulbs.isNotEmpty()) {
                bulbs.forEach { bulb ->
                    CheckboxItem(
                        text = "${bulb.displayName} — ${if (bulb.state) "${bulb.dimming}%" else stringResource(Res.string.bulb_off)}",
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
                text = stringResource(Res.string.discover_bulbs),
                onClick = { viewModel.discover() }
            )

            Separator()

            // All On / All Off
            if (bulbs.isNotEmpty()) {
                Item(
                    text = stringResource(Res.string.all_on),
                    onClick = {
                        viewModel.toggleAll(true)
                    }
                )
                Item(
                    text = stringResource(Res.string.all_off),
                    onClick = {
                        viewModel.toggleAll(false)
                    }
                )
                Separator()
            }

            // Show/Exit
            Item(
                text = stringResource(Res.string.show_window),
                onClick = onShowWindow
            )
            Item(
                text = stringResource(Res.string.exit),
                onClick = ::exitApplication
            )
        }
    )
}

/**
 * Generates a simple 64x64 lightbulb tray icon programmatically.
 * Uses a higher resolution for better sharpness on HiDPI displays.
 */
private fun generateTrayIcon(): BitmapPainter {
    val size = 64
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()

    // Enable anti-aliasing and high quality rendering
    g.setRenderingHint(
        java.awt.RenderingHints.KEY_ANTIALIASING,
        java.awt.RenderingHints.VALUE_ANTIALIAS_ON
    )
    g.setRenderingHint(
        java.awt.RenderingHints.KEY_RENDERING,
        java.awt.RenderingHints.VALUE_RENDER_QUALITY
    )

    val amber = java.awt.Color(0xFF, 0xC1, 0x07)
    val amberDark = java.awt.Color(0xFF, 0xA0, 0x00)

    // Bulb body (circle) - scaled from 32x32 to 64x64
    g.color = amber
    g.fillOval(12, 4, 40, 40)

    // Bulb highlight
    g.color = java.awt.Color(0xFF, 0xE0, 0x82, 0x80)
    g.fillOval(20, 8, 20, 20)

    // Screw base (bottom)
    g.color = amberDark
    g.fillRoundRect(20, 40, 24, 16, 6, 6)

    // Base lines
    g.color = java.awt.Color(0xE0, 0x90, 0x00)
    g.setStroke(java.awt.BasicStroke(2f))
    g.drawLine(20, 44, 44, 44)
    g.drawLine(20, 50, 44, 50)

    g.dispose()

    // Convert BufferedImage â†’ PNG bytes â†’ Compose ImageBitmap
    val baos = ByteArrayOutputStream()
    ImageIO.write(image, "PNG", baos)
    val bitmap = baos.toByteArray().decodeToImageBitmap()

    return BitmapPainter(bitmap)
}



