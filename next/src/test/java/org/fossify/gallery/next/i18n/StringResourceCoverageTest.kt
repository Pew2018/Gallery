package org.fossify.gallery.next.i18n

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the promise made in docs/i18n.md: every shipped locale carries the same
 * keys as the Simplified Chinese base, with the same format specifiers. A locale
 * that silently loses a key falls back to Chinese at runtime, which is exactly the
 * failure this test is here to catch.
 */
class StringResourceCoverageTest {

    private val resDir: File = sequenceOf(File("src/main/res"), File("next/src/main/res"))
        .firstOrNull { it.isDirectory }
        ?: error("找不到 src/main/res，测试工作目录是 ${File(".").absolutePath}")

    private val baseFile = File(resDir, "values/strings.xml")
    private val baseStrings = parseStrings(baseFile)
    private val basePlurals = parsePlurals(baseFile)

    private val localeDirs: List<File> = resDir.listFiles().orEmpty()
        .filter { it.isDirectory && it.name.startsWith("values-") }
        .filter { File(it, "strings.xml").isFile }
        .filter { it.name != "values-night" }

    @Test
    fun everyLocaleHasTheSameKeysAsTheBase() {
        assertTrue("没有找到任何语言目录", localeDirs.isNotEmpty())
        for (dir in localeDirs) {
            val file = File(dir, "strings.xml")
            val strings = parseStrings(file)
            val plurals = parsePlurals(file)
            assertEquals("${dir.name} 缺少 key", emptySet<String>(), baseStrings.keys - strings.keys)
            assertEquals("${dir.name} 多出 key", emptySet<String>(), strings.keys - baseStrings.keys)
            assertEquals("${dir.name} 缺少 plurals", emptySet<String>(), basePlurals.keys - plurals.keys)
            assertEquals("${dir.name} 多出 plurals", emptySet<String>(), plurals.keys - basePlurals.keys)
        }
    }

    @Test
    fun everyLocaleKeepsTheSamePlaceholders() {
        for (dir in localeDirs) {
            val file = File(dir, "strings.xml")
            for ((key, value) in parseStrings(file)) {
                assertEquals(
                    "${dir.name} / $key 的占位符不一致",
                    specifiers(baseStrings.getValue(key)),
                    specifiers(value),
                )
            }
            for ((key, items) in parsePlurals(file)) {
                val expected = specifiers(basePlurals.getValue(key).first())
                for (item in items) {
                    val actual = specifiers(item)
                    assertTrue(
                        "${dir.name} / $key 的占位符不一致：$item",
                        actual == expected || actual.isEmpty(),
                    )
                }
            }
        }
    }

    @Test
    fun pluralsKeepAnOtherQuantityInEveryLocale() {
        for (dir in localeDirs) {
            val text = File(dir, "strings.xml").readText(charset = Charsets.UTF_8)
            if ("<plurals" !in text) continue
            val blocks = Regex(
                "<plurals name=\"([^\"]+)\">(.*?)</plurals>",
                RegexOption.DOT_MATCHES_ALL,
            ).findAll(text).associate { it.groupValues[1] to it.groupValues[2] }
            for ((name, body) in blocks) {
                assertTrue("${dir.name} / $name 缺少 other", "quantity=\"other\"" in body)
            }
        }
    }

    private fun specifiers(text: String): List<String> =
        Regex("%(?:\\d+\\$)?[sdfl]").findAll(text).map { it.value }.sorted().toList()

    private fun parseStrings(file: File): Map<String, String> {
        val text = file.readText(charset = Charsets.UTF_8)
        return Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(text)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun parsePlurals(file: File): Map<String, List<String>> {
        val text = file.readText(charset = Charsets.UTF_8)
        return Regex("<plurals name=\"([^\"]+)\">(.*?)</plurals>", RegexOption.DOT_MATCHES_ALL)
            .findAll(text)
            .associate { match ->
                val items = Regex("<item quantity=\"[^\"]*\">(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(match.groupValues[2])
                    .map { it.groupValues[1] }
                    .toList()
                match.groupValues[1] to items
            }
    }
}
