package com.harsh.workout.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.harsh.workout.AppStore
import com.harsh.workout.core.BodyWeight
import com.harsh.workout.core.TREND_WEEKS
import com.harsh.workout.core.bodyText
import com.harsh.workout.core.changeText
import com.harsh.workout.core.dayTextPlain
import com.harsh.workout.core.logWeight
import com.harsh.workout.core.removeWeight
import com.harsh.workout.core.weightOn
import com.harsh.workout.core.weightTrend
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@Composable
fun BodyWeightCard(store: AppStore) {
    val data = store.data
    val unit = data.settings.unit
    val trend = data.weightTrend(store.today())
    Row(
        Modifier.fillMaxWidth().card().padding(start = 18.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (trend == null) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Label("Body weight", 12, color = Palette.muted, line = 16)
                Label("Log your first weigh-in", 14, color = Palette.text3, line = 30)
            }
        } else {
            Column(Modifier.widthIn(min = 92.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Label("Body weight", 12, color = Palette.muted, line = 16)
                Row(verticalAlignment = Alignment.Bottom) {
                    Label(bodyText(trend.latest.kg, unit), 24, weight = SemiBold, line = 30, font = Grotesk, maxLines = 1)
                    Label(
                        " ${unit.label}", 14, Modifier.padding(bottom = 3.dp),
                        color = Palette.text3, weight = Medium, font = Grotesk, maxLines = 1,
                    )
                }
            }
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val change = trend.changeText(unit)
                if (change != null) {
                    TrendLine(trend.points, Modifier.widthIn(max = 132.dp).fillMaxWidth().height(32.dp))
                    Label("$change · last $TREND_WEEKS weeks", 11, color = Palette.text3, line = 14, maxLines = 1)
                } else if (trend.points.isEmpty()) {
                    Label("Logged ${trend.latest.date.dayTextPlain()}", 11, color = Palette.muted, line = 14)
                }
            }
        }
        Box(
            Modifier.size(44.dp).box(LocalAccent.current, 22.dp).tap(CircleShape) { store.weighing = true },
            contentAlignment = Alignment.Center,
        ) { Glyph(Glyphs.PLUS, 22.dp, Palette.background, stroke = 2.4f, description = "Log weight") }
    }
}

/** One accent line with a soft fill and a dot on the latest weigh-in. Spaced by date, no axes. */
@Composable
private fun TrendLine(points: List<BodyWeight>, modifier: Modifier) {
    val accent = LocalAccent.current
    Canvas(modifier) {
        val inset = 4.dp.toPx()
        val first = points.first().date
        val days = ChronoUnit.DAYS.between(first, points.last().date).coerceAtLeast(1)
        val low = points.minOf { it.kg }
        val range = points.maxOf { it.kg } - low
        val at = points.map {
            val x = inset + (size.width - 2 * inset) * ChronoUnit.DAYS.between(first, it.date) / days
            // A flat line sits in the middle.
            val height = if (range == 0.0) 0.5 else (it.kg - low) / range
            Offset(x, size.height - inset - (size.height - 2 * inset) * height.toFloat())
        }
        val line = Path().apply {
            moveTo(at.first().x, at.first().y)
            at.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(at.last().x, size.height)
            lineTo(at.first().x, size.height)
            close()
        }
        drawPath(fill, accent.copy(alpha = 0.10f))
        drawPath(line, accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(accent, 3.5.dp.toPx(), at.last())
    }
}

private val weightInput = Regex("""\d{0,3}(\.\d?)?""")

/** "Log body weight", over the whole screen. */
@Composable
fun LogWeightSheet(store: AppStore) {
    Sheet(store.weighing, { store.weighing = false }) {
        val today = store.today()
        var date by remember { mutableStateOf(today) }
        var picking by remember { mutableStateOf(false) }
        if (picking) {
            DayPicker(store, date) {
                date = it
                picking = false
            }
        } else {
            WeightForm(store, date, onPickDate = { picking = true })
        }
    }
}

@Composable
private fun WeightForm(store: AppStore, date: LocalDate, onPickDate: () -> Unit) {
    val data = store.data
    val unit = data.settings.unit
    val accent = LocalAccent.current
    val focusManager = LocalFocusManager.current

    val existing = remember(date) { store.data.weightOn(date) }
    val previous = remember(date) { store.data.bodyWeights.lastOrNull { it.date < date } }
    // Start from this day's value, else the last one before it, so a small change is a tap or two.
    val start = remember(date) {
        (existing ?: previous ?: store.data.bodyWeights.firstOrNull())?.let { bodyText(it.kg, unit) }.orEmpty()
    }
    var field by remember(date) { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    var focused by remember { mutableStateOf(false) }
    val value = field.text.toDoubleOrNull()?.takeIf { it > 0 }

    fun step(direction: Int) {
        val current = field.text.toBigDecimalOrNull() ?: return
        val next = current + BigDecimal("0.1") * BigDecimal(direction)
        val text = next.toPlainString()
        if (next.signum() > 0 && weightInput.matches(text)) field = TextFieldValue(text, TextRange(text.length))
    }

    fun save() {
        val typed = value ?: return
        // An untouched number keeps its exact stored value instead of the rounded one on screen.
        val kg = if (existing != null && field.text == start) existing.kg else unit.toKg(typed)
        focusManager.clearFocus()
        store.update { it.logWeight(date, kg) }
        store.weighing = false
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Label("Log body weight", 22, Modifier.weight(1f), weight = SemiBold, line = 28, font = Grotesk, spacing = -0.01f)
        Row(
            Modifier.height(28.dp).tap(RoundedCornerShape(10.dp), onClick = onPickDate),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val prefix = if (date == store.today()) "Today · " else ""
            Label(prefix + date.dayTextPlain(), 13, color = Palette.muted, maxLines = 1)
            Glyph(Glyphs.DOWN, 14.dp, Palette.muted, description = "Change date")
        }
    }

    Row(
        Modifier.padding(top = 24.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BigStep(Glyphs.MINUS, "Decrease by 0.1 ${unit.label}") { step(-1) }

        val requester = remember { FocusRequester() }
        // Select everything on focus so typing replaces the old number.
        LaunchedEffect(focused) {
            if (focused) {
                withFrameNanos {}
                field = field.copy(selection = TextRange(0, field.text.length))
            }
        }
        BasicTextField(
            value = field,
            onValueChange = {
                val text = it.text.replace(',', '.')
                if (weightInput.matches(text)) field = it.copy(text = text)
            },
            modifier = Modifier.weight(1f).height(72.dp).focusRequester(requester)
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = "Body weight in ${unit.label}" },
            singleLine = true,
            textStyle = textStyle(40, weight = SemiBold, line = 48, font = Grotesk, align = TextAlign.End),
            cursorBrush = SolidColor(accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().height(72.dp).box(Palette.background, 20.dp, accent, 1.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) { inner() }
                    Label(
                        unit.label, 18, Modifier.padding(top = 12.dp),
                        color = Palette.text3, weight = Medium, font = Grotesk,
                    )
                }
            },
        )
        // With nothing to start from, go straight to typing.
        if (start.isEmpty()) LaunchedEffect(Unit) { requester.requestFocus() }

        BigStep(Glyphs.PLUS, "Increase by 0.1 ${unit.label}") { step(1) }
    }

    if (previous != null) {
        Label(
            "Last logged ${bodyText(previous.kg, unit)} ${unit.label} · ${previous.date.dayTextPlain()}", 13,
            Modifier.padding(top = 14.dp).fillMaxWidth(), color = Palette.muted, line = 18, align = TextAlign.Center,
        )
    }
    PrimaryButton(
        "Save weight",
        Modifier.padding(top = 24.dp).fillMaxWidth().alpha(if (value == null) 0.4f else 1f),
        onClick = ::save,
    )
    if (existing != null) {
        TextAction("Remove this weigh-in", Modifier.padding(top = 8.dp).fillMaxWidth(), color = Palette.danger) {
            focusManager.clearFocus()
            store.update { it.removeWeight(date) }
            store.weighing = false
        }
    }
}

@Composable
private fun BigStep(icon: String, description: String, onClick: () -> Unit) = Box(
    Modifier.size(56.dp).box(Palette.surface2, 18.dp, Palette.border).tap(RoundedCornerShape(18.dp), onClick = onClick),
    contentAlignment = Alignment.Center,
) { Glyph(icon, 22.dp, stroke = 2.2f, description = description) }

/** Pick today or an earlier day. Days that already have a weigh-in are tinted. */
@Composable
private fun DayPicker(store: AppStore, selected: LocalDate, onPick: (LocalDate) -> Unit) {
    val today = store.today()
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val logged = store.data.bodyWeights.mapTo(HashSet()) { it.date }
    SheetTitle("Pick a day", "Tinted days already have a weigh-in.")
    Spacer(Modifier.height(16.dp))
    MonthGrid(
        month, store.data.settings.weekStart, onMonth = { month = it },
        canGoForward = month < YearMonth.from(today),
    ) { date ->
        val past = date <= today
        val label = date.spokenText() + if (date in logged) ", logged" else ""
        Box(
            Modifier.fillMaxWidth().height(36.dp)
                .tap(RoundedCornerShape(12.dp), enabled = past) { onPick(date) }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            DayCircle(
                date.dayOfMonth,
                fill = if (date in logged) Palette.border else androidx.compose.ui.graphics.Color.Transparent,
                line = if (date == selected) LocalAccent.current else null,
                lineWidth = 1.5.dp,
                color = if (past) Palette.text else Palette.borderStrong,
                strong = date == selected,
            )
        }
    }
}
