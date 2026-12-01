/*
 * Copyright (C) 2026 Calligo Launcher
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package app.calligolauncher.mist

import android.content.Context
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.android.launcher3.R

/**
 * Calligo's colour language: Material You's accent, given the same twist as the Mist tile icons.
 *
 * Filled surfaces (a switch that is on, a slider, an icon tile) use a vibrant, more saturated
 * gradient of the wallpaper accent instead of a flat colour, and glyphs / thumbs are white that
 * fades out towards the bottom.
 */
object MistPalette {

    /** White at the top of a glyph, fading as it goes down: the same fade the icon glyphs use. */
    const val FADE_TOP = 0xF2FFFFFF.toInt()
    const val FADE_BOTTOM = 0x4DFFFFFF

    /** The accent: the user's override if one is set, else the Material You one from the wallpaper. */
    @JvmStatic
    fun accent(context: Context): Int =
        MistAccent.get(context) ?: context.getColor(R.color.materialColorPrimary)

    /** {top, bottom} of the vibrant gradient for [accent]: lighter and warmer on top, deeper below. */
    @JvmStatic
    @JvmOverloads
    fun gradient(accent: Int, forWhiteGlyph: Boolean = true): IntArray {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(accent, hsl)
        // Material You accents are pastel: push them well past that. Greys have no hue to push.
        val sat = if (hsl[1] < 0.12f) 0.12f else (hsl[1] * 1.4f).coerceIn(0.72f, 0.96f)
        val hue = hsl[0]
        var top = hsl(hue - 14f, sat, 0.58f)
        var bottom = hsl(hue + 16f, (sat + 0.04f).coerceAtMost(0.98f), 0.40f)
        if (forWhiteGlyph) {
            // Keep white readable on top of it
            top = darkenTo(top, 0.34f)
            bottom = darkenTo(bottom, 0.20f)
        }
        return intArrayOf(top, bottom)
    }

    @JvmStatic
    fun gradient(context: Context): IntArray = gradient(accent(context))

    /** A vertical white-to-transparent fade covering [top]..[bottom], for glyphs and thumbs. */
    @JvmStatic
    fun fadeShader(top: Float, bottom: Float): Shader =
        LinearGradient(0f, top, 0f, bottom, FADE_TOP, FADE_BOTTOM, Shader.TileMode.CLAMP)

    @JvmStatic
    fun fadePaint(top: Float, bottom: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = fadeShader(top, bottom) }

    private fun hsl(hue: Float, sat: Float, light: Float): Int =
        ColorUtils.HSLToColor(floatArrayOf((hue % 360f + 360f) % 360f, sat, light))

    private fun darkenTo(color: Int, maxLuminance: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        while (ColorUtils.calculateLuminance(color_(hsl)) > maxLuminance && hsl[2] > 0.2f) {
            hsl[2] -= 0.02f
        }
        return color_(hsl)
    }

    private fun color_(hsl: FloatArray): Int = ColorUtils.HSLToColor(hsl)
}
