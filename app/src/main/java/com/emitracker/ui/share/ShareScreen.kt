package com.emitracker.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.emitracker.domain.LoanPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/**
 * Shows the share image exactly as it will be sent, and shares it as a PNG with a text caption.
 * [installmentNumber] picks a specific EMI; null means the next unpaid one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    plan: LoanPlan,
    installmentNumber: Int?,
    today: LocalDate,
    onBack: () -> Unit,
    /** Share the whole loan (overview, cost breakdown, repayment) instead of one EMI. */
    loanSummary: Boolean = false,
) {
    val installment = remember(plan, installmentNumber, today) { shareInstallment(plan, installmentNumber, today) }
    SharePreviewScreen(
        title = if (loanSummary) "Share loan summary" else "Share EMI details",
        caption = { if (loanSummary) summaryText(plan, today) else reminderText(plan, installment, today) },
        onBack = onBack,
    ) {
        if (loanSummary) {
            LoanSummaryCard(plan, today, Modifier.fillMaxWidth())
        } else {
            EmiShareCard(plan, installment, today, Modifier.fillMaxWidth())
        }
    }
}

/**
 * The share screen around any share image: [image] exactly as it will be sent, and a Share button
 * that sends it as a PNG with [caption].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePreviewScreen(
    title: String,
    caption: () -> String,
    onBack: () -> Unit,
    image: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Sends this image with a short text summary. Pick WhatsApp, SMS or any app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Button(
                        enabled = !sharing,
                        onClick = {
                            sharing = true
                            scope.launch {
                                try {
                                    shareImage(
                                        context = context,
                                        image = layer.toImageBitmap(),
                                        caption = caption(),
                                    )
                                } catch (e: Exception) {
                                    Log.e("ShareScreen", "Sharing failed", e)
                                    Toast.makeText(context, "Couldn't create the image", Toast.LENGTH_SHORT).show()
                                } finally {
                                    sharing = false
                                }
                            }
                        },
                    ) {
                        if (sharing) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Share")
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            // Everything inside this box is recorded into [layer] and becomes the shared image.
            Box(
                Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .aspectRatio(SHARE_IMAGE_ASPECT)
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
                    .background(ShareImageBackground)
                    .padding(14.dp),
            ) {
                ScaleToFit(Modifier.fillMaxSize()) { image() }
            }
        }
    }
}

private suspend fun shareImage(context: Context, image: ImageBitmap, caption: String) {
    val uri: Uri = withContext(Dispatchers.IO) {
        var bitmap = image.asAndroidBitmap()
        // Hardware bitmaps live in GPU memory; copy to a normal bitmap before encoding.
        if (bitmap.config == Bitmap.Config.HARDWARE) bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "emi-reminder.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, caption)
        // ClipData lets the share sheet show a preview and passes read access to the chosen app.
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share EMI details"))
}
