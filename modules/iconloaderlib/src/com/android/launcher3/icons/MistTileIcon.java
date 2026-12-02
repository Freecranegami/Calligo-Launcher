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
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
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
import androidx.core.graphics.ColorUtils;

import app.lawnchair.icons.CustomAdaptiveIconDrawable;

/**
 * Builds the "Mist tile" icon style: every app icon becomes a tile with a smooth, vibrant
 * gradient taken from the app's own background colour, with the app's glyph redrawn on top as a
 * semi-transparent white silhouette that fades out towards the bottom.
 *
 * The glyph is taken, in order of preference, from the app's own monochrome layer, from the
 * foreground of its adaptive icon, or (for opaque icons that have no usable transparency) from a
 * luminance-derived mask produced by {@link MonochromeIconFactory}.
 */
public final class MistTileIcon {

    /** Side of the glyph mask bitmap: 2px per dp of the 108dp adaptive icon layer. */
    private static final int MASK_SIZE = 216;

    /** Side of the bitmap used to sample colours from the icon. */
    private static final int SAMPLE_SIZE = 48;

    /** Side of the layer coordinate space everything below is drawn in (the 108dp viewport). */
    private static final float VIEWPORT = 108f;

    /** Foregrounds covering more than this fraction of their area are not usable as silhouettes. */
    private static final float MAX_SILHOUETTE_COVERAGE = 0.80f;

    /** Fraction of the layer a legacy (non adaptive) icon is shrunk to, so it sits in the safe zone. */
    private static final float LEGACY_GLYPH_FRACTION = 0.62f;

    /** Colours with less saturation than this carry no usable hue (white, grey, black backgrounds). */
    private static final float MIN_HUE_SATURATION = 0.18f;

    /** Side of the grid the complexity analysis runs on. */
    private static final int GRID = 72;

    /** Colour clusters closer than this (RGB distance) are the same layer. */
    private static final float CLUSTER_MERGE_DISTANCE = 40f;

    /** An enclosed region must differ at least this much in luminance (0..1) from its surroundings. */
    private static final float ISLAND_CONTRAST = 0.22f;

    /** Enclosed regions must cover at least this share of the glyph to count as real detail. */
    private static final float MIN_ISLAND_SHARE = 0.006f;

    /** The glyph must fill at least this share of the visible area, or it is a small simple mark. */
    private static final float MIN_COMPLEX_COVERAGE = 0.25f;

    /** How solid the rim of a removed background plate stays (the rest of the plate is cleared). */
    private static final float PLATE_RIM_ALPHA = 0.9f;

    /** How solid the body of a removed plate stays: a faint tone, so the shape is still there. */
    private static final float PLATE_BODY_ALPHA = 0f;

    /** The weakest the drawing on a removed plate gets, relative to its strongest part. */
    private static final float GLYPH_MIN_ALPHA = 0.8f;

    // Glyph: white, semi-transparent at the top, fading as it goes down
    private static final int GLYPH_TOP = 0xF2FFFFFF;
    private static final int GLYPH_BOTTOM = 0x4DFFFFFF;

    // Tile used when the app has no colour to take (greyscale icons): a calm slate
    private static final int NEUTRAL_TOP = 0xFF5F7A8E;
    private static final int NEUTRAL_BOTTOM = 0xFF2B3A4A;

    private MistTileIcon() { }

    /**
     * Wraps the given app icon into a Mist tile, or returns null if no glyph could be extracted
     * (the caller then falls back to its normal handling).
     */
    @Nullable
    @WorkerThread
    public static CustomAdaptiveIconDrawable wrap(@NonNull Drawable icon) {
        Bitmap mask;
        int[] colors;
        try {
            mask = createGlyphMask(icon);
            colors = createTileColors(icon);
        } catch (RuntimeException e) {
            return null;
        }
        if (mask == null) {
            return null;
        }
        GradientDrawable background =
                new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
        // Same mask, plain, as the themed-icon (monochrome) layer so "Monochrome icons" keeps working
        BitmapDrawable mono = new BitmapDrawable(mask);
        return new CustomAdaptiveIconDrawable(background, new TileForeground(mask), mono);
    }

    // ---------------------------------------------------------------------------------------
    // Tile colours
    // ---------------------------------------------------------------------------------------

    /**
     * Returns {top, bottom} colours of the tile gradient: a vibrant version of the app's average
     * background colour, lighter at the top and deeper (with a slight hue shift) at the bottom.
     */
    @WorkerThread
    private static int[] createTileColors(@NonNull Drawable icon) {
        int base = sampleBackgroundColor(icon);
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(base, hsl);
        if (hsl[1] < MIN_HUE_SATURATION) {
            // White / grey / black background: borrow the hue from the glyph instead
            Integer glyphColor = sampleGlyphColor(icon);
            if (glyphColor == null) {
                return new int[] {NEUTRAL_TOP, NEUTRAL_BOTTOM};
            }
            ColorUtils.colorToHSL(glyphColor, hsl);
            if (hsl[1] < MIN_HUE_SATURATION) {
                return new int[] {NEUTRAL_TOP, NEUTRAL_BOTTOM};
            }
        }
        float hue = hsl[0];
        float sat = Math.min(0.92f, Math.max(0.62f, hsl[1] * 1.15f));
        // Keep the white glyph readable: darken until the luminance is low enough
        int top = withMaxLuminance(hue - 8f, sat, 0.56f, 0.30f);
        int bottom = withMaxLuminance(hue + 12f, Math.min(0.95f, sat + 0.04f), 0.36f, 0.16f);
        return new int[] {top, bottom};
    }

    private static int withMaxLuminance(float hue, float sat, float lightness, float maxLuminance) {
        float h = (hue % 360f + 360f) % 360f;
        float l = lightness;
        int color = ColorUtils.HSLToColor(new float[] {h, sat, l});
        while (ColorUtils.calculateLuminance(color) > maxLuminance && l > 0.22f) {
            l -= 0.02f;
            color = ColorUtils.HSLToColor(new float[] {h, sat, l});
        }
        return color;
    }

    /** Average colour of the app's background: its background layer, or the rim of a legacy icon. */
    @WorkerThread
    private static int sampleBackgroundColor(@NonNull Drawable icon) {
        if (icon instanceof AdaptiveIconDrawable aid) {
            Drawable bg = aid.getBackground();
            if (bg != null) {
                Bitmap bmp = render(bg, new Rect(0, 0, SAMPLE_SIZE, SAMPLE_SIZE));
                int avg = averageColor(bmp, false, null);
                if (avg != 0) {
                    return avg;
                }
            }
            Drawable fg = aid.getForeground();
            if (fg != null) {
                int avg = averageColor(render(fg, new Rect(0, 0, SAMPLE_SIZE, SAMPLE_SIZE)),
                        true, null);
                if (avg != 0) {
                    return avg;
                }
            }
            return Color.GRAY;
        }
        // Legacy icon: the rim is almost always the icon's own background
        Bitmap bmp = render(icon, new Rect(0, 0, SAMPLE_SIZE, SAMPLE_SIZE));
        int rim = SAMPLE_SIZE / 8;
        Rect inside = new Rect(rim, rim, SAMPLE_SIZE - rim, SAMPLE_SIZE - rim);
        int avg = averageColor(bmp, false, inside);
        return avg != 0 ? avg : Math.max(averageColor(bmp, true, null), Color.GRAY);
    }

    /** Most saturated average colour of the glyph, or null if it has none. */
    @Nullable
    @WorkerThread
    private static Integer sampleGlyphColor(@NonNull Drawable icon) {
        Drawable src = icon instanceof AdaptiveIconDrawable aid ? aid.getForeground() : icon;
        if (src == null) {
            return null;
        }
        int avg = averageColor(render(src, new Rect(0, 0, SAMPLE_SIZE, SAMPLE_SIZE)), true, null);
        return avg == 0 ? null : avg;
    }

    /**
     * Average colour of the mostly-opaque pixels of {@code bmp} (outside {@code exclude}, if
     * given). With {@code saturationWeighted}, vivid pixels count more so a coloured glyph is not
     * washed out by white or grey around it. Returns 0 if there were no usable pixels.
     */
    private static int averageColor(@NonNull Bitmap bmp, boolean saturationWeighted,
            @Nullable Rect exclude) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        float[] hsv = new float[3];
        double r = 0, g = 0, b = 0, total = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (exclude != null && exclude.contains(x, y)) {
                    continue;
                }
                int p = px[y * w + x];
                if (Color.alpha(p) < 0x80) {
                    continue;
                }
                double weight = 1;
                if (saturationWeighted) {
                    Color.colorToHSV(p, hsv);
                    weight = hsv[1] * hsv[2] + 0.01;
                }
                r += Color.red(p) * weight;
                g += Color.green(p) * weight;
                b += Color.blue(p) * weight;
                total += weight;
            }
        }
        if (total <= 0) {
            return 0;
        }
        return Color.rgb((int) (r / total), (int) (g / total), (int) (b / total));
    }

    private static Bitmap render(@NonNull Drawable drawable, @NonNull Rect bounds) {
        Bitmap bmp = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888);
        drawInto(drawable, new Canvas(bmp), bounds);
        return bmp;
    }

    // ---------------------------------------------------------------------------------------
    // Glyph mask
    // ---------------------------------------------------------------------------------------

    /** Adaptive layers show their centre 72 of 108 units: the margin of the rest, in mask pixels. */
    private static int visInset() {
        return Math.round(MASK_SIZE * 18f / VIEWPORT);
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
                    // Adaptive layers show their centre 72 of 108 units
                    return redrawIfComplex(bitmap, new Rect(visInset(), visInset(),
                            MASK_SIZE - visInset(), MASK_SIZE - visInset()));
                }
            }
            // Opaque foreground: it carries its own background plate. Take the plate out and keep
            // what was drawn on it; only if there is nothing on it fall back to luminance
            Bitmap noPlate = redrawComplex(bitmap, new Rect(visInset(), visInset(),
                    MASK_SIZE - visInset(), MASK_SIZE - visInset()), false);
            return noPlate != null ? noPlate : luminanceMask(aid);
        }

        // Legacy icon: shrink it into the safe zone and use its alpha as the silhouette
        int inset = Math.round(MASK_SIZE * (1 - LEGACY_GLYPH_FRACTION) / 2);
        Rect inner = new Rect(inset, inset, MASK_SIZE - inset, MASK_SIZE - inset);
        drawInto(icon, canvas, inner);
        if (coverage(bitmap, inner) <= MAX_SILHOUETTE_COVERAGE) {
            return redrawIfComplex(bitmap, inner);
        }
        // Opaque square: its background is part of the picture. Remove it, keep what is on it
        Bitmap noPlate = redrawComplex(bitmap, inner, false);
        if (noPlate != null) {
            return noPlate;
        }
        // Nothing stands out from the background: derive the glyph from luminance instead
        float insetFraction = (1 - LEGACY_GLYPH_FRACTION) / 2;
        AdaptiveIconDrawable wrapped = new AdaptiveIconDrawable(
                new ColorDrawable(Color.BLACK), new InsetDrawable(icon, insetFraction));
        return luminanceMask(wrapped);
    }

    // ---------------------------------------------------------------------------------------
    // Complex icons
    // ---------------------------------------------------------------------------------------

    /**
     * Decides whether the glyph in {@code mask} (the app's foreground, still in full colour) is
     * complex, and if so returns a tonal version of it instead of a flat silhouette.
     *
     * An icon is complex when its silhouette would lose information: it is a large shape that
     * contains separate, enclosed, clearly contrasting parts (a clock: a face with two hands in
     * it). A flat silhouette of that is just a disc. Icons made of one colour (an outline camera,
     * a play triangle) or of regions that all run out to the edge of the shape (the Play Store
     * triangle) are simple and returned untouched.
     *
     * The redraw clears the background plate (the layer the contrasting parts sit in), keeping
     * only a thin rim of it, and turns everything that was drawn on the plate into the white
     * glyph. A clock becomes a ring with two solid hands instead of a white disc with the hands
     * punched out of it.
     */
    @NonNull
    private static Bitmap redrawIfComplex(@NonNull Bitmap mask, @NonNull Rect visible) {
        Bitmap redrawn = redrawComplex(mask, visible, true);
        return redrawn != null ? redrawn : mask;
    }

    /** The redrawn mask, or null if the icon is not complex. Only the {@code visible} area counts. */
    @Nullable
    private static Bitmap redrawComplex(@NonNull Bitmap mask, @NonNull Rect visible,
            boolean keepRim) {
        // Analyse the visible area only, so a shape running off its edge counts as touching it
        Bitmap crop = Bitmap.createBitmap(mask, visible.left, visible.top,
                visible.width(), visible.height());
        Bitmap grid = Bitmap.createScaledBitmap(crop, GRID, GRID, true);
        int[] px = new int[GRID * GRID];
        grid.getPixels(px, 0, GRID, 0, 0, GRID, GRID);
        boolean[] opaque = new boolean[px.length];
        int opaqueCount = 0;
        for (int i = 0; i < px.length; i++) {
            opaque[i] = Color.alpha(px[i]) >= 0x80;
            if (opaque[i]) {
                opaqueCount++;
            }
        }
        if (opaqueCount < 30 || opaqueCount / (float) (GRID * GRID) < MIN_COMPLEX_COVERAGE) {
            return null;
        }

        int[] centres = clusterColours(px, opaque);
        int[] labels = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            labels[i] = -1;
            if (opaque[i]) {
                labels[i] = nearest(centres, px[i]);
            }
        }
        int plate = findPlate(labels, centres, opaqueCount);
        if (plate < 0) {
            return null;
        }
        // The plate's rim, so the shape of the background is still there as a thin ring
        boolean[] rim = new boolean[px.length];
        for (int i = 0; i < px.length; i++) {
            rim[i] = keepRim && labels[i] == plate && nearTransparent(labels, i % GRID, i / GRID);
        }
        return redrawWithoutPlate(mask, visible, centres, plate, rim);
    }

    /**
     * If some region of one layer sits fully inside another, with real luminance contrast, returns
     * the layer around them: the background plate of the icon. Otherwise -1.
     */
    private static int findPlate(int[] labels, int[] centres, int opaqueCount) {
        int[] votes = new int[centres.length];
        boolean[] seen = new boolean[labels.length];
        int[] queue = new int[labels.length];
        int islandPixels = 0;
        for (int start = 0; start < labels.length; start++) {
            if (labels[start] < 0 || seen[start]) {
                continue;
            }
            int label = labels[start];
            int head = 0, tail = 0;
            queue[tail++] = start;
            seen[start] = true;
            boolean touchesEdge = false;
            int[] around = new int[centres.length];
            while (head < tail) {
                int cur = queue[head++];
                int x = cur % GRID, y = cur / GRID;
                if (nearTransparent(labels, x, y)) {
                    touchesEdge = true;
                }
                int[] nx = {x - 1, x + 1, x, x};
                int[] ny = {y, y, y - 1, y + 1};
                for (int d = 0; d < 4; d++) {
                    if (nx[d] < 0 || ny[d] < 0 || nx[d] >= GRID || ny[d] >= GRID) {
                        continue;
                    }
                    int n = ny[d] * GRID + nx[d];
                    if (labels[n] == label && !seen[n]) {
                        seen[n] = true;
                        queue[tail++] = n;
                    } else if (labels[n] >= 0 && labels[n] != label) {
                        around[labels[n]]++;
                    }
                }
            }
            if (touchesEdge || tail < 12) {
                continue;
            }
            int surrounding = 0;
            for (int c = 1; c < around.length; c++) {
                if (around[c] > around[surrounding]) {
                    surrounding = c;
                }
            }
            if (Math.abs(luma(centres[label]) - luma(centres[surrounding])) >= ISLAND_CONTRAST) {
                islandPixels += tail;
                votes[surrounding] += tail;
            }
        }
        if (islandPixels < opaqueCount * MIN_ISLAND_SHARE) {
            return -1;
        }
        int plate = 0;
        for (int c = 1; c < votes.length; c++) {
            if (votes[c] > votes[plate]) {
                plate = c;
            }
        }
        return plate;
    }

    /** True if a transparent pixel (or the grid edge) lies within 2 cells of (x, y). */
    private static boolean nearTransparent(int[] labels, int x, int y) {
        for (int r = 1; r <= 2; r++) {
            int[] nx = {x - r, x + r, x, x};
            int[] ny = {y, y, y - r, y + r};
            for (int d = 0; d < 4; d++) {
                if (nx[d] < 0 || ny[d] < 0 || nx[d] >= GRID || ny[d] >= GRID
                        || labels[ny[d] * GRID + nx[d]] < 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Rewrites the mask of a complex icon so the background plate does not turn into a solid
     * blob in the glyph: the plate disappears (the tile shows through) except for a thin rim, and
     * everything that sat on it, the actual drawing, becomes the white glyph.
     */
    @NonNull
    private static Bitmap redrawWithoutPlate(@NonNull Bitmap mask, @NonNull Rect visible,
            @NonNull int[] centres, int plate, @NonNull boolean[] rim) {
        int w = mask.getWidth(), h = mask.getHeight();
        int[] px = new int[w * h];
        mask.getPixels(px, 0, w, 0, 0, w, h);

        // How far each layer is from the plate: the further, the more solid it is drawn, so the
        // rings of a lens or the details of a symbol keep their relative strength
        float plateLuma = luma(centres[plate]);
        float maxDiff = 0.001f;
        for (int c = 0; c < centres.length; c++) {
            if (c != plate) {
                maxDiff = Math.max(maxDiff, Math.abs(luma(centres[c]) - plateLuma));
            }
        }

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int a = Color.alpha(px[i]);
                if (a == 0) {
                    continue;
                }
                if (!visible.contains(x, y)) {
                    px[i] = 0;
                    continue;
                }
                int gx = Math.min(GRID - 1, (x - visible.left) * GRID / visible.width());
                int gy = Math.min(GRID - 1, (y - visible.top) * GRID / visible.height());
                float k;
                if (nearest(centres, px[i]) == plate) {
                    k = rim[gy * GRID + gx] ? PLATE_RIM_ALPHA : PLATE_BODY_ALPHA;
                } else {
                    float diff = Math.abs(luma(px[i]) - plateLuma) / maxDiff;
                    k = GLYPH_MIN_ALPHA + (1f - GLYPH_MIN_ALPHA) * Math.min(1f, diff);
                }
                px[i] = Color.argb(Math.round(a * k), 255, 255, 255);
            }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    /** Up to four dominant colours of the opaque pixels (k-means, deterministic start). */
    @NonNull
    private static int[] clusterColours(int[] px, boolean[] opaque) {
        final int k = 4;
        int[] centres = new int[k];
        long r = 0, g = 0, b = 0;
        int n = 0;
        for (int i = 0; i < px.length; i++) {
            if (opaque[i]) {
                r += Color.red(px[i]);
                g += Color.green(px[i]);
                b += Color.blue(px[i]);
                n++;
            }
        }
        centres[0] = Color.rgb((int) (r / n), (int) (g / n), (int) (b / n));
        // Farthest-point start: each new centre is the pixel furthest from the ones chosen so far
        for (int c = 1; c < k; c++) {
            float best = -1;
            int pick = centres[0];
            for (int i = 0; i < px.length; i += 2) {
                if (!opaque[i]) {
                    continue;
                }
                float d = Float.MAX_VALUE;
                for (int j = 0; j < c; j++) {
                    d = Math.min(d, distance(px[i], centres[j]));
                }
                if (d > best) {
                    best = d;
                    pick = px[i];
                }
            }
            centres[c] = pick;
        }
        for (int iter = 0; iter < 6; iter++) {
            long[] sr = new long[k], sg = new long[k], sb = new long[k];
            int[] cnt = new int[k];
            for (int i = 0; i < px.length; i++) {
                if (!opaque[i]) {
                    continue;
                }
                int c = nearest(centres, px[i]);
                sr[c] += Color.red(px[i]);
                sg[c] += Color.green(px[i]);
                sb[c] += Color.blue(px[i]);
                cnt[c]++;
            }
            for (int c = 0; c < k; c++) {
                if (cnt[c] > 0) {
                    centres[c] = Color.rgb((int) (sr[c] / cnt[c]), (int) (sg[c] / cnt[c]),
                            (int) (sb[c] / cnt[c]));
                }
            }
        }
        // Merge centres that are visually the same layer
        int kept = 0;
        int[] merged = new int[k];
        for (int c = 0; c < k; c++) {
            boolean dup = false;
            for (int j = 0; j < kept; j++) {
                if (distance(centres[c], merged[j]) < CLUSTER_MERGE_DISTANCE) {
                    dup = true;
                    break;
                }
            }
            if (!dup) {
                merged[kept++] = centres[c];
            }
        }
        return java.util.Arrays.copyOf(merged, kept);
    }

    private static int nearest(int[] centres, int color) {
        int best = 0;
        float bestDistance = Float.MAX_VALUE;
        for (int c = 0; c < centres.length; c++) {
            float d = distance(color, centres[c]);
            if (d < bestDistance) {
                bestDistance = d;
                best = c;
            }
        }
        return best;
    }

    private static float distance(int a, int b) {
        float dr = Color.red(a) - Color.red(b);
        float dg = Color.green(a) - Color.green(b);
        float db = Color.blue(a) - Color.blue(b);
        return (float) Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /** Perceived luminance, 0..1. */
    private static float luma(int color) {
        return (0.299f * Color.red(color) + 0.587f * Color.green(color)
                + 0.114f * Color.blue(color)) / 255f;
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
     * Foreground layer of the tile: the glyph in a white gradient that is semi-transparent at the
     * top and fades out towards the bottom, drawn in the 108 unit adaptive icon viewport.
     */
    private static final class TileForeground extends Drawable {
        private final Bitmap mMask;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint mMaskPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF mViewport = new RectF(0, 0, VIEWPORT, VIEWPORT);

        TileForeground(@NonNull Bitmap mask) {
            mMask = mask;
            mMaskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            // The visible part of the layer is its centre 72 units (18..90): fade across that
            mPaint.setShader(new LinearGradient(0, 22, 0, 88,
                    GLYPH_TOP, GLYPH_BOTTOM, Shader.TileMode.CLAMP));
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

            // Fading white gradient clipped to the glyph's alpha
            int layer = canvas.saveLayer(mViewport, null);
            canvas.drawRect(mViewport, mPaint);
            canvas.drawBitmap(mMask, null, mViewport, mMaskPaint);
            canvas.restoreToCount(layer);

            canvas.restoreToCount(save);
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
