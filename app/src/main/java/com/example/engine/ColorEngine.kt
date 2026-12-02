package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class RgbValues(val r: Int, val g: Int, val b: Int)
data class HslValues(val h: Float, val s: Float, val l: Float)

enum class PaletteHarmony(val label: String) {
    COMPLEMENTARY("Complementary"),
    ANALOGOUS("Analogous"),
    TRIADIC("Triadic"),
    SPLIT_COMPLEMENTARY("Split Comp"),
    MONOCHROMATIC("Monochrome")
}

object ColorEngine {

    val PresetStudioColors: List<Pair<String, String>> = listOf(
        "Obsidian" to "#0B0F17",
        "Pure White" to "#FFFFFF",
        "Electric Blue" to "#2563EB",
        "Bright Cobalt" to "#3B82F6",
        "Cyan Pulse" to "#0EA5E9",
        "Slate Gray" to "#64748B",
        "Emerald" to "#10B981",
        "Amber Gold" to "#F59E0B",
        "Crimson" to "#EF4444",
        "Violet" to "#8B5CF6",
        "Coral" to "#F97316",
        "Mint" to "#14B8A6"
    )

    fun parseHex(hex: String, fallback: Color = Color(0xFF2563EB)): Color {
        return try {
            val cleaned = hex.trim().removePrefix("#")
            val full = when (cleaned.length) {
                3 -> cleaned.map { "$it$it" }.joinToString("")
                6 -> cleaned
                8 -> cleaned
                else -> return fallback
            }
            Color(AndroidColor.parseColor("#$full"))
        } catch (_: Exception) {
            fallback
        }
    }

    fun toHex(color: Color, includeAlpha: Boolean = false): String {
        val argb = color.toArgb()
        return if (includeAlpha) {
            String.format("#%08X", argb)
        } else {
            String.format("#%06X", 0xFFFFFF and argb)
        }
    }

    fun toRgb(color: Color): RgbValues {
        val argb = color.toArgb()
        return RgbValues(
            r = AndroidColor.red(argb),
            g = AndroidColor.green(argb),
            b = AndroidColor.blue(argb)
        )
    }

    fun fromRgb(r: Int, g: Int, b: Int): Color =
        Color(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), 255)

    fun toHsl(color: Color): HslValues {
        val rgb = toRgb(color)
        val rf = rgb.r / 255f
        val gf = rgb.g / 255f
        val bf = rgb.b / 255f

        val maxVal = max(rf, max(gf, bf))
        val minVal = min(rf, min(gf, bf))
        val delta = maxVal - minVal
        val l = (maxVal + minVal) / 2f

        var h = 0f
        val s = if (delta == 0f) {
            0f
        } else {
            if (l > 0.5f) delta / (2f - maxVal - minVal) else delta / (maxVal + minVal)
        }

        if (delta != 0f) {
            h = when (maxVal) {
                rf -> ((gf - bf) / delta + (if (gf < bf) 6f else 0f)) * 60f
                gf -> ((bf - rf) / delta + 2f) * 60f
                else -> ((rf - gf) / delta + 4f) * 60f
            }
        }
        return HslValues(
            h = ((h % 360f) + 360f) % 360f,
            s = (s * 100f).coerceIn(0f, 100f),
            l = (l * 100f).coerceIn(0f, 100f)
        )
    }

    fun fromHsl(hDeg: Float, sPct: Float, lPct: Float): Color {
        val h = ((hDeg % 360f) + 360f) % 360f
        val s = (sPct / 100f).coerceIn(0f, 1f)
        val l = (lPct / 100f).coerceIn(0f, 1f)

        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f

        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            green = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            blue = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255),
            alpha = 255
        )
    }

    fun generatePalette(base: Color, harmony: PaletteHarmony): List<Color> {
        val hsl = toHsl(base)
        return when (harmony) {
            PaletteHarmony.COMPLEMENTARY -> listOf(
                base,
                fromHsl(hsl.h, hsl.s, (hsl.l + 18f).coerceAtMost(92f)),
                fromHsl(hsl.h + 180f, hsl.s, hsl.l),
                fromHsl(hsl.h + 180f, hsl.s, (hsl.l - 18f).coerceAtLeast(12f)),
                fromHsl(hsl.h, (hsl.s * 0.35f), 14f)
            )
            PaletteHarmony.ANALOGOUS -> listOf(
                fromHsl(hsl.h - 40f, hsl.s, hsl.l),
                fromHsl(hsl.h - 20f, hsl.s, hsl.l),
                base,
                fromHsl(hsl.h + 20f, hsl.s, hsl.l),
                fromHsl(hsl.h + 40f, hsl.s, hsl.l)
            )
            PaletteHarmony.TRIADIC -> listOf(
                base,
                fromHsl(hsl.h + 120f, hsl.s, hsl.l),
                fromHsl(hsl.h + 240f, hsl.s, hsl.l),
                fromHsl(hsl.h + 120f, hsl.s, (hsl.l + 18f).coerceAtMost(90f)),
                fromHsl(hsl.h + 240f, hsl.s, (hsl.l - 16f).coerceAtLeast(14f))
            )
            PaletteHarmony.SPLIT_COMPLEMENTARY -> listOf(
                base,
                fromHsl(hsl.h + 150f, hsl.s, hsl.l),
                fromHsl(hsl.h + 210f, hsl.s, hsl.l),
                fromHsl(hsl.h + 150f, hsl.s, (hsl.l + 18f).coerceAtMost(90f)),
                fromHsl(hsl.h + 210f, hsl.s, (hsl.l - 16f).coerceAtLeast(14f))
            )
            PaletteHarmony.MONOCHROMATIC -> listOf(
                fromHsl(hsl.h, hsl.s, 14f),
                fromHsl(hsl.h, hsl.s, 30f),
                base,
                fromHsl(hsl.h, hsl.s, 68f),
                fromHsl(hsl.h, (hsl.s * 0.6f), 88f)
            )
        }
    }

    /**
     * Extracts up to [maxColors] visually distinct dominant colors from a bitmap locally.
     */
    suspend fun extractPaletteFromBitmap(bitmap: Bitmap, maxColors: Int = 5): List<Color> =
        withContext(Dispatchers.Default) {
            val sample = Bitmap.createScaledBitmap(bitmap, 72, 72, true)
            val w = sample.width
            val h = sample.height
            val pixels = IntArray(w * h)
            sample.getPixels(pixels, 0, w, 0, 0, w, h)
            if (sample != bitmap) sample.recycle()

            val buckets = HashMap<Int, LongArray>() // quantized key -> [count, rSum, gSum, bSum]
            for (c in pixels) {
                val a = (c ushr 24) and 0xFF
                if (a < 80) continue
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val qKey = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                val acc = buckets.getOrPut(qKey) { LongArray(4) }
                acc[0] += 1L
                acc[1] += r.toLong()
                acc[2] += g.toLong()
                acc[3] += b.toLong()
            }

            val sorted = buckets.values.sortedByDescending { it[0] }
            val result = mutableListOf<Color>()
            for (entry in sorted) {
                val cnt = entry[0].coerceAtLeast(1L)
                val r = (entry[1] / cnt).toInt().coerceIn(0, 255)
                val g = (entry[2] / cnt).toInt().coerceIn(0, 255)
                val b = (entry[3] / cnt).toInt().coerceIn(0, 255)
                val candidate = Color(r, g, b, 255)
                val tooClose = result.any { existing ->
                    val er = (existing.red * 255).toInt()
                    val eg = (existing.green * 255).toInt()
                    val eb = (existing.blue * 255).toInt()
                    val distSq = (r - er) * (r - er) + (g - eg) * (g - eg) + (b - eb) * (b - eb)
                    distSq < 2600
                }
                if (!tooClose) {
                    result.add(candidate)
                    if (result.size >= maxColors) break
                }
            }
            if (result.isEmpty()) listOf(Color(0xFF2563EB)) else result
        }

    suspend fun applyDuotoneAndOverlay(
        source: Bitmap,
        duotoneEnabled: Boolean,
        shadowColor: Color,
        highlightColor: Color,
        overlayEnabled: Boolean,
        overlayColor: Color,
        overlayIntensity: Float
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val sr = AndroidColor.red(shadowColor.toArgb())
        val sg = AndroidColor.green(shadowColor.toArgb())
        val sb = AndroidColor.blue(shadowColor.toArgb())

        val hr = AndroidColor.red(highlightColor.toArgb())
        val hg = AndroidColor.green(highlightColor.toArgb())
        val hb = AndroidColor.blue(highlightColor.toArgb())

        val or = AndroidColor.red(overlayColor.toArgb())
        val og = AndroidColor.green(overlayColor.toArgb())
        val ob = AndroidColor.blue(overlayColor.toArgb())
        val ovAlpha = overlayIntensity.coerceIn(0f, 1f)

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            var r = (c ushr 16) and 0xFF
            var g = (c ushr 8) and 0xFF
            var b = c and 0xFF

            if (duotoneEnabled) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                r = (sr + (hr - sr) * lum).roundToInt().coerceIn(0, 255)
                g = (sg + (hg - sg) * lum).roundToInt().coerceIn(0, 255)
                b = (sb + (hb - sb) * lum).roundToInt().coerceIn(0, 255)
            }

            if (overlayEnabled && ovAlpha > 0f) {
                r = (r * (1f - ovAlpha) + or * ovAlpha).roundToInt().coerceIn(0, 255)
                g = (g * (1f - ovAlpha) + og * ovAlpha).roundToInt().coerceIn(0, 255)
                b = (b * (1f - ovAlpha) + ob * ovAlpha).roundToInt().coerceIn(0, 255)
            }

            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
