package com.polauti.app.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

class OnnxKomboPatternConverterTest {

    private fun resolveModelFile(name: String): File {
        val candidates = listOf(
            File("src/main/assets/models/$name"),
            File("app/src/main/assets/models/$name"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Model asset not found: $name (cwd=${File(".").absolutePath})")
    }

    private fun loadImageIfPresent(file: File): RawImage? {
        if (!file.exists()) return null
        return runCatching {
            val imageIoClass = Class.forName("javax.imageio.ImageIO")
            val readMethod = imageIoClass.getMethod("read", File::class.java)
            val buffered = readMethod.invoke(null, file) ?: return null
            val biClass = buffered.javaClass
            val w = biClass.getMethod("getWidth").invoke(buffered) as Int
            val h = biClass.getMethod("getHeight").invoke(buffered) as Int
            val getRgb = biClass.getMethod(
                "getRGB",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                IntArray::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
            val pixels = IntArray(w * h)
            getRgb.invoke(buffered, 0, 0, w, h, pixels, 0, w)
            RawImage(w, h, pixels)
        }.getOrNull()
    }

    private fun createSyntheticEmbroideryImage(w: Int, h: Int): RawImage {
        val pixels = IntArray(w * h)
        val cx = w / 2f
        val cy = h / 2f
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val d = hypot(dx, dy)
                val stripe = ((x * 0.25f + y * 0.08f).roundToInt() and 1) * 8
                var r = (146 + stripe).coerceIn(0, 255)
                var g = (176 + stripe).coerceIn(0, 255)
                var b = (204 + stripe).coerceIn(0, 255)

                // Outer ring motif
                if (abs(d - 88f) < 5f) {
                    r = 242; g = 244; b = 245
                }
                // Inner flower center
                if (d < 28f) {
                    r = 225; g = 188; b = 78
                }
                // Stem
                if (abs(dx) < 4f && y in (cy.toInt() + 28)..(cy.toInt() + 125)) {
                    r = 68; g = 112; b = 54
                }
                pixels[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return RawImage(w, h, pixels)
    }

    @Test
    fun inkMapCacheRoundTripPreservesExactBytes() {
        val tempFile = File.createTempFile("ink_cache_test", ".bin")
        try {
            val data = ByteArray(16) { (it * 17).toByte() }
            val expected = InkMap(4, 4, data)
            InkMapCacheStore.write(tempFile, expected)
            val loaded = checkNotNull(InkMapCacheStore.read(tempFile))
            assertEquals(expected.width, loaded.width)
            assertEquals(expected.height, loaded.height)
            assertTrue(expected.inkU8.contentEquals(loaded.inkU8))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun komboDetailProducesCleanWhitePaperAndFastThicknessRenders() = runBlocking {
        val converter = OnnxKomboPatternConverter(
            modelFileProvider = ::resolveModelFile,
            maxWorkSide = 384,
        )
        converter.use {
            val sampleFile = File(
                "C:/Users/Arfandi/.gemini/antigravity/brain/0a0e86cb-e349-44d3-a306-e771f8c2684b/scratch/p1_crop.jpg",
            )
            val sample = loadImageIfPresent(sampleFile) ?: createSyntheticEmbroideryImage(320, 320)
            val ink = converter.extractInkMap(sample)
            assertEquals(sample.width, ink.width)
            assertEquals(sample.height, ink.height)

            val defaultRender = converter.renderLines(ink, thickness = 3)
            var whiteCount = 0
            var darkLineCount = 0
            for (pixel in defaultRender.argb) {
                val gray = pixel and 0xFF
                if (gray >= 245) whiteCount++
                if (gray <= 80) darkLineCount++
            }
            val total = defaultRender.argb.size.toFloat()
            val whiteRatio = whiteCount / total
            val darkRatio = darkLineCount / total
            println(
                "KOMBO Detail output (${sample.width}x${sample.height}, realPhoto=${sampleFile.exists()}): " +
                    "white=${"%.1f".format(whiteRatio * 100)}%, dark=${"%.1f".format(darkRatio * 100)}%",
            )
            assertTrue("Expected majority clean white background, got $whiteRatio", whiteRatio > 0.50f)
            assertTrue("Expected visible dark embroidery lines, got $darkRatio", darkRatio > 0.005f)

            // Warmup all thickness paths so JIT compiles erode/dilate before timing
            for (level in 1..5) {
                converter.renderLines(ink, thickness = level)
            }
            for (level in 1..5) {
                var rendered = defaultRender
                val bestMs = (1..3).minOf {
                    val t0 = System.nanoTime()
                    rendered = converter.renderLines(ink, thickness = level)
                    (System.nanoTime() - t0) / 1_000_000.0
                }
                println("renderLines(thickness=$level) best of 3 took ${"%.2f".format(bestMs)} ms")
                assertEquals(sample.argb.size, rendered.argb.size)
                assertTrue("Expected render < 50ms after warmup, got ${bestMs}ms", bestMs < 50.0)
            }

            // Verify monotonic ink darkness as thickness increases from 1 to 5
            var prevInkSum = 0L
            for (level in 1..5) {
                val r = converter.renderLines(ink, thickness = level)
                val inkSum = r.argb.sumOf { (255 - (it and 0xFF)).toLong() }
                if (level > 1) {
                    assertTrue("Thickness $level should have more ink than ${level - 1}", inkSum > prevInkSum)
                }
                prevInkSum = inkSum
            }
        }
    }
}
