@file:OptIn(ExperimentalTextApi::class)

package com.harsh.workout.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.harsh.workout.R

object Palette {
    val background = Color(0xFF0B0B0C)
    val surface = Color(0xFF151517)
    val surface2 = Color(0xFF1E1E21)
    val hairline = Color(0xFF1E1E21)
    val border = Color(0xFF26262A)
    val borderStrong = Color(0xFF3A3A40)
    val text = Color(0xFFF4F4F5)
    val text2 = Color(0xFFD4D4D8)
    val text3 = Color(0xFFA1A1AA)
    val muted = Color(0xFF8E8E96)
    val danger = Color(0xFFFF8A80)
    val bar = Color(0xFF2A2A2F)
    val rowDone = Color(0xFF1A1A1D)
    val cell = Color(0xFF232327)
    val scrim = Color(0x9E000000)
}

/** The one accent colour; Settings changes it. */
val LocalAccent = staticCompositionLocalOf { Color(0xFFC8F031) }

private fun face(resource: Int, weight: Int) = Font(
    resource,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Headings and every number. */
val Grotesk = FontFamily(face(R.font.space_grotesk, 500), face(R.font.space_grotesk, 600))

/** Everything else. */
val Inter = FontFamily(face(R.font.inter, 400), face(R.font.inter, 500), face(R.font.inter, 600))

val Regular = FontWeight(400)
val Medium = FontWeight(500)
val SemiBold = FontWeight(600)

fun textStyle(
    size: Int,
    color: Color = Palette.text,
    weight: FontWeight = Regular,
    line: Int = size + 5,
    font: FontFamily = Inter,
    spacing: Float = 0f,
    align: TextAlign = TextAlign.Unspecified,
) = TextStyle(
    color = color,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    fontFamily = font,
    letterSpacing = spacing.em,
    textAlign = align,
    fontFeatureSettings = if (font == Grotesk) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

@Composable
fun Label(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = Palette.text,
    weight: FontWeight = Regular,
    line: Int = size + 5,
    font: FontFamily = Inter,
    spacing: Float = 0f,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) = BasicText(
    text = text,
    modifier = modifier,
    style = textStyle(size, color, weight, line, font, spacing, align),
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
fun Label(text: AnnotatedString, size: Int, modifier: Modifier = Modifier, color: Color = Palette.text, line: Int = size + 5) =
    BasicText(text = text, modifier = modifier, style = textStyle(size, color, line = line))
