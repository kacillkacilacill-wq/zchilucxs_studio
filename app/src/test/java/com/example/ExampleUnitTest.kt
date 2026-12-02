package com.example

import com.example.engine.BannerProjectState
import com.example.engine.BannerTemplate
import com.example.engine.BannerTemplates
import com.example.engine.ColorEngine
import com.example.engine.CropAspect
import com.example.engine.FilterPreset
import com.example.engine.FrameStyle
import com.example.engine.PaletteHarmony
import com.example.engine.PhotoAdjustments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleUnitTest {

    @Test
    fun photoAdjustments_jsonAndMapRoundTrip_preservesValues() {
        val original = PhotoAdjustments(
            brightness = 24f,
            contrast = -12f,
            exposure = 0.75f,
            saturation = 130f,
            vibrance = 40f,
            temperature = -18f,
            tint = 15f,
            highlights = -25f,
            shadows = 30f,
            sharpness = 50f,
            blur = 4f,
            vignette = 35f,
            grain = 20f,
            noise = 10f,
            pixelate = 6,
            grayscale = false,
            sepia = true,
            negative = false,
            quarterTurns = 2,
            fineRotation = 12f,
            flipHorizontal = true,
            flipVertical = false,
            cropAspect = CropAspect.PORTRAIT_4_5,
            cropZoom = 1.4f,
            resizeWidth = 1080,
            resizeHeight = 1350,
            borderWidth = 12,
            borderColorHex = "#2563EB",
            frameStyle = FrameStyle.ELECTRIC_BLUE,
            filterPreset = FilterPreset.COBALT_CINEMA
        )

        val fromJson = PhotoAdjustments.fromJson(original.toJson())
        assertEquals(original, fromJson)

        val fromMap = PhotoAdjustments.fromConfigMap(original.toConfigMap())
        assertEquals(original, fromMap)
    }

    @Test
    fun bannerProjectState_jsonAndMapRoundTrip_preservesLayers() {
        val original = BannerTemplates.create(BannerTemplate.TECH_LAUNCH)
        val fromJson = BannerProjectState.fromJson(original.toJson())
        assertEquals(original.preset, fromJson.preset)
        assertEquals(original.layers.size, fromJson.layers.size)

        val fromMap = BannerProjectState.fromConfigMap(original.toConfigMap())
        assertEquals(original.preset, fromMap.preset)
        assertEquals(original.layers.size, fromMap.layers.size)
    }

    @Test
    fun colorEngine_hslAndRgbConversion_isAccurate() {
        val blue = ColorEngine.fromRgb(37, 99, 235)
        val hsl = ColorEngine.toHsl(blue)
        val back = ColorEngine.fromHsl(hsl.h, hsl.s, hsl.l)
        val rgbBack = ColorEngine.toRgb(back)
        assertTrue(kotlin.math.abs(rgbBack.r - 37) <= 2)
        assertTrue(kotlin.math.abs(rgbBack.g - 99) <= 2)
        assertTrue(kotlin.math.abs(rgbBack.b - 235) <= 2)

        val palette = ColorEngine.generatePalette(blue, PaletteHarmony.TRIADIC)
        assertEquals(5, palette.size)
    }
}
