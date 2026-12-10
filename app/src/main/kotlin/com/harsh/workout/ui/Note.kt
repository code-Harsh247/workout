package com.harsh.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

private val quickNotes = listOf("Felt strong", "Low energy", "Poor sleep", "Short on time")

@Composable
fun NoteSheet(
    visible: Boolean,
    context: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) = Sheet(visible, onDismiss) {
    // Reset to the saved note each time the sheet opens.
    var note by remember(visible, initial) { mutableStateOf(initial) }
    Row(verticalAlignment = Alignment.Bottom) {
        Label("Add a note", 22, Modifier.weight(1f), weight = SemiBold, line = 28, font = Grotesk, spacing = -0.01f)
        Label(context, 13, color = Palette.muted, maxLines = 1)
    }
    BasicTextField(
        value = note,
        onValueChange = { note = it },
        modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(132.dp)
            .semantics { contentDescription = "Note" },
        textStyle = textStyle(15, line = 22),
        cursorBrush = SolidColor(LocalAccent.current),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxSize().box(Palette.background, 16.dp, LocalAccent.current)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (note.isEmpty()) {
                    Label("How did it feel? Sleep, energy, anything that hurt…", 15, color = Palette.muted, line = 22)
                }
                inner()
            }
        },
    )
    Label("Quick add", 12, Modifier.padding(top = 16.dp, bottom = 8.dp), color = Palette.muted, line = 16)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        quickNotes.forEach { quick ->
            Box(
                Modifier.height(36.dp).box(Palette.surface2, 18.dp, Palette.border)
                    .tap(RoundedCornerShape(18.dp)) {
                        note = if (note.isBlank()) quick else "${note.trimEnd().trimEnd('.')}. $quick"
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Label(quick, 13, color = Palette.text2, weight = Medium) }
        }
    }
    PrimaryButton("Save note", Modifier.padding(top = 24.dp).fillMaxWidth()) { onSave(note) }
}
