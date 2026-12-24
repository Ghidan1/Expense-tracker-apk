package com.ahmed.expensetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.DebtItem
import com.ahmed.expensetracker.data.SavingsGoal
import com.ahmed.expensetracker.data.parseMoneyToPiasters

/** كارت صافي رصيد كل الحسابات (الكل / Net Worth) — v3.0.0. */
@Composable
fun NetWorthHeroCard(
    summary: NetWorthSummary,
    accounts: List<Account>,
    totals: Map<Long, AccountTotals>,
    onSelectAccount: (Account) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(container, primary.copy(alpha = 0.28f))))
                .padding(18.dp)
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.net_worth_title),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(4.dp))
                AnimatedAmount(
                    value = summary.netBalance,
                    fontSize = 30.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.debit_and_wallets),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                            Text(
                                egp(summary.totalDebitWallet),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = primary
                            )
                        }
                    }
                    Box(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.credit_dues),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                            Text(
                                egp(summary.totalCreditSpent),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Amber
                            )
                        }
                    }
                }
            }
        }
    }

    // قائمة سريعة لكل الحسابات وأرصدتها
    AppCard {
        accounts.forEach { acc ->
            val t = totals[acc.id] ?: AccountTotals(0L, 0L)
            val value = if (acc.isCredit) t.out else t.remaining(acc.openingBalance)
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectAccount(acc) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(accountDisplayName(acc), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "•••• ${acc.last4} · " + stringResource(
                            if (acc.isCredit) R.string.spent else R.string.remaining
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                Text(
                    egp(value),
                    fontWeight = FontWeight.Bold,
                    color = if (acc.isCredit) Amber else primary
                )
            }
        }
    }
}

/** شاشة أهداف الادخار + متابعة "ليّا وعليّا" (v3.0.0). */
@Composable
fun GoalsAndDebtsSection(
    goals: List<SavingsGoal>,
    debts: List<DebtItem>,
    selectedAccount: Account?,
    onAddGoal: (name: String, target: Long, savedInitial: Long, icon: String) -> Unit,
    onContributeGoal: (goalId: Long, delta: Long) -> Unit,
    onDeleteGoal: (SavingsGoal) -> Unit,
    onAddDebt: (personName: String, amount: Long, kind: String, note: String) -> Unit,
    onSettleDebt: (DebtItem, Account?) -> Unit,
    onDeleteDebt: (DebtItem) -> Unit
) {
    var showAddGoal by remember { mutableStateOf(false) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showAddDebt by remember { mutableStateOf(false) }
    var settlingDebt by remember { mutableStateOf<DebtItem?>(null) }

    // ---------- أهداف الادخار ----------
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.savings_goals_title),
            fontWeight = FontWeight.Bold, fontSize = 18.sp
        )
        OutlinedButton(onClick = { showAddGoal = true }) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.add_goal_button), fontSize = 13.sp)
        }
    }

    if (goals.isEmpty()) {
        AppCard {
            Text(
                stringResource(R.string.goals_empty),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                fontSize = 14.sp
            )
        }
    } else {
        goals.forEach { goal ->
            val pct = (goal.progress * 100f).toInt()
            AppCard {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(goal.icon, fontSize = 24.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(goal.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "${egp(goal.savedAmount)} / ${egp(goal.targetAmount)} · $pct%",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                    }
                    IconButton(onClick = { onDeleteGoal(goal) }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.delete),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AnimatedProgress(
                    target = goal.progress,
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
                    color = if (goal.isCompleted) GreenBright else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (goal.isCompleted) stringResource(R.string.goal_completed_badge)
                        else stringResource(R.string.goal_remaining_line, egp(goal.remainingAmount)),
                        fontSize = 12.sp,
                        fontWeight = if (goal.isCompleted) FontWeight.Bold else FontWeight.Normal,
                        color = if (goal.isCompleted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    OutlinedButton(onClick = { contributingGoal = goal }) {
                        Text(stringResource(R.string.goal_add_payment), fontSize = 12.sp)
                    }
                }
            }
        }
    }

    // ---------- ليّا وعليّا (الديون والسلف) ----------
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.debts_title),
            fontWeight = FontWeight.Bold, fontSize = 18.sp
        )
        OutlinedButton(onClick = { showAddDebt = true }) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.add_debt_button), fontSize = 13.sp)
        }
    }

    val activeDebts = debts.filter { !it.settled }
    val lentTotal = activeDebts.filter { it.isLent }.sumOf { it.amount }
    val borrowedTotal = activeDebts.filter { !it.isLent }.sumOf { it.amount }
    if (debts.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatMini(stringResource(R.string.debt_lent_label), egp(lentTotal), Modifier.weight(1f))
            StatMini(stringResource(R.string.debt_borrowed_label), egp(borrowedTotal), Modifier.weight(1f))
        }
    }

    if (debts.isEmpty()) {
        AppCard {
            Text(
                stringResource(R.string.debts_empty),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                fontSize = 14.sp
            )
        }
    } else {
        debts.forEach { debt ->
            AppCard {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(
                                if (debt.isLent) R.string.debt_lent_row else R.string.debt_borrowed_row,
                                debt.personName
                            ),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            egp(debt.amount) + if (debt.note.isNotBlank()) " · ${debt.note}" else "",
                            fontSize = 13.sp,
                            color = if (debt.settled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            else if (debt.isLent) MaterialTheme.colorScheme.primary else Amber
                        )
                    }
                    if (!debt.settled) {
                        Button(
                            onClick = { settlingDebt = debt },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 12.dp, vertical = 4.dp
                            )
                        ) {
                            Text(stringResource(R.string.debt_settle_button), fontSize = 12.sp)
                        }
                    } else {
                        Text(
                            stringResource(R.string.debt_settled_badge),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onDeleteDebt(debt) }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.delete),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // ---------- حوارات الإضافة والسداد ----------
    if (showAddGoal) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var initial by remember { mutableStateOf("") }
        var icon by remember { mutableStateOf("🎯") }
        val icons = listOf("🎯", "🛡️", "✈️", "📱", "🚗", "🏠")
        val targetPiasters = parseMoneyToPiasters(target) ?: 0L
        AlertDialog(
            onDismissRequest = { showAddGoal = false },
            title = { Text(stringResource(R.string.add_goal_button), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        icons.forEach { emoji ->
                            Chip(emoji, icon == emoji) { icon = emoji }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text(stringResource(R.string.goal_name_label)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = target, onValueChange = { target = it },
                        label = { Text(stringResource(R.string.goal_target_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = initial, onValueChange = { initial = it },
                        label = { Text(stringResource(R.string.goal_saved_initial_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && targetPiasters > 0L,
                    onClick = {
                        onAddGoal(name, targetPiasters, parseMoneyToPiasters(initial) ?: 0L, icon)
                        showAddGoal = false
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddGoal = false }) { Text(stringResource(R.string.back)) }
            }
        )
    }

    contributingGoal?.let { goal ->
        var amountText by remember { mutableStateOf("") }
        val delta = parseMoneyToPiasters(amountText) ?: 0L
        AlertDialog(
            onDismissRequest = { contributingGoal = null },
            title = { Text(stringResource(R.string.goal_contribute_title, goal.name), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = amountText, onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.amount_egp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = delta > 0L,
                    onClick = {
                        onContributeGoal(goal.id, delta)
                        contributingGoal = null
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { contributingGoal = null }) { Text(stringResource(R.string.back)) }
            }
        )
    }

    if (showAddDebt) {
        var person by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("lent") }
        var note by remember { mutableStateOf("") }
        val amount = parseMoneyToPiasters(amountText) ?: 0L
        AlertDialog(
            onDismissRequest = { showAddDebt = false },
            title = { Text(stringResource(R.string.debts_title), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(R.string.debt_lent_label), kind == "lent") { kind = "lent" }
                        Chip(stringResource(R.string.debt_borrowed_label), kind == "borrowed") { kind = "borrowed" }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = person, onValueChange = { person = it },
                        label = { Text(stringResource(R.string.debt_person_label)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amountText, onValueChange = { amountText = it },
                        label = { Text(stringResource(R.string.amount_egp)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = note, onValueChange = { note = it },
                        label = { Text(stringResource(R.string.transfer_note_hint)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = person.isNotBlank() && amount > 0L,
                    onClick = {
                        onAddDebt(person, amount, kind, note)
                        showAddDebt = false
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDebt = false }) { Text(stringResource(R.string.back)) }
            }
        )
    }

    settlingDebt?.let { debt ->
        var recordInAcc by remember { mutableStateOf(selectedAccount != null && !selectedAccount.isCredit) }
        AlertDialog(
            onDismissRequest = { settlingDebt = null },
            title = { Text(stringResource(R.string.debt_settle_button), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        stringResource(
                            if (debt.isLent) R.string.debt_lent_row else R.string.debt_borrowed_row,
                            debt.personName
                        ) + " · " + egp(debt.amount)
                    )
                    if (selectedAccount != null && !selectedAccount.isCredit) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = recordInAcc, onCheckedChange = { recordInAcc = it })
                            Text(
                                stringResource(
                                    R.string.debt_record_in_account,
                                    accountDisplayName(selectedAccount)
                                ),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSettleDebt(debt, if (recordInAcc) selectedAccount else null)
                    settlingDebt = null
                }) { Text(stringResource(R.string.debt_settle_button)) }
            },
            dismissButton = {
                TextButton(onClick = { settlingDebt = null }) { Text(stringResource(R.string.back)) }
            }
        )
    }
}
