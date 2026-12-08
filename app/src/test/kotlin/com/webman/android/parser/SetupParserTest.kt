package com.webman.android.parser

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.parser.SetupParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupParserTest {

    @Test
    fun parsesCheckboxesAndInvertsNoGroup() {
        val html = """
            <html><body><form action="/setup.ps3">
              <input type="checkbox" name="rf" value="1" checked="checked" />
              <input type="checkbox" name="ng" value="1" />
              <input type="checkbox" name="tid" value="1" checked />
              <input type="checkbox" name="lp" value="1" />
              <input type="checkbox" name="wn" value="1" checked />
              <input type="checkbox" name="warn" value="1" />
            </form></body></html>
        """.trimIndent()

        val parsed = SetupParser.parseSetupForm(html)
        assertEquals(true, parsed.disableStartupScan)
        assertEquals(true, parsed.groupXmbContent) // ng desmarcado = agrupar ativo
        assertEquals(true, parsed.showTitleId)
        assertEquals(false, parsed.loadLastGame)
        assertEquals(true, parsed.disableStartupNotify)
        assertEquals(false, parsed.disableTempWarnings)
    }

    @Test
    fun handlesNoGroupCheckedAndMissingInputs() {
        val html = """<input type="checkbox" name="ng" value="1" checked>"""
        val parsed = SetupParser.parseSetupForm(html)
        assertEquals(false, parsed.groupXmbContent)
        assertNull(parsed.disableStartupScan)
        assertEquals("/setup.ps3@32=1", WebmanEndpoints.setupPatch(SetupParser.OFFSET_DISABLE_STARTUP_SCAN, 1))
    }

    @Test
    fun parsesDynamicMaxTempAndTempWarningToggle() {
        val html = """
            <html><body><form action="/setup.ps3">
              <input type="text" name="step" value="71" />
              <input type="checkbox" name="warn" value="1" checked />
            </form></body></html>
        """.trimIndent()
        val parsed = SetupParser.parseSetupForm(html)
        assertEquals(71, parsed.dynamicMaxTempC)
        assertEquals(true, parsed.disableTempWarnings)
    }
}
