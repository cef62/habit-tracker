package app.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.habittracker.R

val LocalShades = staticCompositionLocalOf<Shades> { error("Outside HabitTheme") }

// One variable font file, with the weights the app uses.
@OptIn(ExperimentalTextApi::class)
private val rubik =
    FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map {
            Font(R.font.rubik, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
        },
    )

private val typography =
    Typography().run {
        // The two styles the text fields take from the theme; every other text starts from LocalTextStyle.
        copy(bodyLarge = bodyLarge.copy(fontFamily = rubik), bodySmall = bodySmall.copy(fontFamily = rubik))
    }

/** Draws [content] on the background of [palette], with every Material colour taken from it. */
@Composable
fun HabitTheme(
    palette: Palette,
    content: @Composable () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val shades = remember(palette, dark) { palette.shades(dark) }
    val scheme =
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = shades.ink,
            onPrimary = shades.card,
            background = shades.background,
            onBackground = shades.ink,
            surface = shades.background,
            onSurface = shades.ink,
            onSurfaceVariant = shades.muted,
            surfaceContainerLow = shades.card,
            surfaceContainer = shades.card,
            surfaceContainerHigh = shades.card,
            surfaceContainerHighest = shades.card,
            outline = shades.muted,
            outlineVariant = shades.line,
            error = shades.past.bar,
        )
    MaterialTheme(colorScheme = scheme, typography = typography) {
        // Material's body text is spaced wide, with a fixed line height that does not suit every size used here.
        val text = LocalTextStyle.current.copy(letterSpacing = 0.sp, lineHeight = 1.3.em)
        CompositionLocalProvider(
            LocalShades provides shades,
            LocalContentColor provides shades.ink,
            LocalTextStyle provides text,
        ) {
            Box(Modifier.fillMaxSize().background(shades.background)) { content() }
        }
    }
}
