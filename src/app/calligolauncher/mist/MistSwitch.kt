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
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.AttributeSet
import android.widget.Switch
import androidx.core.graphics.ColorUtils
import com.android.launcher3.R

/**
 * The Calligo switch.
 *
 * Off: the Material You shape, a pill drawn as an outline with the ball sitting in it, but the
 * ball is the fading white of the icon glyphs. On: the pill is filled, not with a flat colour but
 * with a vibrant, more saturated gradient of the wallpaper's accent colour.
 */
class MistSwitch @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.switchStyle,
) : Switch(context, attrs, defStyleAttr) {

    init {
        showText = false
        setBackgroundResource(0)
        isClickable = false
        isFocusable = false
        applyMist()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // The accent can change under us (wallpaper, dark mode)
        applyMist()
    }

    private fun applyMist() {
        val d = resources.displayMetrics.density
        val accent = MistPalette.accent(context)
        val outline = context.getColor(R.color.materialColorOutline)

        val on = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, MistPalette.gradient(accent)).apply {
            cornerRadius = TRACK_H * d / 2
            setSize((TRACK_W * d).toInt(), (TRACK_H * d).toInt())
        }
        val off = GradientDrawable().apply {
            cornerRadius = TRACK_H * d / 2
            // A faint fill of the outline colour, so the white ball can be seen on a light surface too
            setColor(ColorUtils.setAlphaComponent(outline, 0x66))
            setStroke((2 * d).toInt(), outline)
            setSize((TRACK_W * d).toInt(), (TRACK_H * d).toInt())
        }
        val track = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_checked), on)
            addState(intArrayOf(), off)
        }
        // Keep the ball off the edges: the track reports a padding the thumb travels inside, so the
        // ball sits as far from the end as it is from the top and bottom
        trackDrawable = object : android.graphics.drawable.DrawableWrapper(track) {
            override fun getPadding(padding: android.graphics.Rect): Boolean {
                padding.set((TRACK_INSET * d).toInt(), 0, (TRACK_INSET * d).toInt(), 0)
                return true
            }
        }
        switchMinWidth = (TRACK_W * d).toInt()
        thumbDrawable = BallDrawable(d)
        trackTintList = null
        thumbTintList = null
    }

    /** The ball: fading white, small when off, larger when on, larger still while pressed. */
    private class BallDrawable(private val density: Float) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var shaderTop = Float.NaN
        private var diameter = OFF_BALL

        override fun isStateful() = true

        override fun onStateChange(state: IntArray): Boolean {
            val checked = state.contains(android.R.attr.state_checked)
            val pressed = state.contains(android.R.attr.state_pressed)
            val next = when {
                pressed -> PRESSED_BALL
                checked -> ON_BALL
                else -> OFF_BALL
            }
            if (next == diameter) return false
            diameter = next
            invalidateSelf()
            return true
        }

        override fun getIntrinsicWidth() = (THUMB * density).toInt()
        override fun getIntrinsicHeight() = (TRACK_H * density).toInt()

        override fun draw(canvas: Canvas) {
            val b = bounds
            val r = diameter * density / 2
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            // Fade across the ball's own height
            // One shader, rebuilt only when the ball moves or changes size
            if (shaderTop != cy - r || paint.shader == null) {
                shaderTop = cy - r
                paint.shader = MistPalette.fadeShader(cy - r, cy + r)
            }
            canvas.drawCircle(cx, cy, r, paint)
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private companion object {
        const val TRACK_W = 52f
        const val TRACK_H = 32f
        const val THUMB = 26f
        const val TRACK_INSET = 5f
        const val OFF_BALL = 14f
        const val ON_BALL = 20f
        const val PRESSED_BALL = 22f
    }
}
