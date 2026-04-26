import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/repository/BulbRepository.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

repo1 = """        _bulbs.update { existing ->
            val existingByMac = existing.associateBy { it.mac }
            allFound.map { newBulb ->
                val old = existingByMac[newBulb.mac]
                if (old != null) {
                    newBulb.copy(alias = old.alias.ifBlank { newBulb.alias })
                } else {
                    newBulb
                }
            }
        }"""

repo2 = """        _bulbs.update { existing ->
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

text = text.replace(repo1, repo2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("Done")
