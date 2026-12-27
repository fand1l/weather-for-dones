package app.droneweather.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.droneweather.R
import app.droneweather.data.RefreshResult

@Composable
internal fun ForecastHeader(
    state: ForecastUiState,
    onRefresh: () -> Unit,
    onSelectPlace: (Long) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onAddPlace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Selector(
            label = stringResource(R.string.choose_place),
            icon = R.drawable.ic_place,
            selectedId = state.place?.id,
            options = state.places.map { Option(it.id, it.name, it.detail) },
            onSelect = onSelectPlace,
            modifier = Modifier.weight(1f),
            onAdd = onAddPlace,
        )
        Selector(
            label = stringResource(R.string.choose_profile),
            icon = R.drawable.ic_drone,
            selectedId = state.profile?.id,
            options = state.profiles.map { Option(it.id, it.name) },
            onSelect = onSelectProfile,
            modifier = Modifier.weight(1f),
        )
        RefreshButton(state.isRefreshing, onRefresh)
    }
}

private data class Option(val id: Long, val name: String, val detail: String? = null)

@Composable
private fun RefreshButton(isRefreshing: Boolean, onRefresh: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    AnimatedContent(
        isRefreshing,
        Modifier.size(48.dp),
        transitionSpec = {
            (scaleIn(motion.fastSpatialSpec(), 0.6f) + fadeIn(motion.fastEffectsSpec()))
                .togetherWith(scaleOut(motion.fastSpatialSpec(), 0.6f) + fadeOut(motion.fastEffectsSpec()))
        },
        contentAlignment = Alignment.Center,
        label = "refresh",
    ) { refreshing ->
        if (refreshing) {
            ContainedLoadingIndicator()
        } else {
            FilledTonalIconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onRefresh()
                },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh))
            }
        }
    }
}

@Composable
private fun Selector(
    label: String,
    @DrawableRes icon: Int,
    selectedId: Long?,
    options: List<Option>,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onAdd: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val arrow by animateFloatAsState(
        if (expanded) 180f else 0f,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "arrow",
    )
    val selected = options.find { it.id == selectedId }?.name.orEmpty()
    Box(modifier) {
        FilledTonalButton(
            onClick = { expanded = true },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = "$label: $selected" },
            contentPadding = ButtonDefaults.ExtraSmallContentPadding,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                selected,
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                painterResource(R.drawable.ic_expand),
                contentDescription = null,
                Modifier.size(20.dp).graphicsLayer { rotationZ = arrow },
            )
        }
        DropdownMenuPopup(expanded, onDismissRequest = { expanded = false }) {
            val groups = if (onAdd == null) 1 else 2
            DropdownMenuGroup(MenuDefaults.groupShape(0, groups)) {
                options.forEachIndexed { index, option ->
                    SelectableDropdownMenuItem(
                        selected = option.id == selectedId,
                        onClick = {
                            expanded = false
                            onSelect(option.id)
                        },
                        text = { Text(option.name) },
                        supportingText = option.detail?.let { { Text(it) } },
                        shapes = MenuDefaults.itemShape(index, options.size),
                    )
                }
            }
            if (onAdd != null) {
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(MenuDefaults.groupShape(1, groups)) {
                    DropdownMenuItem(
                        onClick = {
                            expanded = false
                            onAdd()
                        },
                        text = { Text(stringResource(R.string.add_place)) },
                        shape = MenuDefaults.itemShape(0, 1).shape,
                        leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun RefreshErrors(result: RefreshResult?, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    val failed = result?.takeIf { it.weather != null || it.kp != null }
    // Під час зникнення картка ще показує останню помилку.
    var shown by remember { mutableStateOf(failed) }
    if (failed != null) shown = failed
    AnimatedVisibility(
        failed != null,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        val weather = shown?.weather
        val kp = shown?.kp
        val text = when {
            weather == kp -> weather?.message().orEmpty()
            else -> listOfNotNull(
                weather?.let { stringResource(R.string.error_weather, it.message()) },
                kp?.let { stringResource(R.string.error_kp, it.message()) },
            ).joinToString("\n")
        }
        Surface(
            modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = MaterialTheme.shapes.largeIncreased,
            color = MaterialTheme.colorScheme.errorContainer,
        ) {
            Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun NoPlaces(onAddPlace: () -> Unit) {
    EmptyMessage(
        stringResource(R.string.no_places_title),
        stringResource(R.string.no_places_body),
        stringResource(R.string.add_place),
        onAddPlace,
        Modifier.sharedContainer(ADD_PLACE, MaterialTheme.shapes.extraLarge),
    )
}

@Composable
internal fun EmptyMessage(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    actionModifier: Modifier = Modifier,
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            Modifier.size(128.dp),
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(painterResource(R.drawable.ic_drone), contentDescription = null, Modifier.padding(36.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onAction,
            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
            modifier = actionModifier.heightIn(ButtonDefaults.MediumContainerHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
        ) { Text(action, style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)) }
    }
}
