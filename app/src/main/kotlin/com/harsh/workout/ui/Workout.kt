package com.harsh.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Entry
import com.harsh.workout.core.Kind
import com.harsh.workout.core.SetEntry
import com.harsh.workout.core.Workout
import com.harsh.workout.core.addSet
import com.harsh.workout.core.clockText
import com.harsh.workout.core.dayText
import com.harsh.workout.core.dayTextPlain
import com.harsh.workout.core.deleteWorkout
import com.harsh.workout.core.doneSets
import com.harsh.workout.core.durationMinutes
import com.harsh.workout.core.finishWorkout
import com.harsh.workout.core.moveEntry
import com.harsh.workout.core.num
import com.harsh.workout.core.plural
import com.harsh.workout.core.previousSets
import com.harsh.workout.core.removeEntry
import com.harsh.workout.core.removeSet
import com.harsh.workout.core.setEntryNote
import com.harsh.workout.core.setLong
import com.harsh.workout.core.setShort
import com.harsh.workout.core.suggestion
import com.harsh.workout.core.toggleDone
import com.harsh.workout.core.totalSets
import com.harsh.workout.core.updateSet
import com.harsh.workout.core.weightText
import kotlinx.coroutines.delay

private enum class WorkoutSheet { NONE, LEAVE, OPTIONS, NOTE, REORDER, DELETE }

@Composable
fun WorkoutScreen(store: AppStore, nav: NavHostController, workoutId: Long) {
    val data = store.data
    val workout = data.workout(workoutId)
    if (workout == null) {
        // Only if still on this screen: after a delete we may already be on the way elsewhere.
        LaunchedEffect(Unit) { if (nav.currentDestination?.route == Routes.WORKOUT) nav.home() }
        return
    }
    val editing = remember(workoutId) { workout.endedAt != null }
    var current by rememberSaveable(workoutId) {
        mutableIntStateOf(workout.entries.indexOfFirst { e -> e.sets.any { !it.done } }.coerceAtLeast(0))
    }
    var sheet by rememberSaveable { mutableStateOf(WorkoutSheet.NONE) }
    var weightFocus by remember { mutableStateOf<Int?>(null) }
    var count by rememberSaveable(workoutId) { mutableIntStateOf(workout.entries.size) }
    // Newly added exercises become the current one.
    if (workout.entries.size != count) {
        if (workout.entries.size > count) current = count
        count = workout.entries.size
    }
    val index = current.coerceIn(0, (workout.entries.size - 1).coerceAtLeast(0))
    val entry = workout.entries.getOrNull(index)
    val focusManager = LocalFocusManager.current

    fun leave() {
        focusManager.clearFocus()
        if (editing && workout.doneSets() == 0) {
            // Saving now would remove the workout, so ask first.
            sheet = WorkoutSheet.DELETE
        } else if (editing) {
            store.update { it.finishWorkout(workoutId, store.now()) }
            nav.popBackStack()
        } else {
            sheet = WorkoutSheet.LEAVE
        }
    }

    fun finish() {
        focusManager.clearFocus()
        if (editing) {
            leave()
        } else if (workout.doneSets() == 0) {
            sheet = WorkoutSheet.LEAVE
        } else {
            sheet = WorkoutSheet.NONE
            store.update { it.finishWorkout(workoutId, store.now()) }
            nav.navigate(Routes.summary(workoutId)) { popUpTo(Routes.TODAY) }
        }
    }

    BackHandler { leave() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
            ) {
                Header(store, workout, editing, onBack = ::leave, onFinish = ::finish)

                if (entry == null) {
                    Column(
                        Modifier.padding(top = 20.dp).fillMaxWidth().card().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Label("No exercises yet", 17, weight = SemiBold, line = 22)
                        Label(
                            "Add one to start logging sets.", 14, Modifier.padding(top = 6.dp),
                            color = Palette.text3, line = 20,
                        )
                        PrimaryButton("Add exercise", Modifier.padding(top = 20.dp).fillMaxWidth(), height = 52.dp) {
                            nav.picker(PickerMode.WORKOUT, workoutId)
                        }
                    }
                } else {
                    Progress(index, workout, entry)
                    key(workoutId, entry.exerciseId) {
                        ExerciseCard(
                            store, workout, index, entry,
                            onOptions = {
                                focusManager.clearFocus()
                                sheet = WorkoutSheet.OPTIONS
                            },
                            onWeightFocus = { set, focused ->
                                if (focused) weightFocus = set else if (weightFocus == set) weightFocus = null
                            },
                        )
                    }
                    OtherExercises(store, nav, workout, index) {
                        focusManager.clearFocus()
                        current = it
                    }
                }

                if (editing) {
                    TextAction(
                        "Delete workout", Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp).width(160.dp),
                        color = Palette.danger, size = 14, weight = Medium,
                    ) { sheet = WorkoutSheet.DELETE }
                }
            }

            val focused = weightFocus
            val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (keyboardOpen && focused != null && entry != null && focused in entry.sets.indices) {
                StepBar(store, workoutId, index, focused)
            }
        }

        Sheet(sheet == WorkoutSheet.LEAVE, { sheet = WorkoutSheet.NONE }) {
            val sets = workout.doneSets()
            val minutes = workout.durationMinutes(store.now())
            SheetTitle(
                "Leave this workout?",
                if (sets == 0) "Nothing is logged yet. Discard to throw this session away."
                else "You've logged ${plural(sets, "set")} in ${plural(minutes, "minute")}. Finish to save them, " +
                    "or discard to throw this session away.",
            )
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Keep logging", Modifier.fillMaxWidth()) { sheet = WorkoutSheet.NONE }
                if (sets > 0) SecondaryButton("Finish & save", Modifier.fillMaxWidth()) { finish() }
                TextAction(
                    "Discard workout", Modifier.fillMaxWidth(), color = Palette.danger, size = 15,
                    weight = Medium, height = 48.dp,
                ) {
                    nav.home()
                    store.update { it.deleteWorkout(workoutId) }
                }
            }
        }

        Sheet(sheet == WorkoutSheet.OPTIONS && entry != null, { sheet = WorkoutSheet.NONE }) {
            if (entry == null) return@Sheet
            val exercise = data.exercise(entry.exerciseId)
            SheetTitle(
                exercise.name,
                "${exercise.equipment} · ${exercise.muscle} · " +
                    "${entry.sets.count { it.done }} of ${plural(entry.sets.size, "set")} done",
            )
            Column(Modifier.padding(top = 16.dp)) {
                OptionRow(Glyphs.SWAP, "Replace exercise") {
                    sheet = WorkoutSheet.NONE
                    nav.picker(PickerMode.REPLACE, workoutId, index)
                }
                OptionRow(Glyphs.LIST, "Reorder exercises") { sheet = WorkoutSheet.REORDER }
                OptionRow(Glyphs.PENCIL, if (entry.note == null) "Add a note" else "Edit note") {
                    sheet = WorkoutSheet.NOTE
                }
                OptionRow(Glyphs.CHART, "View history") {
                    sheet = WorkoutSheet.NONE
                    nav.navigate(Routes.exercise(entry.exerciseId))
                }
                OptionRow(Glyphs.TRASH, "Remove from workout", danger = true, last = true) {
                    sheet = WorkoutSheet.NONE
                    count -= 1
                    store.update { it.removeEntry(workoutId, index) }
                }
            }
        }

        NoteSheet(
            visible = sheet == WorkoutSheet.NOTE && entry != null,
            context = entry?.let { "${data.exercise(it.exerciseId).name} · ${store.date(workout.startedAt).dayTextPlain()}" }.orEmpty(),
            initial = entry?.note.orEmpty(),
            onDismiss = { sheet = WorkoutSheet.NONE },
        ) { note ->
            store.update { it.setEntryNote(workoutId, index, note) }
            sheet = WorkoutSheet.NONE
        }

        Sheet(sheet == WorkoutSheet.REORDER, { sheet = WorkoutSheet.NONE }) {
            SheetTitle("Reorder exercises", "Drag to change the order.")
            ReorderColumn(
                workout.entries,
                id = { it.exerciseId },
                spacing = 8.dp,
                modifier = Modifier.padding(top = 16.dp),
                onMove = { from, to ->
                    // The exercise on screen stays on screen.
                    if (current == from) current = to
                    else if (current in minOf(from, to)..maxOf(from, to)) current += if (from < to) -1 else 1
                    store.update { it.moveEntry(workoutId, from, to) }
                },
            ) { _, item, handle ->
                Row(
                    Modifier.fillMaxWidth().height(56.dp).box(Palette.surface2, 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(handle.size(48.dp), contentAlignment = Alignment.Center) {
                        Glyph(Glyphs.GRIP, 16.dp, Palette.muted, filled = true, description = "Drag")
                    }
                    Label(data.exercise(item.exerciseId).name, 15, weight = Medium)
                }
            }
            PrimaryButton("Done", Modifier.padding(top = 24.dp).fillMaxWidth()) { sheet = WorkoutSheet.NONE }
        }

        Sheet(sheet == WorkoutSheet.DELETE, { sheet = WorkoutSheet.NONE }) {
            ConfirmDelete(
                "Delete this workout?", "Its sets are removed from History, and PRs are worked out again without it.",
                onCancel = { sheet = WorkoutSheet.NONE },
            ) {
                nav.tab(Routes.HISTORY)
                store.update { it.deleteWorkout(workoutId) }
            }
        }
    }
}

@Composable
fun ConfirmDelete(title: String, message: String, onCancel: () -> Unit, onDelete: () -> Unit) {
    Box(
        Modifier.size(48.dp).box(Palette.danger.copy(alpha = 0.12f), 16.dp),
        contentAlignment = Alignment.Center,
    ) { Glyph(Glyphs.TRASH, color = Palette.danger) }
    Spacer(Modifier.height(16.dp))
    SheetTitle(title, message)
    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton("Cancel", Modifier.weight(1f), onClick = onCancel)
        PrimaryButton("Delete", Modifier.weight(1f), fill = Palette.danger, onClick = onDelete)
    }
}

@Composable
private fun OptionRow(icon: String, text: String, danger: Boolean = false, last: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) Palette.danger else Palette.text
    Row(
        Modifier.fillMaxWidth().height(56.dp).bottomLine(!last).tap(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(36.dp).box(Palette.surface2, 10.dp), contentAlignment = Alignment.Center) {
            Glyph(icon, color = if (danger) Palette.danger else Palette.text2)
        }
        Label(text, 15, Modifier.weight(1f), color = color, weight = Medium)
        if (!danger) Glyph(Glyphs.CHEVRON, color = Palette.muted)
    }
}

@Composable
private fun Header(store: AppStore, workout: Workout, editing: Boolean, onBack: () -> Unit, onFinish: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        // Equal side widths keep the title centred.
        Box(Modifier.width(88.dp)) { BackButton(onBack, if (editing) "Back" else "Leave workout") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(workout.name, 16, weight = SemiBold, line = 22, maxLines = 1)
            if (editing) {
                Label(store.date(workout.startedAt).dayText(), 13, color = Palette.text3, line = 18)
            } else {
                Timer(store, workout.startedAt)
            }
        }
        Box(Modifier.width(88.dp), contentAlignment = Alignment.CenterEnd) {
            PrimaryButton(
                if (editing) "Done" else "Finish", Modifier.width(80.dp),
                height = 44.dp, radius = 22.dp, size = 14, onClick = onFinish,
            )
        }
    }
}

/** Only this recomposes each second. */
@Composable
private fun Timer(store: AppStore, startedAt: Long) {
    var now by remember { mutableStateOf(store.now()) }
    LaunchedEffect(startedAt) {
        while (true) {
            now = store.now()
            delay(1000 - (now - startedAt).mod(1000L))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).box(LocalAccent.current, 3.dp))
        Label(clockText(now - startedAt), 13, color = Palette.text3, line = 18, font = Grotesk, weight = Medium)
    }
}

@Composable
private fun Progress(index: Int, workout: Workout, entry: Entry) {
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Label(
                "Exercise ${index + 1} of ${workout.entries.size}", 13, Modifier.weight(1f),
                color = Palette.text3, line = 16,
            )
            Label(
                "${entry.sets.count { it.done }} of ${plural(entry.sets.size, "set")}", 13,
                color = Palette.text3, line = 16,
            )
        }
        val fraction = if (workout.totalSets() == 0) 0f else workout.doneSets().toFloat() / workout.totalSets()
        Box(Modifier.fillMaxWidth().height(4.dp).box(Palette.surface2, 2.dp)) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(4.dp).box(LocalAccent.current, 2.dp))
        }
    }
}

private val setColumn = 28.dp
private val weightColumn = 68.dp
private val repsColumn = 56.dp
private val doneColumn = 44.dp

@Composable
private fun ExerciseCard(
    store: AppStore,
    workout: Workout,
    index: Int,
    entry: Entry,
    onOptions: () -> Unit,
    onWeightFocus: (set: Int, focused: Boolean) -> Unit,
) {
    val data = store.data
    val unit = data.settings.unit
    val exercise = data.exercise(entry.exerciseId)
    val previous = previousSets(data, entry.exerciseId, workout.startedAt)
    val record = store.records.best[entry.exerciseId]
    val activeSet = entry.sets.indexOfFirst { !it.done }
    var refused by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.padding(top = 20.dp).fillMaxWidth().card().padding(20.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Label(exercise.name, 22, weight = SemiBold, line = 28, font = Grotesk, spacing = -0.01f)
                Label("${exercise.equipment} · ${exercise.muscle}", 13, color = Palette.muted, line = 18)
            }
            Box(
                Modifier.offset(x = 10.dp, y = (-6).dp).size(44.dp).tap(RoundedCornerShape(14.dp), onClick = onOptions),
                contentAlignment = Alignment.Center,
            ) { Glyph(Glyphs.MORE, color = Palette.text3, filled = true, description = "Exercise options") }
        }

        val accent = LocalAccent.current
        Label(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Palette.muted)) { append("Current PR  ") }
                if (record == null) {
                    append("None yet")
                } else {
                    withStyle(SpanStyle(color = accent, fontFamily = Grotesk, fontWeight = SemiBold)) {
                        append(setLong(exercise.kind, record.set, unit))
                    }
                    val date = store.date(record.date)
                    append(if (date == store.today()) " · Today" else " · ${date.dayTextPlain()}")
                }
            },
            13, Modifier.padding(top = 16.dp), color = Palette.text3, line = 18,
        )
        if (entry.note != null) {
            Label(entry.note.orEmpty(), 13, Modifier.padding(top = 8.dp), color = Palette.text2, line = 18)
        }

        Row(
            Modifier.padding(top = 16.dp, start = 6.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            @Composable
            fun head(text: String, modifier: Modifier, center: Boolean = true) = Label(
                text.uppercase(), 11, modifier, color = Palette.muted, line = 14, spacing = 0.06f,
                align = if (center) TextAlign.Center else TextAlign.Start, maxLines = 1,
            )
            head("Set", Modifier.width(setColumn), center = false)
            head("Previous", Modifier.weight(1f), center = false)
            head(if (exercise.kind == Kind.WEIGHTED) unit.label else "—", Modifier.width(weightColumn))
            head(if (exercise.kind == Kind.TIMED) "Secs" else "Reps", Modifier.width(repsColumn))
            head("Done", Modifier.width(doneColumn))
        }

        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entry.sets.forEachIndexed { setIndex, set ->
                key(setIndex) {
                    SetRow(
                        store = store,
                        kind = exercise.kind,
                        number = setIndex + 1,
                        set = set,
                        previous = previous.getOrNull(setIndex),
                        hint = data.suggestion(workout.id, index, setIndex),
                        active = setIndex == activeSet,
                        refused = refused == setIndex,
                        onChange = { change ->
                            refused = null
                            store.update { it.updateSet(workout.id, index, setIndex, change) }
                        },
                        onToggle = {
                            val next = store.data.toggleDone(workout.id, index, setIndex)
                            if (next == null) refused = setIndex else {
                                refused = null
                                store.update { next }
                            }
                        },
                        onRemove = { store.update { it.removeSet(workout.id, index, setIndex) } },
                        onWeightFocus = { onWeightFocus(setIndex, it) },
                    )
                }
            }
        }

        DashedButton("Add set", Modifier.padding(top = 12.dp), height = 44.dp, size = 13, radius = 12.dp) {
            store.update { it.addSet(workout.id, index) }
        }
    }
}

private enum class CellStyle { DONE, ACTIVE_PRIMARY, ACTIVE, PENDING }

@Composable
private fun SetRow(
    store: AppStore,
    kind: Kind,
    number: Int,
    set: SetEntry,
    previous: SetEntry?,
    hint: SetEntry,
    active: Boolean,
    refused: Boolean,
    onChange: ((SetEntry) -> SetEntry) -> Unit,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
    onWeightFocus: (Boolean) -> Unit,
) {
    val unit = store.data.settings.unit
    val accent = LocalAccent.current
    val fill = when {
        set.done -> Palette.rowDone
        active -> Palette.surface2
        else -> Color.Transparent
    }
    val first = if (set.done) CellStyle.DONE else if (active) CellStyle.ACTIVE_PRIMARY else CellStyle.PENDING
    val second = if (set.done) CellStyle.DONE else if (active) CellStyle.ACTIVE else CellStyle.PENDING
    Row(
        Modifier.fillMaxWidth().height(48.dp).box(fill, 12.dp, if (refused) Palette.danger else null)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.width(setColumn).height(40.dp).clip(RoundedCornerShape(8.dp))
                .combinedClickable(onClick = {}, onLongClickLabel = "Remove set", onLongClick = onRemove),
            contentAlignment = Alignment.CenterStart,
        ) {
            Label(
                "$number", 15,
                color = if (set.done) Palette.text else if (active) accent else Palette.muted,
                weight = SemiBold, font = Grotesk,
            )
        }
        Label(
            previous?.let { setShort(kind, it, unit) } ?: "—", 13, Modifier.weight(1f),
            color = Palette.muted, maxLines = 1,
        )

        if (kind == Kind.WEIGHTED) {
            NumberCell(
                value = set.weight?.let { weightText(it, unit) }.orEmpty(),
                placeholder = if (active) hint.weight?.let { weightText(it, unit) } ?: unit.label else unit.label,
                decimal = true,
                style = first,
                width = weightColumn,
                description = "Weight in ${unit.label}, set $number",
                onFocus = onWeightFocus,
            ) { typed -> onChange { it.copy(weight = typed.toDoubleOrNull()?.let(unit::toKg)) } }
        } else {
            Box(Modifier.width(weightColumn), contentAlignment = Alignment.Center) {
                Label(if (kind == Kind.BODYWEIGHT) "BW" else "—", 13, color = Palette.muted)
            }
        }

        val timed = kind == Kind.TIMED
        val value = if (timed) set.seconds else set.reps
        val suggested = if (timed) hint.seconds else hint.reps
        val word = if (timed) "secs" else "reps"
        NumberCell(
            value = value?.toString().orEmpty(),
            placeholder = if (active) suggested?.toString() ?: word else word,
            decimal = false,
            style = if (kind == Kind.WEIGHTED) second else first,
            width = repsColumn,
            description = "${if (timed) "Seconds" else "Reps"}, set $number",
        ) { typed ->
            val parsed = typed.toIntOrNull()
            onChange { if (timed) it.copy(seconds = parsed) else it.copy(reps = parsed) }
        }

        Box(
            Modifier.width(doneColumn).height(40.dp)
                .box(
                    if (set.done) accent else Color.Transparent, 12.dp,
                    if (set.done) null else if (active) Palette.borderStrong else Palette.border,
                    if (active) 1.5.dp else 1.dp,
                )
                .tap(RoundedCornerShape(12.dp), onClick = onToggle)
                .semantics {
                    contentDescription = "Set $number done"
                    stateDescription = if (set.done) "Done" else "Not done"
                },
            contentAlignment = Alignment.Center,
        ) { Glyph(Glyphs.CHECK, 18.dp, if (set.done) Palette.background else Palette.muted, stroke = 2.4f) }
    }
}

private val decimalInput = Regex("\\d{0,4}([.]\\d{0,2})?")
private val wholeInput = Regex("\\d{0,4}")

@Composable
private fun NumberCell(
    value: String,
    placeholder: String,
    decimal: Boolean,
    style: CellStyle,
    width: androidx.compose.ui.unit.Dp,
    description: String,
    onFocus: (Boolean) -> Unit = {},
    onValue: (String) -> Unit,
) {
    val accent = LocalAccent.current
    val focusManager = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    var focused by remember { mutableStateOf(false) }
    // Take outside changes (auto-fill, step buttons) without disturbing what is being typed.
    LaunchedEffect(value) {
        if (field.text.toDoubleOrNull() != value.toDoubleOrNull()) field = TextFieldValue(value, TextRange(value.length))
    }
    // Select everything on focus so typing replaces the old number.
    LaunchedEffect(focused) {
        if (focused) {
            withFrameNanos {}
            field = field.copy(selection = TextRange(0, field.text.length))
        }
    }
    val fill = when (style) {
        CellStyle.DONE -> Palette.cell
        CellStyle.ACTIVE, CellStyle.ACTIVE_PRIMARY -> Palette.background
        CellStyle.PENDING -> Color.Transparent
    }
    val line = when (style) {
        CellStyle.DONE -> null
        CellStyle.ACTIVE_PRIMARY -> accent
        CellStyle.ACTIVE -> Palette.borderStrong
        CellStyle.PENDING -> Palette.border
    }
    BasicTextField(
        value = field,
        onValueChange = { next ->
            val text = next.text.replace(',', '.')
            if ((if (decimal) decimalInput else wholeInput).matches(text)) {
                val changed = text != field.text
                field = next.copy(text = text)
                if (changed) onValue(text)
            }
        },
        modifier = Modifier.width(width).height(36.dp).semantics { contentDescription = description }
            .onFocusChanged {
                if (focused != it.isFocused) {
                    focused = it.isFocused
                    onFocus(it.isFocused)
                }
            },
        singleLine = true,
        textStyle = textStyle(15, weight = Medium, font = Grotesk, align = TextAlign.Center),
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = if (decimal) ImeAction.Next else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Right) },
            onDone = { focusManager.clearFocus() },
        ),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxSize().box(fill, 10.dp, line, if (style == CellStyle.ACTIVE_PRIMARY) 1.5.dp else 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (field.text.isEmpty()) Label(placeholder, 15, color = Palette.muted, font = Grotesk, weight = Medium)
                inner()
            }
        },
    )
}

/** Sits above the keyboard while a weight is being typed; the step comes from Settings. */
@Composable
private fun StepBar(store: AppStore, workoutId: Long, entry: Int, set: Int) {
    val unit = store.data.settings.unit
    val step = store.data.settings.weightStep
    fun nudge(direction: Int) {
        val data = store.data
        val current = data.workout(workoutId)?.entries?.getOrNull(entry)?.sets?.getOrNull(set) ?: return
        val base = current.weight ?: data.suggestion(workoutId, entry, set).weight ?: 0.0
        val next = (Math.round((unit.fromKg(base) + direction * step) * 100) / 100.0).coerceAtLeast(0.0)
        store.update { it.updateSet(workoutId, entry, set) { s -> s.copy(weight = unit.toKg(next)) } }
    }
    Row(
        Modifier.fillMaxWidth().background(Palette.surface).padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SecondaryButton("−${num(step)} ${unit.label}", Modifier.weight(1f), height = 44.dp, radius = 12.dp, size = 14) { nudge(-1) }
        SecondaryButton("+${num(step)} ${unit.label}", Modifier.weight(1f), height = 44.dp, radius = 12.dp, size = 14) { nudge(1) }
    }
}

/** "3 × 8 · 40 kg": planned sets, reps and the weight used last time. */
private fun planText(store: AppStore, workout: Workout, entry: Entry): String {
    val data = store.data
    val exercise = data.exercise(entry.exerciseId)
    val previous = previousSets(data, entry.exerciseId, workout.startedAt)
    val target = data.routine(workout.routineId)?.items?.firstOrNull { it.exerciseId == entry.exerciseId }
    val done = entry.sets.count { it.done }
    if (done > 0) return "$done of ${plural(entry.sets.size, "set")} done"
    val sets = "${entry.sets.size}"
    val top = previous.maxByOrNull { it.weight ?: 0.0 }
    return when {
        exercise.kind == Kind.TIMED -> plural(entry.sets.size, "set")
        else -> {
            val reps = top?.reps ?: target?.repMin
            val weight = top?.weight?.takeIf { exercise.kind == Kind.WEIGHTED }
            val head = if (reps == null) plural(entry.sets.size, "set") else "$sets × $reps"
            if (weight == null) head
            else "$head · ${weightText(weight, data.settings.unit)} ${data.settings.unit.label}"
        }
    }
}

@Composable
private fun OtherExercises(
    store: AppStore,
    nav: NavHostController,
    workout: Workout,
    current: Int,
    onPick: (Int) -> Unit,
) {
    @Composable
    fun rows(range: IntRange) {
        for (i in range) {
            val entry = workout.entries[i]
            Row(
                Modifier.fillMaxWidth().height(56.dp).bottomLine(i != range.last).tap { onPick(i) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label(store.data.exercise(entry.exerciseId).name, 15, weight = Medium, line = 20, maxLines = 1)
                    Label(planText(store, workout, entry), 13, color = Palette.muted, line = 18)
                }
                if (entry.sets.all { it.done }) Glyph(Glyphs.CHECK, 16.dp, LocalAccent.current, 2.4f, description = "Done")
                else Label("${i + 1}", 13, color = Palette.muted, font = Grotesk, weight = Medium)
            }
        }
    }

    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(if (current < workout.entries.lastIndex) "Up next" else "Last exercise", Modifier.weight(1f))
            TextAction("Add exercise") { nav.picker(PickerMode.WORKOUT, workout.id) }
        }
        if (current < workout.entries.lastIndex) Column { rows(current + 1..workout.entries.lastIndex) }
        if (current > 0) {
            SectionTitle("Earlier", Modifier.padding(top = 12.dp))
            Column { rows(0 until current) }
        }
    }
}
