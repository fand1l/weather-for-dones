package app.droneweather.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.droneweather.R
import app.droneweather.core.PlaceCandidate
import app.droneweather.core.PlaceSearch

@Composable
fun AddPlaceScreen(viewModel: AddPlaceViewModel, hasLocationPermission: () -> Boolean, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.locate() }
    AddPlaceContent(
        viewModel.query,
        state,
        onQueryChange = viewModel::onQueryChange,
        onLocate = {
            if (hasLocationPermission()) viewModel.locate() else permissionRequest.launch(LocationPermissions)
        },
        onPick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            viewModel.add(it)
            onClose()
        },
        onClose = onClose,
    )
}

@Composable
internal fun AddPlaceContent(
    query: String,
    state: AddPlaceUiState,
    onQueryChange: (String) -> Unit,
    onLocate: () -> Unit,
    onPick: (PlaceCandidate) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .sharedContainer(ADD_PLACE, MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp),
    ) {
        OverlayTitle(stringResource(R.string.add_place), onClose)
        SearchField(query, onQueryChange)
        GpsSection(state.gps, onLocate, onPick)
        SearchResults(state.search, onPick)
    }
}

@Composable
internal fun OverlayTitle(title: String, onClose: () -> Unit) {
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClose, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val motion = MaterialTheme.motionScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    TextField(
        query,
        onQueryChange,
        Modifier.fillMaxWidth().focusRequester(focus),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            AnimatedVisibility(
                query.isNotEmpty(),
                enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                IconButton({ onQueryChange("") }, shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun GpsSection(gps: GpsFix, onLocate: () -> Unit, onPick: (PlaceCandidate) -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        gps,
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        transitionSpec = {
            (scaleIn(motion.defaultSpatialSpec(), 0.9f) + fadeIn(motion.defaultEffectsSpec()))
                .togetherWith(fadeOut(motion.fastEffectsSpec()))
        },
        label = "gps",
    ) { shown ->
        when (shown) {
            GpsFix.Searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                LoadingIndicator()
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.gps_searching), style = MaterialTheme.typography.bodyMedium)
            }
            is GpsFix.Found -> CandidateRow(shown.candidate, 0, 1, Modifier, onPick)
            GpsFix.Idle, GpsFix.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown == GpsFix.Failed) {
                    Text(
                        stringResource(R.string.place_gps_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                FilledTonalButton(onLocate, shapes = ButtonDefaults.shapes()) {
                    Icon(painterResource(R.drawable.ic_gps), contentDescription = null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.place_from_gps))
                }
            }
        }
    }
}

@Composable
private fun SearchResults(search: PlaceSearch, onPick: (PlaceCandidate) -> Unit) {
    val motion = MaterialTheme.motionScheme
    val candidates = (search as? PlaceSearch.Found)?.candidates.orEmpty()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        if (candidates.isEmpty()) {
            item(key = search.javaClass.simpleName) {
                Text(
                    stringResource(
                        when (search) {
                            PlaceSearch.NotFound -> R.string.search_not_found
                            PlaceSearch.InvalidMgrs -> R.string.search_invalid_mgrs
                            else -> R.string.search_empty
                        },
                    ),
                    Modifier.animateItem().padding(8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(candidates, key = { _, it -> "${it.name}|${it.detail}|${it.location}" }) { index, candidate ->
            CandidateRow(
                candidate,
                index,
                candidates.size,
                Modifier.animateItem(
                    motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec(),
                ),
                onPick,
            )
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: PlaceCandidate,
    index: Int,
    count: Int,
    modifier: Modifier,
    onPick: (PlaceCandidate) -> Unit,
) {
    SegmentedListItem(
        onClick = { onPick(candidate) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        leadingContent = { ShapeIcon(R.drawable.ic_place, MaterialShapes.Cookie6Sided.toShape()) },
        supportingContent = { Text(candidate.detail) },
    ) { Text(candidate.name) }
}

@Composable
internal fun ShapeIcon(icon: Int, shape: Shape) {
    Surface(Modifier.size(40.dp), shape = shape, color = MaterialTheme.colorScheme.primaryContainer) {
        Icon(painterResource(icon), contentDescription = null, Modifier.padding(9.dp))
    }
}
