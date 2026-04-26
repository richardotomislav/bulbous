import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

import_func = """        // Check if any known bulbs weren't found via broadcast"""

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

        // Check if any known bulbs weren't found via broadcast"""

text = text.replace(import_func, replace_func, 1)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("Injected fetchCapabilities")
