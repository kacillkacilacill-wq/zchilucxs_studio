package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.StudioFontOption
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class StudioTextAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class TextStylePreset(val label: String) {
    CUSTOM("Custom"),
    NEON_BLUE("Electric Glow"),
    EDITORIAL_GOLD("Editorial Serif"),
    BOLD_POSTER("Impact Poster"),
    MINIMAL_TAG("Mono Badge"),
    GLASS_PILL("Dark Pill")
}

data class TextLayerItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Layer",
    val text: String = "SUBTITLE LAYER",
    val fontId: String = StudioFontOption.PLUS_JAKARTA.id,
    val fontSizePx: Float = 44f,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: StudioTextAlign = StudioTextAlign.CENTER,
    val letterSpacingEm: Float = 0.04f,
    val lineSpacingMult: Float = 1.15f,
    val textColorHex: String = "#93C5FD",
    val useGradient: Boolean = false,
    val gradientStartHex: String = "#FFFFFF",
    val gradientEndHex: String = "#3B82F6",
    val shadowRadius: Float = 8f,
    val outlineWidth: Float = 0f,
    val outlineColorHex: String = "#0B0F17",
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f,
    val curvatureDeg: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0.22f,
    val textBgEnabled: Boolean = false,
    val textBgHex: String = "#1E293B",
    val visible: Boolean = true
) {
    fun duplicate(): TextLayerItem = copy(
        id = UUID.randomUUID().toString(),
        name = "$name Copy",
        offsetY = (offsetY + 0.1f).coerceIn(-0.42f, 0.42f)
    )
}

data class TextStudioState(
    val text: String = "zChiLucxs Studio",
    val fontId: String = StudioFontOption.SPACE_GROTESK.id,
    val fontSizePx: Float = 96f,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: StudioTextAlign = StudioTextAlign.CENTER,
    val letterSpacingEm: Float = 0.02f,
    val lineSpacingMult: Float = 1.15f,
    val textColorHex: String = "#FFFFFF",
    val useGradient: Boolean = true,
    val gradientStartHex: String = "#FFFFFF",
    val gradientEndHex: String = "#3B82F6",
    val shadowRadius: Float = 12f,
    val shadowDx: Float = 0f,
    val shadowDy: Float = 6f,
    val shadowColorHex: String = "#000000",
    val outlineWidth: Float = 0f,
    val outlineColorHex: String = "#2563EB",
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f,
    val curvatureDeg: Float = 0f,
    val transparentBackground: Boolean = true,
    val backdropHex: String = "#0B0F17",
    val stylePreset: TextStylePreset = TextStylePreset.CUSTOM,
    val textBgEnabled: Boolean = false,
    val textBgHex: String = "#111827",
    val textBgPaddingPx: Float = 32f,
    val textBgCornerPx: Float = 24f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val extraLayers: List<TextLayerItem> = emptyList()
) {
    fun applyPreset(preset: TextStylePreset): TextStudioState = when (preset) {
        TextStylePreset.CUSTOM -> copy(stylePreset = preset)
        TextStylePreset.NEON_BLUE -> copy(
            stylePreset = preset,
            fontId = StudioFontOption.SPACE_GROTESK.id,
            isBold = true,
            isItalic = false,
            useGradient = true,
            gradientStartHex = "#FFFFFF",
            gradientEndHex = "#3B82F6",
            outlineWidth = 2f,
            outlineColorHex = "#1D4ED8",
            shadowRadius = 20f,
            shadowColorHex = "#2563EB",
            textBgEnabled = false
        )
        TextStylePreset.EDITORIAL_GOLD -> copy(
            stylePreset = preset,
            fontId = StudioFontOption.PLAYFAIR.id,
            isBold = false,
            isItalic = true,
            useGradient = false,
            textColorHex = "#FDE68A",
            outlineWidth = 0f,
            shadowRadius = 8f,
            textBgEnabled = false
        )
        TextStylePreset.BOLD_POSTER -> copy(
            stylePreset = preset,
            fontId = StudioFontOption.BEBAS_NEUE.id,
            fontSizePx = 136f,
            isBold = true,
            isItalic = false,
            useGradient = false,
            textColorHex = "#FFFFFF",
            outlineWidth = 6f,
            outlineColorHex = "#0B0F17",
            shadowRadius = 14f,
            textBgEnabled = false
        )
        TextStylePreset.MINIMAL_TAG -> copy(
            stylePreset = preset,
            fontId = StudioFontOption.JETBRAINS_MONO.id,
            fontSizePx = 56f,
            isBold = true,
            letterSpacingEm = 0.14f,
            useGradient = false,
            textColorHex = "#FFFFFF",
            outlineWidth = 0f,
            shadowRadius = 0f,
            textBgEnabled = true,
            textBgHex = "#2563EB",
            textBgCornerPx = 14f
        )
        TextStylePreset.GLASS_PILL -> copy(
            stylePreset = preset,
            fontId = StudioFontOption.PLUS_JAKARTA.id,
            fontSizePx = 72f,
            isBold = true,
            useGradient = true,
            gradientStartHex = "#FFFFFF",
            gradientEndHex = "#93C5FD",
            outlineWidth = 0f,
            shadowRadius = 10f,
            textBgEnabled = true,
            textBgHex = "#0F172A",
            textBgCornerPx = 64f
        )
    }
}

object TextStudioRenderer {

    fun render(
        context: Context,
        state: TextStudioState,
        width: Int = 1080,
        height: Int = 1080
    ): Bitmap {
        val w = width.coerceIn(256, 2560)
        val h = height.coerceIn(256, 2560)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (!state.transparentBackground) {
            canvas.drawColor(ColorEngine.parseHex(state.backdropHex).toArgb())
        }

        val scale = (w / 1080f).coerceAtLeast(0.2f)

        // Render primary layer
        renderSingleItem(
            context = context,
            canvas = canvas,
            w = w,
            h = h,
            scale = scale,
            text = state.text.ifBlank { "Text" },
            fontId = state.fontId,
            fontSizePx = state.fontSizePx,
            isBold = state.isBold,
            isItalic = state.isItalic,
            isUnderline = state.isUnderline,
            alignment = state.alignment,
            letterSpacingEm = state.letterSpacingEm,
            lineSpacingMult = state.lineSpacingMult,
            textColorHex = state.textColorHex,
            useGradient = state.useGradient,
            gradientStartHex = state.gradientStartHex,
            gradientEndHex = state.gradientEndHex,
            shadowRadius = state.shadowRadius,
            shadowDx = state.shadowDx,
            shadowDy = state.shadowDy,
            shadowColorHex = state.shadowColorHex,
            outlineWidth = state.outlineWidth,
            outlineColorHex = state.outlineColorHex,
            opacity = state.opacity,
            rotationDeg = state.rotationDeg,
            curvatureDeg = state.curvatureDeg,
            offsetX = state.offsetX,
            offsetY = state.offsetY,
            textBgEnabled = state.textBgEnabled,
            textBgHex = state.textBgHex,
            textBgPaddingPx = state.textBgPaddingPx,
            textBgCornerPx = state.textBgCornerPx
        )

        // Render extra text layers
        state.extraLayers.filter { it.visible }.forEach { item ->
            renderSingleItem(
                context = context,
                canvas = canvas,
                w = w,
                h = h,
                scale = scale,
                text = item.text.ifBlank { "Layer" },
                fontId = item.fontId,
                fontSizePx = item.fontSizePx,
                isBold = item.isBold,
                isItalic = item.isItalic,
                isUnderline = item.isUnderline,
                alignment = item.alignment,
                letterSpacingEm = item.letterSpacingEm,
                lineSpacingMult = item.lineSpacingMult,
                textColorHex = item.textColorHex,
                useGradient = item.useGradient,
                gradientStartHex = item.gradientStartHex,
                gradientEndHex = item.gradientEndHex,
                shadowRadius = item.shadowRadius,
                shadowDx = 0f,
                shadowDy = 4f,
                shadowColorHex = "#000000",
                outlineWidth = item.outlineWidth,
                outlineColorHex = item.outlineColorHex,
                opacity = item.opacity,
                rotationDeg = item.rotationDeg,
                curvatureDeg = item.curvatureDeg,
                offsetX = item.offsetX,
                offsetY = item.offsetY,
                textBgEnabled = item.textBgEnabled,
                textBgHex = item.textBgHex,
                textBgPaddingPx = 22f,
                textBgCornerPx = 18f
            )
        }

        return bitmap
    }

    private fun renderSingleItem(
        context: Context,
        canvas: Canvas,
        w: Int,
        h: Int,
        scale: Float,
        text: String,
        fontId: String,
        fontSizePx: Float,
        isBold: Boolean,
        isItalic: Boolean,
        isUnderline: Boolean,
        alignment: StudioTextAlign,
        letterSpacingEm: Float,
        lineSpacingMult: Float,
        textColorHex: String,
        useGradient: Boolean,
        gradientStartHex: String,
        gradientEndHex: String,
        shadowRadius: Float,
        shadowDx: Float,
        shadowDy: Float,
        shadowColorHex: String,
        outlineWidth: Float,
        outlineColorHex: String,
        opacity: Float,
        rotationDeg: Float,
        curvatureDeg: Float,
        offsetX: Float,
        offsetY: Float,
        textBgEnabled: Boolean,
        textBgHex: String,
        textBgPaddingPx: Float,
        textBgCornerPx: Float
    ) {
        val baseTypeface = StudioFontOption.fromId(fontId).loadTypeface(context)
        val styleMask = when {
            isBold && isItalic -> Typeface.BOLD_ITALIC
            isBold -> Typeface.BOLD
            isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val typeface = Typeface.create(baseTypeface, styleMask)
        val alphaInt = (opacity.coerceIn(0f, 1f) * 255).toInt()
        val fontSize = (fontSizePx * scale).coerceAtLeast(16f)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = fontSize
            this.isUnderlineText = isUnderline
            this.letterSpacing = letterSpacingEm
            this.alpha = alphaInt
            this.color = ColorEngine.parseHex(textColorHex).toArgb()
        }

        val cx = w / 2f + offsetX.coerceIn(-0.45f, 0.45f) * w
        val cy = h / 2f + offsetY.coerceIn(-0.45f, 0.45f) * h

        canvas.save()
        canvas.translate(offsetX.coerceIn(-0.45f, 0.45f) * w, offsetY.coerceIn(-0.45f, 0.45f) * h)
        canvas.rotate(rotationDeg, w / 2f, h / 2f)

        if (abs(curvatureDeg) > 4f) {
            drawCurvedText(
                canvas, text, alignment, useGradient, gradientStartHex, gradientEndHex,
                shadowRadius, shadowDx, shadowDy, shadowColorHex,
                outlineWidth, outlineColorHex, curvatureDeg, paint, w, h, scale, alphaInt
            )
        } else {
            drawStandardText(
                canvas, text, alignment, lineSpacingMult, useGradient, gradientStartHex, gradientEndHex,
                shadowRadius, shadowDx, shadowDy, shadowColorHex,
                outlineWidth, outlineColorHex, textBgEnabled, textBgHex, textBgPaddingPx, textBgCornerPx,
                paint, w, h, scale, alphaInt
            )
        }

        canvas.restore()
    }

    private fun drawStandardText(
        canvas: Canvas,
        text: String,
        alignment: StudioTextAlign,
        lineSpacingMult: Float,
        useGradient: Boolean,
        gradientStartHex: String,
        gradientEndHex: String,
        shadowRadius: Float,
        shadowDx: Float,
        shadowDy: Float,
        shadowColorHex: String,
        outlineWidth: Float,
        outlineColorHex: String,
        textBgEnabled: Boolean,
        textBgHex: String,
        textBgPaddingPx: Float,
        textBgCornerPx: Float,
        paint: TextPaint,
        w: Int,
        h: Int,
        scale: Float,
        alphaInt: Int
    ) {
        val layoutWidth = (w * 0.86f).toInt().coerceAtLeast(100)
        val align = when (alignment) {
            StudioTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            StudioTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            StudioTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        if (shadowRadius > 0.5f) {
            paint.setShadowLayer(
                shadowRadius * scale,
                shadowDx * scale,
                shadowDy * scale,
                ColorEngine.parseHex(shadowColorHex).toArgb()
            )
        }

        val fillLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, layoutWidth)
            .setAlignment(align)
            .setLineSpacing(0f, lineSpacingMult.coerceIn(0.8f, 2.5f))
            .build()

        val tx = (w - layoutWidth) / 2f
        val ty = ((h - fillLayout.height) / 2f).coerceAtLeast(24f)

        canvas.save()
        canvas.translate(tx, ty)

        if (textBgEnabled) {
            var maxLineW = 0f
            for (i in 0 until fillLayout.lineCount) {
                maxLineW = max(maxLineW, fillLayout.getLineWidth(i))
            }
            val pad = textBgPaddingPx * scale
            val corner = textBgCornerPx * scale
            val boxW = (maxLineW + pad * 2f).coerceAtMost(layoutWidth.toFloat() + pad)
            val left = when (alignment) {
                StudioTextAlign.LEFT -> -pad
                StudioTextAlign.CENTER -> (layoutWidth - boxW) / 2f
                StudioTextAlign.RIGHT -> layoutWidth - boxW + pad
            }
            val bgRect = RectF(left, -pad * 0.65f, left + boxW, fillLayout.height + pad * 0.65f)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorEngine.parseHex(textBgHex).toArgb()
                alpha = (alphaInt * 0.92f).toInt()
            }
            canvas.drawRoundRect(bgRect, corner, corner, bgPaint)
        }

        if (outlineWidth > 0.5f) {
            val strokePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = outlineWidth * 2f * scale
                strokeJoin = Paint.Join.ROUND
                shader = null
                color = ColorEngine.parseHex(outlineColorHex).toArgb()
                alpha = alphaInt
                clearShadowLayer()
            }
            val strokeLayout = StaticLayout.Builder
                .obtain(text, 0, text.length, strokePaint, layoutWidth)
                .setAlignment(align)
                .setLineSpacing(0f, lineSpacingMult.coerceIn(0.8f, 2.5f))
                .build()
            strokeLayout.draw(canvas)
        }

        if (useGradient) {
            val c1 = ColorEngine.parseHex(gradientStartHex).toArgb()
            val c2 = ColorEngine.parseHex(gradientEndHex).toArgb()
            paint.shader = LinearGradient(
                0f,
                0f,
                layoutWidth.toFloat(),
                fillLayout.height.toFloat().coerceAtLeast(1f),
                c1,
                c2,
                Shader.TileMode.CLAMP
            )
        }

        fillLayout.draw(canvas)
        canvas.restore()
    }

    private fun drawCurvedText(
        canvas: Canvas,
        text: String,
        alignment: StudioTextAlign,
        useGradient: Boolean,
        gradientStartHex: String,
        gradientEndHex: String,
        shadowRadius: Float,
        shadowDx: Float,
        shadowDy: Float,
        shadowColorHex: String,
        outlineWidth: Float,
        outlineColorHex: String,
        curvatureDeg: Float,
        paint: TextPaint,
        w: Int,
        h: Int,
        scale: Float,
        alphaInt: Int
    ) {
        val singleLine = text.replace("\n", " ")
        val sweep = curvatureDeg.coerceIn(-220f, 220f)
        val radius = max(140f * scale, (min(w, h) * 0.42f) * (180f / max(abs(sweep), 35f)))
        val cx = w / 2f
        val cy = if (sweep > 0f) h / 2f + radius * 0.45f else h / 2f - radius * 0.45f
        val startAngle = if (sweep > 0f) -90f - sweep / 2f else 90f - sweep / 2f

        val arcPath = Path().apply {
            val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            addArc(oval, startAngle, sweep)
        }

        paint.textAlign = when (alignment) {
            StudioTextAlign.LEFT -> Paint.Align.LEFT
            StudioTextAlign.CENTER -> Paint.Align.CENTER
            StudioTextAlign.RIGHT -> Paint.Align.RIGHT
        }

        if (shadowRadius > 0.5f) {
            paint.setShadowLayer(
                shadowRadius * scale,
                shadowDx * scale,
                shadowDy * scale,
                ColorEngine.parseHex(shadowColorHex).toArgb()
            )
        }

        if (outlineWidth > 0.5f) {
            val strokePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = outlineWidth * 2f * scale
                strokeJoin = Paint.Join.ROUND
                shader = null
                color = ColorEngine.parseHex(outlineColorHex).toArgb()
                alpha = alphaInt
                clearShadowLayer()
            }
            canvas.drawTextOnPath(singleLine, arcPath, 0f, 0f, strokePaint)
        }

        if (useGradient) {
            val c1 = ColorEngine.parseHex(gradientStartHex).toArgb()
            val c2 = ColorEngine.parseHex(gradientEndHex).toArgb()
            paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        }

        canvas.drawTextOnPath(singleLine, arcPath, 0f, 0f, paint)
    }
}
