package com.lumina.media.engine.video

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Pure-Kotlin Animated GIF89a Encoder with 3-3-2 / 256-color palette quantization
 * and standard GIF LZW compression. Zero native dependencies!
 */
object GifEncoderEngine {

    /**
     * Encode a sequence of ARGB pixel frames (each of size [width] * [height]) into a valid
     * looping animated GIF89a written to [out].
     */
    fun encodeFrames(
        width: Int,
        height: Int,
        framesArgb: List<IntArray>,
        delayMs: Int = 100,
        loopCount: Int = 0, // 0 = infinite loop
        out: OutputStream
    ) {
        if (framesArgb.isEmpty() || width <= 0 || height <= 0) return
        val palette = buildUniform256Palette()

        // GIF89a Header
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShortLE(out, width)
        writeShortLE(out, height)
        // GCT flag = 1, Color res = 7 (8-bit), Sort = 0, Size of GCT = 7 (256 colors)
        out.write(0xF7)
        out.write(0) // background index
        out.write(0) // pixel aspect ratio

        // Global Color Table (256 * 3 bytes)
        out.write(palette)

        // NETSCAPE 2.0 Application Extension for looping
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01))
        writeShortLE(out, loopCount)
        out.write(0x00)

        val delayCs = (delayMs / 10).coerceIn(2, 65535)

        for (argb in framesArgb) {
            // Graphics Control Extension
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShortLE(out, delayCs)
            out.write(0x00) // transparent index (unused)
            out.write(0x00)

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(out, 0)
            writeShortLE(out, 0)
            writeShortLE(out, width)
            writeShortLE(out, height)
            out.write(0x00) // local color table = 0

            // Quantize ARGB -> 3-3-2 palette index (fast O(1) per pixel!)
            val indexed = ByteArray(width * height)
            for (i in 0 until width * height) {
                val p = argb[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val idx = ((r shr 5) shl 5) or ((g shr 5) shl 2) or (b shr 6)
                indexed[i] = idx.toByte()
            }

            // LZW compress frame
            writeLzw(out, indexed, colorDepth = 8)
        }

        // GIF Trailer
        out.write(0x3B)
        out.flush()
    }

    private fun buildUniform256Palette(): ByteArray {
        val pal = ByteArray(256 * 3)
        var k = 0
        for (i in 0 until 256) {
            val r3 = (i shr 5) and 0x07
            val g3 = (i shr 2) and 0x07
            val b2 = i and 0x03
            pal[k++] = ((r3 * 255) / 7).toByte()
            pal[k++] = ((g3 * 255) / 7).toByte()
            pal[k++] = ((b2 * 255) / 3).toByte()
        }
        return pal
    }

    private fun writeLzw(out: OutputStream, pixels: ByteArray, colorDepth: Int) {
        val minCodeSize = colorDepth.coerceAtLeast(2)
        out.write(minCodeSize)

        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1
        var nextCode = eoiCode + 1
        var codeSize = minCodeSize + 1
        val maxTableSize = 4096

        val subBlocks = ByteArrayOutputStream()
        var bitBuf = 0
        var bitCount = 0

        fun flushBits() {
            while (bitCount >= 8) {
                subBlocks.write(bitBuf and 0xFF)
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        fun emitCode(code: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            flushBits()
        }

        val dict = HashMap<Int, Int>(4096)
        emitCode(clearCode)

        var prefix = pixels[0].toInt() and 0xFF
        for (i in 1 until pixels.size) {
            val k = pixels[i].toInt() and 0xFF
            val key = (prefix shl 8) or k
            val existing = dict[key]
            if (existing != null) {
                prefix = existing
            } else {
                emitCode(prefix)
                if (nextCode < maxTableSize) {
                    dict[key] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                } else {
                    emitCode(clearCode)
                    dict.clear()
                    nextCode = eoiCode + 1
                    codeSize = minCodeSize + 1
                }
                prefix = k
            }
        }
        emitCode(prefix)
        emitCode(eoiCode)
        if (bitCount > 0) {
            subBlocks.write(bitBuf and 0xFF)
        }

        val raw = subBlocks.toByteArray()
        var offset = 0
        while (offset < raw.size) {
            val chunk = minOf(255, raw.size - offset)
            out.write(chunk)
            out.write(raw, offset, chunk)
            offset += chunk
        }
        out.write(0x00) // block terminator
    }

    private fun writeShortLE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }
}
