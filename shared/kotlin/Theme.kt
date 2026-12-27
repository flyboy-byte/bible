package com.flyboybyte.bible

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The Cattle Records record book, for reading: warm paper, ink, ruled lines, square corners, serif.
data class Palette(val paper: Color, val ink: Color, val soft: Color, val line: Color, val accent: Color)

private fun palette(paper: Long, ink: Long, soft: Long, line: Long, accent: Long) =
    Palette(Color(paper), Color(ink), Color(soft), Color(line), Color(accent))

val PALETTES = linkedMapOf(
    "Paper" to palette(0xFFFBF5E6, 0xFF2A2118, 0xFF5A4C3A, 0xFFBBA77F, 0xFF8C2F1B),
    "Vellum" to palette(0xFFEBDDC0, 0xFF2B1D0E, 0xFF51402A, 0xFFA68D60, 0xFF8A2A14),
    "White" to palette(0xFFFFFFFF, 0xFF000000, 0xFF333333, 0xFF999999, 0xFFA00000),
    "Lamp" to palette(0xFF1B1611, 0xFFE8DCC3, 0xFFB5A586, 0xFF574A36, 0xFFD98A6C),
)

val LocalPalette = staticCompositionLocalOf { PALETTES.getValue("Paper") }
val Paper: Color @Composable get() = LocalPalette.current.paper
val Ink: Color @Composable get() = LocalPalette.current.ink
val Soft: Color @Composable get() = LocalPalette.current.soft
val Line: Color @Composable get() = LocalPalette.current.line
val Accent: Color @Composable get() = LocalPalette.current.accent
val Square = RoundedCornerShape(4.dp)

@Composable
fun AppTheme(name: String, content: @Composable () -> Unit) {
    val p = PALETTES[name] ?: PALETTES.getValue("Paper")
    // Every slot Material might use is set, so no default purple shows through.
    val colors = lightColorScheme(
        primary = p.ink, onPrimary = p.paper, primaryContainer = p.paper, onPrimaryContainer = p.ink,
        secondary = p.ink, onSecondary = p.paper, secondaryContainer = p.paper, onSecondaryContainer = p.ink,
        tertiary = p.accent, background = p.paper, onBackground = p.ink, surface = p.paper, onSurface = p.ink,
        surfaceVariant = p.paper, onSurfaceVariant = p.soft, outline = p.ink, outlineVariant = p.line,
        surfaceContainerLowest = p.paper, surfaceContainerLow = p.paper, surfaceContainer = p.paper,
        surfaceContainerHigh = p.paper, surfaceContainerHighest = p.paper,
    )
    val base = Typography()
    fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif)
    val type = Typography(
        titleLarge = base.titleLarge.serif(), titleMedium = base.titleMedium.serif(), bodyLarge = base.bodyLarge.serif(),
        bodyMedium = base.bodyMedium.serif(), bodySmall = base.bodySmall.serif(), labelLarge = base.labelLarge.serif(),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = colors, typography = type) { Surface(Modifier.fillMaxSize(), content = content) }
    }
}

@Composable
fun Rule() = HorizontalDivider(thickness = 1.dp, color = Line)

@Composable
fun DoubleRule() = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    HorizontalDivider(thickness = 1.dp, color = Soft)
    HorizontalDivider(thickness = 1.dp, color = Soft)
}

/** Solid = the main thing or the picked choice, outlined = everything else. */
@Composable
fun BookButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val ink = Ink
    val paper = Paper
    Box(
        modifier.heightIn(min = 48.dp).background(if (primary) ink else paper, Square).border(2.dp, ink, Square)
            .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (primary) paper else ink, fontSize = if (text.length > 10) 15.sp else 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun Tabs(options: List<String>, picked: String, onPick: (String) -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { BookButton(it, Modifier.weight(1f), primary = it == picked) { onPick(it) } }
    }

@Composable
fun Title(text: String) {
    Text(text, Modifier.padding(top = 8.dp, bottom = 8.dp), fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    DoubleRule()
}

@Composable
fun Heading(text: String) = Text(
    text.uppercase(), Modifier.padding(top = 14.dp, bottom = 4.dp),
    color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
)

/** One ruled line in the book. */
@Composable
fun LedgerRow(title: String, under: String = "", mark: String = "›", onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (under.isNotBlank()) Text(under, color = Soft, fontSize = 16.sp, maxLines = 2)
            }
            Text(mark, Modifier.padding(start = 8.dp), color = Soft, fontSize = 22.sp)
        }
        Rule()
    }
}

@Composable
fun Field(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), lines: Int = 1, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, modifier, label = { Text(label) }, shape = Square, singleLine = lines == 1, minLines = lines)
