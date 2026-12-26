package app.habittracker.ui

import android.content.res.Resources
import app.habittracker.R
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold

/** Where a count stands, in words: colour is never the only signal. Null without a threshold. */
fun statusOf(
    resources: Resources,
    count: Int,
    threshold: Threshold?,
): String? {
    if (threshold == null) return null
    val limit = threshold.direction == Direction.LIMIT
    val apart = count - threshold.value
    return when {
        apart < 0 -> resources.getString(if (limit) R.string.left else R.string.to_go, -apart)
        apart == 0 -> resources.getString(if (limit) R.string.at_limit else R.string.reached)
        else -> resources.getString(if (limit) R.string.over_limit else R.string.extra, apart)
    }
}
