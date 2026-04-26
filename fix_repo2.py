import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

# Remove the incorrectly placed fetchCapabilities
wrong_func = """    private suspend fun fetchCapabilities(bulb: WizBulb): WizBulb {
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

"""

text = text.replace(wrong_func, "")

# Insert it before discoverBulbs
target = """    /**
     * Discover all WiZ bulbs on the LAN and merge with existing state."""

correct_func = """    private suspend fun fetchCapabilities(bulb: WizBulb): WizBulb {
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
     * Discover all WiZ bulbs on the LAN and merge with existing state."""

text = text.replace(target, correct_func)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("Fixed repo 2")
