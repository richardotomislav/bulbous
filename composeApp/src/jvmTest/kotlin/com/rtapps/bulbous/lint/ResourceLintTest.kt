package com.rtapps.bulbous.lint

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Deterministic lint for invariants the compiler cannot see. Rides the existing jvmTest CI job.
 *
 * - String resources: CMP substitutes only positional placeholders (`%1$s`), so a bare `%s`
 *   silently ships as literal text; and every key must exist in EN and ES.
 * - Composables: spacing (paddings, arrangements, elevations, Spacer gaps) comes from `Spacing`
 *   tokens, not literal `.dp` values (coding-standards.md).
 * - File size: screens and repository files stay under the cap that keeps them reviewable.
 *
 * Known limit: the spacing rule covers spacing positions only - component dimensions (icon and
 * hero sizes, shape radii, layout thresholds) are deliberately out of scope.
 */
class ResourceLintTest {

    private val moduleDir: File =
        listOf("", "composeApp", "../composeApp")
            .map { File(System.getProperty("user.dir"), it) }
            .firstOrNull { File(it, "src/commonMain/composeResources").isDirectory }
            ?: fail("cannot locate the composeApp module from ${System.getProperty("user.dir")}")

    /** EN to ES pairs, for both the shared and the Android-only resource sets. */
    private val resourcePairs = listOf(
        "src/commonMain/composeResources/values/strings.xml" to
            "src/commonMain/composeResources/values-es/strings.xml",
        "src/androidMain/res/values/strings.xml" to
            "src/androidMain/res/values-es/strings.xml",
    )

    @Test
    fun `string resources use only positional format specifiers`() {
        val offenders = mutableListOf<String>()
        for ((en, es) in resourcePairs) {
            for (path in listOf(en, es)) {
                File(moduleDir, path).readLines().forEachIndexed { index, line ->
                    Regex("%(?!%|\\d+\\$)[-+0-9#]*(\\.[0-9]+)?[A-Za-z]").findAll(line).forEach {
                        offenders += "$path:${index + 1}: ${line.trim()}"
                    }
                }
            }
        }
        assertTrue(
            offenders.isEmpty(),
            "non-positional placeholders (CMP substitutes only %N\$s):\n${offenders.joinToString("\n")}",
        )
    }

    @Test
    fun `EN and ES string resources have identical key sets`() {
        for ((en, es) in resourcePairs) {
            val enKeys = keysOf(File(moduleDir, en))
            val esKeys = keysOf(File(moduleDir, es))
            assertEquals(enKeys.toSet(), esKeys.toSet(), "$en and $es declare different keys")
            assertEquals(enKeys.size, enKeys.toSet().size, "$en declares a duplicate key")
            assertEquals(esKeys.size, esKeys.toSet().size, "$es declares a duplicate key")
        }
    }

    @Test
    fun `composables use spacing tokens instead of literal dp`() {
        val tokenFiles = setOf("Spacing.kt", "Shapes.kt", "Theme.kt", "ExtendedColors.kt")
        val spacingPosition = Regex(
            """(padding|spacedBy|PaddingValues|contentPadding|ContentPadding|tonalElevation|shadowElevation)\s*\([^)]*\d+\.dp""" +
                """|Spacer\([^)]*(?:height|width)\([^)]*\d+\.dp""",
        )
        val roots = listOf(
            "src/commonMain/kotlin/com/rtapps/bulbous/ui",
            "src/androidMain/kotlin",
            "src/jvmMain/kotlin",
        )
        val offenders = mutableListOf<String>()
        roots
            .map { File(moduleDir, it) }
            .flatMap { root -> root.walkTopDown().filter { it.isFile && it.extension == "kt" && it.name !in tokenFiles } }
            .forEach { file ->
                val text = file.readText()
                spacingPosition.findAll(text).forEach { match ->
                    val line = text.take(match.range.first).count { it == '\n' } + 1
                    offenders += "${file.relativeTo(moduleDir)}:$line: ${text.lineSequence().elementAt(line - 1).trim()}"
                }
            }
        assertTrue(
            offenders.isEmpty(),
            "spacing literals - pull from Spacing tokens:\n${offenders.joinToString("\n")}",
        )
    }

    @Test
    fun `ui screens and repository files stay under the size cap`() {
        val cap = 700
        val roots = listOf(
            "src/commonMain/kotlin/com/rtapps/bulbous/ui/screens",
            "src/commonMain/kotlin/com/rtapps/bulbous/repository",
        )
        val offenders = roots
            .map { File(moduleDir, it) }
            .flatMap { root -> root.walkTopDown().filter { it.isFile && it.extension == "kt" } }
            .map { it to it.readLines().size }
            .filter { (_, lines) -> lines > cap }
            .map { (file, lines) -> "${file.relativeTo(moduleDir)}: $lines lines" }
        assertTrue(offenders.isEmpty(), "files over $cap lines - decompose into collaborators:\n${offenders.joinToString("\n")}")
    }

    private fun keysOf(file: File): List<String> =
        Regex("""name="([^"]+)"""").findAll(file.readText()).map { it.groupValues[1] }.toList()
}
