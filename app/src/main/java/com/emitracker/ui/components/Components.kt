package com.emitracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emitracker.ui.theme.Numeric

/** A label on the left and an amount on the right, optionally with a colour key. */
@Composable
fun AmountRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    note: String? = null,
    emphasize: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                color = if (emphasize) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
        Text(
            value,
            style = (if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
                .merge(Numeric),
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** Horizontal stacked bar showing the share of each component. */
@Composable
fun BreakdownBar(segments: List<Pair<Double, Color>>, modifier: Modifier = Modifier) {
    val visible = segments.filter { it.first > 0 }
    val total = visible.sumOf { it.first }
    Row(
        modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        visible.forEach { (value, color) ->
            Box(
                Modifier
                    .weight((value / total).toFloat().coerceAtLeast(0.005f))
                    .height(12.dp)
                    .background(color),
            )
        }
    }
}

/** Small caption-over-value block used in summary cards. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = color.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant })
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.merge(Numeric),
            fontWeight = FontWeight.SemiBold,
            color = color.takeOrElse { MaterialTheme.colorScheme.onSurface },
        )
    }
}

@Composable
private fun Color.takeOrElse(fallback: @Composable () -> Color): Color =
    if (this == Color.Unspecified) fallback() else this
