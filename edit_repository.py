import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

# 1. Add jsonArray import
import_line = "import kotlinx.serialization.json.jsonPrimitive"
replace_import = "import kotlinx.serialization.json.jsonPrimitive\nimport kotlinx.serialization.json.jsonArray\nimport kotlinx.serialization.json.int"
if "import kotlinx.serialization.json.jsonArray" not in text:
    text = text.replace(import_line, replace_import)

# 2. Add fetchCapabilities function
fetch_func = """    /**
     * Check if any known bulbs weren't found via broadcast
"""

replace_func = """    private suspend fun fetchCapabilities(bulb: WizBulb): WizBulb {
        if (bulb.cctRange != null) return bulb
        
        try {
            val response = protocol.getModelConfig(bulb.ip)
            val result = response?.result ?: return bulb
            
            val cctRangeArray = result["cctRange"]?.jsonArray
            if (cctRangeArray != null && cctRangeArray.size >= 4) {
                val cctRange = cctRangeArray.mapNotNull { it.jsonPrimitive.int }
                if (cctRange.size >= 4) {
                    log.i("BulbRepository", "Fetched capabilities for ${bulb.mac}: $cctRange")
                    return bulb.copy(cctRange = cctRange)
                }
            }
        } catch (e: Exception) {
            log.w("BulbRepository", "Failed to fetch capabilities for ${bulb.mac}: ${e.message}")
        }
        return bulb
    }

    /**
     * Check if any known bulbs weren't found via broadcast
"""
text = text.replace(fetch_func, replace_func)

# 3. Update merging in discoverBulbs
merge_old = """        _bulbs.update { existing ->
            val existingByMac = existing.associateBy { it.mac }.toMutableMap()
            allFound.forEach { newBulb ->
                val old = existingByMac[newBulb.mac]
                existingByMac[newBulb.mac] = if (old != null) {
                    newBulb.copy(alias = old.alias.ifBlank { newBulb.alias })
                } else {
                    newBulb
                }
            }
            existingByMac.values.toList()
        }"""

merge_new = """        // Fetch capabilities for all newly discovered bulbs that don't have them
        // We do this concurrently or one by one. One by one is safer.
        val fullyResolvedBulbs = allFound.map { newBulb ->
            val existingCct = knownBulbs.find { it.mac == newBulb.mac }?.cctRange
            if (existingCct != null) {
                newBulb.copy(cctRange = existingCct)
            } else {
                fetchCapabilities(newBulb)
            }
        }

        _bulbs.update { existing ->
            val existingByMac = existing.associateBy { it.mac }.toMutableMap()
            fullyResolvedBulbs.forEach { newBulb ->
                val old = existingByMac[newBulb.mac]
                existingByMac[newBulb.mac] = if (old != null) {
                    newBulb.copy(
                        alias = old.alias.ifBlank { newBulb.alias },
                        cctRange = old.cctRange ?: newBulb.cctRange,
                        temp = newBulb.temp ?: old.temp,
                        r = newBulb.r ?: old.r,
                        g = newBulb.g ?: old.g,
                        b = newBulb.b ?: old.b
                    )
                } else {
                    newBulb
                }
            }
            existingByMac.values.toList()
        }"""
text = text.replace(merge_old, merge_new)

# 4. Update refreshBulb merge
refresh_old = """        _bulbs.update { list ->
            list.map { if (it.mac == mac) updated.copy(alias = it.alias) else it }
        }"""

refresh_new = """        val fullyResolved = fetchCapabilities(updated.copy(cctRange = bulb.cctRange))
        _bulbs.update { list ->
            list.map { 
                if (it.mac == mac) {
                    fullyResolved.copy(
                        alias = it.alias,
                        cctRange = fullyResolved.cctRange ?: it.cctRange,
                        temp = fullyResolved.temp ?: it.temp,
                        r = fullyResolved.r ?: it.r,
                        g = fullyResolved.g ?: it.g,
                        b = fullyResolved.b ?: it.b
                    )
                } else it 
            }
        }"""
text = text.replace(refresh_old, refresh_new)


with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("BulbRepository Done")
