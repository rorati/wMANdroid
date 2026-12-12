package com.webman.android.parser

import com.webman.android.data.parser.XRegistryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Fixture binária Big-Endian no layout lido por `get_xreg_value()` (include/feat/xregistry.h). */
class XRegistryParserTest {

    private class Builder {
        val bytes = ByteArray(0x10400)
        private var stringCursor = 0x20
        private var entryCursor = 0x10000

        private fun putU16(at: Int, v: Int) {
            bytes[at] = (v shr 8).toByte(); bytes[at + 1] = v.toByte()
        }

        /** Grava a chave na tabela de strings e devolve o `off_string` relativo. */
        private fun addKey(key: String): Int {
            val off = stringCursor
            val k = key.toByteArray(Charsets.UTF_8)
            putU16(off + 0x12, k.size + 1)
            k.copyInto(bytes, off + 0x15)
            stringCursor = off + 0x15 + k.size + 1
            return off
        }

        fun entry(key: String, data: ByteArray, type: Int = 2, flags: Int = 0xBCAD): Builder {
            val off = addKey(key)
            putU16(entryCursor, flags)           // flags/checksum
            putU16(entryCursor + 2, off)         // off_string
            putU16(entryCursor + 4, 0)           // unk
            putU16(entryCursor + 6, data.size)   // len_data
            bytes[entryCursor + 8] = type.toByte()
            data.copyInto(bytes, entryCursor + 9)
            entryCursor += 9 + data.size + 1
            return this
        }

        fun end(endFlags: Int = 0x0000): ByteArray {
            putU16(entryCursor, endFlags)
            putU16(entryCursor + 2, 0xCCDD)
            return bytes
        }
    }

    private fun str(value: String, size: Int = 0x80) =
        ByteArray(size).also { value.toByteArray(Charsets.UTF_8).copyInto(it) }

    @Test
    fun extractsNicknameAfterOtherEntries() {
        val bytes = Builder()
            .entry("/setting/system/language", byteArrayOf(0, 0, 0, 10), type = 1)
            .entry("/setting/system/hddSerial", str("5VX0ABCD"))
            .entry(XRegistryParser.NICKNAME_KEY, str("  Console Sala  "))
            .entry("/setting/system/updateServerUrl", str("http://x"))
            .end()
        assertEquals("Console Sala", XRegistryParser.extractNickname(bytes))
        assertEquals(10, XRegistryParser.extractInt(bytes, "/setting/system/language"))
        assertEquals("5VX0ABCD", XRegistryParser.extractString(bytes, "/setting/system/hddSerial"))
    }

    @Test
    fun utf8Nickname() {
        val bytes = Builder().entry(XRegistryParser.NICKNAME_KEY, str("Sala de Estar ç")).end()
        assertEquals("Sala de Estar ç", XRegistryParser.extractNickname(bytes))
    }

    @Test
    fun missingOrEmptyReturnsNull() {
        assertNull(XRegistryParser.extractNickname(ByteArray(0)))
        assertNull(XRegistryParser.extractNickname(ByteArray(0x100)))
        val noKey = Builder().entry("/setting/system/language", byteArrayOf(0, 0, 0, 1)).end()
        assertNull(XRegistryParser.extractNickname(noKey))
        val blank = Builder().entry(XRegistryParser.NICKNAME_KEY, str("")).end()
        assertNull(XRegistryParser.extractNickname(blank))
    }

    @Test
    fun extractsEntriesWithRealFlagsAndSkipsDeletedTypeZero() {
        val bytes = Builder()
            .entry("/setting/system/language", byteArrayOf(0, 0, 0, 11), type = 1, flags = 0xAABB)
            .entry(XRegistryParser.NICKNAME_KEY, str("PS3 Antigo"), type = 2, flags = 0x0000)
            .entry(XRegistryParser.NICKNAME_KEY, str("Apagado"), type = 0, flags = 0x7A7B)
            .entry("/setting/system/hddSerial", str("5VX0TEST"), type = 2, flags = 0x7A7B)
            .end(endFlags = 0xAABB)
        assertEquals("PS3 Antigo", XRegistryParser.extractNickname(bytes))
        assertEquals(11, XRegistryParser.extractInt(bytes, "/setting/system/language"))
        assertEquals("5VX0TEST", XRegistryParser.extractString(bytes, "/setting/system/hddSerial"))

        val updated = Builder()
            .entry(XRegistryParser.NICKNAME_KEY, str("Antigo"), type = 0, flags = 0xAABB)
            .entry(XRegistryParser.NICKNAME_KEY, str("PS3 Sala"), type = 2, flags = 0x0000)
            .end(endFlags = 0xAABB)
        assertEquals("PS3 Sala", XRegistryParser.extractNickname(updated))
    }
}
