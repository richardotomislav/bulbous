package com.rtapps.bulbous

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.window.*
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.viewmodel.BulbViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import bulbous.composeapp.generated.resources.*
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * Minimal projection of a bulb for the tray menu. The menu only shows name/state/dimming,
 * so rebuilding it is gated on changes to these fields — discovery churn in rssi/ip/etc.
 * no longer reconstructs every AWT menu item.
 */
private data class TrayBulbEntry(
    val mac: String,
    val name: String,
    val state: Boolean,
    val dimming: Int
)

private fun List<com.rtapps.bulbous.model.WizBulb>.toTrayEntries(): List<TrayBulbEntry> =
    map { TrayBulbEntry(it.mac, it.displayName, it.state, it.dimming) }

/**
 * System tray integration for Bulbous.
 * Shows a tray icon with a context menu containing one toggle item per visible bulb/room,
 * all-on/all-off controls, and discovery trigger.
 *
 * [onExit] is invoked by the Exit item; `exitApplication()` = `exitProcess(0)` skips Compose's
 * disposal callbacks, so the caller is responsible for flushing persistence before exiting.
 */
@Composable
fun ApplicationScope.BulbousTray(
    viewModel: BulbViewModel,
    facade: BulbActionsFacade,
    trayState: TrayState,
    onShowWindow: () -> Unit,
    onExit: () -> Unit
) {
    // Bulbs and rooms of the active, non-hidden set come straight from the facade — the tray never
    // re-derives the visibility filter (see BulbActionsFacade.visibleEntities).
    val bulbs by remember(facade) {
        facade.visibleEntities()
            .map { list -> list.toTrayEntries() }
            .distinctUntilChanged()
    }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    // Use official app icon
    val trayIcon = painterResource(Res.drawable.app_icon)

    Tray(
        state = trayState,
        icon = trayIcon,
        tooltip = stringResource(Res.string.tray_tooltip_format, stringResource(Res.string.app_name), bulbs.size),
        onAction = onShowWindow, // Double-click opens window
        menu = {
            // Per-bulb toggle items
            if (bulbs.isNotEmpty()) {
                bulbs.forEach { bulb ->
                    CheckboxItem(
                        text = if (bulb.state)
                            // The percent sign travels as an argument: the desktop resource
                            // formatter does not collapse an escaped "%%" (it renders "30%%").
                            stringResource(Res.string.tray_bulb_status_on, bulb.name, "${bulb.dimming}%")
                        else
                            stringResource(Res.string.tray_bulb_status_off, bulb.name),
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
                onClick = onExit
            )
        }
    )
}




