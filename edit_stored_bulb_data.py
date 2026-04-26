import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/BulbStorage.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

import1 = """data class StoredBulbData(
    val ip: String,
    val mac: String,
    val alias: String = "",
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null
)"""

replace1 = """data class StoredBulbData(
    val ip: String,
    val mac: String,
    val alias: String = "",
    val state: Boolean = false,
    val dimming: Int = 100,
    val sceneId: Int = 0,
    val temp: Int? = null,
    val r: Int? = null,
    val g: Int? = null,
    val b: Int? = null,
    val cctRange: List<Int>? = null
)"""

text = text.replace(import1, replace1)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("BulbStorage Done")
