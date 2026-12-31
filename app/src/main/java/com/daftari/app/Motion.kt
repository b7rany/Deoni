package com.daftari.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.using
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/**
 * A small, shared motion language for Deoni.
 *
 * Durations are intentionally restrained: the app is a financial utility,
 * so motion should clarify state changes without delaying frequent tasks.
 */
object AppMotion {
    const val ScreenEnterMs = 240
    const val ScreenExitMs = 140
    const val ValueEnterMs = 190
    const val ValueExitMs = 110
    const val ColorMs = 180

    // Material-inspired cubic Bézier curves, shared across screens and controls.
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

/**
 * NumberFlow-inspired value transition for localized financial strings.
 *
 * Unlike the React component, this implementation keeps the app's existing
 * Arabic/RTL formatting intact and animates the complete formatted value.
 */
@Composable
fun AnimatedValueText(
    value: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (
                fadeIn(
                    animationSpec = tween(
                        durationMillis = AppMotion.ValueEnterMs,
                        easing = AppMotion.EmphasizedDecelerate
                    )
                ) + slideInVertically(
                    animationSpec = tween(
                        durationMillis = AppMotion.ValueEnterMs,
                        easing = AppMotion.EmphasizedDecelerate
                    ),
                    initialOffsetY = { height -> height / 6 }
                )
            ) togetherWith fadeOut(
                animationSpec = tween(
                    durationMillis = AppMotion.ValueExitMs,
                    easing = AppMotion.EmphasizedAccelerate
                )
            ) using SizeTransform(clip = false)
        },
        label = "financial-value-transition"
    ) { displayedValue ->
        Text(
            text = displayedValue,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
    }
}
