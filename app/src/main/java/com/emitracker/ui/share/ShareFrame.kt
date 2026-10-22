package com.emitracker.ui.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.min
import kotlin.math.roundToInt

/** Shared images are phone-screen shaped (9:16), so they open full screen in chats without scrolling. */
const val SHARE_IMAGE_ASPECT = 9f / 16f

/**
 * Lays [content] out at full width and centres it in the frame. If it is taller than the frame
 * (a long loan name, several warnings), it is laid out wider so its text re-wraps onto fewer lines,
 * then scaled down uniformly until it fits. The image is never cropped.
 */
@Composable
fun ScaleToFit(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val child = measurables.single()
        val frameW = constraints.maxWidth
        val frameH = constraints.maxHeight
        val naturalH = child.maxIntrinsicHeight(frameW)
        // Widen by the overflow ratio: scaled back to the frame width, the content is then no taller
        // than the frame (re-wrapping only ever makes it shorter).
        val layoutW = if (naturalH <= frameH) frameW else (frameW.toLong() * naturalH / frameH).toInt()
        val placeable = child.measure(Constraints.fixedWidth(layoutW))
        val scale = min(1f, min(frameW.toFloat() / placeable.width, frameH.toFloat() / placeable.height))
        layout(frameW, frameH) {
            val x = ((frameW - placeable.width * scale) / 2).roundToInt()
            val y = ((frameH - placeable.height * scale) / 2).roundToInt()
            placeable.placeWithLayer(x, y) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}
