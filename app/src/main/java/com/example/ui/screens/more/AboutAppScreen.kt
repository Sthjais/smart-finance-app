package com.example.ui.screens.more

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.SffCard
import com.example.ui.theme.LocalSffTokens
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppBuildMetadata(
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
    val packageName: String,
    val installedOn: String,
    val signingKeyShortSha256: String,
    val dbSchemaVersion: Int = 6,
)

object AppBuildInfoHelper {
    fun read(context: Context): AppBuildMetadata {
        val pm = context.packageManager
        val pkg = context.packageName
        val lastUpdateMs = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).lastUpdateTime
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0).lastUpdateTime
            }
        }.getOrDefault(0L)
        val installedLabel = if (lastUpdateMs > 0L) {
            SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date(lastUpdateMs))
        } else {
            "Unknown"
        }
        val shaShort = runCatching {
            val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: info.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()?.toByteArray()
            }
            if (sigBytes != null) {
                MessageDigest.getInstance("SHA-256")
                    .digest(sigBytes)
                    .take(8)
                    .joinToString(":") { "%02X".format(it) }
            } else {
                "Unavailable"
            }
        }.getOrDefault("Unavailable")

        return AppBuildMetadata(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE,
            packageName = pkg,
            installedOn = installedLabel,
            signingKeyShortSha256 = shaShort,
            dbSchemaVersion = 6,
        )
    }

    fun formatShareText(info: AppBuildMetadata): String = buildString {
        appendLine("Super Finance v${info.versionName} (Build ${info.versionCode})")
        appendLine("Build Type: ${info.buildType}")
        appendLine("Package: ${info.packageName}")
        appendLine("Updated On: ${info.installedOn}")
        appendLine("Database Schema: Room v${info.dbSchemaVersion}")
        append("Key SHA-256: ${info.signingKeyShortSha256}")
    }
}

@Composable
fun AboutAppScreen(
    language: String,
    dbSizeKb: Long,
    transactionCount: Int,
) {
    val context = LocalContext.current
    val isHi = language == "hi"
    val extras = LocalSffTokens.current
    val info = remember(context) { AppBuildInfoHelper.read(context) }
    var copiedFeedback by remember { mutableStateOf(false) }

    val whatsNewItems = remember(isHi) {
        if (isHi) {
            listOf(
                "सेटिंग्स में नया 'ऐप के बारे में' पेज — संस्करण, बिल्ड नंबर, अपडेट तिथि और साइनिंग की जाँचें",
                "लेजर में सर्च के नीचे कॉम्पैक्ट 2-लाइन फ़िल्टर: क्विक फ़िल्टर और भुगतान माध्यम एक टैप में उपलब्ध",
                "लेजर में दैनिक हेडर (आज, कल, DD-MM-YYYY) और दैनिक नेट योग",
                "CSV स्टेटमेंट मैपर में बैंक प्रोफ़ाइल (HDFC, SBI, ICICI आदि) सेव व री-अप्लाई करें",
                "बिल स्प्लिट (Bill Split) के साझा खर्चों पर नया एडिट (Edit) बटन",
            )
        } else {
            listOf(
                "New About App page in Settings — verify version, build number, update time & signing key",
                "Compact 2-row Ledger filters with always-visible Quick Filters & Payment Modes below Search",
                "Daily Ledger headers (Today, Yesterday, DD-MM-YYYY) with daily net subtotals",
                "Saved Bank CSV Profiles (HDFC, SBI, ICICI, etc.) for one-tap monthly imports",
                "Edit button on Shared Expenses inside Bill Split (including Custom ₹ / Percent % splits)",
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("about_app_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero Identity Card
        item {
            SffCard(modifier = Modifier.testTag("about_hero_card")) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Super Finance logo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (isHi) "सुपर फाइनेंस" else "Super Finance",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (isHi) "ऑफ़लाइन भारतीय परिवार बजट और लेजर ऐप" else "Offline-First Indian Family Finance & Ledger",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("about_version_badge"),
                    ) {
                        Text(
                            "v${info.versionName} • ${if (isHi) "बिल्ड" else "Build"} ${info.versionCode}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // Build & Update Verification Card
        item {
            SffCard(modifier = Modifier.testTag("about_build_info_card")) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (isHi) "संस्करण और बिल्ड विवरण" else "Version & Build Details",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = CircleShape,
                        color = extras.positive.copy(alpha = 0.14f),
                        contentColor = extras.positive,
                    ) {
                        Text(
                            info.buildType.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = extras.positive,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                AboutInfoRow(
                    icon = Icons.Default.Tag,
                    label = if (isHi) "ऐप संस्करण" else "App Version",
                    value = "v${info.versionName} (Build ${info.versionCode})",
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutInfoRow(
                    icon = Icons.Default.Update,
                    label = if (isHi) "फ़ोन पर अपडेट हुआ" else "Installed / Updated",
                    value = info.installedOn,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutInfoRow(
                    icon = Icons.Default.Android,
                    label = if (isHi) "पैकेज आईडी" else "Package ID",
                    value = info.packageName,
                    monospace = true,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutInfoRow(
                    icon = Icons.Default.Storage,
                    label = if (isHi) "डेटाबेस व रिकॉर्ड" else "Database & Records",
                    value = "Room v${info.dbSchemaVersion} • $dbSizeKb KB • $transactionCount entries",
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                AboutInfoRow(
                    icon = Icons.Default.Key,
                    label = if (isHi) "साइनिंग की (SHA-256)" else "Signing Key (SHA-256)",
                    value = info.signingKeyShortSha256,
                    monospace = true,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Super Finance Version", AppBuildInfoHelper.formatShareText(info)))
                        copiedFeedback = true
                        Toast.makeText(
                            context,
                            if (isHi) "संस्करण जानकारी कॉपी हो गई" else "Version info copied",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("copy_version_info_btn"),
                ) {
                    Icon(
                        if (copiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (copiedFeedback) {
                            if (isHi) "कॉपी हो गया!" else "Copied!"
                        } else {
                            if (isHi) "संस्करण जानकारी कॉपी करें" else "Copy Version Info"
                        },
                    )
                }
            }
        }

        // What's New Card (Instant visual proof of installed build)
        item {
            SffCard(modifier = Modifier.testTag("about_whats_new_card")) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        if (isHi) "v${info.versionName} (बिल्ड ${info.versionCode}) में नया क्या है" else "What's New in v${info.versionName} (Build ${info.versionCode})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(10.dp))
                whatsNewItems.forEach { bullet ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = extras.positive,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp),
                        )
                        Text(
                            bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Privacy & Offline Guarantee Card
        item {
            SffCard(modifier = Modifier.testTag("about_privacy_card")) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        if (isHi) "गोपनीयता और ऑफ़लाइन सुरक्षा" else "Privacy & Offline Guarantee",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (isHi) {
                        "आपका पूरा डेटा केवल आपके फ़ोन में सुरक्षित रहता है। कोई अनिवार्य लॉगिन नहीं, कोई विज्ञापन नहीं, और कोई SMS-रीड अनुमति नहीं। यदि साइनिंग की (SHA-256) मेल खाती है तो नया APK बिना डेटा खोए सीधे अपडेट हो जाता है।"
                    } else {
                        "All your financial records live locally on your device. No mandatory login, no ads, and no SMS-read permission. When two APKs share the same Signing Key (SHA-256), updates install cleanly without losing data."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
