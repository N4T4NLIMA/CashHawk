package com.fabio.cashcontrol.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.R

/* Visual baseado no Ivy Wallet (GPL-3.0): preto/branco, roxo, verde e cantos arredondados. */

val Purple = Color(0xFF6B4DFF)
val IncomeColor = Color(0xFF14CC9E)
val ExpenseColor = Color(0xFFFF4060)
val Gray = Color(0xFF939199)

val PurpleGradient = Brush.horizontalGradient(listOf(Purple, Color(0xFFC34CFF)))
val IncomeGradient = Brush.horizontalGradient(listOf(IncomeColor, Color(0xFF49F2C8)))

/** Cores das etiquetas; cada nome recebe sempre a mesma. */
private val tagColors = listOf(
    Purple, Color(0xFF4CC3FF), IncomeColor, Color(0xFFF29F30),
    Color(0xFFFF4CA6), Color(0xFFC34CFF), Color(0xFF457BE6), Color(0xFFE67B45)
)

fun colorFor(name: String): Color = tagColors[name.hashCode().mod(tagColors.size)]

/** Fonte dos números. */
val NumberFont = FontFamily(
    Font(R.font.opensans_semibold, FontWeight.Medium),
    Font(R.font.opensans_bold, FontWeight.Bold),
    Font(R.font.opensans_extrabold, FontWeight.ExtraBold)
)

private val TextFont = FontFamily(
    Font(R.font.raleway_regular, FontWeight.Normal),
    Font(R.font.raleway_semibold, FontWeight.Medium),
    Font(R.font.raleway_bold, FontWeight.Bold),
    Font(R.font.raleway_extrabold, FontWeight.ExtraBold)
)

private val Type = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontFamily = TextFont, fontWeight = FontWeight.ExtraBold),
        titleMedium = titleMedium.copy(fontFamily = TextFont, fontWeight = FontWeight.Bold),
        bodyLarge = bodyLarge.copy(fontFamily = TextFont, fontWeight = FontWeight.Medium),
        bodyMedium = bodyMedium.copy(fontFamily = TextFont, fontWeight = FontWeight.Medium),
        bodySmall = bodySmall.copy(fontFamily = TextFont),
        labelLarge = labelLarge.copy(fontFamily = TextFont, fontWeight = FontWeight.Bold),
        labelMedium = labelMedium.copy(fontFamily = TextFont, fontWeight = FontWeight.Bold)
    )
}

private fun scheme(dark: Boolean): ColorScheme {
    val pure = if (dark) Color(0xFF09090A) else Color(0xFFFAFAFA)
    val inverse = if (dark) Color(0xFFFAFAFA) else Color(0xFF111114)
    val medium = if (dark) Color(0xFF2B2C2D) else Color(0xFFEFEEF0)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = Purple, onPrimary = Color.White,
        primaryContainer = Purple, onPrimaryContainer = Color.White,
        secondaryContainer = Purple, onSecondaryContainer = Color.White,
        background = pure, onBackground = inverse,
        surface = pure, onSurface = inverse,
        surfaceVariant = medium, onSurfaceVariant = Gray,
        surfaceContainer = medium, surfaceContainerHigh = medium, surfaceContainerHighest = medium,
        outline = Gray, outlineVariant = medium
    )
}

@Composable
fun CashHawkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = scheme(isSystemInDarkTheme()),
        typography = Type,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(16.dp), // campos de texto
            extraLarge = RoundedCornerShape(32.dp)  // diálogos
        ),
        content = content
    )
}
