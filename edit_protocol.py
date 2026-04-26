import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

# Add getModelConfig
import1 = """    suspend fun getSystemConfig(ip: String): WizResponse? {
        return sendCommand(ip, "getSystemConfig")
    }"""

replace1 = """    suspend fun getSystemConfig(ip: String): WizResponse? {
        return sendCommand(ip, "getSystemConfig")
    }

    /**
     * Get model configuration (including cctRange, hardware capabilities).
     */
    suspend fun getModelConfig(ip: String): WizResponse? {
        return sendCommand(ip, "getModelConfig")
    }"""

text = text.replace(import1, replace1)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("WizProtocol Done")
