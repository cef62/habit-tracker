package app.habittracker.ui

import androidx.compose.ui.graphics.Color
import app.habittracker.domain.Direction
import app.habittracker.domain.Level
import app.habittracker.domain.Threshold
import app.habittracker.domain.levelOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** A colour without its lightness, in OKLCH. */
data class Tone(
    val chroma: Double,
    val hue: Double,
)

/** The few tones a palette is made of. Every shade is derived from them. */
data class Palette(
    val id: String,
    val name: String,
    val background: Tone,
    val far: Tone,
    val near: Tone,
    val over: Tone,
    val goal: Tone,
    // One hue for everything: states differ by lightness alone.
    val soft: Boolean = false,
)

/** A palette made by the user: three choices. */
data class CustomPalette(
    val id: String,
    val name: String,
    val background: Tone,
    val limit: Tone,
    val goal: Tone,
) {
    fun toPalette() =
        Palette(
            id,
            name,
            background.copy(chroma = background.chroma.coerceAtMost(0.025)),
            far = limit,
            near = limit,
            over = limit,
            goal = goal,
        )
}

private fun single(
    id: String,
    name: String,
    background: Tone,
    tone: Tone,
) = Palette(id, name, background, tone, tone, tone, tone, soft = true)

/** From plain to colourful. */
val PRESETS =
    listOf(
        single("mono", "Mono", Tone(0.0, 0.0), Tone(0.0, 0.0)),
        single("ink", "Ink", Tone(0.012, 262.0), Tone(0.13, 262.0)),
        Palette(
            "duo",
            "Duo",
            Tone(0.008, 220.0),
            far = Tone(0.13, 38.0),
            near = Tone(0.13, 38.0),
            over = Tone(0.15, 32.0),
            goal = Tone(0.11, 200.0),
        ),
        Palette(
            "signal",
            "Signal",
            Tone(0.006, 250.0),
            far = Tone(0.12, 160.0),
            near = Tone(0.16, 85.0),
            over = Tone(0.19, 27.0),
            goal = Tone(0.16, 262.0),
        ),
        Palette(
            "dusk",
            "Dusk",
            Tone(0.012, 300.0),
            far = Tone(0.12, 155.0),
            near = Tone(0.16, 82.0),
            over = Tone(0.18, 12.0),
            goal = Tone(0.19, 292.0),
        ),
        Palette(
            "candy",
            "Candy",
            Tone(0.022, 340.0),
            far = Tone(0.15, 180.0),
            near = Tone(0.17, 95.0),
            over = Tone(0.23, 355.0),
            goal = Tone(0.18, 235.0),
        ),
    )

val DEFAULT_PALETTE = PRESETS.first { it.id == "dusk" }

/** The colours of one state of a tracker. */
data class StateColors(
    // The empty and the filled part of a level.
    val base: Color,
    val fill: Color,
    // Text and icons on both of them.
    val on: Color,
    // The quiet fill behind a dashboard row, under the normal text colours.
    val gauge: Color,
    // Strong enough to stand out as a chart bar on a card.
    val bar: Color,
)

/** Every colour the app and the widgets draw with, for one palette by day or by night. */
data class Shades(
    val background: Color,
    val card: Color,
    val ink: Color,
    val line: Color,
    val muted: Color,
    val plain: StateColors,
    val far: StateColors,
    val near: StateColors,
    val reached: StateColors,
    val past: StateColors,
    val goalEmpty: StateColors,
    val goalPart: StateColors,
    val goalFull: StateColors,
) {
    /** The one colour rule, shared by the app and the widget. */
    fun of(
        count: Int,
        threshold: Threshold?,
    ): StateColors {
        if (threshold?.direction == Direction.GOAL) {
            return when {
                count == 0 -> goalEmpty
                count < threshold.value -> goalPart
                else -> goalFull
            }
        }
        return when (levelOf(count, threshold)) {
            Level.PLAIN -> plain
            Level.FAR -> far
            Level.NEAR -> near
            Level.REACHED -> reached
            Level.PAST -> past
        }
    }
}

private fun linear(
    lightness: Double,
    chroma: Double,
    hue: Double,
): DoubleArray {
    val a = chroma * cos(hue * PI / 180)
    val b = chroma * sin(hue * PI / 180)
    val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s = (lightness - 0.0894841775 * a - 1.291485548 * b).pow(3)
    return doubleArrayOf(
        4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s,
    )
}

/** OKLCH as a screen colour. A chroma the screen cannot show is lowered until it can, so the hue stays. */
fun oklch(
    lightness: Double,
    tone: Tone,
): Color {
    var chroma = tone.chroma
    var rgb = linear(lightness, chroma, tone.hue)
    while (chroma > 0 && rgb.any { it < -0.0005 || it > 1.0005 }) {
        chroma = (chroma - 0.004).coerceAtLeast(0.0)
        rgb = linear(lightness, chroma, tone.hue)
    }
    val (r, g, b) =
        rgb.map {
            val v = it.coerceIn(0.0, 1.0)
            val encoded = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
            (encoded * 255 + 0.5).toInt()
        }
    return Color(r, g, b)
}

private fun Color.luminance(): Double {
    fun part(v: Float) = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    return 0.2126 * part(red) + 0.7152 * part(green) + 0.0722 * part(blue)
}

/** The WCAG contrast ratio, from 1 to 21. */
fun contrast(
    a: Color,
    b: Color,
): Double {
    val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
    return (high + 0.05) / (low + 0.05)
}

private operator fun Tone.times(factor: Double) = copy(chroma = chroma * factor)

// Moves the lightness in steps until the shade stands out from [against] by [ratio].
private fun standOut(
    start: Double,
    tone: Tone,
    against: Color,
    ratio: Double,
    lighter: Boolean,
): Color {
    var lightness = start
    var color = oklch(lightness, tone)
    while (contrast(color, against) < ratio && lightness > 0 && lightness < 1) {
        lightness += if (lighter) 0.01 else -0.01
        color = oklch(lightness, tone)
    }
    return color
}

// A little over 4.5, the least contrast for text.
private fun under(
    text: Color,
    start: Double,
    tone: Tone,
) = standOut(start, tone, text, 4.6, lighter = text.luminance() < 0.2)

private class Surface(
    val base: Color,
    val fill: Color,
    val on: Color,
)

fun Palette.shades(dark: Boolean): Shades {
    fun pick(
        day: Double,
        night: Double,
    ) = if (dark) night else day
    val ink = if (dark) oklch(0.95, background * 0.5) else oklch(0.22, background * 2.0)
    val card = oklch(pick(0.995, 0.27), background * pick(0.2, 1.3))
    val muted = if (dark) under(card, 0.76, background) else under(oklch(0.965, background), 0.45, background)

    fun tint(
        tone: Tone,
        base: Double,
        fill: Double,
        strength: Double,
    ): Surface {
        val on = if (dark) oklch(0.96, tone * 0.15) else oklch(0.24, tone * 0.5)
        return Surface(under(on, base, tone * (strength * 0.4)), under(on, fill, tone * strength), on)
    }

    fun solid(
        tone: Tone,
        lightness: Double,
    ): Surface {
        val on = if (lightness > 0.6) oklch(0.2, tone * 0.5) else oklch(0.99, tone * 0.05)
        val fill = under(on, lightness, tone)
        return Surface(fill, fill, on)
    }

    fun gauge(
        tone: Tone,
        strength: Double,
    ) = under(muted, pick(0.9, 0.37), tone * strength)

    // Graphics need 3:1 against what is behind them.
    fun bar(
        tone: Tone,
        day: Double,
        night: Double,
    ) = standOut(pick(day, night), tone, card, 3.05, lighter = dark)

    fun Surface.with(
        gauge: Color,
        bar: Color,
    ) = StateColors(base, fill, on, gauge, bar)

    val goalPart = if (dark) tint(goal, 0.3, 0.47, 0.65) else tint(goal, 0.95, 0.84, 0.5)
    val goalFull = solid(goal, if (soft) pick(0.72, 0.68) else pick(0.46, 0.82))
    val past =
        solid(
            over,
            if (dark) {
                0.85
            } else if (soft) {
                0.3
            } else {
                0.45
            },
        )
    val neutral = under(ink, pick(0.92, 0.33), background)
    val goalGauge = gauge(goal, 0.4)
    val goalBar = bar(goal, 0.68, 0.6)
    return Shades(
        background = oklch(pick(0.965, 0.2), background),
        card = card,
        ink = ink,
        line = oklch(pick(0.88, 0.38), background),
        muted = muted,
        plain = StateColors(neutral, neutral, ink, gauge = card, bar = ink),
        far =
            (if (dark) tint(far, 0.3, 0.42, 0.45) else tint(far, 0.955, 0.87, 0.4))
                .with(gauge(far, 0.35), bar(far, 0.68, 0.6)),
        near =
            (if (dark) tint(near, 0.32, 0.5, 0.75) else tint(near, 0.95, 0.82, 0.85))
                .with(gauge(near, 0.5), bar(near, 0.64, 0.72)),
        reached = solid(over, pick(0.72, 0.68)).with(gauge(over, 0.4), bar(over, 0.62, 0.68)),
        past = past.with(gauge(over, 0.55), bar = past.fill),
        goalEmpty = Surface(goalPart.base, goalPart.base, goalPart.on).with(goalGauge, goalBar),
        goalPart = goalPart.with(goalGauge, goalBar),
        goalFull = goalFull.with(goalGauge, bar(goal, 0.46, 0.82)),
    )
}
