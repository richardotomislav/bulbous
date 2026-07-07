package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.SceneCategory
import com.rtapps.bulbous.model.SceneStyle
import com.rtapps.bulbous.model.SceneStyles
import com.rtapps.bulbous.model.WizScene
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

private const val GridColumns = 3

/**
 * Scene picker as a gradient tile grid: square tiles in [GridColumns] columns,
 * grouped under small category headers ([SceneCategory] order). Non-lazy —
 * chunked Rows so it can sit inside the screen's existing scroll container.
 * Tile gradients come from the [SceneStyles] data table beside the scene
 * definitions; the selected tile gets a `primary` ring. Tap-to-apply routes
 * through [onSceneSelected] exactly like the previous chip list.
 */
@Composable
fun SceneTileGrid(
    currentSceneId: Int,
    onSceneSelected: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val sections = remember {
        val scenes = WizScene.entries.filter { it.id > 0 && it.id != WizScene.NIGHT_LIGHT_ID }
        SceneCategory.entries.mapNotNull { category ->
            val matching = scenes.filter { styleFor(it).category == category }
            if (matching.isEmpty()) null else category to matching
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.SM)
    ) {
        sections.forEachIndexed { index, (category, scenes) ->
            Text(
                text = categoryLabel(category),
                style = MaterialTheme.typography.labelLarge,
                color = BulbousTheme.colors.ink2,
                modifier = Modifier.padding(top = if (index == 0) Spacing.None else Spacing.XS)
            )
            scenes.chunked(GridColumns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    row.forEach { scene ->
                        SceneTile(
                            scene = scene,
                            selected = currentSceneId == scene.id,
                            enabled = enabled,
                            onClick = { onSceneSelected(scene.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(GridColumns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneTile(
    scene: WizScene,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = styleFor(scene)
    // ~36 tiles compose at once; remember the gradient so selection changes don't
    // reallocate every tile's brush.
    val tileBrush = remember(style) { Brush.linearGradient(listOf(style.gradientStart, style.gradientEnd)) }
    Box(
        modifier = modifier
            .heightIn(min = 80.dp)
            .aspectRatio(1f)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(BulbousShapes.card)
            .background(tileBrush)
            .border(
                width = 2.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = BulbousShapes.card
            )
            .clickable(enabled = enabled) {
                haptic.clickFeedback()
                onClick()
            }
            .padding(Spacing.XS),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = sceneName(scene),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2
        )
    }
}

private fun styleFor(scene: WizScene): SceneStyle =
    SceneStyles[scene.id] ?: SceneStyles.getValue(WizScene.COZY.id)

@Composable
private fun categoryLabel(category: SceneCategory): String = when (category) {
    SceneCategory.WHITES -> stringResource(Res.string.scene_category_whites)
    SceneCategory.MOODS -> stringResource(Res.string.scene_category_moods)
    SceneCategory.COLORS -> stringResource(Res.string.scene_category_colors)
    SceneCategory.SEASONAL -> stringResource(Res.string.scene_category_seasonal)
    SceneCategory.FUNCTIONAL -> stringResource(Res.string.scene_category_functional)
}

@Composable
private fun sceneName(scene: WizScene): String = when (scene) {
    WizScene.OCEAN -> stringResource(Res.string.scene_ocean)
    WizScene.ROMANCE -> stringResource(Res.string.scene_romance)
    WizScene.SUNSET -> stringResource(Res.string.scene_sunset)
    WizScene.PARTY -> stringResource(Res.string.scene_party)
    WizScene.FIREPLACE -> stringResource(Res.string.scene_fireplace)
    WizScene.COZY -> stringResource(Res.string.scene_cozy)
    WizScene.FOREST -> stringResource(Res.string.scene_forest)
    WizScene.PASTEL_COLORS -> stringResource(Res.string.scene_pastel_colors)
    WizScene.WAKE_UP -> stringResource(Res.string.scene_wake_up)
    WizScene.BEDTIME -> stringResource(Res.string.scene_bedtime)
    WizScene.WARM_WHITE -> stringResource(Res.string.scene_warm_white)
    WizScene.DAYLIGHT -> stringResource(Res.string.scene_daylight)
    WizScene.COOL_WHITE -> stringResource(Res.string.scene_cool_white)
    WizScene.NIGHT_LIGHT -> stringResource(Res.string.scene_night_light)
    WizScene.PLANT_GROWTH -> stringResource(Res.string.scene_plant_growth)
    WizScene.SPRING -> stringResource(Res.string.scene_spring)
    WizScene.SUMMER -> stringResource(Res.string.scene_summer)
    WizScene.FALL -> stringResource(Res.string.scene_fall)
    WizScene.DEEP_DIVE -> stringResource(Res.string.scene_deep_dive)
    WizScene.JUNGLE -> stringResource(Res.string.scene_jungle)
    WizScene.MOJITO -> stringResource(Res.string.scene_mojito)
    WizScene.CLUB -> stringResource(Res.string.scene_club)
    WizScene.CHRISTMAS -> stringResource(Res.string.scene_christmas)
    WizScene.HALLOWEEN -> stringResource(Res.string.scene_halloween)
    WizScene.CANDLELIGHT -> stringResource(Res.string.scene_candlelight)
    WizScene.GOLDEN_WHITE -> stringResource(Res.string.scene_golden_white)
    WizScene.PULSE -> stringResource(Res.string.scene_pulse)
    WizScene.STEAMPUNK -> stringResource(Res.string.scene_steampunk)
    WizScene.DIWALI -> stringResource(Res.string.scene_diwali)
    WizScene.WHITE_AMBIANCE -> stringResource(Res.string.scene_white_ambiance)
    WizScene.RHYTHM -> stringResource(Res.string.scene_rhythm)
    WizScene.STROBOSCOPE -> stringResource(Res.string.scene_stroboscope)
    WizScene.ALARM -> stringResource(Res.string.scene_alarm)
    WizScene.FOCUS -> stringResource(Res.string.scene_focus)
    WizScene.RELAX -> stringResource(Res.string.scene_relax)
    WizScene.DIM_TO_WARM -> stringResource(Res.string.scene_dim_to_warm)
}
