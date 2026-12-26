package app.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.habittracker.R

private fun icon(
    path: String,
    width: Float = 2.5f,
) = ImageVector
    .Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(
        addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

internal object Icons {
    val plus = icon("M12 5v14M5 12h14")
    val minus = icon("M5 12h14")
    val back = icon("M15 5l-7 7 7 7")
    val down = icon("M5 9l7 7 7-7")
    val open = icon("M8 16L18 6M9.5 6H18v8.5")
    val colours =
        icon(
            "M14 9a5 5 0 1 1-10 0a5 5 0 1 1 10 0M20 9a5 5 0 1 1-10 0a5 5 0 1 1 10 0" +
                "M17 14.5a5 5 0 1 1-10 0a5 5 0 1 1 10 0",
            width = 2f,
        )
}

/** One line that shrinks to the width it has instead of being cut. */
@Composable
internal fun FitText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    weight: FontWeight = FontWeight.Normal,
    style: TextStyle = TextStyle.Default,
    smallest: Dp = 6.dp,
) = Text(
    text,
    modifier,
    color = color,
    fontWeight = weight,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    style = style.copy(fontFamily = LocalTextStyle.current.fontFamily),
    autoSize =
        TextAutoSize.StepBased(
            minFontSize =
                with(LocalDensity.current) {
                    smallest.toSp()
                },
            maxFontSize = size,
            stepSize = 0.5.sp,
        ),
)

// Tabular digits keep a count from shifting sideways as it changes.
internal val countStyle = TextStyle(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

@Composable
internal fun IconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 24.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    container: Color = Color.Transparent,
    tint: Color = LocalContentColor.current,
    outline: Boolean = false,
) = Box(
    modifier
        .alpha(if (enabled) 1f else 0.4f)
        .clip(shape)
        .background(container)
        .then(if (outline) Modifier.border(2.dp, tint, shape) else Modifier)
        .clickable(enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) {
    Icon(icon, null, Modifier.size(iconSize), tint)
}

@Composable
internal fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
) = Box(
    modifier
        .clip(RoundedCornerShape(16.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp)
        .padding(horizontal = 8.dp),
    contentAlignment = Alignment.Center,
) {
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium, style = LocalTextStyle.current.merge(style))
}

/** The one main action of a screen. */
@Composable
internal fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = LocalShades.current.ink,
    content: Color = LocalShades.current.card,
) = Box(
    modifier
        .fillMaxWidth()
        .alpha(if (enabled) 1f else 0.4f)
        .clip(RoundedCornerShape(20.dp))
        .background(container)
        .clickable(enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 60.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
) {
    Text(text, color = content, fontSize = 18.sp, fontWeight = FontWeight.Medium)
}

@Composable
internal fun Header(
    title: String,
    onBack: () -> Unit,
    action: @Composable RowScope.() -> Unit = {},
) = Row(
    Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    IconButton(Icons.back, stringResource(R.string.back), onBack, Modifier.size(48.dp))
    Text(
        title,
        Modifier.weight(1f).semantics { heading() },
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    action()
}

/** The number, title and status of a tracker, as the dashboard and the widget's choice show it. */
@Composable
internal fun RowScope.TrackerSummary(
    count: Int,
    title: String,
    line: String,
    colors: StateColors,
) {
    Box(
        Modifier.size(64.dp).background(colors.fill, RoundedCornerShape(16.dp)).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        FitText("$count", 36.sp, color = colors.on, style = countStyle, weight = FontWeight.SemiBold)
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (' ' in title) {
            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            // A second line would break the word in the middle.
            FitText(title, 17.sp, weight = FontWeight.Medium, smallest = 12.dp)
        }
        // As high as its largest text: a row must not change its height when longer words shrink this line.
        val height = with(LocalDensity.current) { (15.sp * 1.3f).toDp() }
        Box(Modifier.height(height), contentAlignment = Alignment.CenterStart) {
            FitText(line, 15.sp, color = LocalShades.current.muted)
        }
    }
}
