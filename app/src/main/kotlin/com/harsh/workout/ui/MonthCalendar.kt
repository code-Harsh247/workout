package com.harsh.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.CalendarDay
import com.harsh.workout.core.DayState
import com.harsh.workout.core.calendarDays
import com.harsh.workout.core.calendarIsEmpty
import com.harsh.workout.core.monthGrid
import com.harsh.workout.core.weekStreak
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

fun DayOfWeek.letter(): String = getDisplayName(TextStyle.NARROW, Locale.ENGLISH)

fun LocalDate.spokenText(): String = "$dayOfMonth ${month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}"

/** Month name with previous/next buttons, weekday letters and a grid of whole weeks. */
@Composable
fun MonthGrid(
    month: YearMonth,
    weekStart: DayOfWeek,
    onMonth: (YearMonth) -> Unit,
    canGoForward: Boolean = true,
    day: @Composable (LocalDate) -> Unit,
) = Column(Modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Label(
                month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " ", 20,
                weight = SemiBold, line = 26, font = Grotesk, spacing = -0.01f,
            )
            Label("${month.year}", 20, color = Palette.muted, weight = Medium, line = 26, font = Grotesk)
        }
        // Pulled out so the arrow itself lines up with the card's edge.
        Row(Modifier.offset(x = 10.dp)) {
            MonthButton(Glyphs.BACK, "Previous month", true) { onMonth(month.minusMonths(1)) }
            MonthButton(Glyphs.CHEVRON, "Next month", canGoForward) { onMonth(month.plusMonths(1)) }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        for (offset in 0L..6L) {
            Box(Modifier.weight(1f).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                Label(weekStart.plus(offset).letter(), 12, color = Palette.muted, line = 16)
            }
        }
    }
    monthGrid(month, weekStart).chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { date ->
                Box(Modifier.weight(1f).height(36.dp)) { if (date != null) day(date) }
            }
        }
    }
}

@Composable
private fun MonthButton(icon: String, description: String, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.width(44.dp).height(40.dp).tap(RoundedCornerShape(14.dp), enabled, onClick),
    contentAlignment = Alignment.Center,
) { Glyph(icon, 20.dp, if (enabled) Palette.text3 else Palette.borderStrong, description = description) }

/** The 32dp circle holding a day number. */
@Composable
fun DayCircle(
    number: Int,
    fill: Color = Color.Transparent,
    line: Color? = null,
    lineWidth: androidx.compose.ui.unit.Dp = 1.dp,
    color: Color = Palette.muted,
    strong: Boolean = false,
) = Box(Modifier.size(32.dp).box(fill, 16.dp, line, lineWidth), contentAlignment = Alignment.Center) {
    Label("$number", 14, color = color, weight = if (strong) SemiBold else Medium, font = Grotesk)
}

@Composable
fun WorkoutCalendar(store: AppStore, nav: NavHostController) {
    val data = store.data
    val today = store.today()
    var monthsAhead by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(today).plusMonths(monthsAhead.toLong())
    val days = data.calendarDays(month, today, store.zone)
    val empty = data.calendarIsEmpty

    Column(Modifier.fillMaxWidth().card().padding(16.dp)) {
        MonthGrid(
            month, data.settings.weekStart,
            onMonth = {
                monthsAhead = ((it.year - today.year) * 12 + it.monthValue - today.monthValue)
            },
        ) { date -> Day(store, nav, days.getValue(date), empty) }

        if (empty) {
            Label(
                "Plan your week and rest days show up here.", 12,
                Modifier.padding(top = 8.dp).height(16.dp), color = Palette.muted, line = 16,
            )
        } else {
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth().height(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Legend("Workout", LocalAccent.current)
                Legend("Planned", Color.Transparent, Palette.borderStrong)
                Legend("Rest", Palette.border)
                val streak = weekStreak(
                    data.finished.map { store.date(it.startedAt) }, today, data.settings.weekStart,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (streak > 0) {
                        Label("$streak-week streak", 12, color = Palette.text3, line = 16, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(text: String, fill: Color, line: Color? = null) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    Box(Modifier.size(12.dp).box(fill, 6.dp, line))
    Label(text, 12, color = Palette.muted, line = 16)
}

@Composable
private fun Day(store: AppStore, nav: NavHostController, day: CalendarDay, empty: Boolean) {
    val date = day.date
    val spoken = date.spokenText() + when (day.state) {
        DayState.WORKOUT -> ", workout done"
        DayState.TODAY -> {
            val planned = store.data.routine(store.data.settings.schedule[date.dayOfWeek])
            if (planned == null) ", today" else ", today, ${planned.name} planned"
        }
        DayState.PLANNED -> ", workout planned"
        DayState.REST -> if (empty) "" else ", rest day"
    }
    val workout = day.workoutId
    val open = if (workout == null) Modifier else Modifier.tap(RoundedCornerShape(12.dp)) {
        nav.navigate(Routes.detail(workout))
    }
    Box(
        Modifier.fillMaxWidth().height(36.dp).then(open).clearAndSetSemantics {
            contentDescription = spoken
            if (workout != null) {
                role = Role.Button
                onClick { nav.navigate(Routes.detail(workout)); true }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val number = date.dayOfMonth
        when (day.state) {
            DayState.WORKOUT -> DayCircle(number, LocalAccent.current, color = Palette.background, strong = true)
            DayState.TODAY -> DayCircle(
                number, line = LocalAccent.current, lineWidth = 1.5.dp, color = Palette.text, strong = true,
            )
            DayState.PLANNED -> DayCircle(number, line = Palette.borderStrong, color = Palette.text2)
            DayState.REST -> DayCircle(number, fill = if (empty) Color.Transparent else Palette.surface2)
        }
    }
}
