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

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import com.google.android.material.color.ColorResourcesOverride
import com.google.android.material.color.utilities.CorePalette
import com.google.android.material.color.utilities.TonalPalette

/**
 * Makes the launcher pick its colours from the chosen accent instead of from the wallpaper.
 *
 * Android hands every app the wallpaper's palette as `system_accent1_*`, `system_neutral1_*` and
 * so on, and the launcher's Material You colours are all read from those. With an Accent Colour
 * Override set, those same colour resources are replaced, for this app only, with the tones of a
 * palette built from the chosen colour. So cards, dialogs, popups, the drawer and the settings all
 * follow it, the same way they follow the wallpaper.
 */
object MistTheme {

    /** Palette steps of the system colours, and the Material tone each one is. */
    private val STEPS_TONES = intArrayOf(100, 99, 95, 90, 80, 70, 60, 50, 40, 30, 20, 10, 0)

    private val ACCENT1 = intArrayOf(android.R.color.system_accent1_0, android.R.color.system_accent1_10, android.R.color.system_accent1_50, android.R.color.system_accent1_100, android.R.color.system_accent1_200, android.R.color.system_accent1_300, android.R.color.system_accent1_400, android.R.color.system_accent1_500, android.R.color.system_accent1_600, android.R.color.system_accent1_700, android.R.color.system_accent1_800, android.R.color.system_accent1_900, android.R.color.system_accent1_1000)
    private val ACCENT2 = intArrayOf(android.R.color.system_accent2_0, android.R.color.system_accent2_10, android.R.color.system_accent2_50, android.R.color.system_accent2_100, android.R.color.system_accent2_200, android.R.color.system_accent2_300, android.R.color.system_accent2_400, android.R.color.system_accent2_500, android.R.color.system_accent2_600, android.R.color.system_accent2_700, android.R.color.system_accent2_800, android.R.color.system_accent2_900, android.R.color.system_accent2_1000)
    private val ACCENT3 = intArrayOf(android.R.color.system_accent3_0, android.R.color.system_accent3_10, android.R.color.system_accent3_50, android.R.color.system_accent3_100, android.R.color.system_accent3_200, android.R.color.system_accent3_300, android.R.color.system_accent3_400, android.R.color.system_accent3_500, android.R.color.system_accent3_600, android.R.color.system_accent3_700, android.R.color.system_accent3_800, android.R.color.system_accent3_900, android.R.color.system_accent3_1000)
    private val NEUTRAL1 = intArrayOf(android.R.color.system_neutral1_0, android.R.color.system_neutral1_10, android.R.color.system_neutral1_50, android.R.color.system_neutral1_100, android.R.color.system_neutral1_200, android.R.color.system_neutral1_300, android.R.color.system_neutral1_400, android.R.color.system_neutral1_500, android.R.color.system_neutral1_600, android.R.color.system_neutral1_700, android.R.color.system_neutral1_800, android.R.color.system_neutral1_900, android.R.color.system_neutral1_1000)
    private val NEUTRAL2 = intArrayOf(android.R.color.system_neutral2_0, android.R.color.system_neutral2_10, android.R.color.system_neutral2_50, android.R.color.system_neutral2_100, android.R.color.system_neutral2_200, android.R.color.system_neutral2_300, android.R.color.system_neutral2_400, android.R.color.system_neutral2_500, android.R.color.system_neutral2_600, android.R.color.system_neutral2_700, android.R.color.system_neutral2_800, android.R.color.system_neutral2_900, android.R.color.system_neutral2_1000)

    /** Starts applying the override to every activity as it is created. */
    @JvmStatic
    fun install(app: Application) {
        apply(app)
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            // Before the activity inflates anything, so its first frame already has the colours
            override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) =
                apply(activity)
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    /** Overrides the system palette for [context]'s resources, if an accent override is set. */
    @JvmStatic
    fun apply(context: Context) {
        val seed = MistAccent.get(context) ?: return
        val core = CorePalette.of(seed)
        val colors = HashMap<Int, Int>()
        put(colors, ACCENT1, core.a1)
        put(colors, ACCENT2, core.a2)
        put(colors, ACCENT3, core.a3)
        put(colors, NEUTRAL1, core.n1)
        put(colors, NEUTRAL2, core.n2)
        putRoles(context, colors, core)
        ColorResourcesOverride.getInstance()?.applyIfPossible(context, colors)
    }


    /**
     * Android 14+ hands out the named roles (`system_primary_light` ...) as their own colours, and
     * the launcher reads those directly, so they need the same override as the tonal palette.
     * Looked up by name because they don't exist before Android 14.
     */
    private fun putRoles(context: Context, out: MutableMap<Int, Int>, core: CorePalette) {
        val roles = mapOf(
        "system_primary_light" to core.a1.tone(40),
        "system_primary_dark" to core.a1.tone(80),
        "system_on_primary_light" to core.a1.tone(100),
        "system_on_primary_dark" to core.a1.tone(20),
        "system_primary_container_light" to core.a1.tone(90),
        "system_primary_container_dark" to core.a1.tone(30),
        "system_on_primary_container_light" to core.a1.tone(10),
        "system_on_primary_container_dark" to core.a1.tone(90),
        "system_secondary_light" to core.a2.tone(40),
        "system_secondary_dark" to core.a2.tone(80),
        "system_on_secondary_light" to core.a2.tone(100),
        "system_on_secondary_dark" to core.a2.tone(20),
        "system_secondary_container_light" to core.a2.tone(90),
        "system_secondary_container_dark" to core.a2.tone(30),
        "system_on_secondary_container_light" to core.a2.tone(10),
        "system_on_secondary_container_dark" to core.a2.tone(90),
        "system_tertiary_light" to core.a3.tone(40),
        "system_tertiary_dark" to core.a3.tone(80),
        "system_on_tertiary_light" to core.a3.tone(100),
        "system_on_tertiary_dark" to core.a3.tone(20),
        "system_tertiary_container_light" to core.a3.tone(90),
        "system_tertiary_container_dark" to core.a3.tone(30),
        "system_on_tertiary_container_light" to core.a3.tone(10),
        "system_on_tertiary_container_dark" to core.a3.tone(90),
        "system_background_light" to core.n1.tone(99),
        "system_background_dark" to core.n1.tone(10),
        "system_on_background_light" to core.n1.tone(10),
        "system_on_background_dark" to core.n1.tone(90),
        "system_surface_light" to core.n1.tone(99),
        "system_surface_dark" to core.n1.tone(10),
        "system_on_surface_light" to core.n1.tone(10),
        "system_on_surface_dark" to core.n1.tone(90),
        "system_surface_variant_light" to core.n2.tone(90),
        "system_surface_variant_dark" to core.n2.tone(30),
        "system_on_surface_variant_light" to core.n2.tone(30),
        "system_on_surface_variant_dark" to core.n2.tone(80),
        "system_outline_light" to core.n2.tone(50),
        "system_outline_dark" to core.n2.tone(60),
        "system_outline_variant_light" to core.n2.tone(80),
        "system_outline_variant_dark" to core.n2.tone(30),
        "system_surface_container_lowest_light" to core.n1.tone(100),
        "system_surface_container_lowest_dark" to core.n1.tone(0),
        "system_surface_container_low_light" to core.n1.tone(99),
        "system_surface_container_low_dark" to core.n1.tone(10),
        "system_surface_container_light" to core.n1.tone(95),
        "system_surface_container_dark" to core.n1.tone(10),
        "system_surface_container_high_light" to core.n1.tone(95),
        "system_surface_container_high_dark" to core.n1.tone(20),
        "system_surface_container_highest_light" to core.n1.tone(90),
        "system_surface_container_highest_dark" to core.n1.tone(20),
        "system_surface_bright_light" to core.n1.tone(99),
        "system_surface_bright_dark" to core.n1.tone(20),
        "system_surface_dim_light" to core.n1.tone(90),
        "system_surface_dim_dark" to core.n1.tone(0),
        "system_primary_fixed" to core.a1.tone(90),
        "system_primary_fixed_dim" to core.a1.tone(80),
        "system_on_primary_fixed" to core.a1.tone(10),
        "system_on_primary_fixed_variant" to core.a1.tone(30),
        "system_secondary_fixed" to core.a2.tone(90),
        "system_secondary_fixed_dim" to core.a2.tone(80),
        "system_on_secondary_fixed" to core.a2.tone(10),
        "system_on_secondary_fixed_variant" to core.a2.tone(30),
        "system_tertiary_fixed" to core.a3.tone(90),
        "system_tertiary_fixed_dim" to core.a3.tone(80),
        "system_on_tertiary_fixed" to core.a3.tone(10),
        "system_on_tertiary_fixed_variant" to core.a3.tone(30),
        )
        roles.forEach { (name, argb) ->
            val id = context.resources.getIdentifier(name, "color", "android")
            if (id != 0) out[id] = argb
        }
    }

    private fun put(out: MutableMap<Int, Int>, ids: IntArray, palette: TonalPalette) {
        ids.forEachIndexed { i, id -> out[id] = palette.tone(STEPS_TONES[i]) }
    }

    /**
     * Restarts the launcher. The colours are read from the resources a process starts with, so
     * going back to the wallpaper's colours (or changing the override) needs a fresh process.
     */
    @JvmStatic
    fun restart(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.applicationContext.startActivity(launch)
        Process.killProcess(Process.myPid())
    }
}
