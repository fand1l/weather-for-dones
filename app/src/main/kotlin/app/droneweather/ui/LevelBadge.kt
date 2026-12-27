package app.droneweather.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import app.droneweather.R
import app.droneweather.core.Level

/** Рівні розрізняються і формою, а не лише кольором. */
private val Level.polygon: RoundedPolygon
    get() = when (this) {
        Level.GREEN -> MaterialShapes.Cookie9Sided
        Level.UNKNOWN -> MaterialShapes.Cookie4Sided
        Level.YELLOW -> MaterialShapes.Triangle
        Level.RED -> MaterialShapes.SoftBurst
    }

@get:DrawableRes
private val Level.icon: Int
    get() = when (this) {
        Level.GREEN -> R.drawable.ic_level_green
        Level.UNKNOWN -> R.drawable.ic_level_unknown
        Level.YELLOW -> R.drawable.ic_level_yellow
        Level.RED -> R.drawable.ic_level_red
    }

/** Фігура рівня: зі зміною рівня перетікає в іншу форму й робить пів оберту. */
@Composable
internal fun LevelBadge(
    level: Level,
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = level.color,
    iconColor: Color? = null,
) {
    val motion = MaterialTheme.motionScheme
    var from by remember { mutableStateOf(level) }
    var to by remember { mutableStateOf(level) }
    var turns by remember { mutableStateOf(0) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(level) {
        if (level == to) return@LaunchedEffect
        from = to
        to = level
        turns++
        progress.snapTo(0f)
        progress.animateTo(1f, motion.slowSpatialSpec())
    }
    val morph = remember(from, to) { Morph(from.polygon, to.polygon) }
    val rotation by animateFloatAsState(turns * 360f, motion.slowSpatialSpec(), label = "badge rotation")
    val fill by animateColorAsState(color, motion.defaultEffectsSpec(), label = "badge color")
    val path = remember { Path() }
    val label = level.label()

    Box(
        modifier
            .size(size)
            .semantics { contentDescription = label }
            .drawBehind {
                rotate(rotation) {
                    scale(this.size.width, this.size.height, pivot = Offset.Zero) {
                        drawPath(morph.toPath(progress.value, path), fill)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (iconColor != null) {
            Icon(painterResource(level.icon), contentDescription = null, Modifier.fillMaxSize(0.5f), tint = iconColor)
        }
    }
}
