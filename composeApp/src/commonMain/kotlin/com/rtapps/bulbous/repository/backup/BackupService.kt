package com.rtapps.bulbous.repository.backup

import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.repository.core.BulbPersistence
import com.rtapps.bulbous.repository.core.toStoredBulbData
import com.rtapps.bulbous.repository.core.toWizBulb
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/**
 * Versioned JSON backup of everything the app keeps locally, read and written through the storage
 * seam ([BulbPersistence]) — bulbs, homes, Rooms, captured Scenes and settings, all in one file
 * (see [BackupFile]). No cloud and no sync: the file is the user's to move around.
 *
 * Safety rules, in this order:
 * 1. the document is parsed and validated in full *before* the first write, so a file the app
 *    cannot trust leaves the stored state exactly as it was;
 * 2. a restore merges instead of replacing (see [mergedWith]), so nothing the local state knows
 *    and the file does not is lost;
 * 3. if the second of the two writes throws, the first is rolled back — never half-restored.
 */
class BackupService(private val persistence: BulbPersistence) {

    private val logger = AppLogger("BackupService")

    /**
     * Serializes the persisted state. Reads through the repository's persistence layer, so the
     * export contains what the app has committed (including intermediate writes still inside the
     * adapter's debounce window).
     */
    suspend fun export(): Result<String> = try {
        val stored = currentState()
        Result.success(backupJson.encodeToString(stored))
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        logger.e("Backup", "Could not read the stored state for export", throwable = e)
        Result.failure(WizError.StorageError(e.message ?: "could not read the stored state", e))
    }

    /**
     * Merges [text] into the persisted state and writes the result back. Returns the state now in
     * storage, for the caller to keep its in-memory copy in step with.
     */
    suspend fun restore(text: String): Result<BackupState> {
        val incoming = try {
            backupJson.decodeFromString<BackupFile>(text)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return Result.failure(WizError.StorageError("not a readable backup file (${e.message})", e))
        }
        if (incoming.version != BACKUP_FORMAT_VERSION) {
            return Result.failure(
                WizError.StorageError(
                    "unsupported backup format version ${incoming.version}; this build reads version $BACKUP_FORMAT_VERSION"
                )
            )
        }

        return try {
            val previous = currentState()
            val merged = incoming.mergedWith(previous)
            merged.validationError()?.let { reason ->
                return Result.failure(WizError.StorageError(reason))
            }
            write(merged, previous)
            Result.success(BackupState(merged.bulbs.map { it.toWizBulb() }, merged.settings))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logger.e("Backup", "Could not write the restored state", throwable = e)
            Result.failure(WizError.StorageError(e.message ?: "could not write the restored state", e))
        }
    }

    private suspend fun currentState(): BackupFile = BackupFile(
        bulbs = persistence.loadAllBulbs().getOrThrow().map { it.toStoredBulbData() },
        settings = persistence.loadSettings().getOrThrow()
    )

    /** Writes both halves; a throw from the second puts the previous state back. */
    private suspend fun write(state: BackupFile, previous: BackupFile) {
        try {
            persistence.saveAllBulbs(state.bulbs.map { it.toWizBulb() }).getOrThrow()
            persistence.saveSettings(state.settings).getOrThrow()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logger.e("Backup", "Restore write failed; rolling the stored state back", throwable = e)
            persistence.saveAllBulbs(previous.bulbs.map { it.toWizBulb() })
            persistence.saveSettings(previous.settings)
            throw e
        }
    }

    companion object {
        /**
         * Defaults are written out on purpose: a backup is meant to be readable, and a key whose
         * value happens to equal its default must still be visible (and its absence below a
         * version bump would otherwise read as "dropped key"). Unknown keys are tolerated so a
         * same-version file with extra keys from a newer build stays readable.
         *
         * Deliberately NOT lenient: an import must validate (#17), and leniency would accept
         * documents that are not JSON at all (unquoted keys/strings). Our own exports are plain
         * strict JSON, so nothing this app writes is affected.
         */
        private val backupJson = Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}
