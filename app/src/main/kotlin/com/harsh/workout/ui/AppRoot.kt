package com.harsh.workout.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.harsh.workout.AppStore

object Routes {
    const val TODAY = "today"
    const val HISTORY = "history"
    const val PROGRESS = "progress"
    const val DETAIL = "detail/{id}"
    const val EXERCISE = "exercise/{id}"
    const val START = "start"
    const val WORKOUT = "workout/{id}"
    const val SUMMARY = "summary/{id}"
    const val PICKER = "picker/{mode}/{id}/{entry}"
    const val ROUTINE = "routine"
    const val SETTINGS = "settings"

    fun detail(id: Long) = "detail/$id"
    fun exercise(id: Long) = "exercise/$id"
    fun workout(id: Long) = "workout/$id"
    fun summary(id: Long) = "summary/$id"
}

/** What the exercise picker was opened for. */
enum class PickerMode { WORKOUT, REPLACE, ROUTINE }

fun NavHostController.picker(mode: PickerMode, id: Long = 0, entry: Int = 0) = navigate("picker/${mode.name}/$id/$entry")

/** Switches tab; Today stays underneath so Back returns to it. */
fun NavHostController.tab(route: String) = navigate(route) {
    popUpTo(Routes.TODAY)
    launchSingleTop = true
}

/** Leaves the workout flow and lands on Today. */
fun NavHostController.home() {
    popBackStack(Routes.TODAY, inclusive = false)
}

private val tabbed = mapOf(
    Routes.TODAY to 0,
    Routes.HISTORY to 1,
    Routes.DETAIL to 1,
    Routes.EXERCISE to 1,
    Routes.PROGRESS to 2,
)

@Composable
fun AppRoot(store: AppStore, nav: NavHostController = rememberNavController()) {
    CompositionLocalProvider(LocalAccent provides Color(store.data.settings.accent.argb)) {
        val entry by nav.currentBackStackEntryAsState()
        val tab = tabbed[entry?.destination?.route]
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(Palette.background).statusBarsPadding()) {
                NavHost(
                    navController = nav,
                    startDestination = Routes.TODAY,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    enterTransition = { fadeIn(tween(150)) },
                    exitTransition = { fadeOut(tween(100)) },
                    popEnterTransition = { fadeIn(tween(150)) },
                    popExitTransition = { fadeOut(tween(100)) },
                    sizeTransform = null,
                ) {
                    composable(Routes.TODAY) { TodayScreen(store, nav) }
                    composable(Routes.HISTORY) { HistoryScreen(store, nav) }
                    composable(Routes.PROGRESS) { ProgressScreen(store, nav) }
                    composable(Routes.DETAIL) { WorkoutDetailScreen(store, nav, it.id()) }
                    composable(Routes.EXERCISE) { ExerciseHistoryScreen(store, nav, it.id()) }
                    composable(Routes.START) { StartWorkoutScreen(store, nav) }
                    composable(Routes.WORKOUT) { WorkoutScreen(store, nav, it.id()) }
                    composable(Routes.SUMMARY) { SummaryScreen(store, nav, it.id()) }
                    composable(Routes.PICKER) {
                        PickerScreen(
                            store, nav,
                            mode = PickerMode.valueOf(it.arguments?.getString("mode") ?: PickerMode.WORKOUT.name),
                            targetId = it.id(),
                            entryIndex = it.arguments?.getString("entry")?.toIntOrNull() ?: 0,
                        )
                    }
                    composable(Routes.ROUTINE) { RoutineScreen(store, nav) }
                    composable(Routes.SETTINGS) { SettingsScreen(store, nav) }
                }
                if (tab != null) {
                    TabBar(tab) { nav.tab(listOf(Routes.TODAY, Routes.HISTORY, Routes.PROGRESS)[it]) }
                }
            }
            LogWeightSheet(store)
        }
    }
}

private fun androidx.navigation.NavBackStackEntry.id(): Long = arguments?.getString("id")?.toLongOrNull() ?: 0

@Composable
private fun TabBar(selected: Int, onSelect: (Int) -> Unit) {
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Row(
        Modifier.fillMaxWidth().background(Palette.background)
            .drawBehind { drawLine(Palette.hairline, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(top = 8.dp, bottom = max(24.dp, inset)),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        val tabs = listOf("Today" to Glyphs.HOME, "History" to Glyphs.CLOCK, "Progress" to Glyphs.BARS)
        tabs.forEachIndexed { i, (name, icon) ->
            val color = if (i == selected) LocalAccent.current else Palette.muted
            Column(
                Modifier.width(88.dp).height(52.dp).semantics { this.selected = i == selected }
                    .tap(RoundedCornerShape(14.dp)) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Glyph(icon, 22.dp, color, stroke = 1.8f)
                Label(name, 11, color = color, weight = Medium, line = 14)
            }
        }
    }
}
