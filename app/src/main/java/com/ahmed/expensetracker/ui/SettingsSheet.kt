package com.ahmed.expensetracker.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ahmed.expensetracker.AppLanguage
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.LinkedDigit
import com.ahmed.expensetracker.data.MerchantRule
import com.ahmed.expensetracker.displayCategory
import com.ahmed.expensetracker.work.BackupWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** أقسام ورقة الإعدادات — قسم واحد بس مفتوح في كل مرة. */
private enum class SettingsSection { APPEARANCE, SECURITY, STATEMENT, BACKUP, RULES, UPDATES }

/**
 * الإعدادات كلها في ورقة هادية بتطلع فوق الصفحة الحالية بأنيميشن ناعم
 * (ModalBottomSheet + تعتيم)، والسحب لتحت أو زرار القفل أو باك بيرجعك
 * لنفس الصفحة والتبويب ومكان السكرول زي ما كنت.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    onDismiss: () -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit,
    dark: Boolean,
    onToggleDark: () -> Unit,
    themeId: String,
    onThemeChange: (String) -> Unit,
    biometricLock: Boolean,
    biometricAvailable: Boolean,
    onBiometricLockChange: (Boolean) -> Unit,
    hideOnLaunch: Boolean,
    onHideOnLaunchChange: (Boolean) -> Unit,
    autoNotifCapture: Boolean,
    autoNotifPermissionGranted: Boolean,
    onAutoNotifCaptureChange: (Boolean) -> Unit,
    autoUpdate: Boolean,
    onAutoUpdateChange: (Boolean) -> Unit,
    onOpenWebpage: () -> Unit,
    onCheckUpdate: () -> Unit,
    updateMessage: String?,
    statementAccount: Account?,
    onStatementSettingsChange: (Account) -> Unit,
    onExportImport: () -> Unit,
    onExportCsv: () -> Unit,
    onRestoreBackupJson: (String, (Boolean) -> Unit) -> Unit,
    accounts: List<Account>,
    merchantRules: List<MerchantRule>,
    linkedDigits: List<LinkedDigit>,
    onDeleteRule: (Long) -> Unit,
    onDeleteLinkedDigit: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentTheme = walletTheme(themeId)
    var openSection by remember { mutableStateOf<SettingsSection?>(SettingsSection.APPEARANCE) }
    var localBackups by remember { mutableStateOf(BackupWorker.listBackups(context)) }
    var backupStatusMsg by remember { mutableStateOf<String?>(null) }
    var pendingRestoreFile by remember { mutableStateOf<File?>(null) }
    val backupCreatedMsg = stringResource(R.string.backup_created_msg)
    val restoreDoneMsg = stringResource(R.string.restore_done_msg)
    val restoreFailedMsg = stringResource(R.string.restore_failed_msg)
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }
    fun toggle(section: SettingsSection) {
        openSection = if (openSection == section) null else section
        if (openSection == SettingsSection.BACKUP) {
            localBackups = BackupWorker.listBackups(context)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.94f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.settings),
                    fontWeight = FontWeight.Bold, fontSize = 22.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { close() }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.close)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // ---------- المظهر: اللغة + الداكن + السمة ----------
            SettingsAccordion(
                icon = "🎨",
                title = stringResource(R.string.appearance),
                summary = stringResource(
                    R.string.appearance_summary,
                    stringResource(
                        if (language == AppLanguage.ARABIC) R.string.language_arabic
                        else R.string.language_english
                    ),
                    stringResource(if (dark) R.string.dark_on else R.string.dark_off),
                    if (language == AppLanguage.ARABIC) currentTheme.arName else currentTheme.enName
                ),
                expanded = openSection == SettingsSection.APPEARANCE,
                onToggle = { toggle(SettingsSection.APPEARANCE) }
            ) {
                Text(
                    stringResource(R.string.language),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
                Row(Modifier.padding(top = 4.dp)) {
                    Chip(stringResource(R.string.language_arabic), language == AppLanguage.ARABIC) {
                        onLanguageChange(AppLanguage.ARABIC)
                    }
                    Chip(stringResource(R.string.language_english), language == AppLanguage.ENGLISH) {
                        onLanguageChange(AppLanguage.ENGLISH)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.theme_dark), fontWeight = FontWeight.Bold)
                    Switch(checked = dark, onCheckedChange = { onToggleDark() })
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.theme),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
                WalletThemes.forEach { theme ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onThemeChange(theme.id) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThemeDots(theme, 22.dp)
                        Spacer(Modifier.width(58.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (language == AppLanguage.ARABIC) theme.arName else theme.enName,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                theme.enName, fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        if (theme.id == themeId) {
                            Text(
                                "✓", color = theme.primary,
                                fontWeight = FontWeight.Bold, fontSize = 20.sp
                            )
                        }
                    }
                }
            }

            // ---------- الأمان والخصوصية: البصمة + إخفاء الأرصدة ----------
            SettingsAccordion(
                icon = "🔒",
                title = stringResource(R.string.security_section),
                summary = stringResource(
                    if (biometricLock) R.string.security_summary_on else R.string.security_summary_off
                ),
                expanded = openSection == SettingsSection.SECURITY,
                onToggle = { toggle(SettingsSection.SECURITY) }
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(stringResource(R.string.biometric_lock_title), fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(
                                if (biometricAvailable) R.string.biometric_lock_desc
                                else R.string.biometric_not_available
                            ),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = biometricLock,
                        enabled = biometricAvailable || biometricLock,
                        onCheckedChange = onBiometricLockChange
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(stringResource(R.string.hide_on_launch_title), fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.hide_on_launch_desc),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Switch(checked = hideOnLaunch, onCheckedChange = onHideOnLaunchChange)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(stringResource(R.string.auto_notif_title), fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(
                                if (autoNotifCapture && !autoNotifPermissionGranted)
                                    R.string.auto_notif_grant_permission
                                else R.string.auto_notif_desc
                            ),
                            fontSize = 12.sp,
                            color = if (autoNotifCapture && !autoNotifPermissionGranted) Amber
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = autoNotifCapture && autoNotifPermissionGranted,
                        onCheckedChange = onAutoNotifCaptureChange
                    )
                }
            }

            // ---------- كشف الكريديت: أيام الإصدار والتنبيه والدفع ----------
            SettingsAccordion(
                icon = "🧾",
                title = stringResource(R.string.statement_settings),
                summary = if (statementAccount != null && statementAccount.isCredit) {
                    stringResource(
                        R.string.statement_settings_summary,
                        statementAccount.statementDay,
                        statementAccount.statementConfirmDay,
                        statementAccount.statementDueDay
                    )
                } else {
                    stringResource(R.string.statement_credit_only_summary)
                },
                expanded = openSection == SettingsSection.STATEMENT,
                onToggle = { toggle(SettingsSection.STATEMENT) }
            ) {
                if (statementAccount != null && statementAccount.isCredit) {
                    StatementDayStepper(
                        label = stringResource(R.string.statement_day_label),
                        day = statementAccount.statementDay
                    ) { onStatementSettingsChange(statementAccount.copy(statementDay = it)) }
                    StatementDayStepper(
                        label = stringResource(R.string.statement_due_day_label),
                        day = statementAccount.statementDueDay
                    ) { onStatementSettingsChange(statementAccount.copy(statementDueDay = it)) }
                    StatementDayStepper(
                        label = stringResource(R.string.statement_confirm_day_label),
                        day = statementAccount.statementConfirmDay
                    ) { onStatementSettingsChange(statementAccount.copy(statementConfirmDay = it)) }
                    Text(
                        stringResource(
                            R.string.statement_reminder_note,
                            statementAccount.statementConfirmDay
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                } else {
                    Text(
                        stringResource(R.string.statement_credit_only),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
            }

            // ---------- النسخ الاحتياطي: JSON + CSV + النسخ التلقائية المحلية ----------
            SettingsAccordion(
                icon = "💾",
                title = stringResource(R.string.backup_section),
                summary = stringResource(R.string.backup_summary),
                expanded = openSection == SettingsSection.BACKUP,
                onToggle = { toggle(SettingsSection.BACKUP) }
            ) {
                Text(
                    stringResource(R.string.export_import_desc),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onExportImport, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.export_import), maxLines = 1)
                    }
                    OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.export_csv_button), maxLines = 1)
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.local_backups_title),
                        fontWeight = FontWeight.Bold, fontSize = 14.sp
                    )
                    TextButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { BackupWorker.createBackupNow(context) }
                            localBackups = BackupWorker.listBackups(context)
                            backupStatusMsg = backupCreatedMsg
                        }
                    }) {
                        Text(stringResource(R.string.backup_now_button), fontSize = 13.sp)
                    }
                }
                if (localBackups.isEmpty()) {
                    Text(
                        stringResource(R.string.local_backups_empty),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                } else {
                    localBackups.forEach { file ->
                        val label = formatBackupLabel(file)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp
                            )
                            IconButton(onClick = {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context, "com.ahmed.expensetracker.files", file
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, file.name))
                                }
                            }) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Button(
                                onClick = { pendingRestoreFile = file },
                                colors = ButtonDefaults.buttonColors(containerColor = currentTheme.primary),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 12.dp, vertical = 4.dp
                                )
                            ) {
                                Text(stringResource(R.string.restore_button), fontSize = 12.sp)
                            }
                        }
                    }
                }
                backupStatusMsg?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(msg, color = currentTheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            // ---------- قواعد التجار والأرقام المربوطة ----------
            SettingsAccordion(
                icon = "🏷️",
                title = stringResource(R.string.rules_section),
                summary = stringResource(
                    R.string.rules_summary, merchantRules.size, linkedDigits.size
                ),
                expanded = openSection == SettingsSection.RULES,
                onToggle = { toggle(SettingsSection.RULES) }
            ) {
                Text(
                    stringResource(R.string.learned_rules_title),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                Spacer(Modifier.height(6.dp))
                if (merchantRules.isEmpty()) {
                    Text(
                        stringResource(R.string.learned_rules_empty),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        merchantRules.forEach { rule ->
                            InputChip(
                                selected = false,
                                onClick = { onDeleteRule(rule.id) },
                                label = {
                                    Text(
                                        "${rule.merchantKey} → ${displayCategory(rule.category)}",
                                        fontSize = 12.sp
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.delete),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.linked_digits_title),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                Spacer(Modifier.height(6.dp))
                if (linkedDigits.isEmpty()) {
                    Text(
                        stringResource(R.string.linked_digits_empty),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        linkedDigits.forEach { digit ->
                            val accName = accountsById[digit.accountId]?.let { accountDisplayName(it) }
                                ?: "#${digit.accountId}"
                            InputChip(
                                selected = false,
                                onClick = { onDeleteLinkedDigit(digit.last4) },
                                label = {
                                    Text("•••• ${digit.last4} → $accName", fontSize = 12.sp)
                                },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.delete),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // ---------- التحديثات: تلقائي + صفحة التطبيق | تحقق ----------
            SettingsAccordion(
                icon = "🔄",
                title = stringResource(R.string.updates_section),
                summary = stringResource(
                    if (autoUpdate) R.string.updates_summary_on else R.string.updates_summary_off
                ),
                expanded = openSection == SettingsSection.UPDATES,
                onToggle = { toggle(SettingsSection.UPDATES) }
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.auto_update), fontWeight = FontWeight.Bold)
                    Switch(checked = autoUpdate, onCheckedChange = onAutoUpdateChange)
                }
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = currentTheme.soft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier.weight(1f).clickable { onOpenWebpage() }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🌐", fontSize = 22.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.app_page), fontSize = 14.sp,
                                fontWeight = FontWeight.Bold, color = currentTheme.primary
                            )
                        }
                        Box(
                            Modifier.width(1.5.dp).fillMaxHeight(0.65f)
                                .background(currentTheme.primary.copy(alpha = 0.35f))
                        )
                        Column(
                            Modifier.weight(1f).clickable { onCheckUpdate() }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🔄", fontSize = 22.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.check_update), fontSize = 14.sp,
                                fontWeight = FontWeight.Bold, color = currentTheme.primary
                            )
                        }
                    }
                }
                updateMessage?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = currentTheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + context.packageName)
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("⚙️ " + stringResource(R.string.system_settings)) }
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.privacy_note),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                fontSize = 13.sp
            )
        }
    }

    pendingRestoreFile?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingRestoreFile = null },
            title = { Text(stringResource(R.string.restore_confirm_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.restore_confirm_body, formatBackupLabel(file))) },
            confirmButton = {
                TextButton(onClick = {
                    val target = file
                    pendingRestoreFile = null
                    scope.launch {
                        val json = withContext(Dispatchers.IO) { runCatching { target.readText() }.getOrNull() }
                        if (json != null) {
                            onRestoreBackupJson(json) { ok ->
                                backupStatusMsg = if (ok) restoreDoneMsg else restoreFailedMsg
                            }
                        } else {
                            backupStatusMsg = restoreFailedMsg
                        }
                    }
                }) { Text(stringResource(R.string.restore_button), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreFile = null }) {
                    Text(stringResource(R.string.back))
                }
            }
        )
    }
}

private fun formatBackupLabel(file: File): String {
    val rawDate = file.name.removePrefix("expense-tracker-backup-").removeSuffix(".json")
    val date = if (rawDate.length == 8) {
        "${rawDate.substring(0, 4)}-${rawDate.substring(4, 6)}-${rawDate.substring(6, 8)}"
    } else rawDate
    val kb = ((file.length() + 1023L) / 1024L).coerceAtLeast(1L)
    return "$date · $kb KB"
}

/** قسم أكورديون هادي: هيدر بملخص وشيفرون بيلف، وفتح/قفل ناعم 280ms. */
@Composable
private fun SettingsAccordion(
    icon: String,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(280), label = "settingsChevron"
    )
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { onToggle() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(42.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) { Text(icon, fontSize = 20.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        summary,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 13.sp
                    )
                }
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.rotate(chevronRotation)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(280)) + fadeIn(tween(280)),
                exit = shrinkVertically(tween(280)) + fadeOut(tween(280))
            ) {
                Column(Modifier.padding(top = 10.dp)) { content() }
            }
        }
    }
}

/** ثلاث نقاط ألوان السمة المتداخلة زي دوايا. */
@Composable
private fun ThemeDots(theme: WalletTheme, size: androidx.compose.ui.unit.Dp) {
    Box {
        Box(
            Modifier.size(size).offset(x = size + 8.dp)
                .background(theme.soft, CircleShape)
                .border(1.5.dp, Color.White, CircleShape)
        )
        Box(
            Modifier.size(size).offset(x = (size.value / 2 + 4).dp)
                .background(theme.bright, CircleShape)
                .border(1.5.dp, Color.White, CircleShape)
        )
        Box(
            Modifier.size(size)
                .background(theme.primary, CircleShape)
                .border(1.5.dp, Color.White, CircleShape)
        )
    }
}

/** اختيار يوم من الشهر (1–31) بزرارين ناقص/زائد. */
@Composable
fun StatementDayStepper(label: String, day: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp)
        OutlinedButton(onClick = { onChange((day - 1).coerceAtLeast(1)) }) { Text("−") }
        Text(
            "$day", fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        OutlinedButton(onClick = { onChange((day + 1).coerceAtMost(31)) }) { Text("+") }
    }
}
