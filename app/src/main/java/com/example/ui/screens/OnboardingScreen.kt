package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.Money
import com.example.ui.components.SffCard
import com.example.ui.theme.AVAILABLE_THEME_PALETTES
import com.example.ui.theme.LocalSffTokens

@Composable
fun OnboardingScreen(
    onStartBlank: (name: String, incomePaise: Long, openingPaise: Long, language: String, paletteId: String, darkMode: Boolean) -> Unit,
    onLoadSampleData: () -> Unit,
    onRestorePlainOrEncrypted: (uri: Uri, passphrase: String?) -> Unit,
    onPreviewTheme: (paletteId: String, darkMode: Boolean) -> Unit = { _, _ -> },
) {
    val extras = LocalSffTokens.current
    var showBlankSetup by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var incomeText by remember { mutableStateOf("") }
    var openingText by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("en") }
    var selectedPalette by remember { mutableStateOf("neobank") }
    var selectedDark by remember { mutableStateOf(false) }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestoreModeDialog by remember { mutableStateOf(false) }
    var showPassphraseDialog by remember { mutableStateOf(false) }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showRestoreModeDialog = true
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero welcome banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(extras.heroStart, extras.heroMid, extras.heroEnd))
                    )
                    .padding(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.OfflineBolt, contentDescription = null, tint = extras.heroText, modifier = Modifier.size(16.dp))
                            Text(
                                if (lang == "hi") "100% ऑफ़लाइन • कोई लॉगिन नहीं" else "100% Offline • No Login Required",
                                color = extras.heroText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(
                        if (lang == "hi") "सुपर फाइनेंस में आपका स्वागत है" else "Welcome to Super Finance",
                        color = extras.heroText,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 30.sp,
                    )
                    Text(
                        if (lang == "hi") "शुरुआत करने का तरीका चुनें — आपका पूरा डेटा केवल आपके फ़ोन में सुरक्षित रहता है।"
                        else "Choose how you'd like to begin. All data stays private on your phone.",
                        color = extras.heroSubText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            // Quick language toggle
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = lang == "en",
                    onClick = { lang = "en" },
                    label = { Text("English") },
                    shape = CircleShape,
                    modifier = Modifier.testTag("onboard_lang_en"),
                )
                FilterChip(
                    selected = lang == "hi",
                    onClick = { lang = "hi" },
                    label = { Text("हिन्दी (Hindi)") },
                    shape = CircleShape,
                    modifier = Modifier.testTag("onboard_lang_hi"),
                )
            }

            // Option 1: Start Fresh / Blank (recommended primary path)
            SffCard(
                modifier = Modifier
                    .clickable { showBlankSetup = !showBlankSetup }
                    .testTag("onboard_blank_card"),
                contentPadding = 18.dp,
            ) {
                OptionHeader(
                    icon = Icons.Default.AddCircleOutline,
                    accent = MaterialTheme.colorScheme.primary,
                    title = if (lang == "hi") "बिल्कुल नए सिरे से शुरू करें" else "Start Fresh (Blank Ledger)",
                    subtitle = if (lang == "hi") "कोई डमी डेटा नहीं — अपना नाम, आय और थीम सेट करें" else "No sample entries — enter your name, income & opening balance",
                )
                AnimatedVisibility(visible = showBlankSetup) {
                    Column(
                        modifier = Modifier.padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(if (lang == "hi") "आपका नाम" else "Your Name") },
                            placeholder = { Text(if (lang == "hi") "जैसे: सतीश" else "e.g. Satish") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("onboard_name_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = incomeText,
                                onValueChange = { incomeText = it },
                                label = { Text(if (lang == "hi") "मासिक आय ₹" else "Monthly Income ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("onboard_income_input"),
                            )
                            OutlinedTextField(
                                value = openingText,
                                onValueChange = { openingText = it },
                                label = { Text(if (lang == "hi") "बैंक बैलेंस ₹" else "Bank Balance ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("onboard_opening_input"),
                            )
                        }
                        Text(
                            if (lang == "hi") "पसंदीदा थीम चुनें" else "Pick a Theme",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AVAILABLE_THEME_PALETTES) { pal ->
                                val isSel = selectedPalette == pal.id
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedPalette = pal.id
                                        selectedDark = pal.defaultDark
                                        onPreviewTheme(pal.id, pal.defaultDark)
                                    },
                                    leadingIcon = {
                                        Box(
                                            Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(pal.previewAccent)
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                        )
                                    },
                                    label = { Text(pal.title.substringBefore(" ")) },
                                    shape = CircleShape,
                                )
                            }
                        }
                        Button(
                            onClick = {
                                onStartBlank(
                                    name.trim().ifBlank { "Me" },
                                    Money.parseRupeesToPaise(incomeText),
                                    Money.parseRupeesToPaise(openingText),
                                    lang,
                                    selectedPalette,
                                    selectedDark,
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onboard_start_blank_btn"),
                        ) {
                            Text(
                                if (lang == "hi") "मेरा नया खाता शुरू करें" else "Start My Clean Ledger",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Option 2: Explore with Sample Data
            SffCard(
                modifier = Modifier
                    .clickable { onLoadSampleData() }
                    .testTag("onboard_sample_btn"),
                contentPadding = 18.dp,
            ) {
                OptionHeader(
                    icon = Icons.Default.AutoAwesome,
                    accent = extras.positive,
                    title = if (lang == "hi") "सैंपल डेटा के साथ आज़माएं" else "Try with Sample Data",
                    subtitle = if (lang == "hi") "चार्ट, बजट और बिल स्प्लिट देखने के लिए तैयार परिवार डेटा (बाद में एक टैप में हटाएं)" else "Explore charts, budgets & splits with ready demo data (wipe anytime in Settings)",
                )
            }

            // Option 3: Restore from Backup
            SffCard(
                modifier = Modifier
                    .clickable { restorePicker.launch(arrayOf("application/json", "*/*")) }
                    .testTag("onboard_restore_btn"),
                contentPadding = 18.dp,
            ) {
                OptionHeader(
                    icon = Icons.Default.Restore,
                    accent = extras.warning,
                    title = if (lang == "hi") "बैकअप से रीस्टोर करें" else "Restore from Backup File",
                    subtitle = if (lang == "hi") "फ़ोन रीसेट या नए फ़ोन पर अपनी सभी सेटिंग्स, श्रेणियाँ और एंट्री वापस लाएं" else "Bring back all settings, categories & multi-year entries from JSON or AES-256 backup",
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showRestoreModeDialog && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = { showRestoreModeDialog = false },
            title = { Text(if (lang == "hi") "बैकअप फ़ाइल का प्रकार" else "Backup File Type") },
            text = {
                Text(
                    if (lang == "hi") "क्या यह फ़ाइल पासवर्ड-सुरक्षित (AES-256 Encrypted) है या ऑटो-बैकअप JSON फ़ाइल है?"
                    else "Is this a password-protected AES-256 encrypted backup or a plain JSON backup (e.g. SFF_AutoBackup_Latest.json)?",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(onClick = {
                    showRestoreModeDialog = false
                    showPassphraseDialog = true
                }) { Text(if (lang == "hi") "पासवर्ड फ़ाइल" else "Encrypted") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreModeDialog = false
                    pendingRestoreUri?.let { onRestorePlainOrEncrypted(it, null) }
                }) { Text(if (lang == "hi") "सामान्य JSON" else "Plain JSON") }
            },
        )
    }

    if (showPassphraseDialog && pendingRestoreUri != null) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPassphraseDialog = false },
            title = { Text(if (lang == "hi") "पासवर्ड दर्ज करें" else "Enter Backup Passphrase") },
            text = {
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text(if (lang == "hi") "पासफ़्रेज़" else "Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = pass.isNotBlank(),
                    onClick = {
                        showPassphraseDialog = false
                        pendingRestoreUri?.let { onRestorePlainOrEncrypted(it, pass) }
                    },
                ) { Text(if (lang == "hi") "रीस्टोर करें" else "Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showPassphraseDialog = false }) { Text(if (lang == "hi") "रद्द करें" else "Cancel") }
            },
        )
    }
}

@Composable
private fun OptionHeader(icon: ImageVector, accent: Color, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
