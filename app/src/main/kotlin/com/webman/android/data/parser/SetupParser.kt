package com.webman.android.data.parser

import com.webman.android.model.WebmanPluginSettings
import org.jsoup.Jsoup

/**
 * Parser do formulário `/setup.ps3` e offsets de configuração em `wm_config.bin`
 * (`webMAN-MOD/include/init/wm_config.h` e `include/setup.h`).
 */
object SetupParser {

    const val OFFSET_DISABLE_STARTUP_SCAN = 32  // webman_config->refr   (checkbox "rf")
    const val OFFSET_NO_XMB_GROUP = 35          // webman_config->nogrp  (checkbox "ng": 1=sem grupo)
    const val OFFSET_SHOW_TITLE_ID = 41         // webman_config->tid    (checkbox "tid")
    const val OFFSET_DISABLE_STARTUP_NOTIFY = 64 // webman_config->wmstart (checkbox "wn")
    const val OFFSET_LOAD_LAST_GAME = 65        // webman_config->lastp  (checkbox "lp")
    const val OFFSET_DISABLE_TEMP_WARNINGS = 341 // webman_config->nowarn (checkbox "warn")

    fun parseSetupForm(html: String): WebmanPluginSettings {
        if (html.isBlank()) return WebmanPluginSettings()
        val doc = Jsoup.parse(html)

        fun checkbox(name: String): Boolean? {
            val el = doc.selectFirst("input[name=$name]") ?: return null
            return el.hasAttr("checked")
        }

        val noGroup = checkbox("ng")
        return WebmanPluginSettings(
            disableStartupScan = checkbox("rf"),
            groupXmbContent = noGroup?.let { !it },
            showTitleId = checkbox("tid"),
            loadLastGame = checkbox("lp"),
            disableStartupNotify = checkbox("wn"),
            disableTempWarnings = checkbox("warn"),
            dynamicMaxTempC = doc.selectFirst("input[name=step]")?.attr("value")
                ?.toIntOrNull()?.takeIf { it in 40..85 },
        )
    }
}
