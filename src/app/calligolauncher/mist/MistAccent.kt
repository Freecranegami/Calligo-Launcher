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
import app.lawnchair.icons.prefs

/** The "Accent Colour Override" setting: a colour that replaces the one from the wallpaper. */
object MistAccent {

    const val KEY = "pref_accent_override"

    /** The colours offered. The ninth choice, "use the wallpaper", is stored as no override. */
    @JvmField
    val COLORS = intArrayOf(
        0xFF7C5CFC.toInt(), // violet
        0xFF3B82F6.toInt(), // blue
        0xFF14B8A6.toInt(), // teal
        0xFF22C55E.toInt(), // green
        0xFFA3E635.toInt(), // lime
        0xFFF59E0B.toInt(), // amber
        0xFFF9733C.toInt(), // coral
        0xFFEC4899.toInt(), // rose
    )

    /** The chosen colour, or null when the wallpaper's accent is used. */
    @JvmStatic
    fun get(context: Context): Int? = context.prefs.getInt(KEY, 0).takeIf { it != 0 }

    @JvmStatic
    fun set(context: Context, color: Int?) {
        context.prefs.edit().putInt(KEY, color ?: 0).apply()
    }
}
