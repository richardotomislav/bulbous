import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/model/WizBulb.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

import1 = """    /**
     * Check if this bulb supports color temperature.
     */
    val supportsTemp: Boolean
        get() = temp != null"""

import2 = """    /**
     * Check if this bulb supports color temperature.
     */
    val supportsTemp: Boolean
        get() = true"""

text = text.replace(import1, import2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("Done")
