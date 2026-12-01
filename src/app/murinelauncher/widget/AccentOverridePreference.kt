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
package app.murinelauncher.widget

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import app.calligolauncher.mist.MistAccent
import app.calligolauncher.mist.MistPalette
import com.android.launcher3.R

/**
 * "Accent Colour Override": eight colour circles and a ninth, with a barrier icon, that goes back
 * to the accent from the wallpaper.
 */
class AccentOverridePreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {

    init {
        layoutResource = R.layout.mist_accent_override
        isSelectable = false
        isPersistent = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val row1 = holder.findViewById(R.id.accent_row_1) as LinearLayout
        val row2 = holder.findViewById(R.id.accent_row_2) as LinearLayout
        row1.removeAllViews()
        row2.removeAllViews()
        val current = MistAccent.get(context)

        // First row: the wallpaper choice and four colours. Second row: the other four.
        row1.addView(circle(null, current == null))
        MistAccent.COLORS.forEachIndexed { i, color ->
            (if (i < 4) row1 else row2).addView(circle(color, current == color))
        }
    }

    private fun circle(color: Int?, selected: Boolean): View {
        val d = context.resources.displayMetrics.density
        val size = (44 * d).toInt()
        val ring = (3 * d).toInt()
        val onSurface = context.getColor(R.color.materialColorOnSurface)
        val outline = context.getColor(R.color.materialColorOutline)

        val face = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (color != null) {
                orientation = GradientDrawable.Orientation.TOP_BOTTOM
                colors = MistPalette.gradient(color, false)
            } else {
                setColor(0)
                setStroke((2 * d).toInt(), outline)
            }
        }
        val selection = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0)
            setStroke(ring, if (selected) onSurface else 0)
        }
        val gap = (ring + 2 * d).toInt()
        val drawable = LayerDrawable(arrayOf(selection, face)).apply {
            setLayerInset(1, gap, gap, gap, gap)
        }

        return ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (8 * d).toInt() }
            background = drawable
            if (color == null) {
                setImageResource(R.drawable.ic_accent_none)
                val pad = (gap + 8 * d).toInt()
                setPadding(pad, pad, pad, pad)
                contentDescription = context.getString(R.string.accent_override_none_desc)
            } else {
                contentDescription = context.getString(R.string.accent_override_color_desc)
            }
            setOnClickListener {
                MistAccent.set(context, color)
                // Everything drawn in the Mist style reads the accent on creation
                var c = context
                while (c is ContextWrapper) {
                    if (c is Activity) { c.recreate(); break }
                    c = c.baseContext
                }
            }
        }
    }
}
