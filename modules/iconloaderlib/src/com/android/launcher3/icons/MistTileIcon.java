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

package com.android.launcher3.icons;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import app.lawnchair.icons.CustomAdaptiveIconDrawable;

/**
 * Builds the "Mist tile" icon style: every app icon becomes the same slate-to-fog tile with the
 * app's glyph redrawn as a single lime silhouette, a soft glow behind it and a few drifting mist
 * bands over the bottom.
 *
 * The glyph is taken, in order of preference, from the app's own monochrome layer, from the
 * foreground of its adaptive icon, or (for opaque icons that have no usable transparency) from a
 * luminance-derived mask produced by {@link MonochromeIconFactory}.
 */
public final class MistTileIcon {

    /** Side of the glyph mask bitmap: 2px per dp of the 108dp adaptive icon layer. */
    private static final int MASK_SIZE = 216;

    /** Side of the layer coordinate space everything below is drawn in (the 108dp viewport). */
    private static final float VIEWPORT = 108f;

    /** Foregrounds covering more than this fraction of their area are not usable as silhouettes. */
    private static final float MAX_SILHOUETTE_COVERAGE = 0.80f;

    /** Fraction of the layer a legacy (non adaptive) icon is shrunk to, so it sits in the safe zone. */
    private static final float LEGACY_GLYPH_FRACTION = 0.62f;

    // Tile background: dark slate at the top fading into pale fog (same ramp as the launcher icon)
    private static final int[] TILE_COLORS = {0xFF1F2A38, 0xFF4D6577, 0xFFA9BCC9};
    // Glyph accent: the lime ramp of the Calligo logo
    private static final int GLYPH_TOP = 0xFF60FF86;
    private static final int GLYPH_BOTTOM = 0xFFDDFE3B;

    private MistTileIcon() { }

    /**
     * Wraps the given app icon into a Mist tile, or returns null if no glyph could be extracted
     * (the caller then falls back to its normal handling).
     */
    @Nullable
    @WorkerThread
    public static CustomAdaptiveIconDrawable wrap(@NonNull Drawable icon) {
        Bitmap mask;
        try {
            mask = createGlyphMask(icon);
        } catch (RuntimeException e) {
            return null;
        }
        if (mask == null) {
            return null;
        }
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, TILE_COLORS);
        // Same mask, plain, as the themed-icon (monochrome) layer so "Monochrome icons" keeps working
        BitmapDrawable mono = new BitmapDrawable(mask);
        return new CustomAdaptiveIconDrawable(background, new TileForeground(mask), mono);
    }

    @Nullable
    @WorkerThread
    private static Bitmap createGlyphMask(@NonNull Drawable icon) {
        Bitmap bitmap = Bitmap.createBitmap(MASK_SIZE, MASK_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Rect full = new Rect(0, 0, MASK_SIZE, MASK_SIZE);

        if (icon instanceof AdaptiveIconDrawable aid) {
            Drawable mono = Build.VERSION.SDK_INT >= 33 ? aid.getMonochrome() : null;
            if (mono != null) {
                drawInto(mono, canvas, full);
                return bitmap;
            }
            Drawable foreground = aid.getForeground();
            if (foreground != null) {
                drawInto(foreground, canvas, full);
                if (coverage(bitmap, full) <= MAX_SILHOUETTE_COVERAGE) {
                    return bitmap;
                }
            }
            return luminanceMask(aid);
        }

        // Legacy icon: shrink it into the safe zone and use its alpha as the silhouette
        int inset = Math.round(MASK_SIZE * (1 - LEGACY_GLYPH_FRACTION) / 2);
        Rect inner = new Rect(inset, inset, MASK_SIZE - inset, MASK_SIZE - inset);
        drawInto(icon, canvas, inner);
        if (coverage(bitmap, inner) <= MAX_SILHOUETTE_COVERAGE) {
            return bitmap;
        }
        // Opaque square: derive the glyph from luminance instead
        float insetFraction = (1 - LEGACY_GLYPH_FRACTION) / 2;
        AdaptiveIconDrawable wrapped = new AdaptiveIconDrawable(
                new ColorDrawable(Color.BLACK), new InsetDrawable(icon, insetFraction));
        return luminanceMask(wrapped);
    }

    @Nullable
    @WorkerThread
    private static Bitmap luminanceMask(@NonNull AdaptiveIconDrawable icon) {
        MonochromeIconFactory factory = new MonochromeIconFactory(MASK_SIZE * 2 / 3);
        factory.wrap(icon, new Path());
        Bitmap bitmap = Bitmap.createBitmap(MASK_SIZE, MASK_SIZE, Bitmap.Config.ARGB_8888);
        factory.setBounds(0, 0, MASK_SIZE, MASK_SIZE);
        factory.draw(new Canvas(bitmap));
        return bitmap;
    }

    private static void drawInto(@NonNull Drawable drawable, @NonNull Canvas canvas,
            @NonNull Rect bounds) {
        Rect old = new Rect(drawable.getBounds());
        drawable.setBounds(bounds);
        drawable.draw(canvas);
        drawable.setBounds(old);
    }

    /** Fraction of pixels in {@code area} that are mostly opaque. */
    private static float coverage(@NonNull Bitmap bitmap, @NonNull Rect area) {
        int w = area.width();
        int h = area.height();
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, area.left, area.top, w, h);
        int opaque = 0;
        for (int p : pixels) {
            if (Color.alpha(p) > 0x80) {
                opaque++;
            }
        }
        return opaque / (float) pixels.length;
    }

    /**
     * Foreground layer of the tile: glow, lime glyph and mist bands, all drawn in the 108 unit
     * adaptive icon viewport.
     */
    private static final class TileForeground extends Drawable {
        private final Bitmap mMask;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint mMaskPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF mViewport = new RectF(0, 0, VIEWPORT, VIEWPORT);
        private final RectF mBand = new RectF();

        TileForeground(@NonNull Bitmap mask) {
            mMask = mask;
            mMaskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            int save = canvas.save();
            canvas.translate(b.left, b.top);
            canvas.scale(b.width() / VIEWPORT, b.height() / VIEWPORT);

            // Soft glow behind the glyph
            mPaint.setShader(new RadialGradient(54, 54, 36,
                    0x59FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawCircle(54, 54, 36, mPaint);

            // Glyph: lime gradient clipped to the mask's alpha
            int layer = canvas.saveLayer(mViewport, null);
            mPaint.setShader(new LinearGradient(0, 24, 0, 84,
                    GLYPH_TOP, GLYPH_BOTTOM, Shader.TileMode.CLAMP));
            canvas.drawRect(mViewport, mPaint);
            canvas.drawBitmap(mMask, null, mViewport, mMaskPaint);
            canvas.restoreToCount(layer);

            // Drifting mist bands over the lower part of the visible area
            mPaint.setShader(null);
            drawBand(canvas, 54, 66, 46, 6, 0x33FFFFFF);
            drawBand(canvas, 60, 74, 44, 6, 0x29FFFFFF);
            drawBand(canvas, 46, 81, 52, 7, 0x47FFFFFF);
            drawBand(canvas, 66, 88, 50, 7, 0x38FFFFFF);

            canvas.restoreToCount(save);
        }

        private void drawBand(Canvas canvas, float cx, float cy, float rx, float ry, int color) {
            mPaint.setColor(color);
            mBand.set(cx - rx, cy - ry, cx + rx, cy + ry);
            canvas.drawOval(mBand, mPaint);
        }

        @Override
        public void setAlpha(int alpha) { }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) { }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
