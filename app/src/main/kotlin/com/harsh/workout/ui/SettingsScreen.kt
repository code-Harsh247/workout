package com.harsh.workout.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.harsh.workout.AppStore
import com.harsh.workout.cloud.AccountState
import com.harsh.workout.core.Accent
import com.harsh.workout.core.ImportException
import com.harsh.workout.core.WeightUnit
import com.harsh.workout.core.exportCsv
import com.harsh.workout.core.exportWeightCsv
import com.harsh.workout.core.importCsv
import com.harsh.workout.core.num
import com.harsh.workout.core.plural
import com.harsh.workout.core.setUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private enum class SettingsSheet { NONE, NAME, STEP, SCHEDULE, WEEK_START, ACCENT, SIGN_OUT, DELETE_ACCOUNT }

private fun DayOfWeek.fullName() = getDisplayName(TextStyle.FULL, Locale.ENGLISH)

@Composable
fun SettingsScreen(store: AppStore, nav: NavHostController) {
    val data = store.data
    val settings = data.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by rememberSaveable { mutableStateOf(SettingsSheet.NONE) }
    var scheduleDay by rememberSaveable { mutableStateOf<DayOfWeek?>(null) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    fun close() {
        sheet = SettingsSheet.NONE
        scheduleDay = null
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(exportCsv(store.data, store.zone).toByteArray())
                    }
                }.isSuccess
            }
            toast(if (ok) "Exported ${plural(store.data.finished.size, "workout")}" else "Couldn't write the file")
        }
    }
    val exportWeights = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(exportWeightCsv(store.data).toByteArray())
                    }
                }.isSuccess
            }
            toast(if (ok) "Exported ${plural(store.data.bodyWeights.size, "weigh-in")}" else "Couldn't write the file")
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                }.getOrNull()
            }
            if (text == null) {
                toast("Couldn't read the file")
                return@launch
            }
            try {
                val result = importCsv(store.data, text, store.zone)
                store.update { result.data }
                val skipped = if (result.skipped == 0) "" else ", skipped ${result.skipped} already here"
                val what = if (result.weighIns) "weigh-in" else "workout"
                toast("Imported ${plural(result.added, what)}$skipped")
            } catch (error: ImportException) {
                toast(error.message ?: "Import failed")
            } catch (error: RuntimeException) {
                toast("Import failed: the file couldn't be understood")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
        ) {
            BackButton({ nav.popBackStack() }, "Back to Today")
            ScreenTitle("Settings", Modifier.padding(top = 12.dp), size = 26)

            Row(
                Modifier.padding(top = 20.dp).fillMaxWidth().height(72.dp).card(18.dp)
                    .tap(RoundedCornerShape(18.dp)) { sheet = SettingsSheet.NAME }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(44.dp).box(Palette.surface2, 22.dp, Palette.border), contentAlignment = Alignment.Center) {
                    val initial = settings.name.trim().take(1).uppercase()
                    if (initial.isEmpty()) Glyph(Glyphs.PERSON)
                    else Label(initial, 17, weight = SemiBold, font = Grotesk)
                }
                Column(Modifier.weight(1f)) {
                    Label(settings.name.ifBlank { "Your name" }, 15, weight = SemiBold, line = 20, maxLines = 1)
                    Label("Edit profile", 13, color = Palette.muted, line = 18)
                }
                Glyph(Glyphs.CHEVRON, 16.dp, Palette.muted)
            }

            val account = store.account
            if (account != null) {
                AccountGroup(
                    account,
                    onSignOut = { sheet = SettingsSheet.SIGN_OUT },
                    onDelete = { sheet = SettingsSheet.DELETE_ACCOUNT },
                )
            }

            Group("Training") {
                Row(
                    Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label("Units", 15, Modifier.weight(1f))
                    Row(
                        Modifier.width(104.dp).height(36.dp).box(Palette.background, 10.dp).padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        WeightUnit.entries.forEach { unit ->
                            val on = unit == settings.unit
                            Box(
                                Modifier.weight(1f).height(30.dp).box(if (on) Palette.border else Color.Transparent, 8.dp)
                                    .tap(RoundedCornerShape(8.dp)) { store.update { it.setUnit(unit) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                Label(
                                    unit.label, 13, color = if (on) Palette.text else Palette.text3,
                                    weight = if (on) SemiBold else Regular,
                                )
                            }
                        }
                    }
                }
                SettingRow("Weight step", "${num(settings.weightStep)} ${settings.unit.label}") { sheet = SettingsSheet.STEP }
                SettingRow("Weekly schedule", plural(settings.schedule.size, "day")) { sheet = SettingsSheet.SCHEDULE }
                SettingRow("Week starts on", settings.weekStart.fullName()) { sheet = SettingsSheet.WEEK_START }
            }

            Group("Data") {
                SettingRow("Export data", "CSV", divider = false) { export.launch("workouts-${store.today()}.csv") }
                SettingRow("Export body weight", "CSV") { exportWeights.launch("body-weight-${store.today()}.csv") }
                SettingRow("Import from another app", "") { import.launch(arrayOf("*/*")) }
            }

            Group("Appearance") {
                SettingRow(
                    "Accent colour", settings.accent.label, swatch = Color(settings.accent.argb), divider = false,
                ) { sheet = SettingsSheet.ACCENT }
            }

            val version = remember {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }
            Label(
                "Version $version", 12, Modifier.fillMaxWidth().padding(top = 20.dp),
                color = Palette.muted, line = 16, align = TextAlign.Center,
            )
        }

        val cloud = store.account
        val unsent = (cloud?.state as? AccountState.SignedIn)?.confirmSignOut == true
        fun stay() {
            close()
            cloud?.staySignedIn()
        }
        Sheet(sheet == SettingsSheet.SIGN_OUT || unsent, ::stay) {
            SignOutSheet(unsent, onCancel = ::stay) {
                close()
                cloud?.signOut(evenIfUnsent = unsent)
            }
        }

        Sheet(sheet == SettingsSheet.DELETE_ACCOUNT, ::close) {
            ConfirmDelete(
                "Delete account?",
                "Your account and every workout, routine and weigh-in in it are removed, here and in the cloud. " +
                    "This can’t be undone. Google will ask you to confirm.",
                onCancel = ::close,
            ) {
                close()
                cloud?.delete(context)
            }
        }

        Sheet(sheet == SettingsSheet.NAME, ::close) {
            var name by remember(sheet) { mutableStateOf(store.data.settings.name) }
            fun apply() {
                store.update { it.copy(settings = it.settings.copy(name = name.trim())) }
                close()
            }
            SheetTitle("Your name")
            TextBox(name, { name = it }, "Name", Modifier.padding(top = 16.dp), focus = true, onDone = ::apply)
            PrimaryButton("Save", Modifier.padding(top = 24.dp).fillMaxWidth(), onClick = ::apply)
        }

        Sheet(sheet == SettingsSheet.STEP, ::close) {
            SheetTitle("Weight step", "Used by the − and + buttons while typing a weight.")
            Column(Modifier.padding(top = 16.dp)) {
                val steps = if (settings.unit == WeightUnit.KG) listOf(0.5, 1.0, 1.25, 2.5, 5.0)
                else listOf(1.0, 2.5, 5.0, 10.0)
                steps.forEach { step ->
                    ChoiceRow("${num(step)} ${settings.unit.label}", step == settings.weightStep, step == steps.last()) {
                        store.update { it.copy(settings = it.settings.copy(weightStep = step)) }
                        close()
                    }
                }
            }
        }

        Sheet(sheet == SettingsSheet.SCHEDULE, { if (scheduleDay != null) scheduleDay = null else close() }) {
            val day = scheduleDay
            val week = (0L..6L).map { settings.weekStart.plus(it) }
            if (day == null) {
                SheetTitle(
                    "Weekly schedule",
                    if (data.routines.isEmpty()) "Create a routine first, then give it a day." else "Pick a routine for each day.",
                )
                Column(Modifier.padding(top = 16.dp)) {
                    week.forEach { weekDay ->
                        Row(
                            Modifier.fillMaxWidth().height(48.dp).bottomLine(weekDay != week.last())
                                .tap { scheduleDay = weekDay },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val routine = data.routine(settings.schedule[weekDay])
                            Label(weekDay.fullName(), 15, Modifier.weight(1f), weight = Medium)
                            Label(
                                routine?.name ?: "Rest", 14,
                                color = if (routine == null) Palette.muted else Palette.text2, maxLines = 1,
                            )
                        }
                    }
                }
                PrimaryButton("Done", Modifier.padding(top = 24.dp).fillMaxWidth(), onClick = ::close)
            } else {
                SheetTitle(day.fullName())
                Column(Modifier.padding(top = 16.dp)) {
                    fun assign(routineId: Long?) {
                        store.update {
                            val schedule = if (routineId == null) it.settings.schedule - day
                            else it.settings.schedule + (day to routineId)
                            it.copy(settings = it.settings.copy(schedule = schedule))
                        }
                        scheduleDay = null
                    }
                    ChoiceRow("Rest", settings.schedule[day] == null, data.routines.isEmpty()) { assign(null) }
                    data.routines.forEach { routine ->
                        ChoiceRow(routine.name, settings.schedule[day] == routine.id, routine == data.routines.last()) {
                            assign(routine.id)
                        }
                    }
                }
            }
        }

        Sheet(sheet == SettingsSheet.WEEK_START, ::close) {
            SheetTitle("Week starts on")
            Column(Modifier.padding(top = 16.dp)) {
                val options = listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY)
                options.forEach { day ->
                    ChoiceRow(day.fullName(), day == settings.weekStart, day == options.last()) {
                        store.update { it.copy(settings = it.settings.copy(weekStart = day)) }
                        close()
                    }
                }
            }
        }

        Sheet(sheet == SettingsSheet.ACCENT, ::close) {
            SheetTitle("Accent colour")
            FlowRow(
                Modifier.padding(top = 16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Accent.entries.forEach { accent ->
                    Column(
                        Modifier.width(72.dp).tap(RoundedCornerShape(16.dp)) {
                            store.update { it.copy(settings = it.settings.copy(accent = accent)) }
                            close()
                        }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier.size(48.dp).box(Color(accent.argb), 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (accent == settings.accent) {
                                Glyph(Glyphs.CHECK, color = Palette.background, stroke = 2.6f, description = "Selected")
                            }
                        }
                        Label(accent.label, 13, color = Palette.text2)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Group(title: String, content: @Composable () -> Unit) =
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(title)
        Column(Modifier.fillMaxWidth().card(18.dp)) { content() }
    }

@Composable
internal fun SettingRow(
    title: String,
    value: String,
    swatch: Color? = null,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).box(Palette.hairline, 0.dp))
    Row(
        Modifier.fillMaxWidth().height(52.dp).tap(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Label(title, 15, Modifier.weight(1f))
        if (swatch != null) Box(Modifier.padding(end = 2.dp).size(16.dp).box(swatch, 8.dp))
        Label(value, 14, color = Palette.text3)
        Glyph(Glyphs.CHEVRON, 14.dp, Palette.text3)
    }
}
