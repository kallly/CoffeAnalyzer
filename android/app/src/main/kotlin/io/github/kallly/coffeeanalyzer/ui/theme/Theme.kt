package io.github.kallly.coffeeanalyzer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kallly.coffeeanalyzer.R
import io.github.kallly.coffeeanalyzer.data.ThemeChoice

/** Seules les couleurs changent d'un style à l'autre ; formes, polices et disposition sont communes. */
data class Palette(
    val dark: Boolean,
    val background: Color,
    val card: Color,
    val chip: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    /** Valeur reprise du café précédent. */
    val carried: Color,
    val carriedCard: Color,
    /** Séries de graphique : cible, et cafés réels. */
    val target: Color,
    val actual: Color,
    /** Troisième série, pour comparer trois cafés. */
    val third: Color,
    val danger: Color,
)

val Carnet = Palette(
    false, Color(0xFFF6F1E7), Color(0xFFFFFCF5), Color(0xFFEFE6D6), Color(0xFFDDD0BC), Color(0xFF2E1D14), Color(0xFF735F50),
    Color(0xFFA8452A), Color(0xFFFFF9F0), Color(0xFF2A6356), Color(0xFFDFECE3), Color(0xFFA8452A), Color(0xFF007F9E), Color(0xFFB08A00), Color(0xFFA32135),
)
val Labo = Palette(
    false, Color(0xFFEEF1F2), Color(0xFFFFFFFF), Color(0xFFE7ECEE), Color(0xFFD0D8DC), Color(0xFF12191C), Color(0xFF556268),
    Color(0xFF0B6E99), Color(0xFFFFFFFF), Color(0xFF854800), Color(0xFFFFEFCF), Color(0xFF0B7FB0), Color(0xFFD9541E), Color(0xFF6A3FA0), Color(0xFFB3261E),
)
val Nuit = Palette(
    true, Color(0xFF17110E), Color(0xFF241B16), Color(0xFF35291F), Color(0xFF46372D), Color(0xFFF6EADB), Color(0xFFB9A593),
    Color(0xFFE09A5F), Color(0xFF24140A), Color(0xFF98CFBD), Color(0xFF1D352E), Color(0xFFC97B3F), Color(0xFF1FA08C), Color(0xFF9A7BD0), Color(0xFFF2938C),
)

val LocalPalette = staticCompositionLocalOf { Carnet }

val Body = FontFamily(
    Font(R.font.figtree_400, FontWeight.Normal), Font(R.font.figtree_500, FontWeight.Medium),
    Font(R.font.figtree_600, FontWeight.SemiBold), Font(R.font.figtree_700, FontWeight.Bold),
)
val Display = FontFamily(Font(R.font.bricolage_600, FontWeight.SemiBold), Font(R.font.bricolage_700, FontWeight.Bold))

private fun display(size: Int, line: Int, w: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Display, fontWeight = w, fontSize = size.sp, lineHeight = line.sp)

private fun body(size: Int, line: Int, w: FontWeight = FontWeight.Medium) =
    TextStyle(fontFamily = Body, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, fontFeatureSettings = "tnum")

private val Type = Typography(
    displayLarge = display(56, 60), displayMedium = display(44, 48), displaySmall = display(34, 40),
    headlineLarge = display(30, 36), headlineMedium = display(26, 31), headlineSmall = display(22, 27),
    titleLarge = display(20, 25), titleMedium = display(17, 22, FontWeight.SemiBold), titleSmall = body(15, 20, FontWeight.SemiBold),
    bodyLarge = body(16, 23), bodyMedium = body(15, 21), bodySmall = body(13, 18),
    labelLarge = body(15, 20, FontWeight.SemiBold), labelMedium = body(14, 18, FontWeight.SemiBold), labelSmall = body(12, 16, FontWeight.SemiBold),
)

object Radius { val tile = 16.dp; val chip = 12.dp; val button = 16.dp }

fun palette(choice: ThemeChoice, systemDark: Boolean) = when (choice) {
    ThemeChoice.AUTO -> if (systemDark) Nuit else Carnet
    ThemeChoice.CARNET -> Carnet
    ThemeChoice.LABO -> Labo
    ThemeChoice.NUIT -> Nuit
}

@Composable
fun CoffeeTheme(choice: ThemeChoice = ThemeChoice.AUTO, content: @Composable () -> Unit) {
    val p = palette(choice, isSystemInDarkTheme())
    val base = if (p.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accent, onPrimaryContainer = p.onAccent,
        secondary = p.carried, onSecondary = p.card, secondaryContainer = p.chip, onSecondaryContainer = p.ink,
        tertiary = p.actual, background = p.background, onBackground = p.ink, surface = p.background, onSurface = p.ink,
        surfaceVariant = p.chip, onSurfaceVariant = p.muted, surfaceContainerLowest = p.card, surfaceContainerLow = p.card,
        surfaceContainer = p.card, surfaceContainerHigh = p.card, surfaceContainerHighest = p.chip, surfaceTint = Color.Transparent,
        outline = p.muted, outlineVariant = p.line, error = p.danger, inverseSurface = p.ink, inverseOnSurface = p.background,
        inversePrimary = p.accent,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Type,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(Radius.tile),
                large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp),
            ),
        ) {
            CompositionLocalProvider(LocalContentColor provides p.ink, content = content)
        }
    }
}
