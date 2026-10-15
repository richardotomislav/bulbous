package com.rtapps.bulbous.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.ui.screens.LucesHeader
import com.rtapps.bulbous.ui.screens.manage.BulbsSection
import com.rtapps.bulbous.ui.theme.BulbousTheme
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.all_bulbs
import bulbous.composeapp.generated.resources.bulbs_active
import bulbous.composeapp.generated.resources.manage_title
import bulbous.composeapp.generated.resources.reorder_bulbs

/**
 * The two labels #37 reports, rendered at One UI's maximum font scale: the Luces header action
 * ("Gestionar" read "Gesti"/"onar") and the Manage section header ("Reordenar bombillas" read
 * "Reorden"/"ar"/"bombill"/"as"). The app's own bundled typeface and its type scale drive this
 * desktop renderer, so what it lays out at 328dp is what the phone lays out.
 *
 * These pin what the device check would look at: at the maximum scale no soft line break falls
 * inside a word, and at the default scale the trailing action still ends where the row ends.
 */
@OptIn(ExperimentalTestApi::class)
class HeaderActionMaxScaleTest {

    @Test
    fun `the Luces header action keeps its word whole at the maximum font scale`() {
        val action = label(Res.string.manage_title)
        val subtitle = label(Res.string.bulbs_active, 3, 3)
        runComposeUiTest {
            setContent {
                HeaderFixture(fontScale = MAX_SCALE) {
                    LucesHeader(
                        homeName = "Mi hogar",
                        homes = listOf(WizHome(id = HOME_ID, name = "Mi hogar")),
                        activeHomeId = HOME_ID,
                        subtitle = subtitle,
                        isDiscovering = false,
                        onSwitchHome = {},
                        onRefresh = {},
                        onManageClick = {},
                    )
                }
            }

            waitForIdle()
            assertNoWordSplit(action)
            assertNoWordSplit(subtitle)
        }
    }

    @Test
    fun `the Manage section header keeps both labels whole at the maximum font scale`() {
        val heading = label(Res.string.all_bulbs)
        val action = label(Res.string.reorder_bulbs)
        runComposeUiTest {
            setContent {
                HeaderFixture(fontScale = MAX_SCALE) {
                    BulbsSection(
                        bulbs = emptyList(),
                        roomNameFor = { null },
                        canReorder = true,
                        onReorderClick = {},
                        onRename = {},
                        onAssignRoom = {},
                        onToggleHidden = {},
                        onForget = {},
                        onMoveHome = {},
                        onDetails = {},
                    )
                }
            }

            waitForIdle()
            assertNoWordSplit(heading)
            assertNoWordSplit(action)
        }
    }

    @Test
    fun `the default scale leaves the Luces action at the row's trailing edge, on one line`() {
        val action = label(Res.string.manage_title)
        val subtitle = label(Res.string.bulbs_active, 3, 3)
        runComposeUiTest {
            setContent {
                HeaderFixture {
                    LucesHeader(
                        homeName = "Mi hogar",
                        homes = listOf(WizHome(id = HOME_ID, name = "Mi hogar")),
                        activeHomeId = HOME_ID,
                        subtitle = subtitle,
                        isDiscovering = false,
                        onSwitchHome = {},
                        onRefresh = {},
                        onManageClick = {},
                    )
                }
            }

            waitForIdle()
            assertOneLine(action)
            assertOneLine(subtitle)
            assertEndsWhereRowEnds(action)
        }
    }

    @Test
    fun `the default scale leaves the Manage section header as the row it was`() {
        val heading = label(Res.string.all_bulbs)
        val action = label(Res.string.reorder_bulbs)
        runComposeUiTest {
            setContent {
                HeaderFixture {
                    BulbsSection(
                        bulbs = emptyList(),
                        roomNameFor = { null },
                        canReorder = true,
                        onReorderClick = {},
                        onRename = {},
                        onAssignRoom = {},
                        onToggleHidden = {},
                        onForget = {},
                        onMoveHome = {},
                        onDetails = {},
                    )
                }
            }

            waitForIdle()
            assertOneLine(heading)
            assertEndsWhereRowEnds(action)
        }
    }

    /** The row the two headers get on a 360dp phone: `LucesScreen` pads 16dp on each side. */
    @Composable
    private fun HeaderFixture(fontScale: Float = DEFAULT_SCALE, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        BulbousTheme {
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Box(
                    modifier = Modifier
                        .width(ROW_WIDTH)
                        .testTag(ROW_TAG)
                ) {
                    content()
                }
            }
        }
    }

    private fun label(resource: StringResource, vararg formatArgs: Any): String =
        runBlocking { getString(resource, *formatArgs) }

    /** Every soft line break of [label] is at a space: the line breaker split no word in half. */
    private fun ComposeUiTest.assertNoWordSplit(label: String) {
        val layout = onNodeWithText(label, useUnmergedTree = true).textLayout()
        val text = layout.layoutInput.text
        for (line in 0 until layout.lineCount - 1) {
            val breakAt = layout.getLineEnd(line, visibleEnd = true)
            assertTrue(
                breakAt < text.length && text[breakAt] == ' ',
                "\"$label\" breaks inside a word (line $line of \"$text\")",
            )
        }
    }

    private fun ComposeUiTest.assertOneLine(label: String) {
        assertEquals(
            1,
            onNodeWithText(label, useUnmergedTree = true).textLayout().lineCount,
            "\"$label\" must stay on one line",
        )
    }

    private fun ComposeUiTest.assertEndsWhereRowEnds(label: String) {
        val rowEnd = onNodeWithTag(ROW_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right
        val labelEnd = onNodeWithText(label).fetchSemanticsNode().boundsInRoot.right
        assertEquals(rowEnd, labelEnd, 1f, "\"$label\" must end at the row's trailing edge")
    }

    /**
     * The node's own text layout — the line breaks included. `getTextLayoutResult()` is Android
     * only, so the action Compose publishes for accessibility is invoked directly.
     */
    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private companion object {
        const val ROW_TAG = "header-row"
        const val HOME_ID = "h1"
        const val DEFAULT_SCALE = 1f

        /** One UI's maximum font scale (`Ajustes` → `Pantalla` → `Tamaño de fuente`). */
        const val MAX_SCALE = 1.3f

        val ROW_WIDTH = 328.dp
    }
}
