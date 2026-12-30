package com.lumina.media

import com.lumina.media.engine.cleaner.DuplicateCleanerEngine
import com.lumina.media.engine.video.GifEncoderEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class GifAndCleanerEngineTest {

    @Test
    fun gifEncoderProducesValidGif89aHeaderAndTrailer() {
        val w = 16
        val h = 16
        val frame1 = IntArray(w * h) { 0xFF6C63FF.toInt() }
        val frame2 = IntArray(w * h) { 0xFF22D3EE.toInt() }
        val baos = ByteArrayOutputStream()
        GifEncoderEngine.encodeFrames(w, h, listOf(frame1, frame2), delayMs = 120, loopCount = 0, out = baos)
        val bytes = baos.toByteArray()

        assertTrue("GIF too small", bytes.size > 800)
        val header = String(bytes.copyOfRange(0, 6), Charsets.US_ASCII)
        assertEquals("GIF89a", header)
        assertEquals(0x3B.toByte(), bytes.last())
    }

    @Test
    fun dHashDetectsIdenticalAndNearDuplicateGradients() {
        val g1 = FloatArray(72) { i -> (i % 9) * 20f }
        val g2 = FloatArray(72) { i -> (i % 9) * 20f + 5f }
        val inv = FloatArray(72) { i -> (8 - (i % 9)) * 20f }
        val h1 = DuplicateCleanerEngine.computeDHash(g1)
        val h2 = DuplicateCleanerEngine.computeDHash(g2)
        val hInv = DuplicateCleanerEngine.computeDHash(inv)
        assertEquals(0, DuplicateCleanerEngine.hammingDistance(h1, h2))
        assertTrue(DuplicateCleanerEngine.hammingDistance(h1, hInv) > 30)
    }
}
