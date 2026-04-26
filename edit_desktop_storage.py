import sys

path = 'composeApp/src/jvmMain/kotlin/com/example/wiztroller/FileBulbStorage.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

import1 = """                        b = stored.b,
                        rssi = 0
                    )"""

replace1 = """                        b = stored.b,
                        rssi = 0,
                        cctRange = stored.cctRange
                    )"""

text = text.replace(import1, replace1)

import2 = """                    g = bulb.g,
                    b = bulb.b
                )"""

replace2 = """                    g = bulb.g,
                    b = bulb.b,
                    cctRange = bulb.cctRange
                )"""

text = text.replace(import2, replace2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("FileBulbStorage Done")
