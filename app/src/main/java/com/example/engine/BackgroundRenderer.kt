package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

enum class BackgroundMode(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    PATTERN("Pattern"),
    TEXTURE("Texture"),
    IMAGE("Custom Image"),
    TRANSPARENT("Transparent")
}

enum class BgGradientType(val label: String) {
    LINEAR("Linear"),
    RADIAL("Radial"),
    SWEEP("Sweep")
}

enum class PatternType(val label: String) {
    GRID("Grid"),
    DOTS("Dots"),
    STRIPES("Diagonal"),
    CHECKER("Checker"),
    CONCENTRIC("Rings"),
    TECH_MESH("Crosshatch")
}

enum class TextureType(val label: String) {
    PAPER_NOISE("Studio Grain"),
    BRUSHED_METAL("Brushed Metal"),
    BLUEPRINT("Blueprint Grid"),
    CARBON_WEAVE("Carbon Weave"),
    SOFT_GLOW("Radial Glow")
}

enum class BackgroundPreset(val label: String) {
    ELECTRIC_CYBER("Electric Cyber"),
    DEEP_OBSIDIAN("Deep Obsidian"),
    ROYAL_AURORA("Royal Aurora"),
    BLUEPRINT_TECH("Blueprint Tech"),
    CARBON_STEEL("Carbon Steel"),
    CLEAN_PAPER("Clean Studio White")
}

data class BackgroundStudioState(
    val mode: BackgroundMode = BackgroundMode.GRADIENT,
    val solidHex: String = "#0B0F17",
    val gradientType: BgGradientType = BgGradientType.LINEAR,
    val gradientStartHex: String = "#0B0F17",
    val gradientEndHex: String = "#2563EB",
    val gradientAngleDeg: Float = 135f,
    val patternType: PatternType = PatternType.GRID,
    val patternBgHex: String = "#0B0F17",
    val patternFgHex: String = "#2563EB",
    val patternScale: Float = 1f,
    val textureType: TextureType = TextureType.PAPER_NOISE,
    val textureBaseHex: String = "#0B0F17",
    val textureAccentHex: String = "#2563EB",
    val textureIntensity: Float = 0.45f,
    val imageScale: Float = 1f,
    val imageOffsetX: Float = 0f,
    val imageOffsetY: Float = 0f,
    val imageRotationDeg: Float = 0f,
    val overlayEnabled: Boolean = false,
    val overlayHex: String = "#2563EB",
    val overlayAlpha: Float = 0.25f,
    val blurRadius: Int = 0,
    val opacity: Float = 1f
) {
    fun applyPreset(preset: BackgroundPreset): BackgroundStudioState = when (preset) {
        BackgroundPreset.ELECTRIC_CYBER -> copy(
            mode = BackgroundMode.GRADIENT,
            gradientType = BgGradientType.LINEAR,
            gradientStartHex = "#070A10",
            gradientEndHex = "#2563EB",
            gradientAngleDeg = 135f,
            overlayEnabled = false,
            blurRadius = 0,
            opacity = 1f
        )
        BackgroundPreset.DEEP_OBSIDIAN -> copy(
            mode = BackgroundMode.SOLID,
            solidHex = "#0B0F17",
            overlayEnabled = false,
            blurRadius = 0,
            opacity = 1f
        )
        BackgroundPreset.ROYAL_AURORA -> copy(
            mode = BackgroundMode.GRADIENT,
            gradientType = BgGradientType.RADIAL,
            gradientStartHex = "#0B0F17",
            gradientEndHex = "#3B82F6",
            overlayEnabled = false,
            opacity = 1f
        )
        BackgroundPreset.BLUEPRINT_TECH -> copy(
            mode = BackgroundMode.TEXTURE,
            textureType = TextureType.BLUEPRINT,
            textureBaseHex = "#0F172A",
            textureAccentHex = "#3B82F6",
            textureIntensity = 0.65f,
            opacity = 1f
        )
        BackgroundPreset.CARBON_STEEL -> copy(
            mode = BackgroundMode.TEXTURE,
            textureType = TextureType.CARBON_WEAVE,
            textureBaseHex = "#111827",
            textureAccentHex = "#334155",
            textureIntensity = 0.7f,
            opacity = 1f
        )
        BackgroundPreset.CLEAN_PAPER -> copy(
            mode = BackgroundMode.SOLID,
            solidHex = "#F8FAFC",
            overlayEnabled = false,
            opacity = 1f
        )
    }
}

object BackgroundRenderer {

    suspend fun render(
        state: BackgroundStudioState,
        customBitmap: Bitmap?,
        width: Int = 960,
        height: Int = 960
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = width.coerceIn(128, 2560)
        val h = height.coerceIn(128, 2560)
        val base = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(base)
        val alphaInt = (state.opacity.coerceIn(0f, 1f) * 255).toInt()

        when (state.mode) {
            BackgroundMode.TRANSPARENT -> {
                return@withContext base
            }
            BackgroundMode.SOLID -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorEngine.parseHex(state.solidHex).toArgb()
                    alpha = alphaInt
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            BackgroundMode.GRADIENT -> {
                val c1 = ColorEngine.parseHex(state.gradientStartHex).toArgb()
                val c2 = ColorEngine.parseHex(state.gradientEndHex).toArgb()
                val rad = state.gradientAngleDeg * PI / 180.0
                val dx = (cos(rad) * w / 2f).toFloat()
                val dy = (sin(rad) * h / 2f).toFloat()
                val shader = when (state.gradientType) {
                    BgGradientType.LINEAR -> LinearGradient(
                        w / 2f - dx, h / 2f - dy,
                        w / 2f + dx, h / 2f + dy,
                        c1, c2, Shader.TileMode.CLAMP
                    )
                    BgGradientType.RADIAL -> RadialGradient(
                        w / 2f, h / 2f, max(w, h) * 0.65f,
                        c2, c1, Shader.TileMode.CLAMP
                    )
                    BgGradientType.SWEEP -> SweepGradient(w / 2f, h / 2f, intArrayOf(c1, c2, c1), null)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = shader
                    alpha = alphaInt
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            BackgroundMode.PATTERN -> {
                drawPattern(canvas, state, w, h, alphaInt)
            }
            BackgroundMode.TEXTURE -> {
                drawTexture(canvas, base, state, w, h, alphaInt)
            }
            BackgroundMode.IMAGE -> {
                if (customBitmap != null && !customBitmap.isRecycled) {
                    val coverScale = max(
                        w.toFloat() / customBitmap.width.coerceAtLeast(1),
                        h.toFloat() / customBitmap.height.coerceAtLeast(1)
                    ) * state.imageScale.coerceIn(0.4f, 3.0f)
                    val m = Matrix().apply {
                        postTranslate(-customBitmap.width / 2f, -customBitmap.height / 2f)
                        postScale(coverScale, coverScale)
                        if (state.imageRotationDeg != 0f) postRotate(state.imageRotationDeg)
                        postTranslate(
                            w / 2f + state.imageOffsetX.coerceIn(-0.6f, 0.6f) * w,
                            h / 2f + state.imageOffsetY.coerceIn(-0.6f, 0.6f) * h
                        )
                    }
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                        alpha = alphaInt
                    }
                    canvas.drawBitmap(customBitmap, m, paint)
                } else {
                    val paint = Paint().apply {
                        color = ColorEngine.parseHex(state.solidHex).toArgb()
                        alpha = alphaInt
                    }
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                }
            }
        }

        val blurred = if (state.blurRadius > 0) {
            PhotoProcessor.fastBoxBlur(base, state.blurRadius.coerceIn(1, 25))
        } else {
            base
        }

        if (state.overlayEnabled && state.overlayAlpha > 0.01f) {
            val ovCanvas = Canvas(blurred)
            val ovPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorEngine.parseHex(state.overlayHex).toArgb()
                alpha = (state.overlayAlpha.coerceIn(0f, 0.85f) * alphaInt).toInt()
            }
            ovCanvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), ovPaint)
        }

        blurred
    }

    private fun drawTexture(
        canvas: Canvas,
        target: Bitmap,
        state: BackgroundStudioState,
        w: Int,
        h: Int,
        alphaInt: Int
    ) {
        val baseColor = ColorEngine.parseHex(state.textureBaseHex).toArgb()
        val accentColor = ColorEngine.parseHex(state.textureAccentHex).toArgb()
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaInt
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val intensity = state.textureIntensity.coerceIn(0.1f, 1f)
        when (state.textureType) {
            TextureType.PAPER_NOISE -> {
                val rnd = Random(1337)
                val dotPaint = Paint().apply { strokeWidth = 2f }
                val count = (w * h / 48 * intensity).toInt().coerceIn(500, 18000)
                repeat(count) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    dotPaint.color = if (rnd.nextBoolean()) accentColor else android.graphics.Color.WHITE
                    dotPaint.alpha = ((rnd.nextInt(18, 65)) * intensity).toInt().coerceIn(8, 180)
                    canvas.drawPoint(x, y, dotPaint)
                }
            }
            TextureType.BRUSHED_METAL -> {
                val rnd = Random(42)
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f }
                val streaks = (h / 3f * intensity).toInt().coerceIn(40, 450)
                repeat(streaks) {
                    val y = rnd.nextFloat() * h
                    linePaint.color = if (rnd.nextBoolean()) accentColor else android.graphics.Color.WHITE
                    linePaint.alpha = (rnd.nextInt(12, 48) * intensity).toInt().coerceIn(6, 120)
                    canvas.drawLine(0f, y, w.toFloat(), y + rnd.nextFloat() * 4f - 2f, linePaint)
                }
            }
            TextureType.BLUEPRINT -> {
                val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = (160 * intensity).toInt().coerceIn(20, 220)
                    strokeWidth = 2f
                }
                val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = (65 * intensity).toInt().coerceIn(10, 120)
                    strokeWidth = 1f
                }
                val step = max(w, h) / 16f
                var x = 0f
                var idx = 0
                while (x <= w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), if (idx % 4 == 0) majorPaint else minorPaint)
                    x += step
                    idx++
                }
                var y = 0f
                var rIdx = 0
                while (y <= h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, if (rIdx % 4 == 0) majorPaint else minorPaint)
                    y += step
                    rIdx++
                }
            }
            TextureType.CARBON_WEAVE -> {
                val cell = (w / 42f).coerceIn(12f, 28f)
                val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = (130 * intensity).toInt().coerceIn(20, 200)
                }
                val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.BLACK
                    alpha = (110 * intensity).toInt().coerceIn(20, 190)
                }
                var y = 0f
                var row = 0
                while (y < h) {
                    var x = 0f
                    var col = 0
                    while (x < w) {
                        canvas.drawRect(
                            x + 1f, y + 1f, x + cell - 1f, y + cell * 0.5f,
                            if ((row + col) % 2 == 0) p1 else p2
                        )
                        x += cell
                        col++
                    }
                    y += cell * 0.5f
                    row++
                }
            }
            TextureType.SOFT_GLOW -> {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.5f, h * 0.4f, max(w, h) * 0.65f,
                        accentColor, android.graphics.Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                    alpha = (alphaInt * intensity).toInt().coerceIn(20, 255)
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)
            }
        }
    }

    private fun drawPattern(
        canvas: Canvas,
        state: BackgroundStudioState,
        w: Int,
        h: Int,
        alphaInt: Int
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorEngine.parseHex(state.patternBgHex).toArgb()
            alpha = alphaInt
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorEngine.parseHex(state.patternFgHex).toArgb()
            alpha = (alphaInt * 0.55f).toInt().coerceIn(0, 255)
            strokeWidth = (3f * state.patternScale).coerceIn(1.5f, 14f)
        }

        val step = (56f * state.patternScale.coerceIn(0.4f, 2.5f)).coerceAtLeast(18f)

        when (state.patternType) {
            PatternType.GRID -> {
                var x = 0f
                while (x <= w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), fgPaint)
                    x += step
                }
                var y = 0f
                while (y <= h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, fgPaint)
                    y += step
                }
            }
            PatternType.DOTS -> {
                fgPaint.style = Paint.Style.FILL
                val radius = (step * 0.14f).coerceAtLeast(3f)
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        canvas.drawCircle(x, y, radius, fgPaint)
                        x += step
                    }
                    y += step
                }
            }
            PatternType.STRIPES -> {
                var offset = -h.toFloat()
                while (offset < w + h) {
                    canvas.drawLine(offset, 0f, offset + h, h.toFloat(), fgPaint)
                    offset += step
                }
            }
            PatternType.CHECKER -> {
                fgPaint.style = Paint.Style.FILL
                var row = 0
                var y = 0f
                while (y < h) {
                    var col = 0
                    var x = 0f
                    while (x < w) {
                        if ((row + col) % 2 == 0) {
                            canvas.drawRect(x, y, x + step, y + step, fgPaint)
                        }
                        x += step
                        col++
                    }
                    y += step
                    row++
                }
            }
            PatternType.CONCENTRIC -> {
                fgPaint.style = Paint.Style.STROKE
                var r = step
                val maxR = max(w, h) * 0.8f
                while (r < maxR) {
                    canvas.drawCircle(w / 2f, h / 2f, r, fgPaint)
                    r += step
                }
            }
            PatternType.TECH_MESH -> {
                var offset = -h.toFloat()
                while (offset < w + h) {
                    canvas.drawLine(offset, 0f, offset + h, h.toFloat(), fgPaint)
                    canvas.drawLine(offset + h, 0f, offset, h.toFloat(), fgPaint)
                    offset += step * 1.25f
                }
            }
        }
    }
}
