package com.webman.android.parser

import com.webman.android.data.parser.SetupFormParser
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.WebmanEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupFormParserTest {

    private val sampleHtml = """
        <html><body>
        webMAN 1.47.50d MOD
        <form name="f" method="get" action="/setup.ps3">
            <input type="checkbox" name="u0" value="1" checked> USB000
            <input type="checkbox" name="nd0" value="1"> net0
            <input type="text" name="neth0" value="192.168.1.2">
            <input type="number" name="netp0" value="38008">
            <input type="checkbox" name="fc" value="1" checked>
            <input type="radio" name="temp" value="0" checked> Auto
            <input type="radio" name="temp" value="1"> Manual
            <input type="radio" name="temp" value="3"> Auto #2
            <input type="radio" name="temp" value="2"> SYSCON
            <input type="number" name="step" value="68">
            <input type="checkbox" name="umt" value="1" checked>
            <input type="number" name="mt" value="10">
            <input type="text" name="vID1" value="000000010085000B">
            <input type="password" name="pwd" value="segredo123">
            <input type="checkbox" name="unknown_flag" value="1" checked>
            <select name="l" id="l">
                <option value="0">English</option>
                <option value="6">Português</option>
            </select><script>document.getElementById("l").value=1*"   6"</script>
            <select name="ic" id="ic">
                <option value="0">MM COVERS</option>
                <option value="3">ONLINE COVERS</option>
            </select><script>document.getElementById("ic").value=   3</script>
            <select name="xi" id="xi">
                <option value="0x03">None</option>
                <option value="0x01">Path + ID</option>
            </select><script>document.getElementById("xi").value="0x"+("0"+(1*"   1").toString(16)).slice(-2);</script>
            <select name="gc" id="gc"><option value="0000">Default</option></select><script>document.getElementById("gc").value="0550"</script>
            <input type="radio" name="b" value="0" id="b_0"> 0 sec
            <input type="radio" name="b" value="5" id="b_5"> 5 sec
            <script>id=1*"   5";document.getElementById("b_"+id).checked=true;</script>
            <datalist id="cmds">
                <option>/xmb.ps3${'$'}block_servers</option>
                <option>/refresh.ps3?xmb</option>
            </datalist>
            <input type="submit" value="Save">
        </form>
        <hr color="blue"/>webMAN 1.47.50d MOD - Simple Web Server [Full] [ADMIN]
        </body></html>
    """.trimIndent()

    @Test
    fun parsesFullFormJsInitializersOverclockOptionsAndRoundTripsQuerySafely() {
        val state = SetupFormParser.parse(sampleHtml)
        assertEquals(WebmanEdition.FULL, state.edition)
        assertTrue(state.fields.any { it.name == "unknown_flag" && it.checked })
        assertTrue(state.fields.first { it.name == "vID1" }.isSensitive)
        assertTrue(state.fields.first { it.name == "pwd" }.isSensitive)

        assertEquals("6", state.fields.first { it.name == "l" }.value)
        assertEquals("3", state.fields.first { it.name == "ic" }.value)
        assertEquals("0x01", state.fields.first { it.name == "xi" }.value)
        assertEquals("5", state.fields.first { it.name == "b" }.value)

        val gcField = state.fields.first { it.name == "gc" }
        assertEquals("0550", gcField.value)
        assertTrue(gcField.options.any { it.value == "0600" && it.label == "600 MHz" })
        assertEquals(listOf("/xmb.ps3\$block_servers", "/refresh.ps3?xmb"), state.customComboPresets)

        val query = SetupFormParser.buildQueryString(state.fields)
        assertTrue(query.contains("u0=1"))
        assertFalse("Checkbox desmarcado não pode ser enviado!", query.contains("nd0="))
        assertTrue("unknown_flag precisa ser preservado", query.contains("unknown_flag=1"))
        assertTrue("&ic= precisa aparecer após &", query.contains("&ic="))
        assertTrue("mt precisa preceder umt", query.indexOf("mt=10") < query.indexOf("umt=1"))
    }

    @Test
    fun dualCheckedSysconRadioSelectsLastCheckedAndValidatesStepInsteadOfTemp() {
        val dualCheckedHtml = """
            <html><body>
            <form action="/setup.ps3">
                <input type="checkbox" name="u0" value="1" checked>
                <input type="radio" name="temp" value="0" checked> Auto
                <input type="radio" name="temp" value="2" checked> SYSCON
                <input type="number" name="step" value="70">
                <select name="ic" id="ic"><option value="0">MM</option></select>
            </form>
            </body></html>
        """.trimIndent()
        val parsed = SetupFormParser.parse(dualCheckedHtml)
        assertEquals("2", parsed.fields.first { it.name == "temp" }.value)
        assertNull("temp='2' é radio de modo e não pode falhar como °C!", SetupFormParser.validate(parsed.fields))

        val badStep = parsed.fields.map {
            if (it.name == "step") it.copy(kind = SetupFieldKind.NUMBER, value = "99") else it
        }
        assertNotNull(SetupFormParser.validate(badStep))

        val onlyIcForm = SetupFormParser.parse(
            """<form action="/setup.ps3"><select name="ic"><option value="1" selected>ICON0</option></select></form>""",
        )
        val query = SetupFormParser.buildQueryString(onlyIcForm.fields)
        assertTrue("ic= nunca pode estar na posição 0", query.contains("&ic="))
        assertFalse(query.startsWith("ic="))
    }

    @Test
    fun sanitizesSensitiveIdsPasswordAndConsoleTrademarks() {
        val base = SetupFormParser.parse(sampleHtml)
        val leaked = "Erro enviando vID1=000000010085000B pwd=segredo123"
        val sanitized = SetupFormParser.sanitizeForLog(leaked, base.fields)
        assertFalse(sanitized.contains("000000010085000B"))
        assertFalse(sanitized.contains("segredo123"))
        assertTrue(sanitized.contains("********"))

        assertEquals(
            "Console / Clássico 2 / Clássico 1 / Portátil / Servidor LAN / PS3MAPI",
            SetupFormParser.sanitizeServerText("PLAYSTATION®3 / PS2 / PS1 / PSP / PS3NETSRV / PS3MAPI"),
        )
    }

    @Test
    fun classifiesSaveImpactCorrectly() {
        val original = SetupFormParser.parse(sampleHtml).fields
        val changedStep = original.map { if (it.name == "step") it.copy(value = "65") else it }
        assertEquals(SetupSaveImpact.IMMEDIATE, SetupFormParser.classifyImpact(original, changedStep))

        val changedNet = original.map { if (it.name == "nd0") it.copy(checked = true) else it }
        assertEquals(SetupSaveImpact.RELOAD_XMB_OR_REFRESH, SetupFormParser.classifyImpact(original, changedNet))

        val changedBoot = original.map { if (it.name == "b") it.copy(value = "0") else it }
        assertEquals(SetupSaveImpact.REBOOT_REQUIRED, SetupFormParser.classifyImpact(original, changedBoot))
    }

    @Test
    fun parsesSmanVersionZeroPaddedRadioPwdLastAndValidations() {
        val smanHtml = """
            <html><body>
            sMAN 1.15n
            <form action="/setup.ps3">
                <input type="text" name="pwd" value="segredo">
                <input type="number" name="mfan" value="50">
                <input type="number" name="mfs" value="30">
                <input type="radio" name="b" value="00"> Opção 0
                <input type="radio" name="b" value="05"> Opção 5
                <input type="text" name="f0" value="bad&char">
                <select name="ic"><option value="0" selected>MM</option></select>
                <script>id=1*"05";document.getElementById("b_"+id).checked=true;</script>
            </form>
            </body></html>
        """.trimIndent()
        val parsed = SetupFormParser.parse(smanHtml)
        assertEquals("1.15n", parsed.version)
        assertEquals("05", parsed.fields.first { it.name == "b" }.value)

        // mfan <= mfs precisa falhar na validação + & proibido + port não numérico
        assertNotNull(SetupFormParser.validate(parsed.fields))

        val validFields = parsed.fields.map {
            when (it.name) {
                "mfs" -> it.copy(value = "60")
                "f0" -> it.copy(value = "clean_folder")
                else -> it
            }
        }
        assertNull(SetupFormParser.validate(validFields))
        val query = SetupFormParser.buildQueryString(validFields)
        assertTrue("pwd= deve ficar no final da query", query.endsWith("&pwd=segredo"))
    }
}
