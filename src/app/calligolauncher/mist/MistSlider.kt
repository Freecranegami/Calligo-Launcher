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
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import androidx.core.graphics.ColorUtils
import com.android.launcher3.R
import com.google.android.material.slider.Slider

/**
 * The Calligo slider: the thumb is the fading-white ball of the Mist switch, and the active part
 * of the track takes the vibrant accent. (Material's slider draws its track in one flat colour, so
 * this uses the top colour of the Mist gradient.)
 */
class MistSlider @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = com.google.android.material.R.attr.sliderStyle,
) : Slider(context, attrs, defStyleAttr) {

    init {
        applyMist()
    }

    private fun applyMist() {
        val colors = MistPalette.gradient(MistPalette.accent(context))
        val outline = context.getColor(R.color.materialColorOutline)
        trackActiveTintList = ColorStateList.valueOf(colors[0])
        trackInactiveTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(outline, 0x59))
        haloTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(colors[0], 0x33))
        tickActiveTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 0x80))
        tickInactiveTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(outline, 0x99))
        // The ball sits on the vibrant track, so it carries its own tint of that colour behind the fade
        setCustomThumbDrawable(Ball(colors))
    }

    /** A ball in the accent gradient, with the fading white glyph laid over its top. */
    private class Ball(private val colors: IntArray) : Drawable() {
        private val base = Paint(Paint.ANTI_ALIAS_FLAG)
        private val fade = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onBoundsChange(bounds: android.graphics.Rect) {
            base.shader = android.graphics.LinearGradient(0f, bounds.top.toFloat(), 0f,
                bounds.bottom.toFloat(), colors[0], colors[1], android.graphics.Shader.TileMode.CLAMP)
            fade.shader = MistPalette.fadeShader(bounds.top.toFloat(), bounds.bottom.toFloat())
        }

        override fun draw(canvas: Canvas) {
            val r = minOf(bounds.width(), bounds.height()) / 2f
            canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), r, base)
            canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), r * 0.72f, fade)
        }

        // Material copies the custom thumb with newDrawable(), so it needs a constant state
        override fun getConstantState(): ConstantState = object : ConstantState() {
            override fun newDrawable(): Drawable = Ball(colors)
            override fun getChangingConfigurations() = 0
        }

        override fun setAlpha(alpha: Int) { base.alpha = alpha; fade.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
