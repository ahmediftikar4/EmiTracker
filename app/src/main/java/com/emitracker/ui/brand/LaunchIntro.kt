package com.emitracker.ui.brand

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.delay

/** How long the finished badge stays up before the app appears. */
private const val HOLD_MS = 350L

/**
 * The launch screen: the ifSite badge reveal on the app's background, then a fade into the app.
 * Tapping anywhere skips it. [onDone] runs once it has faded out.
 */
@Composable
fun LaunchIntro(visible: Boolean, onFinished: () -> Unit) {
    var filmDone by remember { mutableStateOf(false) }
    LaunchedEffect(filmDone) {
        if (filmDone) {
            delay(HOLD_MS)
            onFinished()
        }
    }
    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = fadeOut(tween(250))) {
        val background = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .fillMaxSize()
                .background(background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Skip",
                    onClick = onFinished,
                ),
            contentAlignment = Alignment.Center,
        ) {
            IfSiteLogoFilm(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f),
                cut = FilmCut.Badge,
                palette = FilmPalette.onDark(background, MaterialTheme.colorScheme.onSurfaceVariant),
                // Zoom in on the badge: the middle of the 1920x1080 stage.
                viewport = Rect(360f, 300f, 1560f, 900f),
                drawGround = false,
                onFinished = { filmDone = true },
            )
        }
    }
}
