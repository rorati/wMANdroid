package com.webman.android.data.parser

/**
 * Metadados extraídos de um arquivo binário `PARAM.SFO` (formato little-endian).
 */
data class ParamSfoInfo(
    val title: String,
    val titleId: String,
    val category: String,
    val bootable: Int,
    val isLaunchable: Boolean,
)

/**
 * Parser leve para arquivos `PARAM.SFO` presentes em `/dev_hdd0/game/<TITLEID>/PARAM.SFO`.
 *
 * Permite identificar jogos e aplicativos instaláveis da XMB, filtrando pastas
 * auxiliares (Game Data, atualizações, troféus e dados salvos).
 */
object ParamSfoParser {

    private val NON_LAUNCHABLE_CATEGORIES = setOf("GD", "AT", "WT", "SD", "SF", "TR", "AM", "AV")

    fun parse(bytes: ByteArray): ParamSfoInfo? {
        if (bytes.size < 20) return null
        if (bytes[0] != 0.toByte() ||
            bytes[1] != 'P'.code.toByte() ||
            bytes[2] != 'S'.code.toByte() ||
            bytes[3] != 'F'.code.toByte()
        ) {
            return null
        }

        val keyTableOffset = u32LE(bytes, 0x08)
        val dataTableOffset = u32LE(bytes, 0x0C)
        val entryCount = u32LE(bytes, 0x10).coerceIn(0, 256)
        if (keyTableOffset < 20 || dataTableOffset <= keyTableOffset || keyTableOffset >= bytes.size) {
            return null
        }

        var title = ""
        var localizedTitleFallback = ""
        var titleId = ""
        var category = ""
        var bootable = 1

        for (i in 0 until entryCount) {
            val idxOffset = 0x14 + i * 0x10
            if (idxOffset + 0x10 > bytes.size) break

            val keyRel = u16LE(bytes, idxOffset)
            val dataFormat = u16LE(bytes, idxOffset + 0x02)
            val dataLen = u32LE(bytes, idxOffset + 0x04)
            val dataRel = u32LE(bytes, idxOffset + 0x0C)

            val keyPos = keyTableOffset + keyRel
            if (keyPos !in 0 until bytes.size) continue
            val keyName = cString(bytes, keyPos, bytes.size - keyPos)
            if (keyName.isEmpty()) continue

            val dataPos = dataTableOffset + dataRel
            if (dataPos < 0 || dataPos >= bytes.size || dataLen < 0) continue
            val safeLen = dataLen.coerceAtMost(bytes.size - dataPos)

            when {
                keyName == "TITLE" -> {
                    title = cString(bytes, dataPos, safeLen).trim()
                }
                keyName.startsWith("TITLE_") && keyName != "TITLE_ID" -> {
                    if (localizedTitleFallback.isEmpty()) {
                        localizedTitleFallback = cString(bytes, dataPos, safeLen).trim()
                    }
                }
                keyName == "TITLE_ID" -> {
                    titleId = cString(bytes, dataPos, safeLen).trim().uppercase()
                }
                keyName == "CATEGORY" -> {
                    category = cString(bytes, dataPos, safeLen).trim().uppercase()
                }
                keyName == "BOOTABLE" && dataFormat == 0x0404 && safeLen >= 4 -> {
                    bootable = u32LE(bytes, dataPos)
                }
            }
        }

        val resolvedTitle = title.ifBlank { localizedTitleFallback }
        val isLaunchable = resolvedTitle.isNotBlank() &&
            bootable != 0 &&
            category !in NON_LAUNCHABLE_CATEGORIES

        return ParamSfoInfo(
            title = resolvedTitle,
            titleId = titleId,
            category = category,
            bootable = bootable,
            isLaunchable = isLaunchable,
        )
    }

    private fun u16LE(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or ((b[offset + 1].toInt() and 0xFF) shl 8)

    private fun u32LE(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)

    private fun cString(b: ByteArray, offset: Int, maxLen: Int): String {
        val end = (offset + maxLen).coerceAtMost(b.size)
        var i = offset
        while (i < end && b[i] != 0.toByte()) i++
        return String(b, offset, i - offset, Charsets.UTF_8)
    }
}
