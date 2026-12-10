package com.harsh.workout.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Exercise
import com.harsh.workout.core.Kind
import com.harsh.workout.core.RoutineItem
import com.harsh.workout.core.addExercise
import com.harsh.workout.core.addExercisesToWorkout
import com.harsh.workout.core.equipmentTypes
import com.harsh.workout.core.muscles
import com.harsh.workout.core.plural
import com.harsh.workout.core.replaceExercise
import com.harsh.workout.core.setLong

@Composable
fun PickerScreen(store: AppStore, nav: NavHostController, mode: PickerMode, targetId: Long, entryIndex: Int) {
    val data = store.data
    val existing: Set<Long> = if (mode == PickerMode.ROUTINE) {
        store.routineDraft?.items.orEmpty().map { it.exerciseId }.toSet()
    } else {
        data.workout(targetId)?.entries.orEmpty().map { it.exerciseId }.toSet()
    }
    var query by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf("All") }
    var picked by rememberSaveable { mutableStateOf(longArrayOf()) }
    var creating by rememberSaveable { mutableStateOf(false) }

    fun toggle(id: Long) {
        picked = when {
            id in picked -> picked.filter { it != id }.toLongArray()
            mode == PickerMode.REPLACE -> longArrayOf(id)
            else -> picked + id
        }
    }

    fun confirm() {
        val ids = picked.toList()
        when (mode) {
            PickerMode.WORKOUT -> store.update { it.addExercisesToWorkout(targetId, ids) }
            PickerMode.REPLACE -> store.update { it.replaceExercise(targetId, entryIndex, ids.first()) }
            PickerMode.ROUTINE -> store.routineDraft = store.routineDraft?.let { draft ->
                draft.copy(items = draft.items + ids.map { RoutineItem(it, 3, 8, 10) })
            }
        }
        nav.popBackStack()
    }

    val filtered = data.exercises
        .filter { muscle == "All" || it.muscle == muscle }
        .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
        .sortedBy { it.name.lowercase() }
    val recent = if (query.isNotBlank() || muscle != "All") emptyList() else {
        data.finished.asReversed().asSequence()
            .flatMap { it.entries.asSequence() }
            .map { it.exerciseId }
            .distinct()
            .filter { it !in existing }
            .take(3)
            .map { data.exercise(it) }
            .toList()
    }
    val best = store.records.best

    @Composable
    fun row(exercise: Exercise, last: Boolean) {
        val added = exercise.id in existing
        val selected = exercise.id in picked
        val record = best[exercise.id]
        val detail = "${exercise.muscle} · ${exercise.equipment}" +
            (record?.let { " · PR ${setLong(exercise.kind, it.set, data.settings.unit)}" } ?: "")
        Row(
            Modifier.fillMaxWidth().height(60.dp).bottomLine(!last)
                .tap(enabled = !added) { toggle(exercise.id) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(40.dp).card(12.dp), contentAlignment = Alignment.Center) {
                Glyph(Glyphs.DUMBBELL, 18.dp, Palette.text2, 1.8f)
            }
            Column(Modifier.weight(1f)) {
                Label(
                    exercise.name, 15, color = if (added) Palette.text3 else Palette.text,
                    weight = Medium, line = 20, maxLines = 1,
                )
                Label(detail, 13, color = Palette.muted, line = 18, maxLines = 1)
            }
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                when {
                    added -> Label("Added", 12, color = Palette.muted)
                    selected -> Box(Modifier.size(30.dp).box(LocalAccent.current, 15.dp), contentAlignment = Alignment.Center) {
                        Glyph(Glyphs.CHECK, 16.dp, Palette.background, 2.6f, description = "${exercise.name} selected")
                    }
                    else -> Box(
                        Modifier.size(30.dp).box(Color.Transparent, 15.dp, Palette.borderStrong, 1.5.dp),
                        contentAlignment = Alignment.Center,
                    ) { Glyph(Glyphs.PLUS, 14.dp, Palette.text3, 2.4f, description = "Add ${exercise.name}") }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            Row(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp).height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterStart) {
                    TextAction("Cancel", size = 15) { nav.popBackStack() }
                }
                Label(
                    if (mode == PickerMode.REPLACE) "Replace exercise" else "Add exercise", 16, Modifier.weight(1f),
                    weight = SemiBold, line = 22, align = TextAlign.Center,
                )
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                    TextAction("New", size = 15) { creating = true }
                }
            }
            TextBox(
                query, { query = it }, "Search exercises",
                Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp), icon = Glyphs.SEARCH,
            )
            // No scrollbar: the chips simply run off the edge.
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (listOf("All") + muscles).forEach { name -> Pill(name, name == muscle) { muscle = name } }
            }

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 16.dp),
            ) {
                if (recent.isNotEmpty()) {
                    item { Eyebrow("Recent", Modifier.padding(top = 20.dp, bottom = 8.dp)) }
                    itemsIndexed(recent) { i, exercise -> row(exercise, i == recent.lastIndex) }
                }
                item { Eyebrow("All exercises", Modifier.padding(top = 20.dp, bottom = 8.dp)) }
                itemsIndexed(filtered) { i, exercise -> row(exercise, i == filtered.lastIndex) }
                if (filtered.isEmpty()) {
                    item { Label("No matches. Tap New to create it.", 14, color = Palette.text3, line = 20) }
                }
            }

            if (picked.isNotEmpty()) {
                Box(
                    Modifier.fillMaxWidth().bottomLine(false).padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
                ) {
                    PrimaryButton(
                        if (mode == PickerMode.REPLACE) "Replace exercise" else "Add ${plural(picked.size, "exercise")}",
                        Modifier.fillMaxWidth(), onClick = ::confirm,
                    )
                }
            }
        }

        NewExerciseSheet(creating, query, onDismiss = { creating = false }) { name, equipment, group, kind ->
            var id = 0L
            store.update { d -> d.addExercise(name, equipment, group, kind).also { id = it.second }.first }
            if (id !in existing && id !in picked) toggle(id)
            query = ""
            muscle = "All"
            creating = false
        }
    }
}

@Composable
private fun NewExerciseSheet(
    visible: Boolean,
    suggestion: String,
    onDismiss: () -> Unit,
    onCreate: (name: String, equipment: String, muscle: String, kind: Kind) -> Unit,
) = Sheet(visible, onDismiss) {
    var name by remember(visible) { mutableStateOf(suggestion.trim()) }
    var muscle by remember(visible) { mutableStateOf(muscles.first()) }
    var equipment by remember(visible) { mutableStateOf(equipmentTypes.first()) }
    var kind by remember(visible) { mutableStateOf(Kind.WEIGHTED) }

    SheetTitle("New exercise")
    TextBox(name, { name = it }, "Name", Modifier.padding(top = 16.dp), focus = true)

    @Composable
    fun choices(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
        Label(title, 12, Modifier.padding(top = 16.dp, bottom = 8.dp), color = Palette.muted, line = 16)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { Pill(it, it == selected) { onSelect(it) } }
        }
    }
    choices("Muscle", muscles, muscle) { muscle = it }
    choices("Equipment", equipmentTypes, equipment) { equipment = it }

    Label("Logged as", 12, Modifier.padding(top = 16.dp, bottom = 8.dp), color = Palette.muted, line = 16)
    Segmented(listOf("Weight × reps", "Reps", "Time"), kind.ordinal) { kind = Kind.entries[it] }

    PrimaryButton("Create exercise", Modifier.padding(top = 24.dp).fillMaxWidth()) {
        if (name.isNotBlank()) onCreate(name, equipment, muscle, kind)
    }
}
