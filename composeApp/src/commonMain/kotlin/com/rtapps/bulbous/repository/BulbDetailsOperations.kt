package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizResponse
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.currentTimeMillis
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * The facts the Bulb details sheet shows about one physical Bulb. Every value the bulb did not
 * report is `null` — the sheet renders that as unknown instead of failing the whole read
 * (a missing field must never blank the surface).
 */
data class BulbDetails(
    val mac: String,
    val ip: String?,
    val firmware: String?,
    val module: String?,
    /** Signal level the bulb reported, or null when it never reported one. */
    val rssi: Int?,
    /** When this Bulb last answered, epoch millis — the interesting fact for one that is offline. */
    val lastSeenAtMillis: Long?,
    val supportsColor: Boolean,
    val supportsTemperature: Boolean,
    /** Kelvin range the bulb can actually reach, or null when nothing reported one. */
    val temperatureRange: IntRange?
)

/**
 * The Bulb details surface (#28): a read-only projection over the `getDevInfo` /
 * `getSystemConfig` / `getUserConfig` results the protocol layer already exposes (no new
 * command methods), plus the one maintenance action worth offering — reboot, behind the
 * caller's confirmation. A factory reset is deliberately absent here and everywhere else.
 *
 * The projection itself is pure ([projectBulbDetails]); this class only does the I/O.
 */
class BulbDetailsOperations(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val protocolCore: BulbousProtocolCore,
    private val bulbControl: WizBulbControl,
    private val lastSeenAt: () -> Map<String, Long>,
    private val refreshBulb: suspend (String) -> Result<Unit>,
    private val pollIntervalMillis: Long = REBOOT_POLL_INTERVAL_MS
) {
    private val logger = AppLogger("BulbDetails")

    /** Never fails for a known Bulb: unreported fields come back null (unknown). */
    suspend fun details(mac: String): Result<BulbDetails> {
        val bulb = bulbs.value.find { it.mac == mac }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val lastSeen = lastSeenAt()[mac]

        // An offline bulb answers nothing: skip the three round-trips (three timeouts) and show
        // what is known — MAC, last IP, last seen — which is exactly what the sheet is for.
        if (!bulb.isOnline) {
            return Result.success(projectBulbDetails(bulb, lastSeenAtMillis = lastSeen))
        }

        return Result.success(
            projectBulbDetails(
                bulb = bulb,
                deviceInfo = queryResult(bulb.ip) { protocolCore.getDevInfo(it) },
                systemConfig = queryResult(bulb.ip) { protocolCore.getSystemConfig(it) },
                userConfig = queryResult(bulb.ip) { protocolCore.getUserConfig(it) },
                lastSeenAtMillis = lastSeen
            )
        )
    }

    /**
     * Reboots [mac] and re-polls until it answers again or [timeoutMillis] runs out.
     * `success(true)` = the bulb is back; `failure` = the reboot was refused or it never
     * answered inside the budget.
     */
    suspend fun rebootAndAwait(
        mac: String,
        timeoutMillis: Long = REBOOT_TIMEOUT_MS
    ): Result<Boolean> {
        val bulb = bulbs.value.find { it.mac == mac }
            ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))

        val reboot = bulbControl.reboot(bulb.ip)
        if (reboot.isFailure) {
            return Result.failure(reboot.exceptionOrNull() ?: WizError.BulbError("Reboot failed"))
        }

        // A bulb acknowledges `reboot` and keeps answering for a moment before it actually
        // restarts, so a poll sent straight away would report it as already back.
        delay(REBOOT_GRACE_MS)
        val deadline = currentTimeMillis() + timeoutMillis
        while (currentTimeMillis() < deadline) {
            refreshBulb(mac)
            if (bulbs.value.find { it.mac == mac }?.isOnline == true) return Result.success(true)
            delay(pollIntervalMillis)
        }

        logger.w("BulbDetails", "Bulb $mac did not answer after a reboot")
        return Result.failure(
            WizError.NetworkError("Bulb $mac did not answer within ${timeoutMillis}ms of a reboot")
        )
    }

    /** A config query's `result` object, or null when the bulb refused/did not answer it. */
    private suspend fun queryResult(
        ip: String,
        query: suspend (String) -> Result<WizResponse>
    ): JsonObject? = query(ip).getOrNull()?.result

    companion object {
        /** Reboot takes ~10-20s on these bulbs; the budget leaves room for a slow one. */
        const val REBOOT_TIMEOUT_MS = 60_000L

        private const val REBOOT_GRACE_MS = 8_000L
        private const val REBOOT_POLL_INTERVAL_MS = 2_000L
    }
}

/**
 * Pure projection over the raw config results ([deviceInfo], [systemConfig], [userConfig]) plus
 * the Bulb's own resolved Capability ([WizBulb.supportsRgb] / [WizBulb.supportsTemp] / its range).
 * Nothing here can throw: an absent, null or wrongly-typed field degrades to `null` (unknown), so
 * one odd firmware version cannot take the sheet down.
 *
 * Firmware and module are looked up in the shapes firmwares use — `getDevInfo` wraps them in an
 * `info` object on some, in the root on others — and the Kelvin range falls back to the config
 * payloads (`cctRange`, then `extRange`/`whiteRange`) while the bulb itself reports none yet.
 */
fun projectBulbDetails(
    bulb: WizBulb,
    deviceInfo: JsonObject? = null,
    systemConfig: JsonObject? = null,
    userConfig: JsonObject? = null,
    lastSeenAtMillis: Long? = null
): BulbDetails {
    val device = deviceInfo?.obj("info") ?: deviceInfo

    return BulbDetails(
        mac = bulb.mac,
        ip = bulb.ip.takeIf { it.isNotBlank() },
        firmware = systemConfig.text("fwVersion") ?: device.text("fwVersion"),
        module = systemConfig.text("moduleName") ?: device.text("moduleName") ?: bulb.moduleName,
        rssi = bulb.rssi.takeIf { it != 0 },
        lastSeenAtMillis = lastSeenAtMillis,
        supportsColor = bulb.supportsRgb,
        supportsTemperature = bulb.supportsTemp,
        temperatureRange = bulb.resolvedRange() ?: systemConfig.kelvinRange() ?: userConfig.kelvinRange()
    )
}

/** Text field: absent, `JsonNull`, blank or non-string → null. */
private fun JsonObject?.text(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonObject?.obj(key: String): JsonObject? = this?.get(key) as? JsonObject

/** `cctRange` (system config) with the `extRange`/`whiteRange` user-config spellings as fallback. */
private fun JsonObject?.kelvinRange(): IntRange? =
    intRange("cctRange") ?: intRange("extRange") ?: intRange("whiteRange")

/** A reported Kelvin range, either `[min, max]` or `[min, step, max]`; anything else is unusable. */
private fun JsonObject?.intRange(key: String): IntRange? {
    val values = (this?.get(key) as? kotlinx.serialization.json.JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        ?: return null
    return when (values.size) {
        2 -> values[0]..values[1]
        in 3..Int.MAX_VALUE -> values.first()..values.last()
        else -> null
    }
}

/** The bulb's own resolved range, or null while it has not reported one. */
private fun WizBulb.resolvedRange(): IntRange? =
    if (supportsTemp && !cctRange.isNullOrEmpty()) minTemp..maxTemp else null
