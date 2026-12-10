package com.harsh.workout.ui

import android.widget.Toast
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Routine
import com.harsh.workout.core.Workout
import com.harsh.workout.core.countInLastDays
import com.harsh.workout.core.dayText
import com.harsh.workout.core.dayTextPlain
import com.harsh.workout.core.doneSets
import com.harsh.workout.core.durationMinutes
import com.harsh.workout.core.estimatedMinutes
import com.harsh.workout.core.longText
import com.harsh.workout.core.nextRoutineId
import com.harsh.workout.core.plural
import com.harsh.workout.core.startWorkout
import com.harsh.workout.core.thousands
import com.harsh.workout.core.totalSets
import com.harsh.workout.core.volumeKg
import com.harsh.workout.core.weekStartOf
import com.harsh.workout.core.weekStreak
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Starts (or resumes) a workout and opens it. */
fun begin(store: AppStore, nav: NavHostController, routineId: Long?) {
    var id = 0L
    store.update { data -> data.startWorkout(routineId, store.now()).also { id = it.second }.first }
    nav.navigate(Routes.workout(id)) { popUpTo(Routes.TODAY) }
}

/** Opens the editor on a routine, or on a new one when [routine] is null. */
fun editRoutine(store: AppStore, nav: NavHostController, routine: Routine?) {
    store.routineDraft = routine ?: Routine(store.data.nextRoutineId(), "New routine", emptyList())
    nav.navigate(Routes.ROUTINE)
}

fun volumeText(store: AppStore, volumeKg: Double): String {
    val unit = store.data.settings.unit
    return "${thousands(unit.fromKg(volumeKg))} ${unit.label}"
}

@Composable
fun TodayScreen(store: AppStore, nav: NavHostController) {
    val data = store.data
    val today = store.today()
    val dates = data.finished.map { store.date(it.startedAt) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Label(today.longText(), 13, color = Palette.muted, line = 18)
                ScreenTitle("Today")
            }
            Box(
                Modifier.size(44.dp).box(Palette.surface, 22.dp, Palette.border).tap(CircleShape) {
                    nav.navigate(Routes.SETTINGS)
                },
                contentAlignment = Alignment.Center,
            ) {
                val initial = data.settings.name.trim().take(1).uppercase()
                if (initial.isEmpty()) Glyph(Glyphs.PERSON, 20.dp, description = "Profile and settings")
                else Label(initial, 15, weight = SemiBold, font = Grotesk)
            }
        }

        val start = weekStartOf(today, data.settings.weekStart)
        val trained = dates.toSet()
        Row(Modifier.fillMaxWidth()) {
            for (offset in 0L..6L) {
                val day = start.plusDays(offset)
                val isToday = day == today
                val done = day in trained
                val accent = LocalAccent.current
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Label(
                        day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), 12,
                        color = if (isToday) Palette.text else Palette.muted,
                        weight = if (isToday) SemiBold else Regular, line = 16,
                    )
                    Box(
                        Modifier.size(36.dp).box(
                            if (done) accent else Color.Transparent, 18.dp,
                            if (isToday && !done) accent else null, 1.5.dp,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Label(
                            day.dayOfMonth.toString(), 13,
                            color = when {
                                done -> Palette.background
                                isToday -> Palette.text
                                else -> Palette.muted
                            },
                            weight = if (done || isToday) SemiBold else Regular,
                        )
                    }
                }
            }
        }

        val active = data.active
        val scheduled = data.routine(data.settings.schedule[today.dayOfWeek])
        when {
            active != null -> ActiveCard(store, nav, active)
            scheduled != null -> PlanCard(store, nav, scheduled)
            data.routines.isNotEmpty() -> RestCard(nav)
            else -> FirstRunCard(store, nav)
        }

        if (data.finished.isEmpty()) {
            Label(
                "Your streak and recent workouts will appear here.", 13,
                Modifier.fillMaxWidth().padding(top = 4.dp), color = Palette.muted, line = 18, align = TextAlign.Center,
            )
        } else {
            val streak = weekStreak(dates, today, data.settings.weekStart)
            val recentCount = countInLastDays(dates, today, 7)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    "Week streak", "$streak", Modifier.weight(1f),
                    unit = if (streak == 1) "week" else "weeks", large = true,
                )
                StatTile(
                    "Last 7 days", "$recentCount", Modifier.weight(1f),
                    unit = if (recentCount == 1) "workout" else "workouts", large = true,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Recent", Modifier.weight(1f))
                    Box(
                        Modifier.width(56.dp).requiredHeight(44.dp)
                            .tap(RoundedCornerShape(8.dp)) { nav.tab(Routes.HISTORY) },
                        contentAlignment = Alignment.CenterEnd,
                    ) { Label("See all", 13, color = Palette.text3) }
                }
                Column {
                    val recent = data.finished.asReversed().take(2)
                    recent.forEachIndexed { i, workout -> RecentRow(store, nav, workout, last = i == recent.lastIndex) }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(store: AppStore, nav: NavHostController, workout: Workout, last: Boolean) = Row(
    Modifier.fillMaxWidth().height(64.dp).bottomLine(!last).tap { nav.navigate(Routes.detail(workout.id)) },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    Box(Modifier.size(44.dp).card(14.dp), contentAlignment = Alignment.Center) {
        Glyph(Glyphs.DUMBBELL, color = Palette.text2, stroke = 1.8f)
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(workout.name, 15, weight = Medium, line = 20, maxLines = 1)
        Label(
            "${store.date(workout.startedAt).dayText()} · ${workout.durationMinutes()} min", 13,
            color = Palette.muted, line = 18,
        )
    }
    Label(volumeText(store, workout.volumeKg()), 13, color = Palette.text3, font = Grotesk, weight = Medium)
}

@Composable
private fun CardColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().card().padding(20.dp), content = content)

@Composable
private fun CardTitle(text: String) =
    Label(text, 24, Modifier.padding(top = 8.dp), weight = SemiBold, line = 30, font = Grotesk, spacing = -0.01f)

@Composable
private fun PlanCard(store: AppStore, nav: NavHostController, routine: Routine) = CardColumn {
    val data = store.data
    Row(Modifier.fillMaxWidth().height(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Eyebrow("Today’s plan", Modifier.weight(1f))
        // Taller than its row so the touch target stays 44dp without moving anything.
        Box(
            Modifier.width(44.dp).requiredHeight(44.dp).tap(RoundedCornerShape(8.dp)) {
                editRoutine(store, nav, routine)
            },
            contentAlignment = Alignment.Center,
        ) { Label("Edit", 13, color = Palette.text3) }
    }
    CardTitle(routine.name)
    val last = data.finished.lastOrNull { it.routineId == routine.id }
    val lastText = last?.let {
        val date = store.date(it.startedAt)
        val days = ChronoUnit.DAYS.between(date, store.today())
        val label = if (days < 7) date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) else date.dayTextPlain()
        " · last done $label"
    }.orEmpty()
    Label(
        "${plural(routine.items.size, "exercise")} · ~${estimatedMinutes(routine, data.finished)} min$lastText",
        14, Modifier.padding(top = 6.dp), color = Palette.text3, line = 20,
    )
    Label(
        routine.items.joinToString(" · ") { data.exercise(it.exerciseId).name }, 14,
        Modifier.padding(top = 16.dp), color = Palette.text2, line = 20,
    )
    Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton("Start workout", Modifier.weight(1.6f), height = 52.dp, icon = Glyphs.PLAY) {
            begin(store, nav, routine.id)
        }
        SecondaryButton("Other workout", Modifier.weight(1f), height = 52.dp, size = 14) { nav.navigate(Routes.START) }
    }
}

@Composable
private fun ActiveCard(store: AppStore, nav: NavHostController, workout: Workout) = CardColumn {
    Eyebrow("In progress")
    CardTitle(workout.name)
    Label(
        "${workout.doneSets()} of ${plural(workout.totalSets(), "set")} done · ${workout.durationMinutes(store.now())} min",
        14, Modifier.padding(top = 6.dp), color = Palette.text3, line = 20,
    )
    PrimaryButton("Resume workout", Modifier.padding(top = 20.dp).fillMaxWidth(), height = 52.dp, icon = Glyphs.PLAY) {
        nav.navigate(Routes.workout(workout.id))
    }
}

@Composable
private fun RestCard(nav: NavHostController) = CardColumn {
    Eyebrow("Today’s plan")
    CardTitle("Rest day")
    Label(
        "Nothing is scheduled today. Set your week in Settings to see a plan here.", 14,
        Modifier.padding(top = 8.dp), color = Palette.text3, line = 20,
    )
    PrimaryButton("Start a workout", Modifier.padding(top = 20.dp).fillMaxWidth(), height = 52.dp, icon = Glyphs.PLAY) {
        nav.navigate(Routes.START)
    }
}

@Composable
private fun FirstRunCard(store: AppStore, nav: NavHostController) = CardColumn {
    Eyebrow("Get started")
    CardTitle("No routine yet")
    Label(
        "Make a routine and today’s plan shows up here. Or start an empty workout and add exercises as you go.",
        14, Modifier.padding(top = 8.dp), color = Palette.text3, line = 20,
    )
    Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton("Create routine", Modifier.weight(1.3f), height = 52.dp) { editRoutine(store, nav, null) }
        SecondaryButton("Empty workout", Modifier.weight(1f), height = 52.dp, size = 14) { begin(store, nav, null) }
    }
}

@Composable
fun StartWorkoutScreen(store: AppStore, nav: NavHostController) {
    val data = store.data
    val context = LocalContext.current
    val todays = data.settings.schedule[store.today().dayOfWeek]
    fun start(routineId: Long?) {
        if (data.active != null) {
            Toast.makeText(context, "Resuming the workout already in progress", Toast.LENGTH_SHORT).show()
        }
        begin(store, nav, routineId)
    }
    Column(
        Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
    ) {
        BackButton({ nav.popBackStack() }, "Back to Today")
        ScreenTitle("Start a workout", Modifier.padding(top = 12.dp), size = 26)

        Row(
            Modifier.padding(top = 20.dp).fillMaxWidth().height(68.dp).card(18.dp)
                .tap(RoundedCornerShape(18.dp)) { start(null) }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(40.dp).box(Palette.surface2, 12.dp), contentAlignment = Alignment.Center) {
                Glyph(Glyphs.PLUS, 18.dp)
            }
            Column {
                Label("Empty workout", 15, weight = SemiBold, line = 20)
                Label("Add exercises as you go", 13, color = Palette.muted, line = 18)
            }
        }

        Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Your routines", Modifier.weight(1f))
            Label("${data.routines.size}", 12, color = Palette.muted, line = 16)
        }

        Column(Modifier.padding(top = 12.dp)) {
            data.routines.forEachIndexed { i, routine ->
                val last = data.finished.lastOrNull { it.routineId == routine.id }
                val lastText = last?.let { "last done ${store.date(it.startedAt).dayTextPlain()}" } ?: "not done yet"
                Row(
                    Modifier.fillMaxWidth().height(72.dp).bottomLine(i != data.routines.lastIndex)
                        .clip(RoundedCornerShape(4.dp))
                        .combinedClickable(
                            onClickLabel = "Start",
                            onLongClickLabel = "Edit",
                            onLongClick = { editRoutine(store, nav, routine) },
                            onClick = { start(routine.id) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Label(routine.name, 15, weight = Medium, line = 20, maxLines = 1)
                            if (routine.id == todays) {
                                Box(
                                    Modifier.height(20.dp).box(LocalAccent.current, 10.dp).padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Label("Today", 11, color = Palette.background, weight = SemiBold, line = 14) }
                            }
                        }
                        Label(
                            "${plural(routine.items.size, "exercise")} · $lastText", 13,
                            color = Palette.muted, line = 18,
                        )
                    }
                    Glyph(Glyphs.PLAY, 18.dp, Palette.text3, filled = true)
                }
            }
        }

        DashedButton("New routine", Modifier.padding(top = 12.dp)) { editRoutine(store, nav, null) }
        if (data.routines.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Label(
                "Hold a routine to edit it", 12, Modifier.fillMaxWidth(),
                color = Palette.muted, line = 16, align = TextAlign.Center,
            )
        }
    }
}
