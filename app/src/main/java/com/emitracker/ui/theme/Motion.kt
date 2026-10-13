package com.emitracker.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntSize
import androidx.navigation.NavBackStackEntry
import kotlin.math.roundToInt

/** Material 3 motion tokens and the app's shared transitions, so every screen moves the same way. */
object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Colour/opacity changes on a row (Material "short4"). */
    const val ROW_MS = 200

    /** Screen-to-screen duration (Material "medium4"). */
    const val SCREEN_MS = 400

    /** How far screens slide, as a fraction of the screen width. */
    private const val SLIDE = 0.1f

    // Shared-axis style: both screens slide together; the old one fades out quickly while the new one
    // fades in over most of the slide. The new screen starts fading in on the very first frame: a
    // screen kept fully transparent isn't drawn at all, so a delayed fade would make the GPU draw the
    // whole new screen for the first time in the middle of the motion (a visible hitch).
    private const val FADE_OUT_MS = (SCREEN_MS * 0.35f).toInt()
    private const val FADE_IN_MS = (SCREEN_MS * 0.7f).toInt()

    private fun slideSpec() = tween<androidx.compose.ui.unit.IntOffset>(SCREEN_MS, easing = Emphasized)

    val screenEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(slideSpec()) { (it * SLIDE).roundToInt() } +
            fadeIn(tween(FADE_IN_MS, easing = EmphasizedDecelerate))
    }

    val screenExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(slideSpec()) { -(it * SLIDE).roundToInt() } +
            fadeOut(tween(FADE_OUT_MS, easing = EmphasizedAccelerate))
    }

    val screenPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(slideSpec()) { -(it * SLIDE).roundToInt() } +
            fadeIn(tween(FADE_IN_MS, easing = EmphasizedDecelerate))
    }

    val screenPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(slideSpec()) { (it * SLIDE).roundToInt() } +
            fadeOut(tween(FADE_OUT_MS, easing = EmphasizedAccelerate))
    }

    /** Expanding a row: a soft spring for the height, content fading in once there is room for it. */
    val expand: EnterTransition =
        expandVertically(
            animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntSize.VisibilityThreshold),
            expandFrom = androidx.compose.ui.Alignment.Top,
        ) + fadeIn(tween(220, delayMillis = 60, easing = EmphasizedDecelerate))

    /** Collapsing: content fades first, then the height closes slightly faster than it opened. */
    val collapse: ExitTransition =
        fadeOut(tween(100, easing = EmphasizedAccelerate)) +
            shrinkVertically(
                animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium, IntSize.VisibilityThreshold),
                shrinkTowards = androidx.compose.ui.Alignment.Top,
            )
}

