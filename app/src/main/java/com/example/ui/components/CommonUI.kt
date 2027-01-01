package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FamilyMember
import com.example.domain.Money
import com.example.domain.TxType
import com.example.ui.theme.*

@Composable
fun SffCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extras = LocalSffTokens.current
    val radius = extras.cardCornerRadius
    val shape = RoundedCornerShape(radius)
    val isDefaultSurface = containerColor == MaterialTheme.colorScheme.surface
    val isTranslucentTint = !isDefaultSurface && containerColor.alpha < 0.5f

    val effectiveContainer = if (extras.isGlass) {
        when {
            isDefaultSurface -> {
                if (extras.isDark) Color(0xFF0F203A).copy(alpha = 0.66f)
                else Color.White.copy(alpha = 0.76f)
            }
            isTranslucentTint -> {
                // Blend subtle alert/status tint over a dark/light frosted base so it glows softly
                // instead of inflating to an opaque mustard/pink block that washes out text.
                val tintAlpha = (containerColor.alpha * if (extras.isDark) 1.6f else 1.25f)
                    .coerceIn(0.14f, 0.28f)
                val frostedBase = if (extras.isDark) Color(0xFF0F203A).copy(alpha = 0.70f)
                else Color.White.copy(alpha = 0.80f)
                containerColor.copy(alpha = tintAlpha).compositeOver(frostedBase)
            }
            else -> {
                containerColor.copy(alpha = if (extras.isDark) 0.78f else 0.86f)
            }
        }
    } else {
        containerColor
    }

    val effectiveContentColor = when {
        isDefaultSurface -> MaterialTheme.colorScheme.onSurface
        isTranslucentTint -> MaterialTheme.colorScheme.onSurface
        else -> {
            // Resolve content color from the opaque base color so translucent Glass containers
            // never cause Material3's contentColorFor() to fall back to pure Color.Black.
            MaterialTheme.colorScheme.contentColorFor(containerColor.copy(alpha = 1f))
                .takeOrElse { MaterialTheme.colorScheme.onSurface }
        }
    }

    val borderColor = if (extras.isGlass) {
        when {
            isTranslucentTint -> containerColor.copy(alpha = if (extras.isDark) 0.48f else 0.55f)
            extras.isDark -> Color.White.copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.92f)
        }
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    extras.isGlass && !extras.isDark -> Modifier.shadow(
                        elevation = 6.dp,
                        shape = shape,
                        ambientColor = Color(0xFF0284C7).copy(alpha = 0.14f),
                        spotColor = Color(0xFF0284C7).copy(alpha = 0.10f),
                    )
                    !extras.isDark && !extras.isGlass -> Modifier.shadow(
                        elevation = 4.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.06f),
                        spotColor = Color.Black.copy(alpha = 0.05f),
                    )
                    else -> Modifier
                }
            )
            .border(1.dp, borderColor, shape),
        shape = shape,
        color = effectiveContainer,
        contentColor = effectiveContentColor,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun MoneyText(
    paise: Long,
    hideAmounts: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSizeSp: Float = 16f,
    fontWeight: FontWeight = FontWeight.Bold,
    compact: Boolean = false,
) {
    val scale = LocalSffTokens.current.fontScale
    val text = if (compact) Money.formatINRCompact(paise, hideAmounts) else Money.formatINR(paise, hideAmounts)
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = TabularMoneyStyle.copy(fontSize = (fontSizeSp * scale).sp, fontWeight = fontWeight),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun AnimatedMoneyText(
    paise: Long,
    hideAmounts: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSizeSp: Float = 32f,
    fontWeight: FontWeight = FontWeight.Bold,
    compact: Boolean = false,
) {
    val startRef = androidx.compose.runtime.remember { longArrayOf(paise) }
    val shownRef = androidx.compose.runtime.remember { longArrayOf(paise) }
    val anim = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(paise) {
        if (shownRef[0] != paise) {
            startRef[0] = shownRef[0]
            anim.snapTo(0f)
            anim.animateTo(1f, animationSpec = tween(durationMillis = 480))
        }
    }
    val displayPaise = if (hideAmounts) {
        shownRef[0] = paise
        paise
    } else {
        val current = (startRef[0] + (paise - startRef[0]).toDouble() * anim.value.toDouble()).toLong()
        shownRef[0] = current
        current
    }
    MoneyText(
        paise = displayPaise,
        hideAmounts = hideAmounts,
        modifier = modifier,
        color = color,
        fontSizeSp = fontSizeSp,
        fontWeight = fontWeight,
        compact = compact,
    )
}

@Composable
fun MemberAvatar(
    member: FamilyMember?,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val bg = Color(member?.avatarColorHex ?: 0xFF2563EBL)
    val initials = member?.name?.split(" ")
        ?.take(2)
        ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
        ?.joinToString("")
        ?.ifBlank { "M" } ?: "M"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f).sp,
        )
    }
}

data class CategoryBadgeStyle(
    val icon: ImageVector,
    val bg: Color,
    val ink: Color,
)

/**
 * Returns clean rounded line icon + calming pastel circular badge matching the user's design tokens:
 * Lavender (#DDD6FE) subscriptions, Mint (#A7F3D0) groceries, Peach (#FED7AA) dining, Sky (#BAE6FD) transport, etc.
 */
@Composable
fun categoryBadgeStyle(category: String): CategoryBadgeStyle {
    val isDark = LocalSffTokens.current.isDark
    val lower = category.lowercase()
    val raw = when {
        "grocer" in lower -> Triple(Icons.Outlined.ShoppingCart, PastelMint, PastelMintInk)
        "dining" in lower || "food" in lower -> Triple(Icons.Outlined.Restaurant, PastelPeach, PastelPeachInk)
        "transport" in lower || "fuel" in lower -> Triple(Icons.Outlined.DirectionsCar, PastelSky, PastelSkyInk)
        "subscrip" in lower -> Triple(Icons.Outlined.Autorenew, PastelLavender, PastelLavenderInk)
        "rent" in lower || "hous" in lower -> Triple(Icons.Outlined.Home, PastelIndigo, PastelIndigoInk)
        "utilit" in lower || "electric" in lower -> Triple(Icons.Outlined.Bolt, PastelButter, PastelButterInk)
        "medic" in lower || "health" in lower -> Triple(Icons.Outlined.MedicalServices, PastelRose, PastelRoseInk)
        "educat" in lower || "school" in lower -> Triple(Icons.Outlined.School, PastelSky, PastelSkyInk)
        "shop" in lower -> Triple(Icons.Outlined.ShoppingBag, PastelPeach, PastelPeachInk)
        "entertain" in lower -> Triple(Icons.Outlined.Movie, PastelLavender, PastelLavenderInk)
        "travel" in lower -> Triple(Icons.Outlined.Flight, PastelSky, PastelSkyInk)
        "insur" in lower -> Triple(Icons.Outlined.Shield, PastelIndigo, PastelIndigoInk)
        "gift" in lower || "charit" in lower -> Triple(Icons.Outlined.CardGiftcard, PastelRose, PastelRoseInk)
        "salary" in lower || "income" in lower || "bonus" in lower || "freelance" in lower || "dividend" in lower || "interest" in lower || "refund" in lower ->
            Triple(Icons.Outlined.TrendingUp, PastelMint, PastelMintInk)
        "emi" in lower || "loan" in lower || "credit card" in lower || "debt" in lower ->
            Triple(Icons.Outlined.AccountBalance, PastelButter, PastelButterInk)
        "sip" in lower || "ppf" in lower || "nps" in lower || "fd" in lower || "saving" in lower || "gold" in lower || "epf" in lower || "emergency" in lower ->
            Triple(Icons.Outlined.Savings, PastelMint, PastelMintInk)
        "transfer" in lower -> Triple(Icons.Outlined.SwapHoriz, PastelIndigo, PastelIndigoInk)
        else -> Triple(Icons.Outlined.ReceiptLong, PastelSlate, PastelSlateInk)
    }
    return if (isDark) {
        CategoryBadgeStyle(raw.first, raw.second.copy(alpha = 0.22f), raw.second)
    } else {
        CategoryBadgeStyle(raw.first, raw.second, raw.third)
    }
}

@Composable
fun CategoryIconBadge(
    category: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val style = categoryBadgeStyle(category)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(style.bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = category,
            tint = style.ink,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun txTypeColor(type: String): Color {
    val extras = LocalSffTokens.current
    return when (type) {
        TxType.INCOME.key -> extras.positive
        TxType.EXPENSE.key -> extras.alert
        TxType.SAVING.key -> extras.positive
        TxType.DEBT_PAYMENT.key -> extras.warning
        TxType.TRANSFER.key -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, shape = CircleShape) {
                Text(
                    actionLabel,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun EmptyHint(
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 26.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (iconRes != null) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = message,
                modifier = Modifier.size(104.dp),
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            FilledTonalButton(onClick = onAction, shape = CircleShape) {
                Text(actionLabel)
            }
        }
    }
}
