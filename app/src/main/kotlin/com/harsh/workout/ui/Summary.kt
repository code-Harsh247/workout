package com.harsh.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Kind
import com.harsh.workout.core.NewPr
import com.harsh.workout.core.beats
import com.harsh.workout.core.dayText
import com.harsh.workout.core.dayTextPlain
import com.harsh.workout.core.doneSets
import com.harsh.workout.core.durationMinutes
import com.harsh.workout.core.plural
import com.harsh.workout.core.setLong
import com.harsh.workout.core.setShort
import com.harsh.workout.core.setWorkoutNote
import com.harsh.workout.core.thousands
import com.harsh.workout.core.timeRange
import com.harsh.workout.core.volumeKg
import com.harsh.workout.core.weightText

@Composable
fun SummaryScreen(store: AppStore, nav: NavHostController, workoutId: Long) {
    val data = store.data
    val workout = data.workout(workoutId)
    if (workout == null) {
        LaunchedEffect(Unit) { nav.home() }
        return
    }
    val unit = data.settings.unit
    var noting by rememberSaveable { mutableStateOf(false) }
    BackHandler { nav.home() }
    val date = store.date(workout.startedAt)

    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 16.dp),
            ) {
                Label("Workout complete", 13, color = LocalAccent.current, weight = SemiBold, line = 18)
                ScreenTitle(workout.name, Modifier.padding(top = 6.dp))
                Label(
                    "${date.dayText()} · ${timeRange(workout.startedAt, workout.endedAt ?: workout.startedAt, store.zone)}",
                    14, Modifier.padding(top = 6.dp), color = Palette.text3, line = 20,
                )

                Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Duration", "${workout.durationMinutes()}", Modifier.weight(1f), unit = "min")
                    StatTile("Volume", thousands(unit.fromKg(workout.volumeKg())), Modifier.weight(1f), unit = unit.label)
                    StatTile("Sets", "${workout.doneSets()}", Modifier.weight(1f))
                }

                val prs = store.records.newIn(workoutId)
                if (prs.isNotEmpty()) PrCard(store, prs)

                if (workout.note != null) {
                    SectionTitle("Note", Modifier.padding(top = 24.dp))
                    Label(workout.note.orEmpty(), 14, Modifier.padding(top = 8.dp), color = Palette.text2, line = 20)
                }

                SectionTitle("Exercises", Modifier.padding(top = 24.dp, bottom = 12.dp))
                workout.entries.forEachIndexed { i, entry ->
                    val exercise = data.exercise(entry.exerciseId)
                    val top = entry.sets.filter { it.done }.reduceOrNull { best, set ->
                        if (beats(exercise.kind, set, best)) set else best
                    }
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).bottomLine(i != workout.entries.lastIndex),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label(exercise.name, 15, Modifier.weight(1f), maxLines = 1)
                        Label(
                            buildAnnotatedString {
                                append("${plural(entry.sets.count { it.done }, "set")} · top ")
                                withStyle(SpanStyle(color = Palette.text2, fontFamily = Grotesk)) {
                                    if (top != null) append(setShort(exercise.kind, top, unit))
                                }
                            },
                            13, color = Palette.muted,
                        )
                    }
                }
            }

            Row(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryButton(
                    if (workout.note == null) "Add note" else "Edit note", Modifier.weight(1f), fill = Palette.surface,
                ) { noting = true }
                PrimaryButton("Done", Modifier.weight(2f)) { nav.home() }
            }
        }

        NoteSheet(
            visible = noting,
            context = "${workout.name} · ${date.dayTextPlain()}",
            initial = workout.note.orEmpty(),
            onDismiss = { noting = false },
        ) { note ->
            store.update { it.setWorkoutNote(workoutId, note) }
            noting = false
        }
    }
}

@Composable
private fun PrCard(store: AppStore, prs: List<NewPr>) {
    val unit = store.data.settings.unit
    Column(
        Modifier.padding(top = 16.dp).fillMaxWidth()
            .box(Palette.surface, 22.dp, LocalAccent.current, 1.5.dp).padding(18.dp),
    ) {
        Label(plural(prs.size, "new PR"), 13, color = LocalAccent.current, weight = SemiBold, line = 18)
        Column(Modifier.padding(top = 8.dp)) {
            prs.forEachIndexed { i, pr ->
                val exercise = store.data.exercise(pr.exerciseId)
                val old = pr.previous.set
                val oldText = if (exercise.kind == Kind.WEIGHTED) {
                    "${weightText(old.weight ?: 0.0, unit)} × ${old.reps}"
                } else {
                    setShort(exercise.kind, old, unit)
                }
                Row(
                    Modifier.fillMaxWidth().height(52.dp).bottomLine(i != prs.lastIndex, Palette.border),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(exercise.name, 15, Modifier.weight(1f), weight = Medium, maxLines = 1)
                    Column(horizontalAlignment = Alignment.End) {
                        Label(setLong(exercise.kind, pr.set, unit), 16, weight = SemiBold, line = 20, font = Grotesk)
                        Label("was $oldText", 12, color = Palette.muted, line = 16)
                    }
                }
            }
        }
    }
}
