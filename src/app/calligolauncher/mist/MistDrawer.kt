/*
 * Copyright (C) 2025 Calligo Launcher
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

/** App drawer layout options that live outside the regular launcher prefs. */
object MistDrawer {
    const val KEY = "pref_drawer_search_position"
    const val TOP = "top"
    const val BOTTOM = "bottom"
    const val OFF = "off"

    @JvmStatic
    fun searchPosition(context: Context): String =
        context.getSharedPreferences("com.android.launcher3.prefs", Context.MODE_PRIVATE)
            .getString(KEY, TOP) ?: TOP
}
