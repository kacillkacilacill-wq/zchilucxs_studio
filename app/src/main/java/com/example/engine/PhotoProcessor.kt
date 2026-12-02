package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    STUDIO_VIVID("Studio Vivid"),
    OBSIDIAN_BW("Obsidian B&W"),
    COBALT_CINEMA("Cobalt Cinema"),
    WARM_VINTAGE("Warm Vintage"),
    NEON_POP("Neon Pop"),
    MATTE_EDITORIAL("Matte Editorial"),
    CRISP_HDR("Crisp HDR");

    companion object {
        fun fromName(name: String?): FilterPreset =
            entries.firstOrNull { it.name == name } ?: ORIGINAL
    }
}

enum class CropAspect(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE_1_1("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    STORY_9_16("9:16", 9f / 16f),
    CLASSIC_4_3("4:3", 4f / 3f);

    companion object {
        fun fromName(name: String?): CropAspect =
            entries.firstOrNull { it.name == name } ?: FREE
    }
}

enum class FrameStyle(val label: String) {
    NONE("None"),
    CLASSIC_WHITE("Classic White"),
    STUDIO_BLACK("Obsidian Matte"),
    ELECTRIC_BLUE("Blue Accent"),
    ROUNDED_FILM("Rounded Film");

    companion object {
        fun fromName(name: String?): FrameStyle =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

data class PhotoAdjustments(
    val brightness: Float = 0f,      // -100..100
    val contrast: Float = 0f,        // -100..100
    val exposure: Float = 0f,        // -2.0..2.0
    val saturation: Float = 100f,    // 0..200
    val vibrance: Float = 0f,        // -100..100
    val temperature: Float = 0f,     // -100..100
    val tint: Float = 0f,            // -100..100
    val highlights: Float = 0f,      // -100..100
    val shadows: Float = 0f,         // -100..100
    val hslHueShift: Float = 0f,     // -180..180
    val hslSaturationShift: Float = 0f, // -100..100
    val hslLightnessShift: Float = 0f,  // -100..100
    val curveShadows: Float = 0f,    // -100..100
    val curveMidtones: Float = 0f,   // -100..100
    val curveHighlights: Float = 0f, // -100..100
    val sharpness: Float = 0f,       // 0..100
    val blur: Float = 0f,            // 0..25
    val vignette: Float = 0f,        // 0..100
    val grain: Float = 0f,           // 0..100
    val noise: Float = 0f,           // 0..100
    val pixelate: Int = 1,           // 1..40
    val grayscale: Boolean = false,
    val sepia: Boolean = false,
    val negative: Boolean = false,
    val duotoneEnabled: Boolean = false,
    val duotoneShadowHex: String = "#0B0F17",
    val duotoneHighlightHex: String = "#3B82F6",
    val quarterTurns: Int = 0,       // 0..3
    val fineRotation: Float = 0f,    // -45..45
    val perspectiveH: Float = 0f,    // -0.28..0.28
    val perspectiveV: Float = 0f,    // -0.28..0.28
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropAspect: CropAspect = CropAspect.FREE,
    val cropZoom: Float = 1f,        // 1f..2.5f
    val resizeWidth: Int = 0,        // 0 = keep auto
    val resizeHeight: Int = 0,       // 0 = keep auto
    val borderWidth: Int = 0,        // 0..48
    val borderColorHex: String = "#FFFFFF",
    val frameStyle: FrameStyle = FrameStyle.NONE,
    val filterPreset: FilterPreset = FilterPreset.ORIGINAL,
    val masterOpacity: Float = 1f,   // 0.1..1.0
    val watermarkText: String = "",
    val watermarkOpacity: Float = 0.45f
) {
    fun withPreset(preset: FilterPreset): PhotoAdjustments {
        val base = PhotoAdjustments(
            quarterTurns = quarterTurns,
            fineRotation = fineRotation,
            perspectiveH = perspectiveH,
            perspectiveV = perspectiveV,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical,
            cropAspect = cropAspect,
            cropZoom = cropZoom,
            resizeWidth = resizeWidth,
            resizeHeight = resizeHeight,
            borderWidth = borderWidth,
            borderColorHex = borderColorHex,
            frameStyle = frameStyle,
            filterPreset = preset,
            masterOpacity = masterOpacity,
            watermarkText = watermarkText,
            watermarkOpacity = watermarkOpacity
        )
        return when (preset) {
            FilterPreset.ORIGINAL -> base
            FilterPreset.STUDIO_VIVID -> base.copy(
                contrast = 18f, vibrance = 35f, saturation = 115f, sharpness = 22f, highlights = -10f
            )
            FilterPreset.OBSIDIAN_BW -> base.copy(
                grayscale = true, contrast = 28f, shadows = -12f, highlights = 14f, grain = 18f, vignette = 25f
            )
            FilterPreset.COBALT_CINEMA -> base.copy(
                temperature = -26f, contrast = 20f, shadows = -8f, saturation = 90f, vignette = 35f
            )
            FilterPreset.WARM_VINTAGE -> base.copy(
                sepia = true, temperature = 22f, contrast = -8f, grain = 26f, vignette = 30f
            )
            FilterPreset.NEON_POP -> base.copy(
                saturation = 145f, vibrance = 45f, contrast = 24f, tint = 18f, sharpness = 30f
            )
            FilterPreset.MATTE_EDITORIAL -> base.copy(
                contrast = -15f, shadows = 25f, highlights = -20f, saturation = 82f, grain = 14f, curveShadows = 16f
            )
            FilterPreset.CRISP_HDR -> base.copy(
                shadows = 32f, highlights = -25f, contrast = 22f, sharpness = 45f, vibrance = 25f
            )
        }
    }

    fun toJson(): String = JSONObject().apply {
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("exposure", exposure.toDouble())
        put("saturation", saturation.toDouble())
        put("vibrance", vibrance.toDouble())
        put("temperature", temperature.toDouble())
        put("tint", tint.toDouble())
        put("highlights", highlights.toDouble())
        put("shadows", shadows.toDouble())
        put("hslHueShift", hslHueShift.toDouble())
        put("hslSaturationShift", hslSaturationShift.toDouble())
        put("hslLightnessShift", hslLightnessShift.toDouble())
        put("curveShadows", curveShadows.toDouble())
        put("curveMidtones", curveMidtones.toDouble())
        put("curveHighlights", curveHighlights.toDouble())
        put("sharpness", sharpness.toDouble())
        put("blur", blur.toDouble())
        put("vignette", vignette.toDouble())
        put("grain", grain.toDouble())
        put("noise", noise.toDouble())
        put("pixelate", pixelate)
        put("grayscale", grayscale)
        put("sepia", sepia)
        put("negative", negative)
        put("duotoneEnabled", duotoneEnabled)
        put("duotoneShadowHex", duotoneShadowHex)
        put("duotoneHighlightHex", duotoneHighlightHex)
        put("quarterTurns", quarterTurns)
        put("fineRotation", fineRotation.toDouble())
        put("perspectiveH", perspectiveH.toDouble())
        put("perspectiveV", perspectiveV.toDouble())
        put("flipHorizontal", flipHorizontal)
        put("flipVertical", flipVertical)
        put("cropAspect", cropAspect.name)
        put("cropZoom", cropZoom.toDouble())
        put("resizeWidth", resizeWidth)
        put("resizeHeight", resizeHeight)
        put("borderWidth", borderWidth)
        put("borderColorHex", borderColorHex)
        put("frameStyle", frameStyle.name)
        put("filterPreset", filterPreset.name)
        put("masterOpacity", masterOpacity.toDouble())
        put("watermarkText", watermarkText)
        put("watermarkOpacity", watermarkOpacity.toDouble())
    }.toString()

    fun toConfigMap(): Map<String, Any> = mapOf(
        "brightness" to brightness.toDouble(),
        "contrast" to contrast.toDouble(),
        "exposure" to exposure.toDouble(),
        "saturation" to saturation.toDouble(),
        "vibrance" to vibrance.toDouble(),
        "temperature" to temperature.toDouble(),
        "tint" to tint.toDouble(),
        "highlights" to highlights.toDouble(),
        "shadows" to shadows.toDouble(),
        "hslHueShift" to hslHueShift.toDouble(),
        "hslSaturationShift" to hslSaturationShift.toDouble(),
        "hslLightnessShift" to hslLightnessShift.toDouble(),
        "curveShadows" to curveShadows.toDouble(),
        "curveMidtones" to curveMidtones.toDouble(),
        "curveHighlights" to curveHighlights.toDouble(),
        "sharpness" to sharpness.toDouble(),
        "blur" to blur.toDouble(),
        "vignette" to vignette.toDouble(),
        "grain" to grain.toDouble(),
        "noise" to noise.toDouble(),
        "pixelate" to pixelate,
        "grayscale" to grayscale,
        "sepia" to sepia,
        "negative" to negative,
        "duotoneEnabled" to duotoneEnabled,
        "duotoneShadowHex" to duotoneShadowHex,
        "duotoneHighlightHex" to duotoneHighlightHex,
        "quarterTurns" to quarterTurns,
        "fineRotation" to fineRotation.toDouble(),
        "perspectiveH" to perspectiveH.toDouble(),
        "perspectiveV" to perspectiveV.toDouble(),
        "flipHorizontal" to flipHorizontal,
        "flipVertical" to flipVertical,
        "cropAspect" to cropAspect.name,
        "cropZoom" to cropZoom.toDouble(),
        "resizeWidth" to resizeWidth,
        "resizeHeight" to resizeHeight,
        "borderWidth" to borderWidth,
        "borderColorHex" to borderColorHex,
        "frameStyle" to frameStyle.name,
        "filterPreset" to filterPreset.name,
        "masterOpacity" to masterOpacity.toDouble(),
        "watermarkText" to watermarkText,
        "watermarkOpacity" to watermarkOpacity.toDouble()
    )

    companion object {
        fun fromJson(json: String): PhotoAdjustments {
            if (json.isBlank()) return PhotoAdjustments()
            return try {
                val o = JSONObject(json)
                PhotoAdjustments(
                    brightness = o.optDouble("brightness", 0.0).toFloat(),
                    contrast = o.optDouble("contrast", 0.0).toFloat(),
                    exposure = o.optDouble("exposure", 0.0).toFloat(),
                    saturation = o.optDouble("saturation", 100.0).toFloat(),
                    vibrance = o.optDouble("vibrance", 0.0).toFloat(),
                    temperature = o.optDouble("temperature", 0.0).toFloat(),
                    tint = o.optDouble("tint", 0.0).toFloat(),
                    highlights = o.optDouble("highlights", 0.0).toFloat(),
                    shadows = o.optDouble("shadows", 0.0).toFloat(),
                    hslHueShift = o.optDouble("hslHueShift", 0.0).toFloat(),
                    hslSaturationShift = o.optDouble("hslSaturationShift", 0.0).toFloat(),
                    hslLightnessShift = o.optDouble("hslLightnessShift", 0.0).toFloat(),
                    curveShadows = o.optDouble("curveShadows", 0.0).toFloat(),
                    curveMidtones = o.optDouble("curveMidtones", 0.0).toFloat(),
                    curveHighlights = o.optDouble("curveHighlights", 0.0).toFloat(),
                    sharpness = o.optDouble("sharpness", 0.0).toFloat(),
                    blur = o.optDouble("blur", 0.0).toFloat(),
                    vignette = o.optDouble("vignette", 0.0).toFloat(),
                    grain = o.optDouble("grain", 0.0).toFloat(),
                    noise = o.optDouble("noise", 0.0).toFloat(),
                    pixelate = o.optInt("pixelate", 1),
                    grayscale = o.optBoolean("grayscale", false),
                    sepia = o.optBoolean("sepia", false),
                    negative = o.optBoolean("negative", false),
                    duotoneEnabled = o.optBoolean("duotoneEnabled", false),
                    duotoneShadowHex = o.optString("duotoneShadowHex", "#0B0F17"),
                    duotoneHighlightHex = o.optString("duotoneHighlightHex", "#3B82F6"),
                    quarterTurns = o.optInt("quarterTurns", 0),
                    fineRotation = o.optDouble("fineRotation", 0.0).toFloat(),
                    perspectiveH = o.optDouble("perspectiveH", 0.0).toFloat(),
                    perspectiveV = o.optDouble("perspectiveV", 0.0).toFloat(),
                    flipHorizontal = o.optBoolean("flipHorizontal", false),
                    flipVertical = o.optBoolean("flipVertical", false),
                    cropAspect = CropAspect.fromName(o.optString("cropAspect")),
                    cropZoom = o.optDouble("cropZoom", 1.0).toFloat(),
                    resizeWidth = o.optInt("resizeWidth", 0),
                    resizeHeight = o.optInt("resizeHeight", 0),
                    borderWidth = o.optInt("borderWidth", 0),
                    borderColorHex = o.optString("borderColorHex", "#FFFFFF"),
                    frameStyle = FrameStyle.fromName(o.optString("frameStyle")),
                    filterPreset = FilterPreset.fromName(o.optString("filterPreset")),
                    masterOpacity = o.optDouble("masterOpacity", 1.0).toFloat(),
                    watermarkText = o.optString("watermarkText", ""),
                    watermarkOpacity = o.optDouble("watermarkOpacity", 0.45).toFloat()
                )
            } catch (_: Exception) {
                PhotoAdjustments()
            }
        }

        fun fromConfigMap(map: Map<String, Any?>): PhotoAdjustments {
            if (map.isEmpty()) return PhotoAdjustments()
            fun f(k: String, d: Float) = (map[k] as? Number)?.toFloat() ?: d
            fun i(k: String, d: Int) = (map[k] as? Number)?.toInt() ?: d
            fun b(k: String, d: Boolean) = (map[k] as? Boolean) ?: d
            fun s(k: String, d: String) = (map[k] as? String) ?: d
            return PhotoAdjustments(
                brightness = f("brightness", 0f),
                contrast = f("contrast", 0f),
                exposure = f("exposure", 0f),
                saturation = f("saturation", 100f),
                vibrance = f("vibrance", 0f),
                temperature = f("temperature", 0f),
                tint = f("tint", 0f),
                highlights = f("highlights", 0f),
                shadows = f("shadows", 0f),
                hslHueShift = f("hslHueShift", 0f),
                hslSaturationShift = f("hslSaturationShift", 0f),
                hslLightnessShift = f("hslLightnessShift", 0f),
                curveShadows = f("curveShadows", 0f),
                curveMidtones = f("curveMidtones", 0f),
                curveHighlights = f("curveHighlights", 0f),
                sharpness = f("sharpness", 0f),
                blur = f("blur", 0f),
                vignette = f("vignette", 0f),
                grain = f("grain", 0f),
                noise = f("noise", 0f),
                pixelate = i("pixelate", 1),
                grayscale = b("grayscale", false),
                sepia = b("sepia", false),
                negative = b("negative", false),
                duotoneEnabled = b("duotoneEnabled", false),
                duotoneShadowHex = s("duotoneShadowHex", "#0B0F17"),
                duotoneHighlightHex = s("duotoneHighlightHex", "#3B82F6"),
                quarterTurns = i("quarterTurns", 0),
                fineRotation = f("fineRotation", 0f),
                perspectiveH = f("perspectiveH", 0f),
                perspectiveV = f("perspectiveV", 0f),
                flipHorizontal = b("flipHorizontal", false),
                flipVertical = b("flipVertical", false),
                cropAspect = CropAspect.fromName(s("cropAspect", "FREE")),
                cropZoom = f("cropZoom", 1f),
                resizeWidth = i("resizeWidth", 0),
                resizeHeight = i("resizeHeight", 0),
                borderWidth = i("borderWidth", 0),
                borderColorHex = s("borderColorHex", "#FFFFFF"),
                frameStyle = FrameStyle.fromName(s("frameStyle", "NONE")),
                filterPreset = FilterPreset.fromName(s("filterPreset", "ORIGINAL")),
                masterOpacity = f("masterOpacity", 1f),
                watermarkText = s("watermarkText", ""),
                watermarkOpacity = f("watermarkOpacity", 0.45f)
            )
        }
    }
}

object PhotoProcessor {

    suspend fun apply(
        source: Bitmap,
        adj: PhotoAdjustments,
        isPreview: Boolean = true
    ): Bitmap = withContext(Dispatchers.Default) {
        var working = if (isPreview) downscaleForPreview(source, 860) else source.copy(Bitmap.Config.ARGB_8888, true)

        // 1. Transform: Quarter rotations & Flips & Fine Rotation & Perspective & Crop
        working = applyGeometry(working, adj)

        // 2. Pixelate
        if (adj.pixelate > 1) {
            val block = adj.pixelate.coerceIn(2, 48)
            val smallW = (working.width / block).coerceAtLeast(8)
            val smallH = (working.height / block).coerceAtLeast(8)
            val tiny = Bitmap.createScaledBitmap(working, smallW, smallH, false)
            val pixelated = Bitmap.createScaledBitmap(tiny, working.width, working.height, false)
            tiny.recycle()
            working.recycle()
            working = pixelated
        }

        // 3. ColorMatrix pass (Exposure, Brightness, Contrast, Saturation, Temperature, Tint, Grayscale, Sepia, Negative, Master Opacity)
        working = applyColorMatrixPass(working, adj)

        // 4. Pixel DSP pass (Vibrance, Highlights, Shadows, HSL, Tone Curves, Duotone, Grain, Noise)
        if (abs(adj.vibrance) > 0.5f || abs(adj.highlights) > 0.5f || abs(adj.shadows) > 0.5f ||
            abs(adj.hslHueShift) > 0.5f || abs(adj.hslSaturationShift) > 0.5f || abs(adj.hslLightnessShift) > 0.5f ||
            abs(adj.curveShadows) > 0.5f || abs(adj.curveMidtones) > 0.5f || abs(adj.curveHighlights) > 0.5f ||
            adj.duotoneEnabled || adj.grain > 0.5f || adj.noise > 0.5f
        ) {
            working = applyPixelDsp(working, adj)
        }

        // 5. Sharpness
        if (adj.sharpness > 1f) {
            working = applySharpen(working, (adj.sharpness / 100f).coerceIn(0f, 1f))
        }

        // 6. Blur
        if (adj.blur >= 1f) {
            working = fastBoxBlur(working, adj.blur.roundToInt().coerceIn(1, 25))
        }

        // 7. Vignette
        if (adj.vignette > 0.5f) {
            applyVignetteOverlay(working, (adj.vignette / 100f).coerceIn(0f, 1f))
        }

        // 8. Resize if explicitly set (for export or non-zero resize)
        if (!isPreview && adj.resizeWidth > 0 && adj.resizeHeight > 0) {
            val rw = adj.resizeWidth.coerceIn(16, 4096)
            val rh = adj.resizeHeight.coerceIn(16, 4096)
            val resized = Bitmap.createScaledBitmap(working, rw, rh, true)
            if (resized != working) working.recycle()
            working = resized
        }

        // 9. Border & FrameStyle
        if (adj.borderWidth > 0 || adj.frameStyle != FrameStyle.NONE) {
            working = applyBorderAndFrame(working, adj)
        }

        // 10. Watermark
        if (adj.watermarkText.isNotBlank()) {
            BitmapUtils.applyWatermark(working, adj.watermarkText, adj.watermarkOpacity)
        }

        working
    }

    private fun downscaleForPreview(src: Bitmap, maxDim: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxDim) return src.copy(Bitmap.Config.ARGB_8888, true)
        val scale = maxDim.toFloat() / longest
        val w = (src.width * scale).roundToInt().coerceAtLeast(1)
        val h = (src.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun applyGeometry(src: Bitmap, adj: PhotoAdjustments): Bitmap {
        var current = src
        val matrix = Matrix()
        val turns = ((adj.quarterTurns % 4) + 4) % 4
        if (turns != 0) matrix.postRotate(turns * 90f)
        if (adj.flipHorizontal || adj.flipVertical) {
            matrix.postScale(if (adj.flipHorizontal) -1f else 1f, if (adj.flipVertical) -1f else 1f)
        }
        if (abs(adj.fineRotation) > 0.2f) {
            matrix.postRotate(adj.fineRotation)
        }
        if (!matrix.isIdentity) {
            val transformed = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
            if (transformed != current) current.recycle()
            current = transformed
        }

        // Perspective Correction via 4-point keystone homography
        val ph = adj.perspectiveH.coerceIn(-0.28f, 0.28f)
        val pv = adj.perspectiveV.coerceIn(-0.28f, 0.28f)
        if (abs(ph) > 0.01f || abs(pv) > 0.01f) {
            val w = current.width.toFloat()
            val h = current.height.toFloat()
            val srcPts = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
            val dxTop = if (ph > 0f) w * ph else 0f
            val dxBot = if (ph < 0f) w * (-ph) else 0f
            val dyLeft = if (pv > 0f) h * pv else 0f
            val dyRight = if (pv < 0f) h * (-pv) else 0f
            val dstPts = floatArrayOf(
                dxTop, dyLeft,
                w - dxTop, dyRight,
                w - dxBot, h - dyRight,
                dxBot, h - dyLeft
            )
            val pMatrix = Matrix()
            pMatrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
            val perspOut = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(perspOut)
            canvas.drawBitmap(current, pMatrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            current.recycle()
            current = perspOut
        }

        // Crop aspect & zoom
        val targetRatio = adj.cropAspect.ratio
        val zoom = adj.cropZoom.coerceIn(1f, 2.5f)
        if (targetRatio != null || zoom > 1.01f) {
            val cw = current.width.coerceAtLeast(8)
            val ch = current.height.coerceAtLeast(8)
            val curRatio = cw.toFloat() / ch.toFloat()
            val desiredRatio = targetRatio ?: curRatio

            var cropW = cw.toFloat()
            var cropH = ch.toFloat()
            if (curRatio > desiredRatio) {
                cropW = ch * desiredRatio
            } else {
                cropH = cw / desiredRatio
            }
            cropW /= zoom
            cropH /= zoom

            val finalW = cropW.roundToInt().coerceIn(8, cw)
            val finalH = cropH.roundToInt().coerceIn(8, ch)
            val left = ((cw - finalW) / 2f).roundToInt().coerceIn(0, cw - finalW)
            val top = ((ch - finalH) / 2f).roundToInt().coerceIn(0, ch - finalH)

            val cropped = Bitmap.createBitmap(current, left, top, finalW, finalH)
            if (cropped != current) current.recycle()
            current = cropped
        }
        return current
    }

    private fun applyColorMatrixPass(src: Bitmap, adj: PhotoAdjustments): Bitmap {
        val cm = ColorMatrix()

        if (abs(adj.exposure) > 0.01f) {
            val exp = 2.0.pow(adj.exposure.toDouble()).toFloat()
            cm.postConcat(ColorMatrix(floatArrayOf(
                exp, 0f, 0f, 0f, 0f,
                0f, exp, 0f, 0f, 0f,
                0f, 0f, exp, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )))
        }

        val brightOffset = adj.brightness * 1.6f
        val contrastScale = ((adj.contrast + 100f) / 100f).let { it * it }
        val contrastTranslate = (-0.5f * contrastScale + 0.5f) * 255f + brightOffset
        cm.postConcat(ColorMatrix(floatArrayOf(
            contrastScale, 0f, 0f, 0f, contrastTranslate,
            0f, contrastScale, 0f, 0f, contrastTranslate,
            0f, 0f, contrastScale, 0f, contrastTranslate,
            0f, 0f, 0f, 1f, 0f
        )))

        val sat = if (adj.grayscale) 0f else (adj.saturation / 100f).coerceIn(0f, 2f)
        if (abs(sat - 1f) > 0.01f || adj.grayscale) {
            val satMatrix = ColorMatrix().apply { setSaturation(sat) }
            cm.postConcat(satMatrix)
        }

        if (abs(adj.temperature) > 0.5f || abs(adj.tint) > 0.5f) {
            val temp = adj.temperature * 0.65f
            val tint = adj.tint * 0.5f
            cm.postConcat(ColorMatrix(floatArrayOf(
                1f, 0f, 0f, 0f, temp + tint * 0.3f,
                0f, 1f, 0f, 0f, -tint * 0.6f,
                0f, 0f, 1f, 0f, -temp + tint * 0.3f,
                0f, 0f, 0f, 1f, 0f
            )))
        }

        if (adj.sepia) {
            cm.postConcat(ColorMatrix(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )))
        }

        if (adj.negative) {
            cm.postConcat(ColorMatrix(floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )))
        }

        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
            alpha = (adj.masterOpacity.coerceIn(0.1f, 1f) * 255f).roundToInt()
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        src.recycle()
        return out
    }

    private fun buildToneCurveLut(shadows: Float, midtones: Float, highlights: Float): IntArray {
        val lut = IntArray(256)
        val sShift = shadows * 0.45f
        val mShift = midtones * 0.55f
        val hShift = highlights * 0.45f
        for (i in 0..255) {
            val t = i / 255f
            val wShadow = (1f - t) * (1f - t)
            val wMid = 2f * t * (1f - t)
            val wHigh = t * t
            val v = i + sShift * wShadow + mShift * wMid + hShift * wHigh
            lut[i] = v.roundToInt().coerceIn(0, 255)
        }
        return lut
    }

    private fun applyPixelDsp(src: Bitmap, adj: PhotoAdjustments): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val vib = (adj.vibrance / 100f) * 0.75f
        val hi = (adj.highlights / 100f) * 65f
        val sh = (adj.shadows / 100f) * 65f
        val grainAmp = (adj.grain / 100f) * 32f
        val noiseAmp = (adj.noise / 100f) * 55f
        val rng = Random(42)

        val hasCurves = abs(adj.curveShadows) > 0.5f || abs(adj.curveMidtones) > 0.5f || abs(adj.curveHighlights) > 0.5f
        val curveLut = if (hasCurves) buildToneCurveLut(adj.curveShadows, adj.curveMidtones, adj.curveHighlights) else null
        val hasHsl = abs(adj.hslHueShift) > 0.5f || abs(adj.hslSaturationShift) > 0.5f || abs(adj.hslLightnessShift) > 0.5f
        val hslArray = FloatArray(3)

        val duoS = ColorEngine.parseHex(adj.duotoneShadowHex).toArgb()
        val duoH = ColorEngine.parseHex(adj.duotoneHighlightHex).toArgb()
        val sr = (duoS ushr 16) and 0xFF
        val sg = (duoS ushr 8) and 0xFF
        val sb = duoS and 0xFF
        val hr = (duoH ushr 16) and 0xFF
        val hg = (duoH ushr 8) and 0xFF
        val hb = duoH and 0xFF

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            var r = ((c ushr 16) and 0xFF).toFloat()
            var g = ((c ushr 8) and 0xFF).toFloat()
            var b = (c and 0xFF).toFloat()

            if (curveLut != null) {
                r = curveLut[r.roundToInt().coerceIn(0, 255)].toFloat()
                g = curveLut[g.roundToInt().coerceIn(0, 255)].toFloat()
                b = curveLut[b.roundToInt().coerceIn(0, 255)].toFloat()
            }

            if (abs(hi) > 0.1f || abs(sh) > 0.1f) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                val shadowWeight = (1f - lum).coerceIn(0f, 1f).let { it * it }
                val highlightWeight = lum.coerceIn(0f, 1f).let { it * it }
                val delta = sh * shadowWeight + hi * highlightWeight
                r += delta
                g += delta
                b += delta
            }

            if (abs(vib) > 0.01f) {
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val sat = if (maxCh > 0f) (maxCh - minCh) / maxCh else 0f
                val amt = vib * (1f - sat)
                val avg = (r + g + b) / 3f
                r += (r - avg) * amt
                g += (g - avg) * amt
                b += (b - avg) * amt
            }

            if (hasHsl) {
                android.graphics.Color.RGBToHSV(
                    r.roundToInt().coerceIn(0, 255),
                    g.roundToInt().coerceIn(0, 255),
                    b.roundToInt().coerceIn(0, 255),
                    hslArray
                )
                hslArray[0] = ((hslArray[0] + adj.hslHueShift) % 360f + 360f) % 360f
                hslArray[1] = (hslArray[1] + adj.hslSaturationShift / 100f).coerceIn(0f, 1f)
                hslArray[2] = (hslArray[2] + adj.hslLightnessShift / 100f).coerceIn(0f, 1f)
                val shifted = android.graphics.Color.HSVToColor(a, hslArray)
                r = ((shifted ushr 16) and 0xFF).toFloat()
                g = ((shifted ushr 8) and 0xFF).toFloat()
                b = (shifted and 0xFF).toFloat()
            }

            if (adj.duotoneEnabled) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                r = sr + (hr - sr) * lum
                g = sg + (hg - sg) * lum
                b = sb + (hb - sb) * lum
            }

            if (grainAmp > 0.1f) {
                val gDelta = (rng.nextFloat() * 2f - 1f) * grainAmp
                r += gDelta
                g += gDelta
                b += gDelta
            }

            if (noiseAmp > 0.1f) {
                r += (rng.nextFloat() * 2f - 1f) * noiseAmp
                g += (rng.nextFloat() * 2f - 1f) * noiseAmp
                b += (rng.nextFloat() * 2f - 1f) * noiseAmp
            }

            pixels[i] = (a shl 24) or
                (r.roundToInt().coerceIn(0, 255) shl 16) or
                (g.roundToInt().coerceIn(0, 255) shl 8) or
                b.roundToInt().coerceIn(0, 255)
        }

        src.setPixels(pixels, 0, w, 0, 0, w, h)
        return src
    }

    private fun applySharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val input = IntArray(w * h)
        val output = IntArray(w * h)
        src.getPixels(input, 0, w, 0, 0, w, h)
        System.arraycopy(input, 0, output, 0, input.size)

        val strength = amount * 1.4f
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = input[idx]
                val up = input[idx - w]
                val down = input[idx + w]
                val left = input[idx - 1]
                val right = input[idx + 1]

                val a = (c ushr 24) and 0xFF
                val rC = (c ushr 16) and 0xFF
                val gC = (c ushr 8) and 0xFF
                val bC = c and 0xFF

                val rBlur = (((up ushr 16) and 0xFF) + ((down ushr 16) and 0xFF) +
                    ((left ushr 16) and 0xFF) + ((right ushr 16) and 0xFF)) / 4f
                val gBlur = (((up ushr 8) and 0xFF) + ((down ushr 8) and 0xFF) +
                    ((left ushr 8) and 0xFF) + ((right ushr 8) and 0xFF)) / 4f
                val bBlur = ((up and 0xFF) + (down and 0xFF) + (left and 0xFF) + (right and 0xFF)) / 4f

                val r = (rC + (rC - rBlur) * strength).roundToInt().coerceIn(0, 255)
                val g = (gC + (gC - gBlur) * strength).roundToInt().coerceIn(0, 255)
                val b = (bC + (bC - bBlur) * strength).roundToInt().coerceIn(0, 255)

                output[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        src.setPixels(output, 0, w, 0, 0, w, h)
        return src
    }

    fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val r = radius.coerceIn(1, 25)
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val div = r * 2 + 1

        for (y in 0 until h) {
            val row = y * w
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -r..r) {
                val p = pix[row + k.coerceIn(0, w - 1)]
                aSum += (p ushr 24) and 0xFF
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (x in 0 until w) {
                tmp[row + x] = ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)
                val addIdx = (x + r + 1).coerceAtMost(w - 1)
                val remIdx = (x - r).coerceAtLeast(0)
                val pAdd = pix[row + addIdx]
                val pRem = pix[row + remIdx]
                aSum += ((pAdd ushr 24) and 0xFF) - ((pRem ushr 24) and 0xFF)
                rSum += ((pAdd ushr 16) and 0xFF) - ((pRem ushr 16) and 0xFF)
                gSum += ((pAdd ushr 8) and 0xFF) - ((pRem ushr 8) and 0xFF)
                bSum += (pAdd and 0xFF) - (pRem and 0xFF)
            }
        }

        for (x in 0 until w) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -r..r) {
                val p = tmp[k.coerceIn(0, h - 1) * w + x]
                aSum += (p ushr 24) and 0xFF
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (y in 0 until h) {
                pix[y * w + x] = ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)
                val addIdx = (y + r + 1).coerceAtMost(h - 1)
                val remIdx = (y - r).coerceAtLeast(0)
                val pAdd = tmp[addIdx * w + x]
                val pRem = tmp[remIdx * w + x]
                aSum += ((pAdd ushr 24) and 0xFF) - ((pRem ushr 24) and 0xFF)
                rSum += ((pAdd ushr 16) and 0xFF) - ((pRem ushr 16) and 0xFF)
                gSum += ((pAdd ushr 8) and 0xFF) - ((pRem ushr 8) and 0xFF)
                bSum += (pAdd and 0xFF) - (pRem and 0xFF)
            }
        }
        src.setPixels(pix, 0, w, 0, 0, w, h)
        return src
    }

    private fun applyVignetteOverlay(bitmap: Bitmap, strength: Float) {
        val canvas = Canvas(bitmap)
        val cx = bitmap.width / 2f
        val cy = bitmap.height / 2f
        val radius = max(cx, cy) * 1.15f
        val edgeAlpha = (strength * 210f).roundToInt().coerceIn(0, 230)
        val gradient = RadialGradient(
            cx, cy, radius,
            intArrayOf(0x00000000, 0x00000000, (edgeAlpha shl 24)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = gradient }
        canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
    }

    private fun applyBorderAndFrame(src: Bitmap, adj: PhotoAdjustments): Bitmap {
        val scale = max(src.width, src.height) / 800f
        val extraBorder = (adj.borderWidth * scale).roundToInt()

        val framePad = when (adj.frameStyle) {
            FrameStyle.NONE -> 0
            FrameStyle.CLASSIC_WHITE -> (28 * scale).roundToInt()
            FrameStyle.STUDIO_BLACK -> (28 * scale).roundToInt()
            FrameStyle.ELECTRIC_BLUE -> (22 * scale).roundToInt()
            FrameStyle.ROUNDED_FILM -> (18 * scale).roundToInt()
        }
        val bottomExtra = if (adj.frameStyle == FrameStyle.CLASSIC_WHITE) (56 * scale).roundToInt() else 0

        val totalPad = extraBorder + framePad
        val outW = src.width + totalPad * 2
        val outH = src.height + totalPad * 2 + bottomExtra

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val frameColor = when (adj.frameStyle) {
            FrameStyle.CLASSIC_WHITE -> android.graphics.Color.WHITE
            FrameStyle.STUDIO_BLACK -> android.graphics.Color.parseColor("#0B0F17")
            FrameStyle.ELECTRIC_BLUE -> android.graphics.Color.parseColor("#2563EB")
            FrameStyle.ROUNDED_FILM -> android.graphics.Color.parseColor("#111827")
            FrameStyle.NONE -> ColorEngine.parseHex(adj.borderColorHex).toArgb()
        }
        canvas.drawColor(frameColor)

        if (extraBorder > 0 && adj.frameStyle != FrameStyle.NONE) {
            val borderPaint = Paint().apply {
                color = ColorEngine.parseHex(adj.borderColorHex).toArgb()
            }
            canvas.drawRect(
                framePad.toFloat(),
                framePad.toFloat(),
                (outW - framePad).toFloat(),
                (outH - framePad - bottomExtra).toFloat(),
                borderPaint
            )
        }

        val left = totalPad.toFloat()
        val top = totalPad.toFloat()

        if (adj.frameStyle == FrameStyle.ROUNDED_FILM) {
            val corner = 24f * scale
            val clipPath = Path().apply {
                addRoundRect(
                    RectF(left, top, left + src.width, top + src.height),
                    corner, corner, Path.Direction.CW
                )
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(src, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            canvas.drawBitmap(src, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        src.recycle()
        return out
    }
}
