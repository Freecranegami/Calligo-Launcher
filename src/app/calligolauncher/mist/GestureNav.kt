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

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager

/**
 * Gesture navigation that works with any default launcher and no root: thin invisible strips along
 * the bottom and side edges, run by the accessibility service. The system only offers its own
 * gestures to the launcher it shipped with, so these stand in for them.
 *
 *  - swipe up from the bottom: home
 *  - swipe up and hold: recents
 *  - swipe in from the left or right edge: back
 */
class GestureNav(private val service: AccessibilityService) {

    companion object {
        const val KEY = "pref_gesture_nav"

        @JvmStatic
        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences("com.android.launcher3.prefs", Context.MODE_PRIVATE)
                .getBoolean(KEY, false)

        fun hasSecurePermission(context: Context): Boolean =
            context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED

        /**
         * Hides or restores the system's 3-button bar (Xiaomi's full-screen mode). Needs
         * WRITE_SECURE_SETTINGS, which can only be granted over adb. Without it nothing changes.
         */
        @JvmStatic
        fun setButtonBarHidden(context: Context, hidden: Boolean) {
            if (!hasSecurePermission(context)) return
            runCatching {
                Settings.Global.putInt(context.contentResolver, "force_fsg_nav_bar",
                    if (hidden) 1 else 0)
            }
        }

        // Edge strip sizes and swipe distances, in dp
        private const val BOTTOM_HEIGHT = 14
        private const val EDGE_WIDTH = 14
        private const val MIN_SWIPE = 56
        private const val BACK_SWIPE = 64
        // Faster than this (dp/s) when the finger lifts is a flick (home); slower is a hold (recents)
        private const val FLICK_SPEED = 700
    }

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val density = service.resources.displayMetrics.density
    private val strips = ArrayList<View>()

    /** Shows or removes the strips to match the setting and the current screen size. */
    fun refresh() {
        remove()
        if (isEnabled(service)) {
            add()
            // Only hide the buttons once there are gestures to replace them
            setButtonBarHidden(service, true)
        } else {
            setButtonBarHidden(service, false)
        }
    }

    fun remove() {
        strips.forEach { runCatching { windowManager.removeView(it) } }
        strips.clear()
    }

    private fun add() {
        val bounds = windowManager.currentWindowMetrics.bounds
        val h = (BOTTOM_HEIGHT * density).toInt()
        val w = (EDGE_WIDTH * density).toInt()
        // Bottom strip leaves the corners to the edge strips
        strips += strip(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, bounds.width() - 2 * w, h, 0,
            BottomListener())
        // Edge strips span the middle of the screen so they stay clear of status bar and corners
        val edgeHeight = (bounds.height() * 0.6f).toInt()
        val edgeOffset = (bounds.height() * 0.05f).toInt()
        strips += strip(Gravity.START or Gravity.CENTER_VERTICAL, w, edgeHeight, edgeOffset,
            EdgeListener(1))
        strips += strip(Gravity.END or Gravity.CENTER_VERTICAL, w, edgeHeight, edgeOffset,
            EdgeListener(-1))
    }

    private fun strip(gravity: Int, width: Int, height: Int, yOffset: Int,
            listener: View.OnTouchListener): View {
        val view = View(service)
        view.setOnTouchListener(listener)
        val lp = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = gravity
        lp.y = yOffset
        runCatching { windowManager.addView(view, lp) }
        return view
    }

    private fun done(view: View, action: Int) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        service.performGlobalAction(action)
    }

    private inner class BottomListener : View.OnTouchListener {
        private var startY = 0f
        private var velocity: VelocityTracker? = null

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = e.rawY
                    velocity?.recycle()
                    velocity = VelocityTracker.obtain().also { it.addMovement(e) }
                }
                MotionEvent.ACTION_MOVE -> velocity?.addMovement(e)
                MotionEvent.ACTION_UP -> {
                    velocity?.addMovement(e)
                    velocity?.computeCurrentVelocity(1000)
                    val up = (startY - e.rawY) / density
                    val speed = -(velocity?.yVelocity ?: 0f) / density
                    if (up >= MIN_SWIPE) {
                        done(v, if (speed >= FLICK_SPEED) AccessibilityService.GLOBAL_ACTION_HOME
                            else AccessibilityService.GLOBAL_ACTION_RECENTS)
                    }
                    velocity?.recycle()
                    velocity = null
                }
                MotionEvent.ACTION_CANCEL -> {
                    velocity?.recycle()
                    velocity = null
                }
            }
            return true
        }
    }

    /** [direction] is 1 for the left edge (swipe right) and -1 for the right edge (swipe left). */
    private inner class EdgeListener(private val direction: Int) : View.OnTouchListener {
        private var startX = 0f

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> startX = e.rawX
                MotionEvent.ACTION_UP -> {
                    if ((e.rawX - startX) * direction / density >= BACK_SWIPE) {
                        done(v, AccessibilityService.GLOBAL_ACTION_BACK)
                    }
                }
            }
            return true
        }
    }
}
