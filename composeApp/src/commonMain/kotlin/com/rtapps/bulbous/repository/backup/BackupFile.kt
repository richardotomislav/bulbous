package com.rtapps.bulbous.repository.backup

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.repository.core.StoredBulbData
import kotlinx.serialization.Serializable

/**
 * Version of the backup document written by [BackupService].
 *
 * Versioning policy: the number changes only for something a previous reader cannot survive (a
 * removed or renamed key, a changed meaning, a new required key). Additive keys keep the same
 * version and older files still decode through their defaults — exactly the rule the storage
 * layer's own schema notes follow. A file whose version is not [BACKUP_FORMAT_VERSION] is
 * rejected on import: a version this build does not know could have dropped or re-meant a key,
 * and a half-understood restore is worse than a visible error.
 */
const val BACKUP_FORMAT_VERSION = 1

/** Name offered in the platform save dialog when exporting. */
const val BACKUP_FILE_NAME = "wiz-backup.json"

/**
 * The whole locally persisted configuration in one versioned document: bulbs plus settings,
 * which is where homes, Rooms and captured Scenes live (see [AppSettings]). Bulbs keep the
 * storage layer's own shape ([StoredBulbData]) so a backup is exactly as complete as the app's
 * own store. No cloud, no account, no sync — this is a file the user moves around themselves.
 */
@Serializable
data class BackupFile(
    val version: Int = BACKUP_FORMAT_VERSION,
    val bulbs: List<StoredBulbData> = emptyList(),
    val settings: AppSettings = AppSettings()
)

/** State a restore left in storage, already merged with what was there before. */
data class BackupState(val bulbs: List<WizBulb>, val settings: AppSettings)

/**
 * Merges [incoming] into [current] (the state that is already here): entities are unioned by
 * identity — bulb MAC, home/Room/Scene/Schedule/Timer id — with the incoming entry winning on a
 * clash, and the rest of the settings come from [incoming] (a restore is meant to bring settings
 * back). Nothing the local state knows and the file does not survive being wiped.
 */
fun BackupFile.mergedWith(current: BackupFile): BackupFile {
    val homes = unionById(current.settings.homes, settings.homes) { it.id }
    val homeIds = homes.mapTo(mutableSetOf()) { it.id }
    return BackupFile(
        version = BACKUP_FORMAT_VERSION,
        bulbs = unionById(current.bulbs, bulbs) { it.mac },
        settings = settings.copy(
            homes = homes,
            rooms = unionById(current.settings.rooms, settings.rooms) { it.id },
            scenes = unionById(current.settings.scenes, settings.scenes) { it.id },
            schedules = unionById(current.settings.schedules, settings.schedules) { it.id },
            timers = unionById(current.settings.timers, settings.timers) { it.id },
            // A file naming a home the merged set does not have would leave the active home
            // unresolvable; the local one is known to be valid, so keep it.
            activeHomeId = settings.activeHomeId.takeIf { it in homeIds } ?: current.settings.activeHomeId
        )
    )
}

/**
 * Checks the invariants the rest of the app relies on: ids there at all, every bulb and Room inside
 * a home the document has, an active home that resolves. Returns a human-readable reason, or null
 * when the document is safe to write.
 *
 * Runs on the *merged* result, so it only has to catch what merging cannot fix: duplicate ids are
 * already collapsed by [mergedWith], and a file may reference entities only the local state has
 * (Room members are resolved against the repository's bulbs, so a Room whose members are not in the
 * document is legal — they reappear when the bulbs are discovered).
 */
fun BackupFile.validationError(): String? {
    val homeIds = settings.homes.map { it.id }
    blankId("home", homeIds)?.let { return it }
    blankId("bulb", bulbs.map { it.mac })?.let { return it }
    blankId("room", settings.rooms.map { it.id })?.let { return it }
    blankId("scene", settings.scenes.map { it.id })?.let { return it }
    blankId("schedule", settings.schedules.map { it.id })?.let { return it }
    blankId("timer", settings.timers.map { it.id })?.let { return it }

    val homes = homeIds.toSet()
    if (settings.activeHomeId !in homes) {
        return "the active home '${settings.activeHomeId}' is not in the file"
    }
    bulbs.firstOrNull { !isAllowedBulbIp(it.ip) }?.let { bulb ->
        return "bulb '${bulb.mac}' has disallowed IP '${bulb.ip}' (only private, link-local, or loopback IPv4 addresses are allowed)"
    }
    bulbs.firstOrNull { it.homeId !in homes }?.let { bulb ->
        return "bulb '${bulb.mac}' belongs to the unknown home '${bulb.homeId}'"
    }
    settings.rooms.firstOrNull { it.homeId !in homes }?.let { room ->
        return "Room '${room.id}' belongs to the unknown home '${room.homeId}'"
    }
    return null
}

/**
 * Returns true only for strict dotted-quad IPv4 literals in local/private ranges:
 * RFC 1918 (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), link-local (`169.254.0.0/16`),
 * and loopback (`127.0.0.0/8`, used by local mock bulbs). Rejects hostnames and external IPs
 * so a restored backup cannot direct UDP traffic or DNS lookups off-LAN.
 */
internal fun isAllowedBulbIp(ip: String): Boolean {
    val parts = ip.split('.')
    if (parts.size != 4) return false
    val octets = IntArray(4)
    for (i in 0..3) {
        val p = parts[i]
        if (p.isEmpty() || p.length > 3 || !p.all { it.isDigit() }) return false
        if (p.length > 1 && p[0] == '0') return false
        val value = p.toIntOrNull() ?: return false
        if (value !in 0..255) return false
        octets[i] = value
    }
    val o0 = octets[0]
    val o1 = octets[1]
    return o0 == 10 ||
        (o0 == 172 && o1 in 16..31) ||
        (o0 == 192 && o1 == 168) ||
        (o0 == 169 && o1 == 254) ||
        o0 == 127
}

private fun blankId(kind: String, ids: List<String>): String? =
    if (ids.any { it.isBlank() }) "a $kind has no id" else null

/**
 * Unions [current] and [incoming] by [id], keeping [current]'s order for entries it already had and
 * appending new ones in file order. [incoming] wins on a clash — including a file that names the
 * same id twice, where the last entry is the one kept.
 */
private fun <T, K> unionById(current: List<T>, incoming: List<T>, id: (T) -> K): List<T> {
    val merged = LinkedHashMap<K, T>(current.size + incoming.size)
    current.forEach { merged[id(it)] = it }
    incoming.forEach { merged[id(it)] = it }
    return merged.values.toList()
}
