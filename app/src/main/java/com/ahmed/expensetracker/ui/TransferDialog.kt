package com.ahmed.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.parseMoneyToPiasters

/**
 * حوار "تحويل بين حساباتي": يسجّل صرف من الحساب المصدر + وارد للحساب الوجهة
 * بتصنيف "تحويل داخلي" (يدخل في الأرصدة ولا يُحتسب كمصروف مكرر).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransferDialog(
    accounts: List<Account>,
    defaultFromId: Long,
    onDismiss: () -> Unit,
    onConfirm: (from: Account, to: Account, amount: Long, note: String) -> Unit
) {
    if (accounts.size < 2) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.transfer_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.transfer_need_two_accounts)) },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        )
        return
    }

    val initialFrom = accounts.firstOrNull { it.id == defaultFromId } ?: accounts.first()
    val initialTo = accounts.first { it.id != initialFrom.id }

    var fromId by remember { mutableStateOf(initialFrom.id) }
    var toId by remember { mutableStateOf(initialTo.id) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val fromAccount = accounts.firstOrNull { it.id == fromId } ?: accounts.first()
    val toAccount = accounts.firstOrNull { it.id == toId && it.id != fromAccount.id }
        ?: accounts.first { it.id != fromAccount.id }
    val amountPiasters = parseMoneyToPiasters(amountText) ?: 0L
    val valid = amountPiasters > 0L && fromAccount.id != toAccount.id

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transfer_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.transfer_from),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        Chip(
                            label = "${accountDisplayName(acc)} ${acc.last4}".trim(),
                            selected = acc.id == fromAccount.id
                        ) {
                            fromId = acc.id
                            if (toId == acc.id) {
                                toId = accounts.first { it.id != acc.id }.id
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.transfer_to),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.filter { it.id != fromAccount.id }.forEach { acc ->
                        Chip(
                            label = "${accountDisplayName(acc)} ${acc.last4}".trim(),
                            selected = acc.id == toAccount.id
                        ) {
                            toId = acc.id
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.amount_egp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(stringResource(R.string.transfer_note_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "ℹ️ " + stringResource(R.string.transfer_no_duplicate_note),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = Green),
                onClick = { onConfirm(fromAccount, toAccount, amountPiasters, noteText) }
            ) {
                Text(stringResource(R.string.transfer_confirm), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) }
        }
    )
}
