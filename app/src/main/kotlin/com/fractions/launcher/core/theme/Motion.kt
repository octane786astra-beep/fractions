package com.fractions.launcher.core.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/** Durations and curves of every animation. Nothing overshoots. */
object Motion {
    val ExpoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    fun <T> settle(): FiniteAnimationSpec<T> = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
    fun <T> quickOpen(): FiniteAnimationSpec<T> = tween(300, easing = ExpoOut)
    fun <T> quickFadeIn(): FiniteAnimationSpec<T> = tween(120, easing = LinearEasing)
    fun <T> quickSelect(): FiniteAnimationSpec<T> = tween(150, easing = ExpoOut)
    fun <T> quickClose(): FiniteAnimationSpec<T> = tween(115, easing = LinearEasing)
    fun <T> drawerOpen(): FiniteAnimationSpec<T> = tween(250, easing = ExpoOut)
    fun <T> drawerClose(): FiniteAnimationSpec<T> = tween(200, easing = ExpoOut)
    fun <T> titlesReturn(): FiniteAnimationSpec<T> = tween(320, easing = ExpoOut)
    fun <T> blurIn(): FiniteAnimationSpec<T> = tween(300, easing = LinearEasing)
    fun <T> blurOut(): FiniteAnimationSpec<T> = tween(100, easing = LinearEasing)
    fun <T> hintOut(): FiniteAnimationSpec<T> = tween(150, easing = LinearEasing)
    fun <T> hintIn(): FiniteAnimationSpec<T> = tween(150, easing = LinearEasing)
    fun <T> expand(): FiniteAnimationSpec<T> = tween(200, easing = FastOutSlowInEasing)
    fun <T> sheet(): FiniteAnimationSpec<T> = tween(150, easing = FastOutSlowInEasing)
    fun <T> screen(): FiniteAnimationSpec<T> = tween(200, easing = FastOutSlowInEasing)
    fun <T> chips(): FiniteAnimationSpec<T> = tween(180, easing = LinearEasing)
    fun <T> menuFade(): FiniteAnimationSpec<T> = tween(100, easing = LinearEasing)
    fun <T> menuSlide(): FiniteAnimationSpec<T> = tween(300, easing = ExpoOut)
    fun <T> arrow(): FiniteAnimationSpec<T> = tween(300, easing = FastOutSlowInEasing)
    fun <T> mediaResize(): FiniteAnimationSpec<T> = tween(450, easing = FastOutSlowInEasing)
}
