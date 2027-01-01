package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.Money
import com.example.domain.PaymentModeShare

private fun paymentModeColor(mode: String): Color = when (mode) {
    "UPI" -> Color(0xFF0EA5E9)
    "Card" -> Color(0xFFF59E0B)
    "Cash" -> Color(0xFF10B981)
    "NetBanking" -> Color(0xFF8B5CF6)
    else -> Color(0xFF64748B)
}

private fun paymentModeLabel(mode: String, isHi: Boolean): String = if (!isHi) mode else when (mode) {
    "UPI" -> "UPI"
    "Card" -> "कार्ड"
    "Cash" -> "नकद"
    "NetBanking" -> "नेटबैंकिंग"
    else -> "अन्य"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentModeSplitCard(
    shares: List<PaymentModeShare>,
    hideAmounts: Boolean,
    language: String,
    modifier: Modifier = Modifier,
) {
    if (shares.isEmpty()) return
    val isHi = language == "hi"
    SffCard(modifier = modifier.testTag("payment_mode_split_card"), contentPadding = 16.dp) {
        Text(
            if (isHi) "भुगतान माध्यम विभाजन" else "Payment Mode Split",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            shares.forEach { s ->
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(s.pct.coerceAtLeast(0.03f))
                        .background(paymentModeColor(s.mode)),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shares.forEach { s ->
                val c = paymentModeColor(s.mode)
                Surface(
                    shape = CircleShape,
                    color = c.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                        Text(
                            "${paymentModeLabel(s.mode, isHi)} ${(s.pct * 100).toInt()}% • ${Money.formatINRCompact(s.amountPaise, hideAmounts)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
