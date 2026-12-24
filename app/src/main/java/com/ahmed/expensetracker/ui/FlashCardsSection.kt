package com.ahmed.expensetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account

/**
 * زر اختيار الحساب في الهيدر (v3.1.1): حبة أنيقة وهادية بتفتح ورقة سفلية
 * للتبديل الفوري بين الحسابات من غير لاج ومن غير درج جانبي.
 */
@Composable
fun AccountSelectorPill(
    account: Account?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = if (account != null) {
        accountDisplayName(account) + if (account.last4.isNotBlank()) " · ${account.last4}" else ""
    } else {
        "WalletWise"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (account?.isCredit == true) Icons.Default.CreditCard
            else Icons.Default.AccountBalanceWallet,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * كارت الرصيد الهادي (v3.1.1): لون Surface نضيف مع برواز رفيع جدًا 1dp،
 * متناسق 100% مع كل الـ 8 سمات في الوضع الفاتح والداكن من غير أي Gradient فاقع.
 */
@Composable
fun CalmBalanceCard(
    acc: Account,
    totals: AccountTotals,
    monthIn: Long,
    monthOut: Long,
    creditStatement: CreditStatementUi?,
    onEditBalance: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.dp, onSurface.copy(alpha = 0.10f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(if (acc.isCredit) R.string.spent else R.string.remaining),
                    fontSize = 13.sp,
                    color = onSurface.copy(alpha = 0.65f)
                )
                if (!acc.isCredit) {
                    TextButton(
                        onClick = onEditBalance,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            stringResource(R.string.edit_balance),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            AnimatedAmount(
                value = if (acc.isCredit) totals.out else totals.remaining(acc.openingBalance),
                fontSize = 32.sp,
                color = onSurface
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = onSurface.copy(alpha = 0.08f))
            Spacer(Modifier.height(12.dp))
            if (acc.isCredit && creditStatement != null) {
                val due = creditStatement.issued.dueDate
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.statement_due_date, due.dayOfMonth, monthName(due.monthValue)),
                        fontSize = 13.sp,
                        color = onSurface.copy(alpha = 0.72f)
                    )
                    Text(
                        "− ${egp(monthOut)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Red
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.income_this_month) + " ",
                            fontSize = 12.sp,
                            color = onSurface.copy(alpha = 0.65f)
                        )
                        Text(
                            "+${egp(monthIn)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.total_spent_label) + " ",
                            fontSize = 12.sp,
                            color = onSurface.copy(alpha = 0.65f)
                        )
                        Text(
                            "−${egp(monthOut)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Red
                        )
                    }
                }
            }
        }
    }
}

/**
 * ورقة اختيار وإدارة الحسابات السفلية (v3.1.1) — تبديل فوري بدون أي لاج.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPickerSheet(
    accounts: List<Account>,
    selectedId: Long,
    totals: Map<Long, AccountTotals>,
    onDismiss: () -> Unit,
    onSelect: (Account) -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (Account) -> Unit,
    onDeleteAccount: (Account) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                stringResource(R.string.accounts),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
            Spacer(Modifier.height(6.dp))
            accounts.forEach { acc ->
                val isSelected = acc.id == selectedId
                val accTotals = totals[acc.id] ?: AccountTotals(0L, 0L)
                val value = if (acc.isCredit) accTotals.out else accTotals.remaining(acc.openingBalance)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelect(acc) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (acc.isCredit) Icons.Default.CreditCard
                                else Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(accountDisplayName(acc), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                if (isSelected) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                (if (acc.last4.isNotBlank()) "•••• ${acc.last4} · " else "") + egp(value),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = { onEditAccount(acc) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit), modifier = Modifier.size(18.dp))
                        }
                        if (accounts.size > 1) {
                            IconButton(onClick = { onDeleteAccount(acc) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(18.dp), tint = Red)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onAddAccount,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.add_account_card_title), fontWeight = FontWeight.Bold)
            }
        }
    }
}
