import sys

# 1. Fix WizProtocol
path1 = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/protocol/WizProtocol.kt'
with open(path1, 'r', encoding='utf-8') as f:
    text1 = f.read()

import1 = """    suspend fun getSystemConfig(ip: String): WizResponse? {"""
replace1 = """    suspend fun getModelConfig(ip: String): WizResponse? {
        return sendCommand(ip, "getModelConfig")
    }

    suspend fun getSystemConfig(ip: String): WizResponse? {"""

if "fun getModelConfig" not in text1:
    text1 = text1.replace(import1, replace1, 1)

with open(path1, 'w', encoding='utf-8') as f:
    f.write(text1)

# 2. Fix BulbRepository
path2 = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt'
with open(path2, 'r', encoding='utf-8') as f:
    text2 = f.read()

# Add jsonArray import if missing
if "import kotlinx.serialization.json.jsonArray" not in text2:
    text2 = text2.replace("import kotlinx.serialization.json.jsonPrimitive", "import kotlinx.serialization.json.jsonPrimitive\nimport kotlinx.serialization.json.jsonArray\nimport kotlinx.serialization.json.int")

with open(path2, 'w', encoding='utf-8') as f:
    f.write(text2)

print("Fixed both files")
