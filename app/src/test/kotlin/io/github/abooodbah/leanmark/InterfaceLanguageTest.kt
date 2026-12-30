package io.github.abooodbah.leanmark

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * The Simplified Chinese interface from desktop LeanMark 0.8.0, the
 * Japanese one from 0.9.0 and the Russian one from 0.13.0. The setting follows the desktop core's
 * ParseLanguageSetting and LanguageSettingName; the text in values-zh-rCN,
 * values-ja and values-ru must be the desktop's own, from the tables in reader.js.
 */
class InterfaceLanguageTest {
    @Test
    fun eachSavedLanguageNameReadsBackAsItself() {
        assertEquals(listOf("system", "en", "zh-CN", "ja", "ru"), InterfaceLanguage.SETTINGS)
        for (name in InterfaceLanguage.SETTINGS) assertEquals(name, InterfaceLanguage.settingName(name))
    }

    @Test
    fun namesAreMatchedWithoutRegardToAsciiCase() {
        assertEquals("zh-CN", InterfaceLanguage.settingName("ZH-cn"))
        assertEquals("en", InterfaceLanguage.settingName("EN"))
        assertEquals("system", InterfaceLanguage.settingName("SYSTEM"))
        assertEquals("ja", InterfaceLanguage.settingName("JA"))
        assertEquals("ru", InterfaceLanguage.settingName("RU"))
    }

    @Test
    fun aMissingOrUnknownLanguageFollowsThePhone() {
        // Settings from 0.2.0 have no language; a later version may save one
        // this version does not have.
        for (name in listOf(null, "", "fr", "zh", "zh-TW", "en ", "zh_CN", "ja-JP", "jp", "ja_JP", "ru-RU", "uk")) {
            assertEquals("$name", "system", InterfaceLanguage.settingName(name))
        }
    }

    @Test
    fun theInterfaceIsTheChosenLanguageOrThePhones() {
        assertEquals("zh-CN", InterfaceLanguage.resolve("system", "zh-CN"))
        assertEquals("en", InterfaceLanguage.resolve("system", "en"))
        assertEquals("en", InterfaceLanguage.resolve("en", "zh-CN"))
        assertEquals("zh-CN", InterfaceLanguage.resolve("zh-CN", "en"))
        assertEquals("ja", InterfaceLanguage.resolve("system", "ja"))
        assertEquals("ja", InterfaceLanguage.resolve("ja", "zh-CN"))
        assertEquals("en", InterfaceLanguage.resolve("en", "ja"))
        assertEquals("ru", InterfaceLanguage.resolve("system", "ru"))
        assertEquals("ru", InterfaceLanguage.resolve("ru", "ja"))
        // The page has tables for these four only.
        assertEquals("en", InterfaceLanguage.resolve("system", "fr"))
        assertEquals("en", InterfaceLanguage.resolve("system", ""))
    }

    @Test
    fun thePageReportsALanguageChoice() {
        assertEquals(ReaderCommand.Language("zh-CN"), ReaderCommand.parse("language|zh-CN"))
        assertEquals(ReaderCommand.Language("en"), ReaderCommand.parse("LANGUAGE|En"))
        assertEquals(ReaderCommand.Language("system"), ReaderCommand.parse("language|system"))
        assertEquals(ReaderCommand.Language("ja"), ReaderCommand.parse("language|ja"))
        assertEquals(ReaderCommand.Language("ru"), ReaderCommand.parse("language|ru"))
        assertEquals(ReaderCommand.Language("system"), ReaderCommand.parse("language|klingon"))
    }

    @Test
    fun theHostMessageNamesTheSettingAndThePhonesLanguage() {
        val host = JSONObject(HostMessages.host(125, "wide", "zh-CN", "en", "0.4.0"))
        assertEquals("zh-CN", host.getString("language"))
        assertEquals("en", host.getString("systemLanguage"))
        assertEquals(125, host.getInt("zoom"))
        assertEquals("wide", host.getString("width"))
    }

    @Test
    fun thePageOpensInTheInterfaceLanguage() {
        assertEquals("https://reader.leanmark.invalid/reader.html?lang=zh-CN", ReaderAssets.pageUrl("zh-CN"))
        assertEquals("https://reader.leanmark.invalid/reader.html?lang=en", ReaderAssets.pageUrl("en"))
        assertEquals("https://reader.leanmark.invalid/reader.html?lang=ja", ReaderAssets.pageUrl("ja"))
        assertEquals("https://reader.leanmark.invalid/reader.html?lang=ru", ReaderAssets.pageUrl("ru"))
        assertEquals("https://reader.leanmark.invalid/reader.html?lang=en", ReaderAssets.pageUrl("fr&x=<"))
        assertEquals(ReaderAssets.Asset("reader/reader.html", "text/html"), ReaderAssets.route(ReaderAssets.pageUrl("zh-CN")))
    }

    @Test
    fun everyChineseStringIsTheDesktopsTranslationOfTheSameEnglish() = checkTranslations("values-zh-rCN", "zh-CN")

    @Test
    fun everyJapaneseStringIsTheDesktopsTranslationOfTheSameEnglish() = checkTranslations("values-ja", "ja")

    @Test
    fun everyRussianStringIsTheDesktopsTranslationOfTheSameEnglish() = checkTranslations("values-ru", "ru")

    private fun checkTranslations(folder: String, language: String) {
        val english = strings("values")
        val translated = strings(folder)
        assertTrue("$folder has strings", translated.isNotEmpty())
        for ((name, text) in translated) {
            val source = english[name]
            assertNotNull("$name has no English string", source)
            assertEquals("$name: \"$source\"", desktop(language)[source], text)
        }
    }

    @Test
    fun everyEnglishStringTheDesktopTranslatesIsTranslated() {
        for ((folder, language) in listOf("values-zh-rCN" to "zh-CN", "values-ja" to "ja", "values-ru" to "ru")) {
            val translated = strings(folder)
            for ((name, text) in strings("values")) {
                if (desktop(language).containsKey(text)) assertTrue("$name is translated on the desktop: $folder", name in translated)
            }
        }
    }

    /**
     * The app's strings the desktop has no Chinese, Japanese or Russian for.
     * They stay English, the fallback, in those interfaces. A new string must be
     * added here or translated from the desktop's tables.
     */
    @Test
    fun theseStringsHaveNoDesktopTranslation() {
        for (folder in listOf("values-zh-rCN", "values-ja", "values-ru")) {
            assertEquals(folder, untranslated, strings("values").keys - strings(folder).keys)
        }
    }

    private val untranslated =
        setOf(
            "cannot_read",
            "too_large_for_device",
            "no_file_picker",
            "no_app_for_link",
            "changed_copy_again",
            "section_too_large",
            "link_scheme_blocked",
            "link_other_files",
            "shared_text",
            "untitled",
            "webview_needed",
            "webview_none",
        )

    @Test
    fun androidPicksTheInterfaceLanguageThroughItsResources() {
        assertEquals("en", strings("values", "language.xml")["interface_language"])
        assertEquals("zh-CN", strings("values-zh-rCN", "language.xml")["interface_language"])
        assertEquals("ja", strings("values-ja", "language.xml")["interface_language"])
        assertEquals("ru", strings("values-ru", "language.xml")["interface_language"])
        // Only zh-rCN: a bare values-zh would also be used for Traditional Chinese.
        val folders = File("src/main/res").list()!!.filter { it.startsWith("values-zh") || it.startsWith("values-b+zh") }
        assertEquals(listOf("values-zh-rCN"), folders)
        // One Japanese folder, for every region.
        assertEquals(listOf("values-ja"), File("src/main/res").list()!!.filter { it.startsWith("values-ja") || it.startsWith("values-b+ja") })
    }

    /** Translatable strings in res/[folder]/[file], by name, unescaped. */
    private fun strings(folder: String, file: String = "strings.xml"): Map<String, String> {
        val path = File("src/main/res/$folder/$file")
        if (!path.isFile) return emptyMap()
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path).documentElement
        val nodes = root.getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent.replace("\\'", "'").replace("\\\"", "\"") }
    }

    /** English to [language] ("zh-CN", "ja" or "ru"), from the desktop tables in reader.js. */
    private fun desktop(language: String): Map<String, String> = desktopTables[language].orEmpty()

    private val desktopTables: Map<String, Map<String, String>> by lazy {
        val script = File("src/main/assets/reader/reader.js").readText()
        val block = script.substringAfter("// BEGIN interface strings").substringBefore("// END interface strings")
        val entry = Regex("""^\s*"((?:[^"\\]|\\.)*)": "((?:[^"\\]|\\.)*)",?\s*$""")
        val tables = mutableMapOf<String, MutableMap<String, String>>()
        var table = ""
        for (line in block.lines()) {
            val trimmed = line.trim()
            when {
                trimmed == "en: {" -> table = "en"
                trimmed == "\"zh-CN\": {" -> table = if ("hostMessages" in tables) "host" else "zh-CN"
                // Desktop 0.9.0 adds a Japanese table after each Chinese one.
                trimmed == "ja: {" -> table = if ("hostMessages" in tables) "host-ja" else "ja"
                // Desktop 0.13.0 adds a Russian one after that.
                trimmed == "ru: {" -> table = if ("hostMessages" in tables) "host-ru" else "ru"
                trimmed.startsWith("var hostMessages") -> tables["hostMessages"] = mutableMapOf()
                else -> entry.find(line)?.let { match ->
                    tables.getOrPut(table) { mutableMapOf() }[match.groupValues[1]] = match.groupValues[2]
                }
            }
        }
        val en = tables.getValue("en")
        listOf("zh-CN" to "host", "ja" to "host-ja", "ru" to "host-ru").filter { it.first in tables }.associate { (language, host) ->
            val table = tables.getValue(language)
            assertTrue("reader.js has the desktop's $language table", en.size > 100 && table.size > 100)
            val result = mutableMapOf<String, String>()
            for ((key, text) in en) table[key]?.let { result[text] = it }
            result.putAll(tables.getValue(host))
            language to result
        }
    }
}
