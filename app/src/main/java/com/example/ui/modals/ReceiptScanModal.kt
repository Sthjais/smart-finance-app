package com.example.ui.modals

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.domain.*
import com.example.service.ReceiptOcrHelper
import com.example.ui.components.SffDatePickerField
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * Offline Receipt Scanner with Camera/Photo Picker, JPEG compression (maxWidth=1024, quality=68),
 * on-device ML Kit Text Recognition, and Verified-Before-Save review form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScanModal(
    members: List<FamilyMember>,
    splitGroups: List<SplitGroup> = emptyList(),
    existingTransactions: List<TxRecord> = emptyList(),
    initialImageUri: Uri? = null,
    onDismiss: () -> Unit,
    onSave: (TxRecord) -> Unit,
    onSendToSplitGroup: ((SplitExpense) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isProcessing by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Pick a receipt photo or capture via camera for offline OCR.") }
    var savedPath by remember { mutableStateOf<String?>(null) }
    var merchant by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var totalText by remember { mutableStateOf("") }
    var gstText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Groceries") }
    var memberId by remember { mutableStateOf(members.firstOrNull()?.id.orEmpty()) }
    var hasResult by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var sendToSplit by remember { mutableStateOf(false) }
    var selectedGroupId by remember(splitGroups) { mutableStateOf(splitGroups.firstOrNull()?.id) }

    fun processImageUri(uri: Uri) {
        scope.launch {
            isProcessing = true
            statusText = "Compressing JPEG (max 1024px, q68) & running offline OCR..."
            val comp = ReceiptOcrHelper.compressAndSave(context, uri)
            if (comp == null) {
                statusText = "Could not decode image. Please try another receipt photo."
                isProcessing = false
                return@launch
            }
            val raw = ReceiptOcrHelper.recognizeText(comp.bitmap)
            val parsed = ReceiptOcrHelper.parseReceiptText(raw)
            savedPath = comp.savedFilePath
            merchant = parsed.merchant
            date = parsed.date
            totalText = if (parsed.totalPaise > 0L) "%.2f".format(Money.fromPaise(parsed.totalPaise)) else ""
            gstText = if (parsed.gstPaise > 0L) "%.2f".format(Money.fromPaise(parsed.gstPaise)) else ""
            category = parsed.category
            hasResult = true
            statusText = "Compressed ${comp.originalBytes / 1024}KB → ${comp.compressedBytes / 1024}KB (${comp.savingsPct}% saved). Review before saving."
            isProcessing = false
        }
    }

    LaunchedEffect(initialImageUri) {
        if (initialImageUri != null) {
            processImageUri(initialImageUri)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) processImageUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { processImageUri(it) }
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraUri = uri
        cameraLauncher.launch(uri)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else statusText = "Camera permission denied — use Gallery Picker instead."
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Offline Receipt Scanner", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }

            Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchCamera() else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("scan_camera_btn"),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera")
                }
                Button(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("scan_gallery_btn"),
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery")
                }
            }

            if (isProcessing) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (hasResult) {
                HorizontalDivider()
                Text("Review Before Save", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("Merchant") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { totalText = it },
                        label = { Text("Total (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = gstText,
                        onValueChange = { gstText = it },
                        label = { Text("GST (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                SffDatePickerField(
                    isoDate = date,
                    onIsoDateSelected = { date = it },
                    label = "Date (DD-MM-YYYY)",
                    testTag = "receipt_date_picker",
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (splitGroups.isNotEmpty() && onSendToSplitGroup != null) {
                    HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Send to Bill Split Group", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Directly split this scanned bill among tour or family members", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = sendToSplit, onCheckedChange = { sendToSplit = it }, modifier = Modifier.testTag("scan_send_to_split_toggle"))
                    }
                    if (sendToSplit) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(splitGroups, key = { it.id }) { grp ->
                                FilterChip(
                                    selected = selectedGroupId == grp.id,
                                    onClick = { selectedGroupId = grp.id },
                                    label = { Text(grp.name) },
                                )
                            }
                        }
                    }
                }
                val amtPaise = Money.parseRupeesToPaise(totalText)
                val receiptDupes = remember(existingTransactions, amtPaise, date, merchant) {
                    if (amtPaise <= 0L || sendToSplit) emptyList()
                    else DuplicateGuard.findPotentialDuplicates(
                        transactions = existingTransactions,
                        amountPaise = amtPaise,
                        dateIso = date,
                        type = TxType.EXPENSE.key,
                        description = merchant,
                    )
                }
                if (receiptDupes.isNotEmpty()) {
                    val dup = receiptDupes.first()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth().testTag("receipt_duplicate_warning"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = "Duplicate receipt warning",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Possible Duplicate Receipt",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    "Matches ${dup.description.ifBlank { dup.category }} • ${Money.formatINR(dup.amountPaise, false)} • ${DateDisplayFormat.toDisplay(dup.date)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        if (amtPaise > 0L) {
                            val activeGroup = splitGroups.firstOrNull { it.id == selectedGroupId }
                            if (sendToSplit && activeGroup != null && onSendToSplitGroup != null) {
                                val payer = members.firstOrNull { it.id == memberId }?.name?.substringBefore(" ")
                                    ?: activeGroup.participants.firstOrNull().orEmpty()
                                onSendToSplitGroup(
                                    SplitExpense(
                                        id = "se_${UUID.randomUUID().toString().take(8)}",
                                        groupId = activeGroup.id,
                                        title = merchant.ifBlank { "Scanned Receipt" },
                                        amountPaise = amtPaise,
                                        paidBy = payer,
                                        splitMode = "equal",
                                        participantsCsv = activeGroup.participantsCsv,
                                        category = category.ifBlank { "Dining & Food" },
                                        date = date,
                                    )
                                )
                            } else {
                                onSave(
                                    TxRecord(
                                        id = UUID.randomUUID().toString(),
                                        date = date,
                                        type = TxType.EXPENSE.key,
                                        amountPaise = amtPaise,
                                        category = category.ifBlank { "Shopping" },
                                        description = merchant.ifBlank { "Scanned Receipt" },
                                        memberId = memberId,
                                        paymentMethod = "Card",
                                        receiptPath = savedPath,
                                        gstPaise = Money.parseRupeesToPaise(gstText),
                                    )
                                )
                            }
                        }
                    },
                    enabled = amtPaise > 0L,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("scan_confirm_save_btn"),
                ) {
                    Text(
                        when {
                            sendToSplit && splitGroups.isNotEmpty() && onSendToSplitGroup != null -> "Add to Bill Split Group"
                            receiptDupes.isNotEmpty() -> "Save Receipt Anyway"
                            else -> "Confirm & Save Receipt"
                        }
                    )
                }
            }
        }
    }
}
