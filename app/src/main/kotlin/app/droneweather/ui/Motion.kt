package app.droneweather.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import kotlin.math.abs

@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalSharedTransition: ProvidableCompositionLocal<SharedTransitionScope?> = compositionLocalOf { null }
internal val LocalScreenVisibility: ProvidableCompositionLocal<AnimatedVisibilityScope?> = compositionLocalOf { null }

/** Кнопка чи рядок розгортається в екран із тим самим [key] і згортається назад. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.sharedContainer(key: String, shape: Shape): Modifier {
    val transition = LocalSharedTransition.current ?: return this
    val visibility = LocalScreenVisibility.current ?: return this
    val motion = MaterialTheme.motionScheme
    return with(transition) {
        this@sharedContainer.sharedBounds(
            rememberSharedContentState(key),
            visibility,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
            boundsTransform = { _, _ -> motion.defaultSpatialSpec() },
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** Новий текст виштовхує старий угору, якщо [order] зросла, і вниз, якщо зменшилась. */
@Composable
internal fun RollingText(
    text: String,
    order: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = order to text,
        modifier = modifier,
        transitionSpec = {
            val direction = if (targetState.first >= initialState.first) 1 else -1
            (slideInVertically(motion.fastSpatialSpec()) { it * direction } + fadeIn(motion.fastEffectsSpec()))
                .togetherWith(
                    slideOutVertically(motion.fastSpatialSpec()) { -it * direction } +
                        fadeOut(motion.fastEffectsSpec()),
                )
                .using(SizeTransform(clip = false))
        },
        contentKey = { it.second },
        label = "rolling text",
    ) { (_, value) -> Text(value, style = style, maxLines = 1) }
}

/** Число плавно перетікає до нового значення; у спокої повертає його точно, без похибки Float. */
@Composable
internal fun animatedNumber(value: Double): Double {
    val animated by animateFloatAsState(
        value.toFloat(),
        MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "number",
    )
    return if (abs(animated - value) < 0.05) value else animated.toDouble()
}
