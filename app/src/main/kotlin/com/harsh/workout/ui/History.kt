package com.harsh.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Kind
import com.harsh.workout.core.Workout
import com.harsh.workout.core.dayText
import com.harsh.workout.core.durationMinutes
import com.harsh.workout.core.exerciseHistory
import com.harsh.workout.core.monthDayText
import com.harsh.workout.core.plural
import com.harsh.workout.core.secondsText
import com.harsh.workout.core.setShort
import com.harsh.workout.core.setSpaced
import com.harsh.workout.core.thousands
import com.harsh.workout.core.timeRange
import com.harsh.workout.core.volumeKg
import com.harsh.workout.core.weightText
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(store: AppStore, nav: NavHostController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 28.dp)) {
        ScreenTitle("History")
        Segmented(listOf("Workouts", "Exercises"), tab, Modifier.padding(top = 16.dp)) { tab = it }
        when {
            store.data.finished.isEmpty() -> EmptyState(
                Glyphs.CLOCK, "No workouts yet", "Finished workouts show up here, with every set and PR.",
                "Start a workout",
            ) { nav.navigate(Routes.START) }
            tab == 0 -> WorkoutList(store, nav)
            else -> ExerciseList(store, nav)
        }
    }
}

@Composable
private fun WorkoutList(store: AppStore, nav: NavHostController) {
    val months = store.data.finished.asReversed().groupBy { YearMonth.from(store.date(it.startedAt)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        months.entries.forEachIndexed { monthIndex, (month, workouts) ->
            item(key = month.toString()) {
                Row(
                    Modifier.padding(top = if (monthIndex == 0) 20.dp else 24.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val name = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                    SectionTitle(
                        if (month.year == store.today().year) name else "$name ${month.year}",
                        Modifier.weight(1f),
                    )
                    Label(
                        "${plural(workouts.size, "workout")} · ${volumeText(store, workouts.sumOf { it.volumeKg() })}",
                        13, color = Palette.muted, line = 18,
                    )
                }
            }
            itemsIndexed(workouts, key = { _, w -> w.id }) { i, workout ->
                WorkoutRow(store, workout, last = i == workouts.lastIndex) { nav.navigate(Routes.detail(workout.id)) }
            }
        }
    }
}

@Composable
private fun WorkoutRow(store: AppStore, workout: Workout, last: Boolean, onClick: () -> Unit) {
    val date = store.date(workout.startedAt)
    val prs = store.records.newIn(workout.id).size
    Row(
        Modifier.fillMaxWidth().height(72.dp).bottomLine(!last).tap(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            Modifier.width(44.dp).height(52.dp).card(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Label(
                date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(), 10,
                color = Palette.muted, line = 12, spacing = 0.06f,
            )
            Label("${date.dayOfMonth}", 18, weight = SemiBold, line = 22, font = Grotesk)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(workout.name, 15, weight = Medium, line = 20, maxLines = 1)
            Label(
                "${plural(workout.entries.size, "exercise")} · ${workout.durationMinutes()} min", 13,
                color = Palette.muted, line = 18,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(volumeText(store, workout.volumeKg()), 13, color = Palette.text3, font = Grotesk, weight = Medium)
            if (prs > 0) {
                Label(plural(prs, "PR"), 11, color = LocalAccent.current, weight = SemiBold, spacing = 0.04f)
            }
        }
    }
}

@Composable
private fun ExerciseList(store: AppStore, nav: NavHostController) {
    val data = store.data
    var query by rememberSaveable { mutableStateOf("") }
    val best = store.records.best
    val done = data.exercises.filter { it.id in best }.sortedBy { it.name.lowercase() }
    val shown = done.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    TextBox(query, { query = it }, "Search your exercises", Modifier.padding(top = 16.dp), icon = Glyphs.SEARCH)
    Row(Modifier.padding(top = 20.dp, bottom = 8.dp)) {
        Label("${plural(done.size, "exercise")} · A–Z", 12, Modifier.weight(1f), color = Palette.muted, line = 16)
        Label("Current PR", 12, color = Palette.muted, line = 16)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        itemsIndexed(shown, key = { _, e -> e.id }) { i, exercise ->
            val set = best.getValue(exercise.id).set
            val text = if (exercise.kind == Kind.WEIGHTED) {
                setSpaced(exercise.kind, set, data.settings.unit)
            } else {
                setShort(exercise.kind, set, data.settings.unit)
            }
            Row(
                Modifier.fillMaxWidth().height(64.dp).bottomLine(i != shown.lastIndex)
                    .tap { nav.navigate(Routes.exercise(exercise.id)) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Label(exercise.name, 15, weight = Medium, line = 20, maxLines = 1)
                    Label("${exercise.muscle} · ${exercise.equipment}", 13, color = Palette.muted, line = 18)
                }
                Label(text, 15, font = Grotesk, weight = Medium)
                Glyph(Glyphs.CHEVRON, 16.dp, Palette.muted)
            }
        }
    }
}

@Composable
fun WorkoutDetailScreen(store: AppStore, nav: NavHostController, workoutId: Long) {
    val data = store.data
    val workout = data.workout(workoutId)
    if (workout == null) {
        LaunchedEffect(Unit) { if (nav.currentDestination?.route == Routes.DETAIL) nav.popBackStack() }
        return
    }
    val unit = data.settings.unit
    val prs = store.records.newIn(workoutId)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton({ nav.popBackStack() }, "Back to History")
            Spacer(Modifier.weight(1f))
            TextAction("Edit", Modifier.width(44.dp), size = 15) { nav.navigate(Routes.workout(workoutId)) }
        }
        Label(
            "${store.date(workout.startedAt).dayText()} · " +
                timeRange(workout.startedAt, workout.endedAt ?: workout.startedAt, store.zone),
            13, Modifier.padding(top = 12.dp), color = Palette.muted, line = 18,
        )
        ScreenTitle(workout.name, Modifier.padding(top = 4.dp), size = 30)
        if (workout.note != null) {
            Label(workout.note.orEmpty(), 14, Modifier.padding(top = 8.dp), color = Palette.text2, line = 20)
        }

        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Duration", "${workout.durationMinutes()}", Modifier.weight(1f), unit = "min")
            StatTile("Volume", thousands(unit.fromKg(workout.volumeKg())), Modifier.weight(1f), unit = unit.label)
            StatTile(
                "PRs", "${prs.size}", Modifier.weight(1f),
                valueColor = if (prs.isEmpty()) Palette.text else LocalAccent.current,
            )
        }

        Column(Modifier.padding(top = 20.dp)) {
            workout.entries.forEachIndexed { entryIndex, entry ->
                val exercise = data.exercise(entry.exerciseId)
                val pr = prs.firstOrNull { it.entryIndex == entryIndex }
                Column(
                    Modifier.fillMaxWidth().bottomLine(entryIndex != workout.entries.lastIndex)
                        .tap { nav.navigate(Routes.exercise(exercise.id)) }
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(exercise.name, 15, Modifier.weight(1f), weight = SemiBold, line = 20)
                        if (pr != null) {
                            Label("PR", 11, color = LocalAccent.current, weight = SemiBold, spacing = 0.04f)
                        }
                    }
                    if (entry.note != null) {
                        Label(entry.note.orEmpty(), 13, color = Palette.text3, line = 18)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        entry.sets.forEachIndexed { setIndex, set ->
                            if (set.done) SetChip(setSpaced(exercise.kind, set, unit), outlined = pr?.setIndex == setIndex)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExerciseHistoryScreen(store: AppStore, nav: NavHostController, exerciseId: Long) {
    val data = store.data
    val exercise = data.exercise(exerciseId)
    val unit = data.settings.unit
    val history = exerciseHistory(data, exerciseId, store.records, store.zone)
    val values = history.weeks.mapNotNull { it.value }

    fun chartText(value: Double): String = when (exercise.kind) {
        Kind.WEIGHTED -> "${unit.fromKg(value).roundToInt()} ${unit.label}"
        Kind.BODYWEIGHT -> "${value.roundToInt()} reps"
        Kind.TIMED -> secondsText(value.roundToInt())
    }
    val chartName = when (exercise.kind) {
        Kind.WEIGHTED -> "Estimated 1RM"
        Kind.BODYWEIGHT -> "Most reps"
        Kind.TIMED -> "Longest hold"
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
    ) {
        item {
            BackButton({ nav.popBackStack() })
            ScreenTitle(exercise.name, Modifier.padding(top = 12.dp), size = 30)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(exercise.muscle, exercise.equipment).forEach {
                    Box(
                        Modifier.height(24.dp).box(Palette.surface2, 12.dp).padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Label(it, 12, color = Palette.text2) }
                }
            }

            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val record = history.record?.set
                Tile(
                    "Best set",
                    record?.let {
                        when (exercise.kind) {
                            Kind.WEIGHTED -> "${weightText(it.weight ?: 0.0, unit)}×${it.reps}"
                            Kind.BODYWEIGHT -> "${it.reps}"
                            Kind.TIMED -> secondsText(it.seconds ?: 0)
                        }
                    } ?: "—",
                    when (exercise.kind) {
                        Kind.WEIGHTED -> "${unit.label} × reps"
                        Kind.BODYWEIGHT -> "reps"
                        Kind.TIMED -> "time"
                    },
                    Modifier.weight(1f),
                )
                if (exercise.kind == Kind.WEIGHTED) {
                    val gain = if (values.size < 2) null
                    else (unit.fromKg(values.last()).roundToInt() - unit.fromKg(values.first()).roundToInt())
                    Tile(
                        "Est. 1RM",
                        if (values.isEmpty()) "—" else chartText(values.max()),
                        gain?.let { "${if (it >= 0) "+" else ""}$it in 8 wks" } ?: "last 8 weeks",
                        Modifier.weight(1f),
                        accentFooter = gain != null && gain > 0,
                    )
                }
                val first = history.sessions.lastOrNull()?.let { store.date(it.workout.startedAt) }
                Tile(
                    "Sessions", "${history.sessions.size}",
                    first?.let {
                        val month = it.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                        if (it.year == store.today().year) "since $month" else "since ${it.year}"
                    } ?: "none yet",
                    Modifier.weight(1f),
                )
            }

            if (values.isNotEmpty()) {
                Column(Modifier.padding(top = 20.dp).fillMaxWidth().card().padding(20.dp)) {
                    Label(chartName, 14, weight = SemiBold, line = 20)
                    Label("Weekly best, last 8 weeks", 12, Modifier.padding(top = 2.dp), color = Palette.text3, line = 16)
                    val min = values.min()
                    val span = values.max() - min
                    val lastFilled = history.weeks.indexOfLast { it.value != null }
                    val description = "$chartName from ${chartText(values.first())} to ${chartText(values.last())} over 8 weeks"
                    Row(
                        Modifier.padding(top = 16.dp).fillMaxWidth().height(120.dp)
                            .semantics { contentDescription = description },
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        history.weeks.forEachIndexed { i, week ->
                            // Bars start at 40dp so small gains stay visible; empty weeks are stubs.
                            val value = week.value
                            val height = when {
                                value == null -> 4.dp
                                span <= 0.0 -> 80.dp
                                else -> (40 + (value - min) / span * 80).dp
                            }
                            Box(
                                Modifier.weight(1f).height(height).box(
                                    if (i == lastFilled) LocalAccent.current else Palette.bar,
                                    if (value == null) 2.dp else 6.dp,
                                ),
                            )
                        }
                    }
                    Row(Modifier.padding(top = 8.dp)) {
                        Label(history.weeks.first().date.monthDayText(), 11, Modifier.weight(1f), color = Palette.muted, line = 14)
                        Label(history.weeks.last().date.monthDayText(), 11, color = Palette.muted, line = 14)
                    }
                }
            }

            SectionTitle("Sessions", Modifier.padding(top = 24.dp, bottom = 12.dp))
            if (history.sessions.isEmpty()) {
                Label("Log this exercise to see your sessions here.", 14, color = Palette.text3, line = 20)
            }
        }
        items(history.sessions, key = { it.workout.id }) { session ->
            Column(
                Modifier.padding(bottom = 10.dp).fillMaxWidth().card(18.dp)
                    .tap { nav.navigate(Routes.detail(session.workout.id)) }.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(store.date(session.workout.startedAt).dayText(), 14, Modifier.weight(1f), weight = SemiBold, line = 20)
                    Label(
                        if (session.newBest) "New best" else plural(session.sets.size, "set"), 12,
                        color = if (session.newBest) LocalAccent.current else Palette.muted, line = 16,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    session.sets.forEach { SetChip(setSpaced(exercise.kind, it, unit)) }
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, footer: String, modifier: Modifier, accentFooter: Boolean = false) =
    Column(modifier.card(18.dp).padding(14.dp)) {
        Label(label, 11, color = Palette.muted, line = 14)
        Label(value, 20, Modifier.padding(top = 6.dp), weight = SemiBold, line = 24, font = Grotesk, maxLines = 1)
        Label(
            footer, 11, Modifier.padding(top = 2.dp),
            color = if (accentFooter) LocalAccent.current else Palette.muted, line = 14, maxLines = 1,
        )
    }
