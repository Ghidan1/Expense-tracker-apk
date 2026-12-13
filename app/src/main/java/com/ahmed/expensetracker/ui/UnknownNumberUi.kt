package com.ahmed.expensetracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.AccountSuggestion
import com.ahmed.expensetracker.data.PendingTransaction
import com.ahmed.expensetracker.data.UnknownDecision
import com.ahmed.expensetracker.data.parseMoneyToPiasters
import com.ahmed.expensetracker.data.similarAccountName
import com.ahmed.expensetracker.displayCategory
import com.ahmed.expensetracker.displayNote

/**
 * حالة قرار الرقم المش معروف: إنشاء / ربط / لاحقًا.
 * مفيش اختيار افتراضي أبدًا — [path] فاضية لحد ما المستخدم يختار بنفسه.
 */
class UnknownDecisionState(suggestion: AccountSuggestion?) {
    var path by mutableStateOf<String?>(null) // "create" / "link" / "later"
    var name by mutableStateOf(suggestion?.name ?: "")
    var bank by mutableStateOf(suggestion?.bank ?: "")
    var kind by mutableStateOf(suggestion?.kind ?: "debit")
    var shortName by mutableStateOf(suggestion?.shortName ?: "")
    var balanceText by mutableStateOf("")
    var linkAccountId by mutableStateOf<Long?>(null)
    var permanent by mutableStateOf<Boolean?>(null)

    /** القرار النهائي أو null لو لسه ناقص اختيار — الحفظ بيقف لحد ما يكمل. */
    fun toDecision(): UnknownDecision? = when (path) {
        "create" -> if (name.isBlank()) null else UnknownDecision.Create(
            name = name.trim(),
            bank = bank.trim(),
            kind = kind,
            shortName = shortName.trim(),
            currentBalance = if (kind == "credit") null
                else balanceText.trim().takeIf { it.isNotEmpty() }
                    ?.let { parseMoneyToPiasters(it) }
        )
        "link" -> {
            val id = linkAccountId
            val perm = permanent
            if (id == null || perm == null) null else UnknownDecision.Link(id, perm)
        }
        "later" -> UnknownDecision.Later
        else -> null
    }

    /** رصيد حالي مكتوب بس مش رقم صالح = الحفظ يقف. */
    val balanceInvalid: Boolean
        get() = path == "create" && kind != "credit" &&
            balanceText.isNotBlank() && parseMoneyToPiasters(balanceText) == null
}

/**
 * كارت "رقم جديد •••• XXXX": 3 طرق واضحة — إنشاء حساب جديد من نفس الشاشة
 * (الاسم والبنك والنوع مقترحين وقابلين للتعديل)، ربط بحساب موجود مع سؤال
 * صريح "دايمًا ولا مرة واحدة؟"، أو مراجعة لاحقًا في وارد محتاج تصنيف.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnknownNumberCard(
    last4: String,
    movementCount: Int,
    accounts: List<Account>,
    state: UnknownDecisionState,
    allowLater: Boolean = true
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, Amber.copy(alpha = 0.8f))
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                stringResource(R.string.unknown_number_title, last4),
                fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Amber
            )
            Text(
                stringResource(R.string.unknown_number_hint),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 2.dp)
            )
            if (movementCount > 1) {
                Text(
                    stringResource(R.string.unknown_group_count, movementCount),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                )
            }
            Spacer(Modifier.height(8.dp))

            // 1) إنشاء حساب جديد
            PathRow(
                selected = state.path == "create",
                title = stringResource(R.string.create_new_account, last4),
                onClick = { state.path = "create" }
            )
            if (state.path == "create") {
                Column(Modifier.padding(start = 8.dp, top = 4.dp)) {
                    OutlinedTextField(
                        value = state.name, onValueChange = { state.name = it },
                        label = { Text(stringResource(R.string.account_name_label)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    similarAccountName(state.name, accounts)?.let { similar ->
                        Text(
                            stringResource(
                                R.string.similar_name_warning, accountDisplayName(similar)
                            ),
                            color = Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.bank, onValueChange = { state.bank = it },
                        label = { Text(stringResource(R.string.bank_label)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip(stringResource(R.string.debit_account), state.kind == "debit") {
                            state.kind = "debit"
                        }
                        Chip(stringResource(R.string.credit_card), state.kind == "credit") {
                            state.kind = "credit"
                        }
                        Chip(stringResource(R.string.wallet_kind), state.kind == "wallet") {
                            state.kind = "wallet"
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.shortName, onValueChange = { state.shortName = it },
                        label = { Text(stringResource(R.string.short_circle_name)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    if (state.kind != "credit") {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.balanceText,
                            onValueChange = { state.balanceText = it },
                            label = { Text(stringResource(R.string.current_balance_optional)) },
                            placeholder = { Text(stringResource(R.string.current_balance_hint)) },
                            singleLine = true,
                            isError = state.balanceInvalid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 2) ربط بحساب موجود
            PathRow(
                selected = state.path == "link",
                title = stringResource(R.string.link_existing_account),
                onClick = { state.path = "link" }
            )
            if (state.path == "link") {
                Column(Modifier.padding(start = 8.dp, top = 4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.forEach { acc ->
                            Chip(
                                "${accountDisplayName(acc)} •••• ${acc.last4}",
                                state.linkAccountId == acc.id
                            ) { state.linkAccountId = acc.id }
                        }
                    }
                    if (state.linkAccountId != null && last4.isNotBlank()) {
                        Text(
                            stringResource(R.string.link_always_question, last4),
                            fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(stringResource(R.string.link_always), state.permanent == true) {
                                state.permanent = true
                            }
                            Chip(stringResource(R.string.link_once), state.permanent == false) {
                                state.permanent = false
                            }
                        }
                    } else if (state.linkAccountId != null) {
                        // رسالة من غير رقم: تعيين لمرة واحدة بس، مفيش ربط دائم
                        state.permanent = false
                    }
                }
            }

            // 3) مراجعة لاحقًا
            if (allowLater) {
                PathRow(
                    selected = state.path == "later",
                    title = stringResource(R.string.review_later),
                    subtitle = stringResource(R.string.review_later_hint),
                    onClick = { state.path = "later" }
                )
            }
        }
    }
}

@Composable
private fun PathRow(
    selected: Boolean,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(
                title, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )
            if (subtitle != null) {
                Text(
                    subtitle, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/**
 * وارد "محتاج تصنيف": عمليات برقم مش معروف اتحفظت لمراجعة لاحقة،
 * متجمعة حسب الرقم — قرار واحد (إنشاء/ربط) لكل مجموعة، أو حذف.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PendingInboxDialog(
    vm: ExpenseTrackerViewModel,
    accounts: List<Account>,
    onClose: () -> Unit
) {
    val pending by vm.pendingTransactions.collectAsState()
    val groups = remember(pending) { pending.groupBy { it.last4 } }
    val states = remember(pending.map { it.last4 }.distinct()) {
        groups.keys.associateWith { last4 ->
            UnknownDecisionState(
                com.ahmed.expensetracker.data.suggestAccount(
                    groups[last4]?.firstOrNull()?.rawSms ?: "", last4
                )
            )
        }
    }
    var assigning by remember { mutableStateOf<String?>(null) }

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
                Modifier.padding(20.dp).verticalScroll(rememberScrollState())
            ) {
                Text(
                    stringResource(R.string.needs_sorting),
                    fontWeight = FontWeight.Bold, fontSize = 20.sp
                )
                if (pending.isEmpty()) {
                    Text(
                        stringResource(R.string.needs_sorting_empty),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                groups.forEach { (last4, items) ->
                    val state = states[last4] ?: return@forEach
                    Spacer(Modifier.height(10.dp))
                    items.forEach { item -> PendingRow(item) }
                    UnknownNumberCard(
                        last4 = last4.ifBlank { "••••" },
                        movementCount = items.size,
                        accounts = accounts,
                        state = state,
                        allowLater = false
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { vm.deletePending(items) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.delete_pending), color = Red)
                        }
                        Button(
                            onClick = {
                                val decision = state.toDecision() ?: return@Button
                                assigning = last4
                                vm.assignPendingGroup(items, decision) { assigning = null }
                            },
                            enabled = assigning == null &&
                                state.toDecision() != null && !state.balanceInvalid,
                            colors = ButtonDefaults.buttonColors(containerColor = Green),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (state.path == "create") R.string.create_and_save
                                    else R.string.assign_movements
                                ),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
                }
            }
        }
    }
}

@Composable
private fun PendingRow(item: PendingTransaction) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(displayNote(item.note), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                "${displayCategory(item.category)} · ${item.date}" +
                    if (item.time.isNotBlank()) " ${item.time}" else "",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (item.direction == "out") "− " else "+ ") + egp(item.amount),
            color = if (item.direction == "out") Red else Green,
            fontWeight = FontWeight.Bold, fontSize = 15.sp
        )
    }
}
