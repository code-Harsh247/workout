package com.harsh.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.core.Period
import com.harsh.workout.core.plural
import com.harsh.workout.core.progress
import com.harsh.workout.core.thousands
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(store: AppStore, nav: NavHostController) {
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    val data = store.data
    val unit = data.settings.unit
    val today = store.today()
    val stats = remember(data, period, today) { progress(data, period, today, store.zone) }
    val empty = data.finished.isEmpty()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
    ) {
        ScreenTitle("Progress")
        Segmented(Period.entries.map { it.label }, period.ordinal, Modifier.padding(top = 16.dp)) {
            period = Period.entries[it]
        }

        Column(Modifier.padding(top = 20.dp).fillMaxWidth().card().padding(20.dp)) {
            Label("Volume · ${period.caption}", 12, color = Palette.muted, weight = Medium, line = 16)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
                val color = if (empty) Palette.muted else Palette.text
                Label(
                    thousands(unit.fromKg(stats.volumeKg)), 30, color = color, weight = SemiBold,
                    line = 36, font = Grotesk, spacing = -0.01f,
                )
                Label(
                    " ${unit.label}", 16, Modifier.padding(bottom = 4.dp),
                    color = if (empty) Palette.muted else Palette.text3, weight = Medium, font = Grotesk,
                )
            }
            val change = if (stats.previousVolumeKg <= 0) null
            else ((stats.volumeKg - stats.previousVolumeKg) / stats.previousVolumeKg * 100).roundToInt()
            val previousName = "previous ${period.caption.removePrefix("last ")}"
            Label(
                when {
                    empty -> "Log a workout to start your chart."
                    change == null -> "Nothing in the $previousName to compare"
                    else -> "${if (change >= 0) "+" else ""}$change% vs $previousName"
                },
                13, Modifier.padding(top = 4.dp),
                color = if (change != null && change >= 0) LocalAccent.current else Palette.text3, line = 18,
            )

            val max = stats.buckets.maxOf { it.volumeKg }
            val latest = stats.buckets.indexOfLast { it.volumeKg > 0 }
            val gap = if (period == Period.YEAR) 5.dp else 10.dp
            val description = "Volume " + stats.buckets.filter { it.volumeKg > 0 }
                .joinToString { "${it.label} ${thousands(unit.fromKg(it.volumeKg))} ${unit.label}" }
            Row(
                Modifier.padding(top = 20.dp).fillMaxWidth().height(110.dp)
                    .semantics { contentDescription = description },
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                stats.buckets.forEachIndexed { i, bucket ->
                    val filled = bucket.volumeKg > 0
                    Box(
                        Modifier.weight(1f)
                            .height(if (filled) maxOf(4f, (bucket.volumeKg / max * 110).toFloat()).dp else 4.dp)
                            .box(if (i == latest) LocalAccent.current else Palette.bar, if (filled) 6.dp else 2.dp),
                    )
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                stats.buckets.forEach {
                    Label(
                        it.label, 11, Modifier.weight(1f),
                        color = if (it.isCurrent) Palette.text else Palette.muted,
                        weight = if (it.isCurrent) SemiBold else Regular, line = 14, align = TextAlign.Center,
                    )
                }
            }
        }

        if (empty) {
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().dashed(20.dp).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Label(
                    "Your workout count, sets by muscle and PRs show up here after your first workout.", 14,
                    color = Palette.text3, line = 20, align = TextAlign.Center,
                )
                PrimaryButton(
                    "Start a workout", Modifier.padding(top = 16.dp).width(170.dp),
                    height = 44.dp, radius = 14.dp, size = 14,
                ) { nav.navigate(Routes.START) }
            }
        } else {
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Workouts", "${stats.workouts}", Modifier.weight(1f), large = true)
                StatTile(
                    "Avg. duration", if (stats.workouts == 0) "—" else "${stats.averageMinutes}", Modifier.weight(1f),
                    unit = if (stats.workouts == 0) null else "min", large = true,
                )
            }
            if (stats.setsByMuscle.isNotEmpty()) {
                SectionTitle("Sets by muscle", Modifier.padding(top = 24.dp, bottom = 12.dp))
                val most = stats.setsByMuscle.first().second
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    stats.setsByMuscle.forEach { (muscle, sets) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Label(muscle, 13, Modifier.weight(1f), line = 18)
                                Label(plural(sets, "set"), 13, color = Palette.text3, line = 18, font = Grotesk, weight = Medium)
                            }
                            Box(Modifier.fillMaxWidth().height(6.dp).box(Palette.surface2, 3.dp)) {
                                Box(Modifier.fillMaxWidth(sets.toFloat() / most).height(6.dp).box(LocalAccent.current, 3.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
