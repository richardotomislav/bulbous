package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

/**
 * A user-captured Scene (GLOSSARY: "A user-captured snapshot of the current settings of a Bulb
 * or Room, re-appliable on demand").
 *
 * [scopeMacs] holds the Bulb MAC(s) / Room id(s) the Scene was captured from. A single Room id
 * keeps the Scene following that Room's membership; several MACs mean it was captured from a
 * multi-selection. Ticket #10 only captures and persists these — listing, applying, renaming and
 * deleting arrive with #13, which reads the same `AppSettings.scenes` list.
 */
@Serializable
data class CapturedScene(
    val id: String,
    val name: String,
    val scopeMacs: List<String>,
    val params: SceneParams
)

/**
 * The `setPilot` parameters a captured Scene — or a [LightMode] — re-applies.
 *
 * Rhythm (`schdPsetId`) and dynamic-scene `speed` are deliberately absent: this carries what a
 * Scene authored in the app re-applies, and rhythm authoring is out of scope
 * (docs/redesign-brief.md). Re-activating the bulb's own preset is in scope, but it is not a
 * params write — it is the bare state-on
 * [com.rtapps.bulbous.protocol.core.WizBulbControl.reactivateRhythm] sends.
 */
@Serializable
data class SceneParams(
    val state: Boolean,
    val dimming: Int,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val sceneId: Int = 0
)

/** The parameters that reproduce [entity]'s current light output. */
fun WizBulb.toSceneParams(): SceneParams = SceneParams(
    state = state,
    dimming = dimming,
    temp = temp,
    r = r,
    g = g,
    b = b,
    sceneId = sceneId
)
