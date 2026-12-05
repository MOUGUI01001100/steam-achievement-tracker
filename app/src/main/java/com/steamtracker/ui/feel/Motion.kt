package com.steamtracker.ui.feel

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * The app's four springs. Every animation uses one of them, so the whole app moves the same way.
 * quick: taps, toggles, small things · normal: pages, cards, sheets · bouncy: playful pops (menus,
 * badges, lifts) · gentle: big slow moves (celebration, reveals).
 */
object Motion {
    fun <T> quick(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 900f)
    fun <T> normal(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 520f)
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 520f)
    fun <T> gentle(): SpringSpec<T> = spring(dampingRatio = 0.75f, stiffness = 220f)
}
