package com.example.ui.screens.more

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.SffCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppBuildMetadata(
    val versionName: String,
    val versionCode: Int,
    val updatedDate: String,
)

object AppBuildInfoHelper {
    fun read(context: Context): AppBuildMetadata {
        val lastUpdateMs = runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).lastUpdateTime
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0).lastUpdateTime
            }
        }.getOrDefault(0L)
        val dateLabel = if (lastUpdateMs > 0L) {
            SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(lastUpdateMs))
        } else {
            "—"
        }
        return AppBuildMetadata(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            updatedDate = dateLabel,
        )
    }
}

@Composable
fun AboutAppScreen(
    language: String,
) {
    val context = LocalContext.current
    val isHi = language == "hi"
    val info = remember(context) { AppBuildInfoHelper.read(context) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("about_app_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Minimal Centered Hero
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = "Super Finance logo",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    if (isHi) "सुपर फाइनेंस" else "Super Finance",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (isHi) "सरल और सुरक्षित परिवार बजट ऐप" else "Simple, private family finance",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (isHi) "संस्करण ${info.versionName} (बिल्ड ${info.versionCode})"
                    else "Version ${info.versionName} (Build ${info.versionCode})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("about_version_badge"),
                )
            }
        }

        // Single Clean Info Card
        item {
            SffCard(modifier = Modifier.fillMaxWidth().testTag("about_build_info_card")) {
                AboutDetailRow(
                    label = if (isHi) "संस्करण" else "Version",
                    value = "${info.versionName} (${info.versionCode})",
                )
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutDetailRow(
                    label = if (isHi) "अंतिम अपडेट" else "Last Updated",
                    value = info.updatedDate,
                )
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutDetailRow(
                    label = if (isHi) "डेटा स्टोरेज" else "Data Storage",
                    value = if (isHi) "100% ऑफ़लाइन (फ़ोन में)" else "100% On-Device",
                )
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutDetailRow(
                    label = if (isHi) "गोपनीयता" else "Privacy",
                    value = if (isHi) "विज्ञापन व लॉगिन मुक्त" else "No Ads • No Login",
                )
            }
        }

        // Subtle Footer
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (isHi) "भारतीय परिवारों के लिए बनाया गया।" else "Built for Indian families.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "© 2027 Super Finance",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        item { Spacer(Modifier.height(48.dp)) }
    }
}

@Composable
private fun AboutDetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
