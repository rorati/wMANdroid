package com.webman.android.data.parser

import com.webman.android.model.XRegistrySummary

/**
 * Leitor do registro do sistema `/dev_flash2/etc/xRegistry.sys` (Big-Endian),
 * seguindo `get_xreg_value()` em `webMAN-MOD/include/feat/xregistry.h`:
 *
 * ```
 * Entradas de dados a partir de 0x10000:
 *   +0  u16 flags/checksum (0xAABB na primeira entrada, 0x0000 ou checksum; ignorado por `get_xreg_value`)
 *   +2  u16 off_string     (offset relativo da chave na tabela de strings; 0xCCDD = fim)
 *   +4  u16 unk
 *   +6  u16 len_data
 *   +8  u8  tipo           (0 = entrada vazia/apagada, 1 = inteiro, 2 = string)
 *   +9  data[len_data]     (+1 byte de terminador → próxima entrada em +9+len_data+1)
 *
 * Tabela de strings (chave):
 *   off_string + 0x12 : u16 len_string
 *   off_string + 0x15 : char key[len_string]
 * ```
 */
object XRegistryParser {

    const val NICKNAME_KEY = "/setting/system/nickname"
    const val LANGUAGE_KEY = "/setting/system/language"
    const val BUTTON_ASSIGN_KEY = "/setting/system/buttonAssign"
    const val TV_SYSTEM_KEY = "/setting/display/tvSystem"
    const val AUDIO_OUTPUT_KEY = "/setting/audio/audioOutput"
    const val NET_INTERFACE_KEY = "/setting/net/interface"

    private const val DATA_START = 0x10000
    private const val STRING_HEADER = 0x12
    private const val END_MARKER = 0xCCDD
    private const val MAX_ENTRIES = 8192

    /** Nome do console (XMB → Configurações do Sistema → Nome do sistema) ou `null`. */
    fun extractNickname(bytes: ByteArray): String? = extractString(bytes, NICKNAME_KEY)

    /** Extrai resumo somente leitura de múltiplas chaves seguras do `xRegistry.sys`. */
    fun parseSystemSummary(bytes: ByteArray): XRegistrySummary = XRegistrySummary(
        nickname = extractNickname(bytes),
        languageCode = extractInt(bytes, LANGUAGE_KEY),
        enterButtonCross = extractInt(bytes, BUTTON_ASSIGN_KEY)?.let { it != 0 },
        tvSystem = extractInt(bytes, TV_SYSTEM_KEY),
        audioOutput = extractInt(bytes, AUDIO_OUTPUT_KEY),
        netInterface = extractInt(bytes, NET_INTERFACE_KEY),
    )

    /** Valor string de [key] (até o primeiro `\u0000`, sem espaços nas pontas) ou `null`. */
    fun extractString(bytes: ByteArray, key: String): String? {
        val data = findEntry(bytes, key) ?: return null
        return cString(bytes, data.first, data.second).trim().ifBlank { null }
    }

    /** Valor inteiro (4 bytes BE) de [key] ou `null`. */
    fun extractInt(bytes: ByteArray, key: String): Int? {
        val (offset, len) = findEntry(bytes, key) ?: return null
        if (len != 4 || offset + 4 > bytes.size) return null
        return (u8(bytes, offset) shl 24) or (u8(bytes, offset + 1) shl 16) or
            (u8(bytes, offset + 2) shl 8) or u8(bytes, offset + 3)
    }

    /** Retorna (offset dos dados, tamanho) da última entrada ativa cuja chave é [key]. */
    private fun findEntry(bytes: ByteArray, key: String): Pair<Int, Int>? {
        var entry = DATA_START
        var guard = 0
        var lastMatch: Pair<Int, Int>? = null
        while (entry + 9 <= bytes.size && guard++ < MAX_ENTRIES) {
            val flags = u16(bytes, entry)
            val offString = u16(bytes, entry + 2)
            val lenData = u16(bytes, entry + 6)
            val type = u8(bytes, entry + 8)
            val dataOffset = entry + 9
            if (offString == END_MARKER) break
            if (flags == 0 && offString == 0 && lenData == 0 && type == 0) break

            val isActiveEntry = type != 0 && lenData > 0
            val keyLenPos = offString + STRING_HEADER
            if (isActiveEntry && keyLenPos + 3 <= bytes.size) {
                val keyLen = u16(bytes, keyLenPos)
                val name = cString(bytes, keyLenPos + 3, keyLen)
                if (name == key && dataOffset + lenData <= bytes.size) {
                    lastMatch = dataOffset to lenData
                }
            }
            entry = dataOffset + lenData + 1
        }
        return lastMatch
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private fun u16(b: ByteArray, i: Int): Int = (u8(b, i) shl 8) or u8(b, i + 1)

    private fun cString(b: ByteArray, offset: Int, maxLen: Int): String {
        if (offset < 0 || offset >= b.size) return ""
        val end = (offset + maxLen).coerceAtMost(b.size)
        var i = offset
        while (i < end && b[i] != 0.toByte()) i++
        return String(b, offset, i - offset, Charsets.UTF_8)
    }
}
