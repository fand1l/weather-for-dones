package app.droneweather.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.droneweather.AppContainer
import app.droneweather.R
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

enum class Tab(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    NOW(R.string.tab_now, R.drawable.ic_now),
    HOURS(R.string.tab_hours, R.drawable.ic_hours),
    SATELLITES(R.string.tab_satellites, R.drawable.ic_satellite),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

internal const val ADD_PLACE = "add-place"
internal const val NEW_PROFILE = "profile-new"
internal fun profileKey(id: Long) = "profile-$id"

@Composable
fun AppRoot(container: AppContainer) {
    val forecastViewModel = viewModel {
        ForecastViewModel(
            container.places, container.profiles, container.settings, container.forecasts, container.clock,
        )
    }
    val settingsViewModel = viewModel {
        SettingsViewModel(container.places, container.profiles, container.settings, container.refreshScheduler)
    }
    val addPlaceViewModel = viewModel {
        AddPlaceViewModel(container.places, container.settings, container.gazetteer, container.gnss)
    }
    var tab by rememberSaveable { mutableStateOf(Tab.NOW) }
    // Повноекранний екран поверх вкладок: ADD_PLACE, NEW_PROFILE, profileKey(id) або null.
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }
    val addPlace = {
        addPlaceViewModel.reset()
        overlay = ADD_PLACE
    }
    val closeOverlay = {
        addPlaceViewModel.stopLocating()
        overlay = null
    }

    Screens(overlay, onCloseOverlay = closeOverlay) { shown ->
        when (shown) {
            null -> AppScaffold(tab, onTabChange = { tab = it }) { shownTab ->
                when (shownTab) {
                    Tab.NOW -> NowScreen(forecastViewModel, addPlace)
                    Tab.HOURS -> HoursScreen(forecastViewModel, addPlace)
                    Tab.SATELLITES -> SatellitesScreen(container.gnss)
                    Tab.SETTINGS -> SettingsScreen(settingsViewModel, addPlace, onEditProfile = { overlay = it })
                }
            }
            ADD_PLACE -> AddPlaceScreen(
                addPlaceViewModel,
                hasLocationPermission = container.gnss::hasPermission,
                onClose = closeOverlay,
            )
            else -> ProfileScreen(settingsViewModel, shown, onClose = closeOverlay)
        }
    }
}

/** Перехід між вкладками й повноекранними екранами з розгортанням кнопки в екран і передбачуваним «Назад». */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Screens(
    overlay: String?,
    onCloseOverlay: () -> Unit,
    content: @Composable (String?) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val back = rememberBackProgress(enabled = overlay != null, onBack = onCloseOverlay)
    SharedTransitionLayout(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        AnimatedContent(
            targetState = overlay,
            transitionSpec = {
                val enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), 0.94f)
                val exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.defaultSpatialSpec(), 0.94f)
                enter togetherWith exit
            },
            label = "screens",
        ) { shown ->
            CompositionLocalProvider(
                LocalSharedTransition provides this@SharedTransitionLayout,
                LocalScreenVisibility provides this@AnimatedContent,
            ) {
                Box(if (shown != null) Modifier.backGesture(back) else Modifier) { content(shown) }
            }
        }
    }
}

@Composable
internal fun AppScaffold(tab: Tab, onTabChange: (Tab) -> Unit, content: @Composable (Tab) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val saved = rememberSaveableStateHolder()
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 600.dp
    val back = rememberBackProgress(enabled = tab != Tab.NOW, onBack = { onTabChange(Tab.NOW) })
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        bottomBar = {
            ShortNavigationBar(
                arrangement = if (wide) ShortNavigationBarArrangement.Centered
                else ShortNavigationBarArrangement.EqualWeight,
            ) {
                Tab.entries.forEach {
                    ShortNavigationBarItem(
                        selected = it == tab,
                        onClick = {
                            if (it != tab) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onTabChange(it)
                        },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(stringResource(it.title), maxLines = 1) },
                        iconPosition = if (wide) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top,
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxSize().padding(padding),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally(motion.defaultSpatialSpec()) { it / 4 * direction } +
                    fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(
                        slideOutHorizontally(motion.defaultSpatialSpec()) { -it / 4 * direction } +
                            fadeOut(motion.fastEffectsSpec()),
                    )
            },
            label = "tabs",
        ) { shown ->
            Box(Modifier.fillMaxSize().then(if (shown != Tab.NOW) Modifier.backGesture(back) else Modifier)) {
                saved.SaveableStateProvider(shown) { content(shown) }
            }
        }
    }
}

/** Хід системного жесту «Назад»: 0 — спокій, 1 — кінець жесту. */
@Composable
private fun rememberBackProgress(enabled: Boolean, onBack: () -> Unit): Animatable<Float, *> {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { progress.snapTo(it.progress) }
            onBack()
            scope.launch { progress.animateTo(0f, spec) }
        } catch (e: CancellationException) {
            scope.launch { progress.animateTo(0f, spec) }
            throw e
        }
    }
    return progress
}

private fun Modifier.backGesture(progress: Animatable<Float, *>) = graphicsLayer {
    val value = progress.value
    scaleX = 1f - 0.1f * value
    scaleY = 1f - 0.1f * value
    if (value > 0f) {
        shape = RoundedCornerShape(32.dp * value.coerceAtMost(1f))
        clip = true
    }
}
