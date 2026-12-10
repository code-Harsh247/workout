package com.harsh.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Kind
import com.harsh.workout.core.Routine
import com.harsh.workout.core.RoutineItem
import com.harsh.workout.core.deleteRoutine
import com.harsh.workout.core.estimatedMinutes
import com.harsh.workout.core.moved
import com.harsh.workout.core.plural
import com.harsh.workout.core.saveRoutine

private val presets = listOf(3 to 5, 6 to 8, 8 to 10, 10 to 12, 12 to 15)

private enum class RoutineSheet { NONE, RENAME, REPS, DELETE }

@Composable
fun RoutineScreen(store: AppStore, nav: NavHostController) {
    val draft = store.routineDraft
    if (draft == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val data = store.data
    val saved = data.routine(draft.id) != null
    var expanded by rememberSaveable { mutableStateOf(draft.items.firstOrNull()?.exerciseId) }
    var ranging by rememberSaveable { mutableStateOf<Long?>(null) }
    var sheet by rememberSaveable { mutableStateOf(RoutineSheet.NONE) }

    fun change(next: Routine) {
        store.routineDraft = next
    }

    fun changeItem(exerciseId: Long, edit: (RoutineItem) -> RoutineItem) {
        val current = store.routineDraft ?: return
        change(current.copy(items = current.items.map { if (it.exerciseId == exerciseId) edit(it) else it }))
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
        ) {
            Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterStart) {
                    TextAction("Cancel", size = 15) { nav.popBackStack() }
                }
                Label(
                    if (saved) "Edit routine" else "New routine", 16, Modifier.weight(1f),
                    weight = SemiBold, line = 22, align = TextAlign.Center,
                )
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                    TextAction("Save", color = LocalAccent.current, size = 15, weight = SemiBold) {
                        store.update { it.saveRoutine(draft) }
                        nav.popBackStack()
                    }
                }
            }

            Row(Modifier.padding(top = 20.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(
                    draft.name, 26, Modifier.weight(1f), weight = SemiBold, line = 32, font = Grotesk,
                    spacing = -0.01f, maxLines = 1,
                )
                TextAction("Rename") { sheet = RoutineSheet.RENAME }
            }
            Label(
                "${plural(draft.items.size, "exercise")} · ${plural(draft.items.sumOf { it.sets }, "set")} · " +
                    "~${estimatedMinutes(draft, data.finished)} min",
                13, Modifier.padding(top = 4.dp), color = Palette.muted, line = 18,
            )

            Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Exercises", Modifier.weight(1f))
                if (draft.items.size > 1) Label("Drag to reorder", 12, color = Palette.muted, line = 16)
            }

            ReorderColumn(
                draft.items,
                id = { it.exerciseId },
                spacing = 8.dp,
                modifier = Modifier.padding(top = 12.dp),
                onMove = { from, to ->
                    store.routineDraft?.let { change(it.copy(items = it.items.moved(from, to))) }
                },
            ) { _, item, handle ->
                val exercise = data.exercise(item.exerciseId)
                val open = expanded == item.exerciseId
                val timed = exercise.kind == Kind.TIMED
                Column(
                    Modifier.fillMaxWidth()
                        .box(Palette.surface, 18.dp, if (open) Palette.borderStrong else Palette.hairline),
                ) {
                    Row(
                        Modifier.height(64.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(handle.size(44.dp), contentAlignment = Alignment.Center) {
                            Glyph(Glyphs.GRIP, 16.dp, Palette.muted, filled = true, description = "Reorder ${exercise.name}")
                        }
                        Column(Modifier.weight(1f).tap { expanded = if (open) null else item.exerciseId }) {
                            Label(exercise.name, 15, weight = Medium, line = 20, maxLines = 1)
                            Label(
                                plural(item.sets, "set") + if (timed) "" else " · ${item.repMin}–${item.repMax} reps",
                                13, color = Palette.muted, line = 18,
                            )
                        }
                        Box(
                            Modifier.size(44.dp).tap(RoundedCornerShape(12.dp)) {
                                expanded = if (open) null else item.exerciseId
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Glyph(
                                if (open) Glyphs.UP else Glyphs.DOWN, 18.dp, Palette.text3,
                                description = "${if (open) "Collapse" else "Edit"} ${exercise.name}",
                            )
                        }
                    }
                    if (open) {
                        Row(
                            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Label("Sets", 11, color = Palette.muted, line = 14)
                                Row(
                                    Modifier.fillMaxWidth().height(44.dp).box(Palette.background, 12.dp, Palette.border),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SmallStep(Glyphs.MINUS, "One set fewer") {
                                        changeItem(item.exerciseId) { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) }
                                    }
                                    Label(
                                        "${item.sets}", 17, Modifier.weight(1f), weight = SemiBold,
                                        font = Grotesk, align = TextAlign.Center,
                                    )
                                    SmallStep(Glyphs.PLUS, "One set more") {
                                        changeItem(item.exerciseId) { it.copy(sets = (it.sets + 1).coerceAtMost(20)) }
                                    }
                                }
                            }
                            if (!timed) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Label("Rep range", 11, color = Palette.muted, line = 14)
                                    Box(
                                        Modifier.fillMaxWidth().height(44.dp)
                                            .box(Palette.background, 12.dp, Palette.border)
                                            .tap(RoundedCornerShape(12.dp)) {
                                                ranging = item.exerciseId
                                                sheet = RoutineSheet.REPS
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Label("${item.repMin} – ${item.repMax}", 17, weight = SemiBold, font = Grotesk)
                                    }
                                }
                            }
                        }
                        TextAction(
                            "Remove", Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            color = Palette.danger,
                        ) {
                            change(draft.copy(items = draft.items.filter { it.exerciseId != item.exerciseId }))
                        }
                    }
                }
            }

            DashedButton("Add exercise", Modifier.padding(top = 12.dp)) { nav.picker(PickerMode.ROUTINE) }

            if (saved) {
                TextAction(
                    "Delete routine", Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp).width(150.dp),
                    color = Palette.danger, size = 14, weight = Medium,
                ) { sheet = RoutineSheet.DELETE }
            }
        }

        Sheet(sheet == RoutineSheet.RENAME, { sheet = RoutineSheet.NONE }) {
            var name by remember(sheet) { mutableStateOf(draft.name) }
            fun apply() {
                if (name.isNotBlank()) change(draft.copy(name = name.trim()))
                sheet = RoutineSheet.NONE
            }
            SheetTitle("Rename routine")
            TextBox(name, { name = it }, "Routine name", Modifier.padding(top = 16.dp), focus = true, onDone = ::apply)
            PrimaryButton("Done", Modifier.padding(top = 24.dp).fillMaxWidth(), onClick = ::apply)
        }

        val item = draft.items.firstOrNull { it.exerciseId == ranging }
        Sheet(sheet == RoutineSheet.REPS && item != null, { sheet = RoutineSheet.NONE }) {
            if (item == null) return@Sheet
            val isPreset = (item.repMin to item.repMax) in presets
            SheetTitle("Rep range", "${data.exercise(item.exerciseId).name} · ${plural(item.sets, "set")}")
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (presets + listOf(null)).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { preset ->
                            val selected = if (preset == null) !isPreset else (item.repMin to item.repMax) == preset
                            val accent = LocalAccent.current
                            Box(
                                Modifier.weight(1f).height(52.dp)
                                    .box(
                                        if (selected) accent.copy(alpha = 0.1f) else Palette.surface2, 14.dp,
                                        if (selected) accent else Palette.border,
                                    )
                                    .tap(RoundedCornerShape(14.dp), enabled = preset != null) {
                                        if (preset != null) {
                                            changeItem(item.exerciseId) { it.copy(repMin = preset.first, repMax = preset.second) }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val color = if (selected) accent else Palette.text
                                if (preset == null) Label("Custom", 14, color = color, weight = Medium)
                                else Label("${preset.first} – ${preset.second}", 17, color = color, weight = SemiBold, font = Grotesk)
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RepStepper("Min reps", "min reps", item.repMin, Modifier.weight(1f)) { delta ->
                    changeItem(item.exerciseId) {
                        val min = (it.repMin + delta).coerceIn(1, 100)
                        it.copy(repMin = min, repMax = maxOf(it.repMax, min))
                    }
                }
                RepStepper("Max reps", "max reps", item.repMax, Modifier.weight(1f)) { delta ->
                    changeItem(item.exerciseId) {
                        val max = (it.repMax + delta).coerceIn(1, 100)
                        it.copy(repMax = max, repMin = minOf(it.repMin, max))
                    }
                }
            }
            PrimaryButton("Done", Modifier.padding(top = 24.dp).fillMaxWidth()) { sheet = RoutineSheet.NONE }
        }

        Sheet(sheet == RoutineSheet.DELETE, { sheet = RoutineSheet.NONE }) {
            ConfirmDelete(
                "Delete ${data.routine(draft.id)?.name ?: draft.name}?",
                "Your past workouts and PRs stay in History. Only the routine is removed.",
                onCancel = { sheet = RoutineSheet.NONE },
            ) {
                nav.home()
                store.update { it.deleteRoutine(draft.id) }
            }
        }
    }
}

@Composable
private fun SmallStep(icon: String, description: String, onClick: () -> Unit) = Box(
    Modifier.size(width = 44.dp, height = 42.dp).tap(RoundedCornerShape(10.dp), onClick = onClick),
    contentAlignment = Alignment.Center,
) { Glyph(icon, 16.dp, stroke = 2.2f, description = description) }

@Composable
private fun RepStepper(title: String, name: String, value: Int, modifier: Modifier, onStep: (Int) -> Unit) =
    Column(modifier.box(Palette.background, 16.dp, Palette.border).padding(12.dp)) {
        Label(title, 12, Modifier.padding(bottom = 8.dp), color = Palette.muted, line = 16)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(Glyphs.MINUS, "Decrease $name") { onStep(-1) }
            Label("$value", 28, Modifier.weight(1f), weight = SemiBold, font = Grotesk, align = TextAlign.Center, maxLines = 1)
            StepButton(Glyphs.PLUS, "Increase $name") { onStep(1) }
        }
    }
