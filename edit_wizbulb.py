import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/model/WizBulb.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

# Modify WizBulb definition
import1 = """data class WizBulb(
    val ip: String,
    val mac: String,
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val rssi: Int = 0,
    val speed: Int? = null,
    val alias: String = ""
) {"""

replace1 = """data class WizBulb(
    val ip: String,
    val mac: String,
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val rssi: Int = 0,
    val speed: Int? = null,
    val alias: String = "",
    val cctRange: List<Int>? = null
) {"""

text = text.replace(import1, replace1)

# Modify supportsTemp and minTemp/maxTemp
import2 = """    /**
     * Check if this bulb supports color temperature.
     */
    val supportsTemp: Boolean
        get() = true

    /**
     * Get the minimum temperature supported by this bulb.
     * Default to 2700K for cool-to-warm bulbs.
     */
    val minTemp: Int
        get() = 2700

    /**
     * Get the maximum temperature supported by this bulb.
     * Default to 6500K for cool-to-warm bulbs.
     */
    val maxTemp: Int
        get() = 6500"""

replace2 = """    /**
     * Check if this bulb supports color temperature.
     */
    val supportsTemp: Boolean
        get() = cctRange != null && cctRange.size >= 4

    /**
     * Get the minimum temperature supported by this bulb.
     */
    val minTemp: Int
        get() = if (supportsTemp) cctRange!![0] else 2700

    /**
     * Get the maximum temperature supported by this bulb.
     */
    val maxTemp: Int
        get() = if (supportsTemp) cctRange!![2] else 6500"""

text = text.replace(import2, replace2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("WizBulb Done")
