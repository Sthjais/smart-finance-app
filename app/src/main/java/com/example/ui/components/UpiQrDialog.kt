package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.Money
import com.example.domain.SplitUpiPrefs
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    if (content.isBlank()) return null
    return runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        val black = 0xFF111827.toInt()
        val white = 0xFFFFFFFF.toInt()
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (matrix.get(x, y)) black else white
            }
        }
        Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }.getOrNull()
}

fun launchUpiPayIntent(context: Context, upiUri: String, isHindi: Boolean) {
    if (upiUri.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(
            context,
            if (isHindi) "इस फ़ोन पर कोई UPI ऐप नहीं मिला" else "No UPI app found on this device",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
fun UpiQrDialog(
    payeeName: String,
    upiId: String,
    amountPaise: Long,
    note: String,
    hideAmounts: Boolean,
    language: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isHi = language == "hi"
    val upiUri = remember(upiId, payeeName, amountPaise, note) {
        SplitUpiPrefs.buildUpiPayUri(upiId, payeeName, amountPaise, note)
    }
    val qrBitmap = remember(upiUri) { generateQrBitmap(upiUri, 512) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isHi) "$payeeName को भुगतान करें" else "Pay $payeeName",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "UPI QR code for $payeeName",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().testTag("upi_qr_image"),
                        )
                    }
                }
                Text(
                    Money.formatINR(amountPaise, hideAmounts),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    upiId,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("UPI Link", upiUri))
                            Toast.makeText(
                                context,
                                if (isHi) "UPI लिंक कॉपी हुआ" else "UPI link copied",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("upi_copy_link_btn"),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHi) "कॉपी" else "Copy", maxLines = 1)
                    }
                    Button(
                        onClick = { launchUpiPayIntent(context, upiUri, isHi) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("upi_open_app_btn"),
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHi) "पे करें" else "Pay UPI", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHi) "बंद करें" else "Close")
            }
        },
    )
}
