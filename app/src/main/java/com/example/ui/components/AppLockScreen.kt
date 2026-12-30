package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AppStrings
import com.example.ui.theme.HeroEnd
import com.example.ui.theme.HeroMid
import com.example.ui.theme.HeroStart

@Composable
fun AppLockScreen(
    language: String,
    biometricAvailable: Boolean = false,
    onRequestBiometric: (() -> Unit)? = null,
    onSubmitPin: (String) -> Boolean,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) onRequestBiometric?.invoke()
    }

    fun pushDigit(d: String) {
        if (pin.length >= 4) return
        error = false
        pin += d
        if (pin.length == 4) {
            if (!onSubmitPin(pin)) {
                error = true
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(HeroStart, HeroMid, HeroEnd)))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(horizontal = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(
                AppStrings.tr("lock_title", language),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                AppStrings.tr("lock_subtitle", language),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(26.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { idx ->
                    val filled = idx < pin.length
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (filled) Color.White else Color.Transparent)
                            .border(2.dp, if (error) Color(0xFFFDA4AF) else Color.White.copy(alpha = 0.7f), CircleShape)
                    )
                }
            }
            if (error) {
                Spacer(Modifier.height(12.dp))
                Text(AppStrings.tr("wrong_pin", language), color = Color(0xFFFECDD3), style = MaterialTheme.typography.labelMedium)
            } else {
                Spacer(Modifier.height(28.dp))
            }

            Spacer(Modifier.height(16.dp))
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "BACK"),
            )
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { key ->
                        if (key == "BIO" && (!biometricAvailable || onRequestBiometric == null)) {
                            Spacer(Modifier.size(72.dp))
                        } else {
                            Surface(
                                onClick = {
                                    when (key) {
                                        "BACK" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                        "BIO" -> onRequestBiometric?.invoke()
                                        else -> pushDigit(key)
                                    }
                                },
                                modifier = Modifier
                                    .size(72.dp)
                                    .testTag("pin_key_$key"),
                                shape = RoundedCornerShape(36.dp),
                                color = if (key == "BIO") Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.14f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "BACK" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = Color.White)
                                        "BIO" -> Icon(Icons.Default.Fingerprint, contentDescription = "Fingerprint unlock", tint = Color.White, modifier = Modifier.size(30.dp))
                                        else -> Text(key, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
