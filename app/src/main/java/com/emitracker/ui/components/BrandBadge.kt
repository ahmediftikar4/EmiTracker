package com.emitracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.emitracker.R
import com.emitracker.ui.Brand

/**
 * Space Grotesk, the typeface of the ifSite logo (SIL Open Font License; the license text ships in
 * assets/licenses/SpaceGrotesk-OFL.txt). Bundled so the badge also renders exactly in shared images.
 */
private val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

/**
 * The ifSite logo set in text: slate "ifSite" between slate brackets on a lime pill, optionally with
 * "Consulting" underneath, as on ifsite.in. Drawn here rather than copied from their image files;
 * the brackets are lines that span the whole text block, like the logo's.
 */
@Composable
fun IfSiteBadge(modifier: Modifier = Modifier, size: TextUnit = 16.sp, withConsulting: Boolean = false) {
    val name = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = size,
        letterSpacing = (-0.04).em,
        color = Brand.Slate,
    )
    val unit = size.value.dp
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = Brand.COMPANY_FULL },
        color = Brand.Lime,
        shape = RoundedCornerShape(percent = 22),
    ) {
        Row(
            Modifier
                .height(IntrinsicSize.Min)
                .padding(horizontal = unit * 0.45f, vertical = unit * 0.25f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Bracket(left = true, unit = unit)
            Column(
                Modifier.padding(horizontal = unit * 0.3f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(Brand.COMPANY, style = name)
                if (withConsulting) {
                    Text(
                        "Consulting",
                        style = name.copy(fontWeight = FontWeight.Medium, fontSize = size * 0.39f, letterSpacing = 0.em),
                    )
                }
            }
            Bracket(left = false, unit = unit)
        }
    }
}

/** One square bracket drawn as lines, as tall as the text beside it. */
@Composable
private fun Bracket(left: Boolean, unit: Dp) {
    Canvas(
        Modifier
            .fillMaxHeight()
            .padding(vertical = unit * 0.12f)
            .width(unit * 0.28f),
    ) {
        val stroke = (unit * 0.09f).toPx()
        val x = if (left) stroke / 2 else size.width - stroke / 2
        val armEnd = if (left) size.width else 0f
        drawLine(Brand.Slate, Offset(x, 0f), Offset(x, size.height), stroke)
        drawLine(Brand.Slate, Offset(x, stroke / 2), Offset(armEnd, stroke / 2), stroke)
        drawLine(Brand.Slate, Offset(x, size.height - stroke / 2), Offset(armEnd, size.height - stroke / 2), stroke)
    }
}

/** Small "EMI Tracker · Made by [ifSite]" line for the bottom of screens. */
@Composable
fun MadeByFooter(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "open About", onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${Brand.APP_NAME} · Made by",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        IfSiteBadge(size = 13.sp)
    }
}
