package com.mygallery.app

import java.io.OutputStream

/** ছোট GIF encoder: ২১৬ রঙের প্যালেট + LZW। কোনো বাইরের লাইব্রেরি লাগে না। */
class GifWriter(private val out: OutputStream, private val w: Int, private val h: Int) {
    private val palette = ByteArray(768).also { p ->
        for (i in 0 until 216) {
            p[i * 3] = ((i / 36) * 51).toByte()
            p[i * 3 + 1] = (((i / 6) % 6) * 51).toByte()
            p[i * 3 + 2] = ((i % 6) * 51).toByte()
        }
    }

    init {
        out.write("GIF89a".toByteArray())
        writeShort(w)
        writeShort(h)
        out.write(0xF7)
        out.write(0)
        out.write(0)
        out.write(palette)
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray())
        out.write(byteArrayOf(3, 1, 0, 0, 0))
    }

    private fun writeShort(v: Int) {
        out.write(v and 0xFF)
        out.write((v shr 8) and 0xFF)
    }

    fun addFrame(argb: IntArray, delayMs: Int) {
        val idx = ByteArray(w * h)
        for (i in argb.indices) {
            val c = argb[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            idx[i] = (((r * 5 + 127) / 255) * 36 + ((g * 5 + 127) / 255) * 6 + (b * 5 + 127) / 255).toByte()
        }
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0))
        writeShort(delayMs / 10)
        out.write(0)
        out.write(0)
        out.write(0x2C)
        writeShort(0)
        writeShort(0)
        writeShort(w)
        writeShort(h)
        out.write(0)
        out.write(8)
        lzw(idx)
        out.write(0)
    }

    fun finish() {
        out.write(0x3B)
        out.flush()
    }

    private fun lzw(data: ByteArray) {
        val clear = 256
        val eoi = 257
        var codeSize = 9
        var next = 258
        val dict = HashMap<Int, Int>(8192)
        val block = ByteArray(255)
        var blen = 0
        var acc = 0
        var bits = 0

        fun flushByte(b: Int) {
            block[blen++] = b.toByte()
            if (blen == 255) {
                out.write(255)
                out.write(block, 0, 255)
                blen = 0
            }
        }

        fun emit(code: Int) {
            acc = acc or (code shl bits)
            bits += codeSize
            while (bits >= 8) {
                flushByte(acc and 0xFF)
                acc = acc ushr 8
                bits -= 8
            }
            if (next > (1 shl codeSize) - 1 && codeSize < 12) codeSize++
        }

        emit(clear)
        var prefix = data[0].toInt() and 0xFF
        for (i in 1 until data.size) {
            val c = data[i].toInt() and 0xFF
            val key = (prefix shl 8) or c
            val f = dict[key]
            if (f != null) {
                prefix = f
            } else {
                emit(prefix)
                if (next < 4096) {
                    dict[key] = next
                    next++
                } else {
                    emit(clear)
                    dict.clear()
                    next = 258
                    codeSize = 9
                }
                prefix = c
            }
        }
        emit(prefix)
        emit(eoi)
        if (bits > 0) flushByte(acc and 0xFF)
        if (blen > 0) {
            out.write(blen)
            out.write(block, 0, blen)
        }
    }
}
