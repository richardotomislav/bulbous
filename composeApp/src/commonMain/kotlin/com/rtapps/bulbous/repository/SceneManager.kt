package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.SceneParams

/**
 * Captured Scenes (#13) for [BulbRepository]: the persisted collection in `settings.scenes` and
 * the apply path back to the scope a Scene was captured from. Extracted beside [EffectsEngine] so
 * the repository keeps only the delegating surface.
 *
 * Both collaborators it needs are callbacks into the repository: [updateSettings] (THE settings
 * write path, serialized under the repository's lock) and [applyParams] (the multi-target apply
 * seam in [BulbControlOperations]).
 */
class SceneManager(
    private val updateSettings: suspend ((AppSettings) -> AppSettings) -> Result<Unit>,
    private val applyParams: suspend (macs: List<String>, params: SceneParams) -> Result<Unit>
) {
    /**
     * Stores a captured Scene. `settings.scenes` is kept newest-capture-first and keyed by
     * [CapturedScene.id]: re-capturing an existing id replaces that entry instead of adding a
     * second one, so the list never carries two entries with the same id (which would also be a
     * duplicate LazyColumn key) and persisted order == display order for every consumer (Manage,
     * the quick-actions Guardadas row).
     */
    suspend fun captureScene(scene: CapturedScene): Result<Unit> =
        updateSettings { settings ->
            settings.copy(scenes = listOf(scene) + settings.scenes.filterNot { it.id == scene.id })
        }

    /** Applies a stored Scene to the scope it was captured from (bulb MAC(s) and/or Room id(s)). */
    suspend fun applyScene(scene: CapturedScene): Result<Unit> =
        applyParams(scene.scopeMacs, scene.params)

    /** Renames the Scene with [sceneId]; unknown ids are a no-op. */
    suspend fun renameScene(sceneId: String, name: String): Result<Unit> =
        updateSettings { settings ->
            settings.copy(scenes = settings.scenes.map { if (it.id == sceneId) it.copy(name = name) else it })
        }

    /** Removes the Scene with [sceneId]; unknown ids are a no-op. */
    suspend fun deleteScene(sceneId: String): Result<Unit> =
        updateSettings { settings ->
            settings.copy(scenes = settings.scenes.filterNot { it.id == sceneId })
        }
}
