package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.StudioFontOption
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class CanvasPreset(
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val badge: String
) {
    IG_POST("Instagram Post", 1080, 1080, "1:1"),
    IG_STORY("Instagram Story", 1080, 1920, "9:16"),
    TIKTOK("TikTok", 1080, 1920, "9:16"),
    YT_THUMB("YouTube Thumbnail", 1280, 720, "16:9"),
    YT_BANNER("YouTube Banner", 2560, 1440, "16:9"),
    WA_STATUS("WhatsApp Status", 1080, 1920, "9:16"),
    CUSTOM("Banner Custom", 1200, 628, "Custom");

    companion object {
        fun fromName(name: String?): CanvasPreset =
            entries.firstOrNull { it.name == name } ?: IG_POST
    }
}

enum class BannerTemplate(val label: String, val subtitle: String) {
    BLANK("Blank Canvas", "Start fresh from scratch"),
    TECH_LAUNCH("Tech Launch", "Obsidian + Electric Blue product drop"),
    FLASH_SALE("Promo Sale", "High-impact discount poster"),
    CREATOR_VLOG("Creator Thumbnail", "Bold YouTube headline card"),
    MINIMAL_QUOTE("Minimal Quote", "Editorial typography story"),
    EVENT_POSTER("Event Poster", "Modern geometric flyer")
}

enum class BannerShapeType(val label: String) {
    RECTANGLE("Rectangle"),
    ROUNDED_RECT("Rounded Card"),
    CIRCLE("Circle"),
    PILL("Pill Badge"),
    DIAMOND("Diamond"),
    LINE("Divider Line");

    companion object {
        fun fromName(name: String?): BannerShapeType =
            entries.firstOrNull { it.name == name } ?: ROUNDED_RECT
    }
}

enum class BannerIconType(val label: String, val symbol: String) {
    STAR("Star", "★"),
    BOLT("Bolt", "⚡"),
    SPARKLE("Sparkle", "✦"),
    CROWN("Crown", "♛"),
    PLAY("Play", "▶"),
    CHECK("Verified", "✓"),
    ARROW("Arrow", "➔"),
    HEART("Heart", "♥"),
    FIRE("Flame", "◆"),
    MUSIC("Music", "♪");

    companion object {
        fun fromName(name: String?): BannerIconType =
            entries.firstOrNull { it.name == name } ?: BOLT
    }
}

enum class StickerType(val label: String, val badgeText: String, val defaultColorHex: String) {
    BADGE_NEW("NEW", "NEW", "#2563EB"),
    BADGE_SALE("SALE 50%", "SALE 50%", "#EF4444"),
    BADGE_PRO("PRO STUDIO", "PRO", "#3B82F6"),
    RIBBON_LIVE("LIVE NOW", "● LIVE", "#10B981"),
    STAMP_VERIFIED("VERIFIED", "✓ VERIFIED", "#0EA5E9"),
    GLOW_ARROW("NEXT →", "NEXT →", "#6366F1"),
    NEON_FRAME("LIMITED", "LIMITED EDITION", "#8B5CF6");

    companion object {
        fun fromName(name: String?): StickerType =
            entries.firstOrNull { it.name == name } ?: BADGE_NEW
    }
}

enum class BannerBgType(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    IMAGE("Image");

    companion object {
        fun fromName(name: String?): BannerBgType =
            entries.firstOrNull { it.name == name } ?: GRADIENT
    }
}

data class BannerSnapResult(
    val x: Float,
    val y: Float,
    val verticalGuides: List<Float> = emptyList(),
    val horizontalGuides: List<Float> = emptyList()
)

sealed interface BannerLayer {
    val id: String
    val name: String
    val x: Float // normalized 0..1 center X
    val y: Float // normalized 0..1 center Y
    val widthFraction: Float // 0.05..1.8
    val heightFraction: Float // 0.05..1.8
    val rotation: Float
    val opacity: Float
    val shadowRadius: Float
    val outlineWidth: Float
    val outlineColorHex: String
    val visible: Boolean
    val locked: Boolean
    val groupId: String?

    fun copyCommon(
        name: String = this.name,
        x: Float = this.x,
        y: Float = this.y,
        widthFraction: Float = this.widthFraction,
        heightFraction: Float = this.heightFraction,
        rotation: Float = this.rotation,
        opacity: Float = this.opacity,
        shadowRadius: Float = this.shadowRadius,
        outlineWidth: Float = this.outlineWidth,
        outlineColorHex: String = this.outlineColorHex,
        visible: Boolean = this.visible,
        locked: Boolean = this.locked,
        groupId: String? = this.groupId
    ): BannerLayer

    fun duplicate(): BannerLayer

    data class TextLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Text Layer",
        override val x: Float = 0.5f,
        override val y: Float = 0.5f,
        override val widthFraction: Float = 0.78f,
        override val heightFraction: Float = 0.22f,
        override val rotation: Float = 0f,
        override val opacity: Float = 1f,
        override val shadowRadius: Float = 8f,
        override val outlineWidth: Float = 0f,
        override val outlineColorHex: String = "#0B0F17",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val groupId: String? = null,
        val text: String = "zChiLucxs Studio",
        val fontId: String = StudioFontOption.SPACE_GROTESK.id,
        val fontSizePx: Float = 74f,
        val colorHex: String = "#FFFFFF",
        val isBold: Boolean = true,
        val isItalic: Boolean = false,
        val alignment: StudioTextAlign = StudioTextAlign.CENTER,
        val gradientEnabled: Boolean = false,
        val gradientEndHex: String = "#3B82F6"
    ) : BannerLayer {
        override fun copyCommon(
            name: String, x: Float, y: Float, widthFraction: Float, heightFraction: Float,
            rotation: Float, opacity: Float, shadowRadius: Float, outlineWidth: Float,
            outlineColorHex: String, visible: Boolean, locked: Boolean, groupId: String?
        ) = copy(
            name = name, x = x, y = y, widthFraction = widthFraction, heightFraction = heightFraction,
            rotation = rotation, opacity = opacity, shadowRadius = shadowRadius, outlineWidth = outlineWidth,
            outlineColorHex = outlineColorHex, visible = visible, locked = locked, groupId = groupId
        )

        override fun duplicate() = copy(
            id = UUID.randomUUID().toString(),
            name = "$name Copy",
            x = (x + 0.05f).coerceAtMost(0.92f),
            y = (y + 0.05f).coerceAtMost(0.92f),
            groupId = null
        )
    }

    data class ShapeLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Shape",
        override val x: Float = 0.5f,
        override val y: Float = 0.5f,
        override val widthFraction: Float = 0.45f,
        override val heightFraction: Float = 0.2f,
        override val rotation: Float = 0f,
        override val opacity: Float = 1f,
        override val shadowRadius: Float = 10f,
        override val outlineWidth: Float = 0f,
        override val outlineColorHex: String = "#FFFFFF",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val groupId: String? = null,
        val shapeType: BannerShapeType = BannerShapeType.ROUNDED_RECT,
        val fillColorHex: String = "#2563EB",
        val cornerRadiusPx: Float = 28f,
        val gradientEnabled: Boolean = false,
        val gradientEndHex: String = "#0EA5E9"
    ) : BannerLayer {
        override fun copyCommon(
            name: String, x: Float, y: Float, widthFraction: Float, heightFraction: Float,
            rotation: Float, opacity: Float, shadowRadius: Float, outlineWidth: Float,
            outlineColorHex: String, visible: Boolean, locked: Boolean, groupId: String?
        ) = copy(
            name = name, x = x, y = y, widthFraction = widthFraction, heightFraction = heightFraction,
            rotation = rotation, opacity = opacity, shadowRadius = shadowRadius, outlineWidth = outlineWidth,
            outlineColorHex = outlineColorHex, visible = visible, locked = locked, groupId = groupId
        )

        override fun duplicate() = copy(
            id = UUID.randomUUID().toString(),
            name = "$name Copy",
            x = (x + 0.05f).coerceAtMost(0.92f),
            y = (y + 0.05f).coerceAtMost(0.92f),
            groupId = null
        )
    }

    data class IconLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Icon",
        override val x: Float = 0.5f,
        override val y: Float = 0.25f,
        override val widthFraction: Float = 0.18f,
        override val heightFraction: Float = 0.18f,
        override val rotation: Float = 0f,
        override val opacity: Float = 1f,
        override val shadowRadius: Float = 6f,
        override val outlineWidth: Float = 0f,
        override val outlineColorHex: String = "#0B0F17",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val groupId: String? = null,
        val iconType: BannerIconType = BannerIconType.BOLT,
        val colorHex: String = "#3B82F6"
    ) : BannerLayer {
        override fun copyCommon(
            name: String, x: Float, y: Float, widthFraction: Float, heightFraction: Float,
            rotation: Float, opacity: Float, shadowRadius: Float, outlineWidth: Float,
            outlineColorHex: String, visible: Boolean, locked: Boolean, groupId: String?
        ) = copy(
            name = name, x = x, y = y, widthFraction = widthFraction, heightFraction = heightFraction,
            rotation = rotation, opacity = opacity, shadowRadius = shadowRadius, outlineWidth = outlineWidth,
            outlineColorHex = outlineColorHex, visible = visible, locked = locked, groupId = groupId
        )

        override fun duplicate() = copy(
            id = UUID.randomUUID().toString(),
            name = "$name Copy",
            x = (x + 0.05f).coerceAtMost(0.92f),
            y = (y + 0.05f).coerceAtMost(0.92f),
            groupId = null
        )
    }

    data class ImageLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Image / Logo",
        override val x: Float = 0.5f,
        override val y: Float = 0.5f,
        override val widthFraction: Float = 0.42f,
        override val heightFraction: Float = 0.42f,
        override val rotation: Float = 0f,
        override val opacity: Float = 1f,
        override val shadowRadius: Float = 12f,
        override val outlineWidth: Float = 0f,
        override val outlineColorHex: String = "#FFFFFF",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val groupId: String? = null,
        val imageKey: String = "sample",
        val cornerRadiusPx: Float = 24f,
        val overlayHex: String = "#2563EB",
        val overlayAlpha: Float = 0f
    ) : BannerLayer {
        override fun copyCommon(
            name: String, x: Float, y: Float, widthFraction: Float, heightFraction: Float,
            rotation: Float, opacity: Float, shadowRadius: Float, outlineWidth: Float,
            outlineColorHex: String, visible: Boolean, locked: Boolean, groupId: String?
        ) = copy(
            name = name, x = x, y = y, widthFraction = widthFraction, heightFraction = heightFraction,
            rotation = rotation, opacity = opacity, shadowRadius = shadowRadius, outlineWidth = outlineWidth,
            outlineColorHex = outlineColorHex, visible = visible, locked = locked, groupId = groupId
        )

        override fun duplicate() = copy(
            id = UUID.randomUUID().toString(),
            name = "$name Copy",
            x = (x + 0.05f).coerceAtMost(0.92f),
            y = (y + 0.05f).coerceAtMost(0.92f),
            groupId = null
        )
    }

    data class StickerLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Sticker Badge",
        override val x: Float = 0.5f,
        override val y: Float = 0.22f,
        override val widthFraction: Float = 0.34f,
        override val heightFraction: Float = 0.11f,
        override val rotation: Float = -6f,
        override val opacity: Float = 1f,
        override val shadowRadius: Float = 10f,
        override val outlineWidth: Float = 2f,
        override val outlineColorHex: String = "#FFFFFF",
        override val visible: Boolean = true,
        override val locked: Boolean = false,
        override val groupId: String? = null,
        val stickerType: StickerType = StickerType.BADGE_NEW,
        val customLabel: String = "NEW",
        val colorHex: String = "#2563EB",
        val textColorHex: String = "#FFFFFF"
    ) : BannerLayer {
        override fun copyCommon(
            name: String, x: Float, y: Float, widthFraction: Float, heightFraction: Float,
            rotation: Float, opacity: Float, shadowRadius: Float, outlineWidth: Float,
            outlineColorHex: String, visible: Boolean, locked: Boolean, groupId: String?
        ) = copy(
            name = name, x = x, y = y, widthFraction = widthFraction, heightFraction = heightFraction,
            rotation = rotation, opacity = opacity, shadowRadius = shadowRadius, outlineWidth = outlineWidth,
            outlineColorHex = outlineColorHex, visible = visible, locked = locked, groupId = groupId
        )

        override fun duplicate() = copy(
            id = UUID.randomUUID().toString(),
            name = "$name Copy",
            x = (x + 0.05f).coerceAtMost(0.92f),
            y = (y + 0.05f).coerceAtMost(0.92f),
            groupId = null
        )
    }
}

data class BannerProjectState(
    val preset: CanvasPreset = CanvasPreset.IG_POST,
    val customWidth: Int = 1200,
    val customHeight: Int = 628,
    val bgType: BannerBgType = BannerBgType.GRADIENT,
    val bgGradientType: BgGradientType = BgGradientType.LINEAR,
    val bgColorHex: String = "#0B0F17",
    val bgGradientEndHex: String = "#1D4ED8",
    val bgGradientAngle: Float = 135f,
    val showGrid: Boolean = true,
    val snapToGuides: Boolean = true,
    val layers: List<BannerLayer> = BannerTemplates.create(BannerTemplate.TECH_LAUNCH).layers
) {
    val activeWidth: Int
        get() = if (preset == CanvasPreset.CUSTOM) customWidth.coerceIn(256, 4096) else preset.widthPx

    val activeHeight: Int
        get() = if (preset == CanvasPreset.CUSTOM) customHeight.coerceIn(256, 4096) else preset.heightPx

    fun toJson(): String {
        val root = JSONObject()
        root.put("preset", preset.name)
        root.put("customWidth", customWidth)
        root.put("customHeight", customHeight)
        root.put("bgType", bgType.name)
        root.put("bgGradientType", bgGradientType.name)
        root.put("bgColorHex", bgColorHex)
        root.put("bgGradientEndHex", bgGradientEndHex)
        root.put("bgGradientAngle", bgGradientAngle.toDouble())
        root.put("showGrid", showGrid)
        root.put("snapToGuides", snapToGuides)
        val arr = JSONArray()
        layers.forEach { layer ->
            val o = JSONObject()
            o.put("id", layer.id)
            o.put("name", layer.name)
            o.put("x", layer.x.toDouble())
            o.put("y", layer.y.toDouble())
            o.put("widthFraction", layer.widthFraction.toDouble())
            o.put("heightFraction", layer.heightFraction.toDouble())
            o.put("rotation", layer.rotation.toDouble())
            o.put("opacity", layer.opacity.toDouble())
            o.put("shadowRadius", layer.shadowRadius.toDouble())
            o.put("outlineWidth", layer.outlineWidth.toDouble())
            o.put("outlineColorHex", layer.outlineColorHex)
            o.put("visible", layer.visible)
            o.put("locked", layer.locked)
            if (!layer.groupId.isNullOrBlank()) o.put("groupId", layer.groupId)
            when (layer) {
                is BannerLayer.TextLayer -> {
                    o.put("kind", "TEXT")
                    o.put("text", layer.text)
                    o.put("fontId", layer.fontId)
                    o.put("fontSizePx", layer.fontSizePx.toDouble())
                    o.put("colorHex", layer.colorHex)
                    o.put("isBold", layer.isBold)
                    o.put("isItalic", layer.isItalic)
                    o.put("alignment", layer.alignment.name)
                    o.put("gradientEnabled", layer.gradientEnabled)
                    o.put("gradientEndHex", layer.gradientEndHex)
                }
                is BannerLayer.ShapeLayer -> {
                    o.put("kind", "SHAPE")
                    o.put("shapeType", layer.shapeType.name)
                    o.put("fillColorHex", layer.fillColorHex)
                    o.put("cornerRadiusPx", layer.cornerRadiusPx.toDouble())
                    o.put("gradientEnabled", layer.gradientEnabled)
                    o.put("gradientEndHex", layer.gradientEndHex)
                }
                is BannerLayer.IconLayer -> {
                    o.put("kind", "ICON")
                    o.put("iconType", layer.iconType.name)
                    o.put("colorHex", layer.colorHex)
                }
                is BannerLayer.ImageLayer -> {
                    o.put("kind", "IMAGE")
                    o.put("imageKey", layer.imageKey)
                    o.put("cornerRadiusPx", layer.cornerRadiusPx.toDouble())
                    o.put("overlayHex", layer.overlayHex)
                    o.put("overlayAlpha", layer.overlayAlpha.toDouble())
                }
                is BannerLayer.StickerLayer -> {
                    o.put("kind", "STICKER")
                    o.put("stickerType", layer.stickerType.name)
                    o.put("customLabel", layer.customLabel)
                    o.put("colorHex", layer.colorHex)
                    o.put("textColorHex", layer.textColorHex)
                }
            }
            arr.put(o)
        }
        root.put("layers", arr)
        return root.toString()
    }

    fun toConfigMap(): Map<String, Any> {
        val layerMaps = layers.map { layer ->
            val base = mutableMapOf<String, Any>(
                "id" to layer.id,
                "name" to layer.name,
                "x" to layer.x.toDouble(),
                "y" to layer.y.toDouble(),
                "widthFraction" to layer.widthFraction.toDouble(),
                "heightFraction" to layer.heightFraction.toDouble(),
                "rotation" to layer.rotation.toDouble(),
                "opacity" to layer.opacity.toDouble(),
                "shadowRadius" to layer.shadowRadius.toDouble(),
                "outlineWidth" to layer.outlineWidth.toDouble(),
                "outlineColorHex" to layer.outlineColorHex,
                "visible" to layer.visible,
                "locked" to layer.locked
            )
            layer.groupId?.let { base["groupId"] = it }
            when (layer) {
                is BannerLayer.TextLayer -> {
                    base["kind"] = "TEXT"
                    base["text"] = layer.text
                    base["fontId"] = layer.fontId
                    base["fontSizePx"] = layer.fontSizePx.toDouble()
                    base["colorHex"] = layer.colorHex
                    base["isBold"] = layer.isBold
                    base["isItalic"] = layer.isItalic
                    base["alignment"] = layer.alignment.name
                    base["gradientEnabled"] = layer.gradientEnabled
                    base["gradientEndHex"] = layer.gradientEndHex
                }
                is BannerLayer.ShapeLayer -> {
                    base["kind"] = "SHAPE"
                    base["shapeType"] = layer.shapeType.name
                    base["fillColorHex"] = layer.fillColorHex
                    base["cornerRadiusPx"] = layer.cornerRadiusPx.toDouble()
                    base["gradientEnabled"] = layer.gradientEnabled
                    base["gradientEndHex"] = layer.gradientEndHex
                }
                is BannerLayer.IconLayer -> {
                    base["kind"] = "ICON"
                    base["iconType"] = layer.iconType.name
                    base["colorHex"] = layer.colorHex
                }
                is BannerLayer.ImageLayer -> {
                    base["kind"] = "IMAGE"
                    base["imageKey"] = layer.imageKey
                    base["cornerRadiusPx"] = layer.cornerRadiusPx.toDouble()
                    base["overlayHex"] = layer.overlayHex
                    base["overlayAlpha"] = layer.overlayAlpha.toDouble()
                }
                is BannerLayer.StickerLayer -> {
                    base["kind"] = "STICKER"
                    base["stickerType"] = layer.stickerType.name
                    base["customLabel"] = layer.customLabel
                    base["colorHex"] = layer.colorHex
                    base["textColorHex"] = layer.textColorHex
                }
            }
            base
        }
        return mapOf(
            "preset" to preset.name,
            "customWidth" to customWidth,
            "customHeight" to customHeight,
            "bgType" to bgType.name,
            "bgGradientType" to bgGradientType.name,
            "bgColorHex" to bgColorHex,
            "bgGradientEndHex" to bgGradientEndHex,
            "bgGradientAngle" to bgGradientAngle.toDouble(),
            "showGrid" to showGrid,
            "snapToGuides" to snapToGuides,
            "layers" to layerMaps
        )
    }

    companion object {
        fun fromJson(json: String): BannerProjectState {
            if (json.isBlank()) return BannerProjectState()
            return try {
                val root = JSONObject(json)
                val arr = root.optJSONArray("layers") ?: JSONArray()
                val layers = mutableListOf<BannerLayer>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val map = mutableMapOf<String, Any?>()
                    o.keys().forEach { k -> map[k] = o.get(k) }
                    layerFromMap(map)?.let { layers.add(it) }
                }
                BannerProjectState(
                    preset = CanvasPreset.fromName(root.optString("preset")),
                    customWidth = root.optInt("customWidth", 1200).coerceIn(256, 4096),
                    customHeight = root.optInt("customHeight", 628).coerceIn(256, 4096),
                    bgType = BannerBgType.fromName(root.optString("bgType")),
                    bgGradientType = BgGradientType.entries.firstOrNull { it.name == root.optString("bgGradientType") } ?: BgGradientType.LINEAR,
                    bgColorHex = root.optString("bgColorHex", "#0B0F17"),
                    bgGradientEndHex = root.optString("bgGradientEndHex", "#1D4ED8"),
                    bgGradientAngle = root.optDouble("bgGradientAngle", 135.0).toFloat(),
                    showGrid = root.optBoolean("showGrid", true),
                    snapToGuides = root.optBoolean("snapToGuides", true),
                    layers = layers
                )
            } catch (_: Exception) {
                BannerProjectState()
            }
        }

        @Suppress("UNCHECKED_CAST")
        fun fromConfigMap(map: Map<String, Any?>): BannerProjectState {
            if (map.isEmpty()) return BannerProjectState()
            val rawLayers = (map["layers"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
            val parsedLayers = rawLayers.mapNotNull { layerFromMap(it) }
            return BannerProjectState(
                preset = CanvasPreset.fromName(map["preset"] as? String),
                customWidth = ((map["customWidth"] as? Number)?.toInt() ?: 1200).coerceIn(256, 4096),
                customHeight = ((map["customHeight"] as? Number)?.toInt() ?: 628).coerceIn(256, 4096),
                bgType = BannerBgType.fromName(map["bgType"] as? String),
                bgGradientType = BgGradientType.entries.firstOrNull { it.name == map["bgGradientType"] as? String } ?: BgGradientType.LINEAR,
                bgColorHex = (map["bgColorHex"] as? String) ?: "#0B0F17",
                bgGradientEndHex = (map["bgGradientEndHex"] as? String) ?: "#1D4ED8",
                bgGradientAngle = (map["bgGradientAngle"] as? Number)?.toFloat() ?: 135f,
                showGrid = (map["showGrid"] as? Boolean) ?: true,
                snapToGuides = (map["snapToGuides"] as? Boolean) ?: true,
                layers = parsedLayers
            )
        }

        private fun layerFromMap(m: Map<String, Any?>): BannerLayer? {
            fun f(k: String, d: Float) = (m[k] as? Number)?.toFloat() ?: d
            fun s(k: String, d: String) = (m[k] as? String) ?: d
            fun b(k: String, d: Boolean) = (m[k] as? Boolean) ?: d

            val id = s("id", UUID.randomUUID().toString())
            val name = s("name", "Layer")
            val x = f("x", 0.5f).coerceIn(0.02f, 0.98f)
            val y = f("y", 0.5f).coerceIn(0.02f, 0.98f)
            val wf = f("widthFraction", 0.4f).coerceIn(0.04f, 1.8f)
            val hf = f("heightFraction", 0.2f).coerceIn(0.02f, 1.8f)
            val rot = f("rotation", 0f)
            val op = f("opacity", 1f).coerceIn(0f, 1f)
            val sr = f("shadowRadius", 0f).coerceAtLeast(0f)
            val ow = f("outlineWidth", 0f).coerceAtLeast(0f)
            val oc = s("outlineColorHex", "#0B0F17")
            val vis = b("visible", true)
            val lock = b("locked", false)
            val gid = (m["groupId"] as? String)?.takeIf { it.isNotBlank() }

            return when (s("kind", "TEXT")) {
                "TEXT" -> BannerLayer.TextLayer(
                    id = id, name = name, x = x, y = y, widthFraction = wf, heightFraction = hf,
                    rotation = rot, opacity = op, shadowRadius = sr, outlineWidth = ow,
                    outlineColorHex = oc, visible = vis, locked = lock, groupId = gid,
                    text = s("text", "Text"),
                    fontId = s("fontId", StudioFontOption.SPACE_GROTESK.id),
                    fontSizePx = f("fontSizePx", 64f).coerceIn(10f, 320f),
                    colorHex = s("colorHex", "#FFFFFF"),
                    isBold = b("isBold", true),
                    isItalic = b("isItalic", false),
                    alignment = StudioTextAlign.entries.firstOrNull { it.name == s("alignment", "CENTER") } ?: StudioTextAlign.CENTER,
                    gradientEnabled = b("gradientEnabled", false),
                    gradientEndHex = s("gradientEndHex", "#3B82F6")
                )
                "SHAPE" -> BannerLayer.ShapeLayer(
                    id = id, name = name, x = x, y = y, widthFraction = wf, heightFraction = hf,
                    rotation = rot, opacity = op, shadowRadius = sr, outlineWidth = ow,
                    outlineColorHex = oc, visible = vis, locked = lock, groupId = gid,
                    shapeType = BannerShapeType.fromName(s("shapeType", "ROUNDED_RECT")),
                    fillColorHex = s("fillColorHex", "#2563EB"),
                    cornerRadiusPx = f("cornerRadiusPx", 24f).coerceAtLeast(0f),
                    gradientEnabled = b("gradientEnabled", false),
                    gradientEndHex = s("gradientEndHex", "#0EA5E9")
                )
                "ICON" -> BannerLayer.IconLayer(
                    id = id, name = name, x = x, y = y, widthFraction = wf, heightFraction = hf,
                    rotation = rot, opacity = op, shadowRadius = sr, outlineWidth = ow,
                    outlineColorHex = oc, visible = vis, locked = lock, groupId = gid,
                    iconType = BannerIconType.fromName(s("iconType", "BOLT")),
                    colorHex = s("colorHex", "#3B82F6")
                )
                "IMAGE" -> BannerLayer.ImageLayer(
                    id = id, name = name, x = x, y = y, widthFraction = wf, heightFraction = hf,
                    rotation = rot, opacity = op, shadowRadius = sr, outlineWidth = ow,
                    outlineColorHex = oc, visible = vis, locked = lock, groupId = gid,
                    imageKey = s("imageKey", "sample"),
                    cornerRadiusPx = f("cornerRadiusPx", 24f).coerceAtLeast(0f),
                    overlayHex = s("overlayHex", "#2563EB"),
                    overlayAlpha = f("overlayAlpha", 0f).coerceIn(0f, 0.9f)
                )
                "STICKER" -> BannerLayer.StickerLayer(
                    id = id, name = name, x = x, y = y, widthFraction = wf, heightFraction = hf,
                    rotation = rot, opacity = op, shadowRadius = sr, outlineWidth = ow,
                    outlineColorHex = oc, visible = vis, locked = lock, groupId = gid,
                    stickerType = StickerType.fromName(s("stickerType", "BADGE_NEW")),
                    customLabel = s("customLabel", "NEW"),
                    colorHex = s("colorHex", "#2563EB"),
                    textColorHex = s("textColorHex", "#FFFFFF")
                )
                else -> null
            }
        }
    }
}

object BannerTemplates {
    fun create(template: BannerTemplate): BannerProjectState = when (template) {
        BannerTemplate.BLANK -> BannerProjectState(
            preset = CanvasPreset.IG_POST,
            bgType = BannerBgType.SOLID,
            bgColorHex = "#0B0F17",
            layers = emptyList()
        )
        BannerTemplate.TECH_LAUNCH -> BannerProjectState(
            preset = CanvasPreset.IG_POST,
            bgType = BannerBgType.GRADIENT,
            bgColorHex = "#070A10",
            bgGradientEndHex = "#1E3A8A",
            bgGradientAngle = 135f,
            layers = listOf(
                BannerLayer.ShapeLayer(
                    name = "Accent Glow Card",
                    x = 0.5f, y = 0.5f, widthFraction = 0.84f, heightFraction = 0.84f,
                    shapeType = BannerShapeType.ROUNDED_RECT, fillColorHex = "#111827",
                    outlineWidth = 3f, outlineColorHex = "#2563EB", cornerRadiusPx = 42f, opacity = 0.85f
                ),
                BannerLayer.ShapeLayer(
                    name = "Badge Pill",
                    x = 0.5f, y = 0.23f, widthFraction = 0.36f, heightFraction = 0.08f,
                    shapeType = BannerShapeType.PILL, fillColorHex = "#2563EB", shadowRadius = 12f
                ),
                BannerLayer.TextLayer(
                    name = "Badge Label",
                    x = 0.5f, y = 0.235f, widthFraction = 0.34f, heightFraction = 0.07f,
                    text = "NEW RELEASE", fontId = StudioFontOption.JETBRAINS_MONO.id,
                    fontSizePx = 30f, colorHex = "#FFFFFF", isBold = true, shadowRadius = 0f
                ),
                BannerLayer.TextLayer(
                    name = "Hero Headline",
                    x = 0.5f, y = 0.48f, widthFraction = 0.76f, heightFraction = 0.25f,
                    text = "zChiLucxs\nSTUDIO PRO", fontId = StudioFontOption.SPACE_GROTESK.id,
                    fontSizePx = 88f, colorHex = "#FFFFFF", isBold = true
                ),
                BannerLayer.TextLayer(
                    name = "Subheadline",
                    x = 0.5f, y = 0.72f, widthFraction = 0.7f, heightFraction = 0.12f,
                    text = "Design Smarter • Export Crisp", fontId = StudioFontOption.PLUS_JAKARTA.id,
                    fontSizePx = 36f, colorHex = "#94A3B8", isBold = false
                ),
                BannerLayer.IconLayer(
                    name = "Bolt Accent",
                    x = 0.5f, y = 0.83f, widthFraction = 0.12f, heightFraction = 0.12f,
                    iconType = BannerIconType.BOLT, colorHex = "#3B82F6"
                )
            )
        )
        BannerTemplate.FLASH_SALE -> BannerProjectState(
            preset = CanvasPreset.IG_POST,
            bgType = BannerBgType.GRADIENT,
            bgColorHex = "#0B0F17",
            bgGradientEndHex = "#2563EB",
            bgGradientAngle = 45f,
            layers = listOf(
                BannerLayer.ShapeLayer(
                    name = "Hero Circle",
                    x = 0.5f, y = 0.48f, widthFraction = 0.74f, heightFraction = 0.74f,
                    shapeType = BannerShapeType.CIRCLE, fillColorHex = "#FFFFFF", shadowRadius = 24f
                ),
                BannerLayer.TextLayer(
                    name = "Discount Text",
                    x = 0.5f, y = 0.42f, widthFraction = 0.65f, heightFraction = 0.2f,
                    text = "50% OFF", fontId = StudioFontOption.BEBAS_NEUE.id,
                    fontSizePx = 128f, colorHex = "#0B0F17", isBold = true, shadowRadius = 0f
                ),
                BannerLayer.TextLayer(
                    name = "Promo Sub",
                    x = 0.5f, y = 0.60f, widthFraction = 0.6f, heightFraction = 0.1f,
                    text = "LIMITED STUDIO DROP", fontId = StudioFontOption.MONTSERRAT.id,
                    fontSizePx = 34f, colorHex = "#2563EB", isBold = true, shadowRadius = 0f
                ),
                BannerLayer.IconLayer(
                    name = "Star Left",
                    x = 0.16f, y = 0.18f, widthFraction = 0.1f, heightFraction = 0.1f,
                    iconType = BannerIconType.SPARKLE, colorHex = "#FFFFFF"
                )
            )
        )
        BannerTemplate.CREATOR_VLOG -> BannerProjectState(
            preset = CanvasPreset.YT_THUMB,
            bgType = BannerBgType.GRADIENT,
            bgColorHex = "#090D16",
            bgGradientEndHex = "#0EA5E9",
            bgGradientAngle = 15f,
            layers = listOf(
                BannerLayer.ShapeLayer(
                    name = "Title Backing",
                    x = 0.34f, y = 0.5f, widthFraction = 0.58f, heightFraction = 0.76f,
                    shapeType = BannerShapeType.ROUNDED_RECT, fillColorHex = "#0B0F17",
                    outlineWidth = 4f, outlineColorHex = "#3B82F6", cornerRadiusPx = 32f
                ),
                BannerLayer.TextLayer(
                    name = "Video Title",
                    x = 0.34f, y = 0.44f, widthFraction = 0.5f, heightFraction = 0.4f,
                    text = "HOW TO EDIT\nLIKE A PRO", fontId = StudioFontOption.BEBAS_NEUE.id,
                    fontSizePx = 104f, colorHex = "#FFFFFF", isBold = true
                ),
                BannerLayer.ShapeLayer(
                    name = "Episode Pill",
                    x = 0.24f, y = 0.76f, widthFraction = 0.26f, heightFraction = 0.13f,
                    shapeType = BannerShapeType.PILL, fillColorHex = "#2563EB"
                ),
                BannerLayer.TextLayer(
                    name = "Episode Label",
                    x = 0.24f, y = 0.76f, widthFraction = 0.24f, heightFraction = 0.1f,
                    text = "WATCH NOW", fontId = StudioFontOption.SPACE_GROTESK.id,
                    fontSizePx = 30f, colorHex = "#FFFFFF", isBold = true, shadowRadius = 0f
                ),
                BannerLayer.IconLayer(
                    name = "Play Icon",
                    x = 0.8f, y = 0.5f, widthFraction = 0.24f, heightFraction = 0.24f,
                    iconType = BannerIconType.PLAY, colorHex = "#FFFFFF"
                )
            )
        )
        BannerTemplate.MINIMAL_QUOTE -> BannerProjectState(
            preset = CanvasPreset.IG_STORY,
            bgType = BannerBgType.SOLID,
            bgColorHex = "#F8FAFC",
            layers = listOf(
                BannerLayer.ShapeLayer(
                    name = "Top Rule",
                    x = 0.5f, y = 0.32f, widthFraction = 0.28f, heightFraction = 0.02f,
                    shapeType = BannerShapeType.LINE, fillColorHex = "#2563EB", shadowRadius = 0f
                ),
                BannerLayer.TextLayer(
                    name = "Quote Body",
                    x = 0.5f, y = 0.5f, widthFraction = 0.82f, heightFraction = 0.3f,
                    text = "Simplicity is the\nultimate sophistication.", fontId = StudioFontOption.PLAYFAIR.id,
                    fontSizePx = 76f, colorHex = "#0B0F17", isBold = false, isItalic = true, shadowRadius = 0f
                ),
                BannerLayer.TextLayer(
                    name = "Author Tag",
                    x = 0.5f, y = 0.68f, widthFraction = 0.5f, heightFraction = 0.08f,
                    text = "— STUDIO JOURNAL", fontId = StudioFontOption.JETBRAINS_MONO.id,
                    fontSizePx = 28f, colorHex = "#2563EB", isBold = true, shadowRadius = 0f
                )
            )
        )
        BannerTemplate.EVENT_POSTER -> BannerProjectState(
            preset = CanvasPreset.IG_STORY,
            bgType = BannerBgType.GRADIENT,
            bgColorHex = "#0B0F17",
            bgGradientEndHex = "#1E293B",
            bgGradientAngle = 180f,
            layers = listOf(
                BannerLayer.ShapeLayer(
                    name = "Blue Frame",
                    x = 0.5f, y = 0.5f, widthFraction = 0.88f, heightFraction = 0.9f,
                    shapeType = BannerShapeType.RECTANGLE, fillColorHex = "#00000000",
                    outlineWidth = 5f, outlineColorHex = "#3B82F6", shadowRadius = 0f
                ),
                BannerLayer.TextLayer(
                    name = "Event Name",
                    x = 0.5f, y = 0.36f, widthFraction = 0.78f, heightFraction = 0.22f,
                    text = "CREATIVE\nSUMMIT 2026", fontId = StudioFontOption.MONTSERRAT.id,
                    fontSizePx = 84f, colorHex = "#FFFFFF", isBold = true
                ),
                BannerLayer.ShapeLayer(
                    name = "Date Box",
                    x = 0.5f, y = 0.62f, widthFraction = 0.62f, heightFraction = 0.1f,
                    shapeType = BannerShapeType.ROUNDED_RECT, fillColorHex = "#2563EB", cornerRadiusPx = 20f
                ),
                BannerLayer.TextLayer(
                    name = "Date Text",
                    x = 0.5f, y = 0.62f, widthFraction = 0.58f, heightFraction = 0.08f,
                    text = "DEC 12 • LIVE STUDIO", fontId = StudioFontOption.JETBRAINS_MONO.id,
                    fontSizePx = 32f, colorHex = "#FFFFFF", isBold = true, shadowRadius = 0f
                ),
                BannerLayer.IconLayer(
                    name = "Crown Badge",
                    x = 0.5f, y = 0.18f, widthFraction = 0.14f, heightFraction = 0.14f,
                    iconType = BannerIconType.CROWN, colorHex = "#60A5FA"
                )
            )
        )
    }
}

object BannerRenderer {

    fun computeSnapPosition(
        rawX: Float,
        rawY: Float,
        activeLayerId: String,
        allLayers: List<BannerLayer>,
        snapEnabled: Boolean,
        threshold: Float = 0.018f
    ): BannerSnapResult {
        val clampedX = rawX.coerceIn(0.02f, 0.98f)
        val clampedY = rawY.coerceIn(0.02f, 0.98f)
        if (!snapEnabled) return BannerSnapResult(clampedX, clampedY)

        val candidatesX = mutableListOf(0.5f, 0.25f, 0.75f, 0.333f, 0.667f)
        val candidatesY = mutableListOf(0.5f, 0.25f, 0.75f, 0.333f, 0.667f)
        allLayers.forEach { other ->
            if (other.id != activeLayerId && other.visible) {
                candidatesX.add(other.x)
                candidatesY.add(other.y)
            }
        }

        var finalX = clampedX
        var bestDx = threshold
        val vGuides = mutableListOf<Float>()
        for (cx in candidatesX) {
            val d = abs(clampedX - cx)
            if (d <= bestDx) {
                bestDx = d
                finalX = cx
            }
        }
        if (abs(finalX - clampedX) <= threshold && candidatesX.any { abs(finalX - it) < 0.001f }) {
            vGuides.add(finalX)
        }

        var finalY = clampedY
        var bestDy = threshold
        val hGuides = mutableListOf<Float>()
        for (cy in candidatesY) {
            val d = abs(clampedY - cy)
            if (d <= bestDy) {
                bestDy = d
                finalY = cy
            }
        }
        if (abs(finalY - clampedY) <= threshold && candidatesY.any { abs(finalY - it) < 0.001f }) {
            hGuides.add(finalY)
        }

        return BannerSnapResult(
            x = finalX.coerceIn(0.02f, 0.98f),
            y = finalY.coerceIn(0.02f, 0.98f),
            verticalGuides = vGuides.distinct(),
            horizontalGuides = hGuides.distinct()
        )
    }

    fun render(
        context: Context,
        state: BannerProjectState,
        targetWidth: Int = state.activeWidth,
        targetHeight: Int = state.activeHeight,
        bgBitmap: Bitmap? = null,
        layerBitmaps: Map<String, Bitmap> = emptyMap(),
        showEditorGrid: Boolean = false,
        selectedLayerId: String? = null,
        activeSnapGuides: BannerSnapResult? = null
    ): Bitmap {
        val w = targetWidth.coerceIn(128, 3072)
        val h = targetHeight.coerceIn(128, 3072)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = (min(w, h) / 1080f).coerceAtLeast(0.15f)

        // 1. Background
        when (state.bgType) {
            BannerBgType.SOLID -> {
                canvas.drawColor(ColorEngine.parseHex(state.bgColorHex).toArgb())
            }
            BannerBgType.GRADIENT -> {
                val c1 = ColorEngine.parseHex(state.bgColorHex).toArgb()
                val c2 = ColorEngine.parseHex(state.bgGradientEndHex).toArgb()
                val shader = when (state.bgGradientType) {
                    BgGradientType.LINEAR -> {
                        val rad = state.bgGradientAngle * PI / 180.0
                        val dx = (cos(rad) * w / 2f).toFloat()
                        val dy = (sin(rad) * h / 2f).toFloat()
                        LinearGradient(w / 2f - dx, h / 2f - dy, w / 2f + dx, h / 2f + dy, c1, c2, Shader.TileMode.CLAMP)
                    }
                    BgGradientType.RADIAL -> {
                        RadialGradient(w / 2f, h / 2f, max(w, h) * 0.65f, c2, c1, Shader.TileMode.CLAMP)
                    }
                    BgGradientType.SWEEP -> {
                        SweepGradient(w / 2f, h / 2f, intArrayOf(c1, c2, c1), null)
                    }
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            BannerBgType.IMAGE -> {
                if (bgBitmap != null && !bgBitmap.isRecycled) {
                    val srcRect = Rect(0, 0, bgBitmap.width, bgBitmap.height)
                    val dstRect = Rect(0, 0, w, h)
                    canvas.drawBitmap(bgBitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
                } else {
                    canvas.drawColor(ColorEngine.parseHex(state.bgColorHex).toArgb())
                }
            }
        }

        // 2. Editor Grid & Center Guides
        if (showEditorGrid) {
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(38, 255, 255, 255)
                strokeWidth = 1.5f
            }
            val cols = 6
            val rows = 6
            for (i in 1 until cols) {
                val gx = w * i / cols.toFloat()
                canvas.drawLine(gx, 0f, gx, h.toFloat(), gridPaint)
            }
            for (j in 1 until rows) {
                val gy = h * j / rows.toFloat()
                canvas.drawLine(0f, gy, w.toFloat(), gy, gridPaint)
            }
            val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(90, 59, 130, 246)
                strokeWidth = 2f
            }
            canvas.drawLine(w / 2f, 0f, w / 2f, h.toFloat(), centerPaint)
            canvas.drawLine(0f, h / 2f, w.toFloat(), h / 2f, centerPaint)
        }

        // 3. Layers in Z-order
        val selectedGroupId = state.layers.firstOrNull { it.id == selectedLayerId }?.groupId
        state.layers.filter { it.visible }.forEach { layer ->
            val cx = layer.x.coerceIn(0f, 1f) * w
            val cy = layer.y.coerceIn(0f, 1f) * h
            val lw = (layer.widthFraction.coerceIn(0.03f, 2f) * w).coerceAtLeast(24f)
            val lh = (layer.heightFraction.coerceIn(0.02f, 2f) * h).coerceAtLeast(20f)
            val alphaInt = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(layer.rotation)

            when (layer) {
                is BannerLayer.ShapeLayer -> drawShapeLayer(canvas, layer, lw, lh, scale, alphaInt)
                is BannerLayer.TextLayer -> drawTextLayer(context, canvas, layer, lw, lh, scale, alphaInt)
                is BannerLayer.IconLayer -> drawIconLayer(canvas, layer, lw, lh, scale, alphaInt)
                is BannerLayer.ImageLayer -> drawImageLayer(
                    canvas, layer, layerBitmaps[layer.imageKey], lw, lh, scale, alphaInt
                )
                is BannerLayer.StickerLayer -> drawStickerLayer(context, canvas, layer, lw, lh, scale, alphaInt)
            }

            if (showEditorGrid && (layer.id == selectedLayerId || (selectedGroupId != null && layer.groupId == selectedGroupId))) {
                val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = if (layer.id == selectedLayerId) {
                        android.graphics.Color.parseColor("#3B82F6")
                    } else {
                        android.graphics.Color.parseColor("#60A5FA")
                    }
                    strokeWidth = 3f * scale.coerceAtLeast(0.5f)
                    if (layer.id != selectedLayerId) {
                        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                    }
                }
                canvas.drawRect(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f, selPaint)
                if (layer.id == selectedLayerId) {
                    val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = android.graphics.Color.parseColor("#3B82F6")
                    }
                    val hr = 7f * scale.coerceAtLeast(0.6f)
                    canvas.drawCircle(-lw / 2f, -lh / 2f, hr, handlePaint)
                    canvas.drawCircle(lw / 2f, -lh / 2f, hr, handlePaint)
                    canvas.drawCircle(-lw / 2f, lh / 2f, hr, handlePaint)
                    canvas.drawCircle(lw / 2f, lh / 2f, hr, handlePaint)
                }
            }

            canvas.restore()
        }

        // 4. Smart Snap Guide Overlay during active drag
        if (showEditorGrid && activeSnapGuides != null) {
            val snapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#60A5FA")
                strokeWidth = 2.5f * scale.coerceAtLeast(0.6f)
            }
            activeSnapGuides.verticalGuides.forEach { gx ->
                val xPx = gx * w
                canvas.drawLine(xPx, 0f, xPx, h.toFloat(), snapPaint)
            }
            activeSnapGuides.horizontalGuides.forEach { gy ->
                val yPx = gy * h
                canvas.drawLine(0f, yPx, w.toFloat(), yPx, snapPaint)
            }
        }

        return out
    }

    private fun drawShapeLayer(
        canvas: Canvas,
        layer: BannerLayer.ShapeLayer,
        lw: Float,
        lh: Float,
        scale: Float,
        alphaInt: Int
    ) {
        val rect = RectF(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f)
        val fillColor = ColorEngine.parseHex(layer.fillColorHex, androidx.compose.ui.graphics.Color.Transparent).toArgb()
        val isTransparentFill = layer.fillColorHex.equals("#00000000", ignoreCase = true)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
            alpha = if (isTransparentFill) 0 else alphaInt
            if (layer.gradientEnabled && !isTransparentFill) {
                val endCol = ColorEngine.parseHex(layer.gradientEndHex).toArgb()
                shader = LinearGradient(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f, fillColor, endCol, Shader.TileMode.CLAMP)
            }
            if (layer.shadowRadius > 0.5f && !isTransparentFill) {
                setShadowLayer(layer.shadowRadius * scale, 0f, 4f * scale, android.graphics.Color.argb(140, 0, 0, 0))
            }
        }

        val strokePaint = if (layer.outlineWidth > 0.5f) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.outlineWidth * scale * 2f
                color = ColorEngine.parseHex(layer.outlineColorHex).toArgb()
                alpha = alphaInt
            }
        } else null

        when (layer.shapeType) {
            BannerShapeType.RECTANGLE -> {
                if (!isTransparentFill) canvas.drawRect(rect, paint)
                strokePaint?.let { canvas.drawRect(rect, it) }
            }
            BannerShapeType.ROUNDED_RECT -> {
                val r = layer.cornerRadiusPx * scale
                if (!isTransparentFill) canvas.drawRoundRect(rect, r, r, paint)
                strokePaint?.let { canvas.drawRoundRect(rect, r, r, it) }
            }
            BannerShapeType.PILL -> {
                val r = min(lw, lh) / 2f
                if (!isTransparentFill) canvas.drawRoundRect(rect, r, r, paint)
                strokePaint?.let { canvas.drawRoundRect(rect, r, r, it) }
            }
            BannerShapeType.CIRCLE -> {
                val r = min(lw, lh) / 2f
                if (!isTransparentFill) canvas.drawCircle(0f, 0f, r, paint)
                strokePaint?.let { canvas.drawCircle(0f, 0f, r, it) }
            }
            BannerShapeType.DIAMOND -> {
                val path = Path().apply {
                    moveTo(0f, -lh / 2f)
                    lineTo(lw / 2f, 0f)
                    lineTo(0f, lh / 2f)
                    lineTo(-lw / 2f, 0f)
                    close()
                }
                if (!isTransparentFill) canvas.drawPath(path, paint)
                strokePaint?.let { canvas.drawPath(path, it) }
            }
            BannerShapeType.LINE -> {
                paint.strokeWidth = lh.coerceIn(2f, 24f * scale)
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(-lw / 2f, 0f, lw / 2f, 0f, paint)
            }
        }
    }

    private fun drawTextLayer(
        context: Context,
        canvas: Canvas,
        layer: BannerLayer.TextLayer,
        lw: Float,
        lh: Float,
        scale: Float,
        alphaInt: Int
    ) {
        val baseTf = StudioFontOption.fromId(layer.fontId).loadTypeface(context)
        val styleMask = when {
            layer.isBold && layer.isItalic -> Typeface.BOLD_ITALIC
            layer.isBold -> Typeface.BOLD
            layer.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(baseTf, styleMask)
            textSize = (layer.fontSizePx * scale).coerceAtLeast(12f)
            color = ColorEngine.parseHex(layer.colorHex).toArgb()
            alpha = alphaInt
            if (layer.shadowRadius > 0.5f) {
                setShadowLayer(layer.shadowRadius * scale, 0f, 4f * scale, android.graphics.Color.argb(160, 0, 0, 0))
            }
        }

        val align = when (layer.alignment) {
            StudioTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            StudioTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            StudioTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val txt = layer.text.ifBlank { "Text" }
        val widthInt = lw.toInt().coerceAtLeast(32)
        val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, paint, widthInt)
            .setAlignment(align)
            .build()

        if (layer.gradientEnabled) {
            val c1 = ColorEngine.parseHex(layer.colorHex).toArgb()
            val c2 = ColorEngine.parseHex(layer.gradientEndHex).toArgb()
            paint.shader = LinearGradient(0f, 0f, widthInt.toFloat(), layout.height.toFloat().coerceAtLeast(1f), c1, c2, Shader.TileMode.CLAMP)
        }

        canvas.save()
        canvas.translate(-lw / 2f, -layout.height / 2f)

        if (layer.outlineWidth > 0.5f) {
            val strokePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.outlineWidth * scale * 2f
                strokeJoin = Paint.Join.ROUND
                shader = null
                color = ColorEngine.parseHex(layer.outlineColorHex).toArgb()
                alpha = alphaInt
                clearShadowLayer()
            }
            StaticLayout.Builder.obtain(txt, 0, txt.length, strokePaint, widthInt)
                .setAlignment(align)
                .build()
                .draw(canvas)
        }

        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawIconLayer(
        canvas: Canvas,
        layer: BannerLayer.IconLayer,
        lw: Float,
        lh: Float,
        scale: Float,
        alphaInt: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorEngine.parseHex(layer.colorHex).toArgb()
            alpha = alphaInt
            textSize = (min(lw, lh) * 0.86f).coerceAtLeast(12f)
            textAlign = Paint.Align.CENTER
            if (layer.shadowRadius > 0.5f) {
                setShadowLayer(layer.shadowRadius * scale, 0f, 4f * scale, android.graphics.Color.argb(150, 0, 0, 0))
            }
        }
        val fm = paint.fontMetrics
        val baseline = -(fm.ascent + fm.descent) / 2f

        if (layer.outlineWidth > 0.5f) {
            val sp = Paint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.outlineWidth * scale * 2f
                color = ColorEngine.parseHex(layer.outlineColorHex).toArgb()
                clearShadowLayer()
            }
            canvas.drawText(layer.iconType.symbol, 0f, baseline, sp)
        }
        canvas.drawText(layer.iconType.symbol, 0f, baseline, paint)
    }

    private fun drawImageLayer(
        canvas: Canvas,
        layer: BannerLayer.ImageLayer,
        bitmap: Bitmap?,
        lw: Float,
        lh: Float,
        scale: Float,
        alphaInt: Int
    ) {
        val rect = RectF(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f)
        val radius = layer.cornerRadiusPx * scale

        if (layer.shadowRadius > 0.5f) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((alphaInt * 0.45f).toInt(), 0, 0, 0)
                setShadowLayer(layer.shadowRadius * scale, 0f, 5f * scale, android.graphics.Color.argb(140, 0, 0, 0))
            }
            canvas.drawRoundRect(rect, radius, radius, shadowPaint)
        }

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        if (bitmap != null && !bitmap.isRecycled) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphaInt
            }
            canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), rect, paint)
        } else {
            val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#1E293B")
                alpha = alphaInt
            }
            canvas.drawRect(rect, placeholderPaint)
        }

        if (layer.overlayAlpha > 0.01f) {
            val ovPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorEngine.parseHex(layer.overlayHex).toArgb()
                alpha = (layer.overlayAlpha.coerceIn(0f, 0.9f) * alphaInt).toInt()
            }
            canvas.drawRect(rect, ovPaint)
        }
        canvas.restore()

        if (layer.outlineWidth > 0.5f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.outlineWidth * scale * 2f
                color = ColorEngine.parseHex(layer.outlineColorHex).toArgb()
                alpha = alphaInt
            }
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
    }

    private fun drawStickerLayer(
        context: Context,
        canvas: Canvas,
        layer: BannerLayer.StickerLayer,
        lw: Float,
        lh: Float,
        scale: Float,
        alphaInt: Int
    ) {
        val rect = RectF(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f)
        val radius = min(lw, lh) * 0.45f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorEngine.parseHex(layer.colorHex).toArgb()
            alpha = alphaInt
            if (layer.shadowRadius > 0.5f) {
                setShadowLayer(layer.shadowRadius * scale, 0f, 4f * scale, android.graphics.Color.argb(150, 0, 0, 0))
            }
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        if (layer.outlineWidth > 0.5f) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.outlineWidth * scale * 2f
                color = ColorEngine.parseHex(layer.outlineColorHex).toArgb()
                alpha = alphaInt
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
        }

        val label = layer.customLabel.ifBlank { layer.stickerType.badgeText }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(StudioFontOption.SPACE_GROTESK.loadTypeface(context), Typeface.BOLD)
            color = ColorEngine.parseHex(layer.textColorHex).toArgb()
            alpha = alphaInt
            textAlign = Paint.Align.CENTER
            textSize = (lh * 0.48f).coerceIn(14f, 90f)
        }
        val fm = textPaint.fontMetrics
        val baseline = -(fm.ascent + fm.descent) / 2f
        canvas.drawText(label, 0f, baseline, textPaint)
    }
}
