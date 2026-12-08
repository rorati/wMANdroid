package com.webman.android

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Construtores de fixtures binárias compartilhados pelos testes. */
object TestFixtures {

    /** Registro `_slaunch` de 524 bytes (Big-Endian), como `add_slaunch_entry()`. */
    fun slaunch(type: Int, id: String, title: String, path: String, icon: String): ByteArray {
        val buf = ByteBuffer.allocate(524).order(ByteOrder.BIG_ENDIAN)
        val t = title.toByteArray(Charsets.UTF_8)
        val p = path.toByteArray(Charsets.UTF_8)
        val ic = icon.toByteArray(Charsets.UTF_8)
        val pathPos = t.size + 1
        val iconPos = pathPos + p.size + 1
        buf.put(0, type.toByte())
        id.toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> buf.put(1 + i, b) }
        buf.put(11, pathPos.toByte())
        buf.putShort(12, iconPos.toShort())
        t.forEachIndexed { i, b -> buf.put(16 + i, b) }
        p.forEachIndexed { i, b -> buf.put(16 + pathPos + i, b) }
        ic.forEachIndexed { i, b -> buf.put(16 + iconPos + i, b) }
        return buf.array()
    }

    /** `xRegistry.sys` mínimo com uma única chave string (layout de include/feat/xregistry.h). */
    fun xRegistry(key: String, value: String): ByteArray {
        val bytes = ByteArray(0x10200)
        fun u16(at: Int, v: Int) { bytes[at] = (v shr 8).toByte(); bytes[at + 1] = v.toByte() }
        val off = 0x20
        val k = key.toByteArray(Charsets.UTF_8)
        u16(off + 0x12, k.size + 1)
        k.copyInto(bytes, off + 0x15)
        val data = ByteArray(0x80).also { value.toByteArray(Charsets.UTF_8).copyInto(it) }
        val e = 0x10000
        u16(e, 0xBCAD)
        u16(e + 2, off)
        u16(e + 6, data.size)
        bytes[e + 8] = 2
        data.copyInto(bytes, e + 9)
        u16(e + 9 + data.size + 1 + 2, 0xCCDD)
        return bytes
    }
}
