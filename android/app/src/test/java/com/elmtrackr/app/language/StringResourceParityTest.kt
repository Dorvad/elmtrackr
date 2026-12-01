package com.elmtrackr.app.language

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Holds the 1.4.0 strings to the same shape in all four languages.
 *
 * Lint's `MissingTranslation` is the usual guard, and it says nothing about the two
 * mistakes a translation makes most easily: a format argument dropped or renumbered,
 * which crashes or prints the wrong figure only in that language, and a `<plurals>`
 * that is missing a category its language needs, which falls back to `other` and
 * reads "2 days" where Hebrew wants its dual or Russian its genitive. Both are
 * invisible in English and in review, so they are checked here from the XML itself.
 *
 * Scope: `strings_orbit.xml`, `strings_december.xml` and the `clock_style_*` names in
 * `strings_domain.xml`. The older files were translated before this test existed and
 * are left to lint.
 *
 * Pure JVM: the files are read from the module's `src/main/res`, found by walking up
 * from the working directory, so it runs from Gradle and from `android/app` alike.
 */
class StringResourceParityTest {

    @Test
    fun `every translatable name exists in every language and nowhere else`() {
        val problems = mutableListOf<String>()
        for (file in WHOLE_FILES) {
            val english = parse(ENGLISH, file)
            for (language in TRANSLATIONS) {
                val translated = parse(language, file)
                problems += english.nameMismatches(translated, "$language/$file")
            }
        }
        val englishFaces = parse(ENGLISH, FACE_NAMES_FILE).only(FACE_NAME_PREFIX)
        assertTrue("No clock_style_ names found in $FACE_NAMES_FILE", englishFaces.strings.isNotEmpty())
        for (language in TRANSLATIONS) {
            val translatedFaces = parse(language, FACE_NAMES_FILE).only(FACE_NAME_PREFIX)
            problems += englishFaces.nameMismatches(translatedFaces, "$language/$FACE_NAMES_FILE")
        }
        assertNone("Names that are missing, orphaned or wrongly translated", problems)
    }

    @Test
    fun `every translated string takes the arguments the English one takes`() {
        val problems = mutableListOf<String>()
        for (file in WHOLE_FILES + FACE_NAMES_FILE) {
            val english = parse(ENGLISH, file).scoped(file)
            for (language in TRANSLATIONS) {
                val translated = parse(language, file).scoped(file)
                for ((name, text) in translated.strings) {
                    val expected = english.strings[name]?.let(::formatArguments) ?: continue
                    val actual = formatArguments(text)
                    if (actual != expected) {
                        problems += "$language/$file $name: takes $actual, English takes $expected"
                    }
                }
            }
        }
        assertNone("Strings whose format arguments differ from English", problems)
    }

    /**
     * A plural's items may differ in one way only: a category that stands for a
     * single number — Hebrew's `one` and `two`, Arabic's `zero`, `one` and `two` —
     * may spell that number out ("יומיים", "مناوبتان") and so leave an argument
     * unused. Every other item quotes whatever the English sentence quotes. Russian
     * has no such category: its `one` is also 21 and 101.
     */
    @Test
    fun `every plural item takes the arguments the English plural takes`() {
        val problems = mutableListOf<String>()
        for (file in WHOLE_FILES) {
            val english = parse(ENGLISH, file)
            for (language in TRANSLATIONS) {
                for ((name, items) in parse(language, file).plurals) {
                    val expected = english.plurals[name]?.values?.flatMap(::formatArguments)?.toSet() ?: continue
                    for ((quantity, text) in items) {
                        val actual = formatArguments(text)
                        val fits = if (quantity in SINGLE_NUMBER_QUANTITIES.getValue(language)) {
                            expected.containsAll(actual)
                        } else {
                            actual == expected
                        }
                        if (!fits) {
                            problems += "$language/$file $name[$quantity]: takes $actual, English takes $expected"
                        }
                    }
                }
            }
        }
        assertNone("Plural items whose format arguments differ from English", problems)
    }

    @Test
    fun `every plural carries the quantities its language needs`() {
        val problems = mutableListOf<String>()
        var checked = 0
        for (file in WHOLE_FILES) {
            for (language in TRANSLATIONS + ENGLISH) {
                for ((name, items) in parse(language, file).plurals) {
                    checked++
                    val expected = REQUIRED_QUANTITIES.getValue(language)
                    if (items.keys != expected) {
                        problems += "$language/$file $name: has ${items.keys.sorted()}, needs ${expected.sorted()}"
                    }
                }
            }
        }
        assertTrue("No plurals were found to check", checked > 0)
        assertNone("Plurals with the wrong set of quantities", problems)
    }

    /**
     * A bare `%d` is legal when a string has one argument, and it is how a second one
     * gets added later without anyone noticing that the order now matters. The
     * translations often do reorder — the case ending follows the word order — so
     * they name every argument by position.
     */
    @Test
    fun `translations name every argument by its position`() {
        val problems = mutableListOf<String>()
        for (file in WHOLE_FILES) {
            for (language in TRANSLATIONS) {
                val resources = parse(language, file)
                val texts = resources.strings.entries.map { it.key to it.value } +
                    resources.plurals.flatMap { (name, items) -> items.map { "$name[${it.key}]" to it.value } }
                for ((name, text) in texts) {
                    if (FORMAT_ARGUMENT.findAll(text).any { it.value != "%%" && it.groupValues[1].isEmpty() }) {
                        problems += "$language/$file $name: \"$text\""
                    }
                }
            }
        }
        assertNone("Translated strings with an unnumbered format argument", problems)
    }

    /**
     * A right-to-left line that opens with a Latin word — "ElmTrackr Orbit" — is laid
     * out left to right: the text takes its direction from its first strong
     * character. Such strings open with a RIGHT-TO-LEFT MARK instead, as the rest of
     * `values-iw` and `values-ar` do.
     */
    @Test
    fun `no Hebrew or Arabic string opens with a Latin letter`() {
        val problems = mutableListOf<String>()
        for (file in WHOLE_FILES + FACE_NAMES_FILE) {
            for (language in RIGHT_TO_LEFT) {
                val resources = parse(language, file).scoped(file)
                val texts = resources.strings.entries.map { it.key to it.value } +
                    resources.plurals.flatMap { (name, items) -> items.map { "$name[${it.key}]" to it.value } }
                for ((name, text) in texts) {
                    val first = text.firstOrNull() ?: continue
                    if (first in 'A'..'Z' || first in 'a'..'z') problems += "$language/$file $name: \"$text\""
                }
            }
        }
        assertNone("Right-to-left strings that open with a Latin letter", problems)
    }

    /** The suppressions the English-only rows carried are gone, and stay gone. */
    @Test
    fun `no file in scope hides a missing translation from lint`() {
        val hidden = (WHOLE_FILES + FACE_NAMES_FILE).filter { file ->
            resourceFile(ENGLISH, file).readText().replace(XML_COMMENT, "").contains("MissingTranslation")
        }
        assertEquals("English files that still suppress MissingTranslation", emptyList<String>(), hidden)
    }

    // ── Reading the files ─────────────────────────────────────────────────────

    /** One resource file: its translatable strings, its plurals, and the names marked untranslatable. */
    private data class Resources(
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>,
        val untranslatable: Set<String>,
    ) {
        fun only(prefix: String) = Resources(
            strings = strings.filterKeys { it.startsWith(prefix) },
            plurals = plurals.filterKeys { it.startsWith(prefix) },
            untranslatable = untranslatable.filterTo(mutableSetOf()) { it.startsWith(prefix) },
        )

        /** The whole file, or only the face names for the one file this test reads in part. */
        fun scoped(file: String) = if (file == FACE_NAMES_FILE) only(FACE_NAME_PREFIX) else this

        /** What [translated] lacks, has too much of, or translates although it must not. */
        fun nameMismatches(translated: Resources, where: String): List<String> =
            (strings.keys - translated.strings.keys).map { "$where: string $it is not translated" } +
                (translated.strings.keys - strings.keys).map { "$where: string $it is not in English" } +
                (plurals.keys - translated.plurals.keys).map { "$where: plurals $it is not translated" } +
                (translated.plurals.keys - plurals.keys).map { "$where: plurals $it is not in English" } +
                (translated.strings.keys + translated.untranslatable).intersect(untranslatable)
                    .map { "$where: $it is translatable=\"false\" in English and must not be here" }
    }

    private fun parse(language: String, file: String): Resources {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(resourceFile(language, file)).documentElement
        val strings = mutableMapOf<String, String>()
        val plurals = mutableMapOf<String, Map<String, String>>()
        val untranslatable = mutableSetOf<String>()
        for (element in root.children()) {
            val name = element.getAttribute("name")
            when {
                element.getAttribute("translatable") == "false" -> untranslatable += name
                element.tagName == "string" -> strings[name] = element.textContent
                element.tagName == "plurals" ->
                    plurals[name] = element.children().associate { it.getAttribute("quantity") to it.textContent }
            }
        }
        return Resources(strings, plurals, untranslatable)
    }

    private fun Element.children(): List<Element> =
        (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

    private fun resourceFile(language: String, file: String): File {
        val folder = if (language == ENGLISH) "values" else "values-$language"
        val resource = File(moduleRoot(), "src/main/res/$folder/$file")
        assertTrue("Could not find $resource", resource.isFile)
        return resource
    }

    /** The app module, whether the tests are run from it or from the directory above. */
    private fun moduleRoot(): File {
        val start = File(System.getProperty("user.dir") ?: ".").absoluteFile
        return generateSequence(start) { it.parentFile }
            .firstNotNullOfOrNull { dir ->
                listOf(dir, File(dir, "app")).firstOrNull { File(it, "src/main/res/values").isDirectory }
            }
            ?: throw AssertionError("Could not locate the app module from $start")
    }

    /**
     * The arguments [text] takes, as "position:conversion": `%1$d` and a lone `%d`
     * are both "1:d". Unnumbered arguments count up from one, as `String.format`
     * numbers them. `%%` is a percent sign and takes nothing.
     */
    private fun formatArguments(text: String): Set<String> {
        var next = 1
        return FORMAT_ARGUMENT.findAll(text)
            .filter { it.value != "%%" }
            .map { match ->
                val position = match.groupValues[1].ifEmpty { (next++).toString() }
                "$position:${match.groupValues[2]}"
            }
            .toSet()
    }

    private fun assertNone(what: String, problems: List<String>) {
        assertTrue("$what:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private companion object {
        const val ENGLISH = "en"
        val TRANSLATIONS = listOf("iw", "ar", "ru")
        val RIGHT_TO_LEFT = listOf("iw", "ar")

        val WHOLE_FILES = listOf("strings_orbit.xml", "strings_december.xml")
        const val FACE_NAMES_FILE = "strings_domain.xml"
        const val FACE_NAME_PREFIX = "clock_style_"

        /**
         * The plural categories each language's files carry. Hebrew keeps `many`
         * beside `other`, as every older plural in `values-iw` does: Android releases
         * built on older plural rules still ask for it at 20, 30 and so on.
         */
        val REQUIRED_QUANTITIES = mapOf(
            ENGLISH to setOf("one", "other"),
            "iw" to setOf("one", "two", "many", "other"),
            "ar" to setOf("zero", "one", "two", "few", "many", "other"),
            "ru" to setOf("one", "few", "many", "other"),
        )

        /** The categories that are one number and nothing else, so may write it as a word. */
        val SINGLE_NUMBER_QUANTITIES = mapOf(
            "iw" to setOf("one", "two"),
            "ar" to setOf("zero", "one", "two"),
            "ru" to emptySet(),
        )

        /**
         * `%%`, or an argument: an optional position, flags and width, and the
         * conversion letter. A percent sign followed by a space or a non-Latin
         * letter ("100% is", "100% הוא") is not an argument and does not match.
         */
        val FORMAT_ARGUMENT = Regex("""%%|%(?:(\d+)\$)?[-#+0,(]*\d*(?:\.\d+)?([a-zA-Z])""")

        val XML_COMMENT = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    }
}
