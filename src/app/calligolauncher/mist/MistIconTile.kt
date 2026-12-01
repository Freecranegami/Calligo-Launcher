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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * A settings icon in the Mist style: a rounded tile filled with the vibrant gradient of the
 * Material You accent, with the original icon redrawn on it as a fading white glyph (the same
 * treatment as the Mist tile app icons).
 */
class MistIconTile(context: Context, private val glyph: Drawable) : Drawable() {

    private val density = context.resources.displayMetrics.density
    private val colors = MistPalette.gradient(MistPalette.accent(context))

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** The finished tile, rendered once per size: drawing it per frame is one cheap bitmap blit. */
    private var rendered: Bitmap? = null

    override fun getIntrinsicWidth() = (SIZE * density).toInt()
    override fun getIntrinsicHeight() = (SIZE * density).toInt()

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        rendered = null
    }

    private fun render(): Bitmap? {
        val w = bounds.width()
        val h = bounds.height()
        if (w <= 0 || h <= 0) return null
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val tile = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val radius = w * CORNER
        tilePaint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP)
        c.drawRoundRect(tile, radius, radius, tilePaint)

        // The glyph: the original icon's shape in a white that fades out towards the bottom
        val inset = (w * GLYPH_INSET).toInt()
        val gw = w - 2 * inset
        val gh = h - 2 * inset
        val mask = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888)
        val old = glyph.copyBounds()
        glyph.setBounds(0, 0, gw, gh)
        glyph.draw(Canvas(mask))
        glyph.bounds = old

        val fade = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888)
        val fc = Canvas(fade)
        fc.drawRect(0f, 0f, gw.toFloat(), gh.toFloat(),
            Paint().apply { shader = MistPalette.fadeShader(0f, gh.toFloat()) })
        fc.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        c.drawBitmap(fade, inset.toFloat(), inset.toFloat(), null)
        mask.recycle()
        fade.recycle()
        return bmp
    }

    override fun draw(canvas: Canvas) {
        val bmp = rendered ?: render()?.also { rendered = it } ?: return
        canvas.drawBitmap(bmp, bounds.left.toFloat(), bounds.top.toFloat(), bitmapPaint)
    }

    override fun setAlpha(alpha: Int) { bitmapPaint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { bitmapPaint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val SIZE = 40f
        const val CORNER = 0.3f
        const val GLYPH_INSET = 0.2f
    }
}
