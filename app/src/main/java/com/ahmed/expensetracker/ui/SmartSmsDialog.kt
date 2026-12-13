package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ahmed.expensetracker.displayCategory
import com.ahmed.expensetracker.displayNote

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.Budget
import com.ahmed.expensetracker.data.Expense
import com.ahmed.expensetracker.data.Installment
import com.ahmed.expensetracker.data.MonthSummary
import com.ahmed.expensetracker.data.SeedData
import com.ahmed.expensetracker.data.SmsImportResult
import com.ahmed.expensetracker.data.Subscription
import com.ahmed.expensetracker.data.SubscriptionSuggestion
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import com.ahmed.expensetracker.data.parseMoneyToPiasters
import com.ahmed.expensetracker.data.piastersToInput
import com.ahmed.expensetracker.widget.ExpenseWidgetUpdater
import com.ahmed.expensetracker.work.InstallmentReminderWorker
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ahmed.expensetracker.data.SmsPreviewRow
import com.ahmed.expensetracker.data.groupUnknownRows

/**
 * "إضافة من رسالة": الصق رسالة بنك واحدة أو أكتر (أو شاركها من تطبيق الرسايل)،
 * شوف معاينة لكل رسالة — المبلغ والاتجاه والتاجر والتصنيف والحساب اللي اتوجهت له
 * تلقائيًا برقم آخر 4 أرقام — عدّل الحساب لو محتاج، وبعدين احفظ الكل مرة واحدة.
 * المكرر بيبقى متعلم ومستبعد افتراضيًا.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartSmsDialog(
    vm: ExpenseTrackerViewModel,
    accounts: List<Account>,
    initialText: String = "",
    onClose: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var text by remember { mutableStateOf(initialText) }
    val preview by vm.smsPreview.collectAsState()
    // اختيارات المستخدم لكل صف: الحساب (قابل للتعديل) وهل الصف داخل في الحفظ
    var chosenAccount by remember { mutableStateOf<Map<Int, Long?>>(emptyMap()) }
    var included by remember { mutableStateOf<Map<Int, Boolean>>(emptyMap()) }
    var resultMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    // قرارات الأرقام المش معروفة — حالة لكل رقم، من غير أي اختيار افتراضي
    var decisionStates by remember { mutableStateOf<Map<String, UnknownDecisionState>>(emptyMap()) }

    LaunchedEffect(Unit) {
        vm.clearSmsPreview()
        if (initialText.isNotBlank()) vm.previewSms(initialText)
    }
    // أول ما المعاينة توصل، نهيّئ الاختيارات: المكرر مستبعد، والباقي داخل
    LaunchedEffect(preview) {
        preview?.let { rows ->
            chosenAccount = rows.mapIndexed { i, row -> i to row.accountId }.toMap()
            included = rows.mapIndexed { i, row ->
                i to (row.parsed != null && !row.duplicate)
            }.toMap()
            decisionStates = groupUnknownRows(rows).keys.associateWith { last4 ->
                UnknownDecisionState(
                    rows.firstOrNull { it.unknownLast4 == last4 }?.suggestion
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Column(
                Modifier.padding(20.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
            ) {
                Text(stringResource(R.string.add_from_message_plain), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    stringResource(R.string.sms_intro),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                )
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text(stringResource(R.string.bank_messages)) },
                    placeholder = {
                        Text(stringResource(R.string.sms_example), fontSize = 12.sp)
                    },
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = {
                        clipboard.getText()?.text?.let { text = it }
                    }) { Text(stringResource(R.string.paste)) }
                    Button(
                        onClick = { resultMsg = null; vm.previewSms(text) },
                        enabled = text.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Green),
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.preview), fontWeight = FontWeight.Bold) }
                }

                val rows = preview
                if (rows != null) {
                    Spacer(Modifier.height(12.dp))
                    if (rows.isEmpty()) {
                        Text(stringResource(R.string.no_messages_in_text), fontWeight = FontWeight.Bold)
                    }
                    rows.forEachIndexed { index, row ->
                        SmsPreviewRowCard(
                            row = row,
                            accounts = accounts,
                            chosenAccountId = chosenAccount[index],
                            isIncluded = included[index] == true,
                            onAccountPick = { id -> chosenAccount = chosenAccount + (index to id) },
                            onIncludedChange = { v -> included = included + (index to v) }
                        )
                    }
                    // كارت قرار واحد لكل رقم مش معروف — القرار يتطبق على كل عملياته
                    val unknownGroups = groupUnknownRows(rows)
                    unknownGroups.forEach { (last4, indices) ->
                        val includedCount = indices.count { included[it] == true }
                        if (includedCount > 0) {
                            decisionStates[last4]?.let { state ->
                                UnknownNumberCard(
                                    last4 = last4,
                                    movementCount = includedCount,
                                    accounts = accounts,
                                    state = state
                                )
                            }
                        }
                    }
                    val includedRows = rows.indices.filter { included[it] == true && rows[it].parsed != null }
                    // صف معروف الحساب بس لسه من غير اختيار (رسالة من غير رقم مثلًا)
                    val missingAccount = includedRows.count {
                        rows[it].unknownLast4 == null && chosenAccount[it] == null
                    }
                    // أرقام مش معروفة داخلة في الحفظ ولسه من غير قرار كامل
                    val undecidedGroups = unknownGroups.entries.count { (last4, indices) ->
                        indices.any { included[it] == true } &&
                            (decisionStates[last4]?.toDecision() == null ||
                                decisionStates[last4]?.balanceInvalid == true)
                    }
                    if (missingAccount > 0) {
                        Text(
                            pluralStringResource(R.plurals.missing_account, missingAccount, missingAccount),
                            color = Red, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (undecidedGroups > 0) {
                        Text(
                            stringResource(R.string.unknown_decision_needed),
                            color = Red, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    resultMsg?.let {
                        Text(
                            it, fontWeight = FontWeight.Bold, color = Green,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                            Text(stringResource(if (resultMsg != null) R.string.close else R.string.cancel))
                        }
                        Button(
                            onClick = {
                                val decisions = decisionStates.mapNotNull { (last4, state) ->
                                    state.toDecision()?.let { last4 to it }
                                }.toMap()
                                saving = true
                                vm.saveSmartPreview(
                                    rows, chosenAccount,
                                    includedRows.toSet(), decisions
                                ) { outcome ->
                                    saving = false
                                    resultMsg = buildString {
                                        append(
                                            context.resources.getQuantityString(
                                                R.plurals.sms_saved_count,
                                                outcome.saved, outcome.saved
                                            )
                                        )
                                        if (outcome.pendingSaved > 0) {
                                            append(" · ")
                                            append(
                                                context.getString(
                                                    R.string.pending_saved_msg,
                                                    outcome.pendingSaved
                                                )
                                            )
                                        }
                                        if (outcome.skippedDuplicates > 0) {
                                            append(
                                                context.resources.getQuantityString(
                                                    R.plurals.sms_skipped_duplicates,
                                                    outcome.skippedDuplicates,
                                                    outcome.skippedDuplicates
                                                )
                                            )
                                        }
                                        append(".")
                                    }
                                    vm.clearSmsPreview()
                                }
                            },
                            enabled = !saving && includedRows.isNotEmpty() &&
                                missingAccount == 0 && undecidedGroups == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Green),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                pluralStringResource(
                                    R.plurals.save_movements, includedRows.size, includedRows.size
                                ),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    resultMsg?.let {
                        Text(
                            it, fontWeight = FontWeight.Bold, color = Green,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onClose) {
                            Text(stringResource(if (resultMsg != null) R.string.close else R.string.cancel))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmsPreviewRowCard(
    row: SmsPreviewRow,
    accounts: List<Account>,
    chosenAccountId: Long?,
    isIncluded: Boolean,
    onAccountPick: (Long) -> Unit,
    onIncludedChange: (Boolean) -> Unit
) {
    val parsed = row.parsed
    val referenceLabel = stringResource(
        R.string.reference, parsed?.reference ?: ""
    )
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            when {
                parsed == null -> Red.copy(alpha = 0.5f)
                chosenAccountId == null -> Amber.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            }
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            if (parsed == null) {
                Text(stringResource(R.string.couldnt_read_message), color = Red, fontWeight = FontWeight.Bold)
                Text(
                    row.raw, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                return@Column
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isIncluded, onCheckedChange = onIncludedChange)
                Column(Modifier.weight(1f)) {
                    Text(displayNote(parsed.merchant), fontWeight = FontWeight.Bold)
                    Text(
                        buildString {
                            append(displayCategory(row.category))
                            append(" · ")
                            append(parsed.date)
                            if (parsed.time.isNotBlank()) append(" ${parsed.time}")
                            if (parsed.reference.isNotBlank()) {
                                append(" · ")
                                append(referenceLabel)
                            }
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                Text(
                    (if (parsed.direction == "out") "− " else "+ ") + egp(parsed.amount),
                    color = if (parsed.direction == "out") Red else Green,
                    fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
            }
            if (row.duplicate) {
                Text(
                    stringResource(R.string.duplicate_note),
                    color = Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp
                )
            }
            if (row.unknownLast4 != null) {
                // الرقم مش معروف: القرار في كارت "رقم جديد" تحت — مش اختيار من الموجود بس
                Text(
                    stringResource(R.string.unknown_number_title, row.unknownLast4),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Amber,
                    modifier = Modifier.padding(top = 6.dp)
                )
            } else {
                Text(
                    stringResource(if (chosenAccountId == null) R.string.choose_account else R.string.account_colon),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    color = if (chosenAccountId == null) Amber else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp)
                )
                FlowRow {
                    accounts.forEach { acc ->
                        Chip(
                            "${accountDisplayName(acc)} •••• ${acc.last4}",
                            chosenAccountId == acc.id
                        ) { onAccountPick(acc.id) }
                    }
                }
            }
        }
    }
}
