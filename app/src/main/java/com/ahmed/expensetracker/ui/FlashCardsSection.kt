package com.ahmed.expensetracker.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account

/**
 * بطاقات الحسابات القابلة للسحب يمين/شمال (Flash Cards Deck — v3.1.0).
 * كل حساب له الكارت بتاعه بمظهره (أخضر/سمة للحساب الجاري، عنبري داكن للكريديت)
 * وقائمة ⋮ للتعديل/الحذف من غير الحاجة لدرج جانبي، وفي الآخر كارت "+ إضافة حساب".
 */
@Composable
fun AccountFlashCardsDeck(
    accounts: List<Account>,
    selectedId: Long,
    totals: Map<Long, AccountTotals>,
    monthIn: Long,
    monthOut: Long,
    creditStatement: CreditStatementUi?,
    dark: Boolean,
    onSelectAccount: (Long) -> Unit,
    onAddAccount: () -> Unit,
    onEditBalance: (Account) -> Unit,
    onEditAccount: (Account) -> Unit,
    onDeleteAccount: (Account) -> Unit
) {
    if (accounts.isEmpty()) return

    val initialPage = accounts.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val pageCount = accounts.size + 1 // +1 لكارت "إضافة حساب جديد"
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })

    // مزامنة السحب مع الحساب المختار في الـ ViewModel
    LaunchedEffect(pagerState.currentPage, accounts) {
        val idx = pagerState.currentPage
        if (idx in accounts.indices) {
            val acc = accounts[idx]
            if (acc.id != selectedId) onSelectAccount(acc.id)
        }
    }

    // مزامنة التغيير البرمجي (مثل الضغط على حساب من تبويب الأهداف)
    LaunchedEffect(selectedId, accounts.size) {
        val target = accounts.indexOfFirst { it.id == selectedId }
        if (target >= 0 && target != pagerState.currentPage && pagerState.currentPage < accounts.size) {
            pagerState.animateScrollToPage(target)
        }
    }

    Column(Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            if (page < accounts.size) {
                val acc = accounts[page]
                val accTotals = totals[acc.id] ?: AccountTotals(0L, 0L)
                AccountFlashCard(
                    acc = acc,
                    totals = accTotals,
                    isActive = acc.id == selectedId,
                    monthIn = monthIn,
                    monthOut = monthOut,
                    creditStatement = if (acc.id == selectedId && acc.isCredit) creditStatement else null,
                    dark = dark,
                    canDelete = accounts.size > 1,
                    onEditBalance = { onEditBalance(acc) },
                    onEditAccount = { onEditAccount(acc) },
                    onDeleteAccount = { onDeleteAccount(acc) }
                )
            } else {
                AddAccountFlashCard(onClick = onAddAccount)
            }
        }

        // نقط صغيرة أنيقة تحت الكارت (• — •)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pageCount) { idx ->
                val isCurrent = pagerState.currentPage == idx
                val width by animateDpAsState(
                    targetValue = if (isCurrent) 22.dp else 7.dp,
                    animationSpec = tween(220),
                    label = "dotWidth"
                )
                val isCreditPage = idx < accounts.size && accounts[idx].isCredit
                val activeColor = if (isCreditPage) AmberDark else MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .height(7.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(
                            if (isCurrent) activeColor
                            else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
                        )
                )
            }
        }
    }
}

@Composable
private fun AccountFlashCard(
    acc: Account,
    totals: AccountTotals,
    isActive: Boolean,
    monthIn: Long,
    monthOut: Long,
    creditStatement: CreditStatementUi?,
    dark: Boolean,
    canDelete: Boolean,
    onEditBalance: () -> Unit,
    onEditAccount: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    val (gradient, contentColor, borderTint) = if (acc.isCredit) {
        if (dark) {
            Triple(
                Brush.linearGradient(listOf(Color(0xFF473015), Color(0xFF1A140D))),
                Color(0xFFF6EFE6),
                AmberDark.copy(alpha = 0.35f)
            )
        } else {
            Triple(
                Brush.linearGradient(listOf(Color(0xFFFFF3E0), Color(0xFFFFE0B2))),
                Color(0xFF3E2712),
                Amber.copy(alpha = 0.35f)
            )
        }
    } else {
        Triple(
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.28f else 0.16f)
                )
            ),
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .border(1.dp, borderTint, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = accountDisplayName(acc) + if (acc.last4.isNotBlank()) " · •••• ${acc.last4}" else "",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = contentColor,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(if (acc.isCredit) R.string.spent else R.string.remaining),
                            fontSize = 12.sp,
                            color = contentColor.copy(alpha = 0.7f)
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.edit),
                                tint = contentColor.copy(alpha = 0.85f)
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (!acc.isCredit) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.edit_balance)) },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = { menuOpen = false; onEditBalance() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit_account)) },
                                leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null) },
                                onClick = { menuOpen = false; onEditAccount() }
                            )
                            if (canDelete) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete), color = Red) },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Red) },
                                    onClick = { menuOpen = false; onDeleteAccount() }
                                )
                            }
                        }
                    }
                }

                AnimatedAmount(
                    value = if (acc.isCredit) totals.out else totals.remaining(acc.openingBalance),
                    fontSize = 32.sp,
                    color = contentColor
                )

                val footerText = when {
                    acc.isCredit && creditStatement != null -> {
                        val due = creditStatement.issued.dueDate
                        stringResource(
                            R.string.statement_due_date,
                            due.dayOfMonth,
                            monthName(due.monthValue)
                        )
                    }
                    isActive -> stringResource(R.string.card_month_line, egp(monthIn), egp(monthOut))
                    else -> acc.bank.ifBlank { "WalletWise" }
                }
                Text(
                    text = footerText,
                    fontSize = 13.sp,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AddAccountFlashCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .border(
                1.5.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                RoundedCornerShape(26.dp)
            )
            .clickable { onClick() },
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.add_account_card_title),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Text(
                stringResource(R.string.add_account_card_sub),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        }
    }
}
