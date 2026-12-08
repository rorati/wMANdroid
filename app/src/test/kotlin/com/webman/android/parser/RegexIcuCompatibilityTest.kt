package com.webman.android.parser

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.network.WebmanFtpClient
import com.webman.android.data.parser.FileManagerParser
import com.webman.android.data.parser.GamesParser
import com.webman.android.data.parser.Ps3MapiParser
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.data.parser.StatusParser
import com.webman.android.data.parser.WmAppsXmlParser
import com.webman.android.data.repository.HttpWebmanRepository
import com.webman.android.model.SystemMetrics
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O engine de regex do Android (ICU) rejeita `{`, `}` e `]` literais sem escape,
 * coisa que o java.util.regex da JVM aceita. Este teste faz um lint estrutural das
 * regexes dos parsers para pegar esse tipo de crash antes de ir para o celular.
 */
class RegexIcuCompatibilityTest {

    private val quantifier = Regex("""\{\d+(,\d*)?\}""")

    /** Retorna a lista de problemas encontrados no padrão. */
    private fun lint(pattern: String): List<String> {
        val problems = mutableListOf<String>()
        var i = 0
        var inClass = false
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                c == '\\' -> {
                    if (i + 1 < pattern.length && pattern[i + 1] == 'x' && pattern.getOrNull(i + 2) == '{') {
                        problems += "\\x{...} na posição $i (use \\uXXXX)"
                    }
                    i += 2
                    continue
                }
                inClass && c == ']' -> inClass = false
                !inClass && c == '[' -> {
                    inClass = true
                    if (pattern.getOrNull(i + 1) == '^') i++
                    if (pattern.getOrNull(i + 1) == ']') problems += "']' logo após '[' na posição $i"
                }
                !inClass && c == ']' -> problems += "']' sem escape na posição $i"
                !inClass && c == '{' -> {
                    val m = quantifier.find(pattern, i)?.takeIf { it.range.first == i }
                    if (m == null || i == 0) problems += "'{' sem escape na posição $i" else { i += m.value.length; continue }
                }
                !inClass && c == '}' -> problems += "'}' sem escape na posição $i"
            }
            i++
        }
        return problems
    }

    @Test
    fun lintDetectsKnownBadPatterns() {
        assertTrue(lint("""\{img:"x"}""").isNotEmpty())
        assertTrue(lint("""\[([A-Z]{4}\d{5})]""").isNotEmpty())
        assertTrue(lint("""\x{FFFD}""").isNotEmpty())
        assertTrue(lint("""\{img:"x"\}""").isEmpty())
        assertTrue(lint("""\[([A-Z]{4}\d{5})\]""").isEmpty())
        assertTrue(lint("""\.ntfs\[[^\]]*\]$""").isEmpty())
    }

    @Test
    fun allParserPatternsAreIcuSafe() {
        val all = StatusParser.allPatterns +
            GamesParser.allPatterns +
            SystemMetrics.allPatterns +
            FileManagerParser.allPatterns +
            SetupFormParser.allPatterns +
            WmAppsXmlParser.allPatterns +
            Ps3MapiParser.allPatterns +
            WebmanEndpoints.allPatterns +
            WebmanFtpClient.allPatterns +
            HttpWebmanRepository.allPatterns
        assertTrue(all.size >= 50)
        val failures = all.flatMap { r -> lint(r.pattern).map { "${r.pattern}  →  $it" } }
        assertTrue("Regexes incompatíveis com ICU:\n" + failures.joinToString("\n"), failures.isEmpty())
    }
}
