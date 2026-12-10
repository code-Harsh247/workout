package com.harsh.workout.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** Clips to [shape] first so the ripple follows it. */
fun Modifier.tap(shape: Shape = RoundedCornerShape(0.dp), enabled: Boolean = true, onClick: () -> Unit): Modifier =
    clip(shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)

fun Modifier.box(fill: Color, radius: Dp, line: Color? = null, width: Dp = 1.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val filled = clip(shape).background(fill)
    return if (line == null) filled else filled.border(width, line, shape)
}

fun Modifier.card(radius: Dp = 24.dp): Modifier = box(Palette.surface, radius, Palette.hairline)

fun Modifier.bottomLine(visible: Boolean = true, color: Color = Palette.hairline): Modifier =
    if (!visible) this else drawBehind {
        val y = size.height - 0.5.dp.toPx()
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }

fun Modifier.dashed(radius: Dp, color: Color = Palette.borderStrong): Modifier = drawBehind {
    val width = 1.dp.toPx()
    drawRoundRect(
        color,
        topLeft = Offset(width / 2, width / 2),
        size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    radius: Dp = 16.dp,
    size: Int = 15,
    fill: Color = LocalAccent.current,
    icon: String? = null,
    onClick: () -> Unit,
) = Row(
    modifier.height(height).clip(RoundedCornerShape(radius)).background(fill).tap(RoundedCornerShape(radius), onClick = onClick),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
) {
    if (icon != null) {
        Glyph(icon, 16.dp, Palette.background, filled = true)
        Spacer(Modifier.width(8.dp))
    }
    Label(text, size, color = Palette.background, weight = SemiBold, maxLines = 1)
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    radius: Dp = 16.dp,
    size: Int = 15,
    fill: Color = Palette.surface2,
    onClick: () -> Unit,
) = Box(
    modifier.height(height).box(fill, radius, Palette.border).tap(RoundedCornerShape(radius), onClick = onClick),
    contentAlignment = Alignment.Center,
) { Label(text, size, weight = Medium, maxLines = 1) }

@Composable
fun TextAction(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.text3,
    size: Int = 13,
    weight: androidx.compose.ui.text.font.FontWeight = Regular,
    height: Dp = 44.dp,
    onClick: () -> Unit,
) = Box(
    modifier.height(height).tap(RoundedCornerShape(10.dp), onClick = onClick),
    contentAlignment = Alignment.Center,
) { Label(text, size, color = color, weight = weight, maxLines = 1) }

@Composable
fun DashedButton(text: String, modifier: Modifier = Modifier, height: Dp = 48.dp, size: Int = 14, radius: Dp = 14.dp, onClick: () -> Unit) =
    Row(
        modifier.fillMaxWidth().height(height).dashed(radius).tap(RoundedCornerShape(radius), onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(Glyphs.PLUS, 16.dp, Palette.text2)
        Spacer(Modifier.width(6.dp))
        Label(text, size, color = Palette.text2, weight = Medium)
    }

@Composable
fun BackButton(onClick: () -> Unit, description: String = "Back") = Box(
    Modifier.size(44.dp).clip(CircleShape).background(Palette.surface)
        .border(1.dp, Palette.border, CircleShape).tap(CircleShape, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Glyph(Glyphs.BACK, description = description) }

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier, size: Int = 32) =
    Label(text, size, modifier, weight = SemiBold, line = size + 6, font = Grotesk, spacing = if (size >= 30) -0.02f else -0.01f)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Label(text, 15, modifier, weight = SemiBold, line = 20)

/** Small upper-case heading. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) =
    Label(text.uppercase(), 11, modifier, color = Palette.muted, weight = Medium, line = 14, spacing = 0.08f)

@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) = Row(
    modifier.fillMaxWidth().height(44.dp).box(Palette.surface, 14.dp).padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    options.forEachIndexed { i, option ->
        val on = i == selected
        Box(
            Modifier.weight(1f).height(36.dp)
                .box(if (on) Palette.border else Color.Transparent, 10.dp)
                .tap(RoundedCornerShape(10.dp)) { onSelect(i) },
            contentAlignment = Alignment.Center,
        ) {
            Label(option, 13, color = if (on) Palette.text else Palette.text3, weight = if (on) SemiBold else Medium)
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) = Box(
    Modifier.height(36.dp)
        .box(if (selected) Palette.text else Color.Transparent, 18.dp, if (selected) null else Palette.border)
        .tap(RoundedCornerShape(18.dp), onClick = onClick)
        .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
) {
    Label(text, 13, color = if (selected) Palette.background else Palette.text2, weight = if (selected) SemiBold else Regular)
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    valueColor: Color = Palette.text,
    large: Boolean = false,
) = Column(
    modifier.card(if (large) 20.dp else 18.dp).padding(if (large) 16.dp else 14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    Label(label, if (large) 12 else 11, color = Palette.muted, line = if (large) 16 else 14, maxLines = 1)
    Row(verticalAlignment = Alignment.Bottom) {
        Label(
            value, if (large) 26 else 20, color = valueColor, weight = SemiBold,
            line = if (large) 30 else 24, font = Grotesk, maxLines = 1,
        )
        if (unit != null) {
            Label(
                " $unit", if (large) 14 else 12, Modifier.padding(bottom = 2.dp),
                color = Palette.text3, weight = Medium, font = Grotesk, maxLines = 1,
            )
        }
    }
}

/** A logged set, as shown in past workouts. */
@Composable
fun SetChip(text: String, outlined: Boolean = false) = Box(
    Modifier.height(26.dp).box(Palette.surface2, 8.dp, if (outlined) LocalAccent.current else null)
        .padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
) { Label(text, 13, font = Grotesk, weight = Medium) }

@Composable
fun TextBox(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: String? = null,
    focus: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    Row(
        modifier.fillMaxWidth().height(48.dp).box(Palette.surface, 14.dp, Palette.hairline).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) Glyph(icon, 18.dp, Palette.muted)
        BasicTextField(
            value = field,
            onValueChange = {
                field = it
                if (it.text != value) onValue(it.text)
            },
            modifier = Modifier.weight(1f).focusRequester(requester),
            singleLine = true,
            textStyle = textStyle(15),
            cursorBrush = SolidColor(LocalAccent.current),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                onDone?.invoke()
            }),
            decorationBox = { inner ->
                if (field.text.isEmpty()) Label(placeholder, 15, color = Palette.muted)
                inner()
            },
        )
    }
    if (focus) LaunchedEffect(Unit) { requester.requestFocus() }
}

/** Bottom sheet over the current screen. Tapping the dimmed area or going back closes it. */
@Composable
fun Sheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val focusManager = LocalFocusManager.current
    val dismiss = {
        focusManager.clearFocus()
        onDismiss()
    }
    if (visible) BackHandler(onBack = dismiss)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            Box(
                Modifier.fillMaxSize().background(Palette.scrim).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Close",
                    onClick = dismiss,
                ),
            )
        }
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(220)) { it },
            exit = slideOutVertically(tween(180)) { it },
        ) {
            val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier.imePadding().fillMaxWidth().clip(shape).background(Palette.surface)
                    .border(1.dp, Palette.border, shape)
                    // Swallow taps so they don't reach the dimmed area.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = max(34.dp, inset + 10.dp)),
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(5.dp)
                        .box(Palette.borderStrong, 3.dp),
                )
                Spacer(Modifier.height(20.dp))
                content()
            }
        }
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null) {
    Label(title, 22, weight = SemiBold, line = 28, font = Grotesk, spacing = -0.01f)
    if (subtitle != null) Label(subtitle, 14, Modifier.padding(top = 4.dp), color = Palette.text3, line = 20)
}

/** A tappable row inside a sheet or a settings group. */
@Composable
fun ChoiceRow(text: String, selected: Boolean, last: Boolean = false, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().height(52.dp).bottomLine(!last).tap(onClick = onClick),
    verticalAlignment = Alignment.CenterVertically,
) {
    Label(text, 15, Modifier.weight(1f), weight = Medium)
    if (selected) Glyph(Glyphs.CHECK, 20.dp, LocalAccent.current, stroke = 2.4f, description = "Selected")
}

@Composable
fun StepButton(icon: String, description: String, onClick: () -> Unit) = Box(
    Modifier.size(44.dp).box(Palette.surface2, 12.dp, Palette.border).tap(RoundedCornerShape(12.dp), onClick = onClick),
    contentAlignment = Alignment.Center,
) { Glyph(icon, description = description) }

@Composable
fun EmptyState(icon: String, title: String, message: String, action: String, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(top = 120.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.size(64.dp).box(Palette.surface, 32.dp, Palette.hairline), contentAlignment = Alignment.Center) {
        Glyph(icon, 28.dp, Palette.text3, stroke = 1.6f)
    }
    Label(title, 17, Modifier.padding(top = 16.dp), weight = SemiBold, line = 22)
    Label(message, 14, Modifier.padding(top = 6.dp).width(260.dp), color = Palette.text3, line = 20, align = TextAlign.Center)
    PrimaryButton(action, Modifier.padding(top = 20.dp).width(180.dp), height = 48.dp, radius = 14.dp, onClick = onClick)
}
