package com.ahmed.expensetracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalLayoutDirection
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ahmed.expensetracker.MainActivity
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.SeedData
import com.ahmed.expensetracker.ui.egp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Home-screen widget: CIB remaining balance, credit-card spent total
 * (spent only — never a balance/remaining for credit), and the next
 * installment due. Tap opens the app.
 */
class ExpenseWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                WidgetContent(state)
            }
        }
    }

    private data class WidgetState(
        val cibLine: String,
        val creditLine: String,
        val installmentLine: String,
    )

    private suspend fun loadState(context: Context): WidgetState {
        return runCatching {
            val dao = AppDatabase.get(context).dao()
            val accounts = dao.accountsList()
            val totals = dao.accountTotalsList().associateBy { it.accountId }

            val cib = accounts.firstOrNull { it.id == SeedData.CIB_ACCOUNT_ID }
            val cibTotals = totals[SeedData.CIB_ACCOUNT_ID]
            val cibRemaining = (cib?.openingBalance ?: 0L) +
                (cibTotals?.inTotal ?: 0L) - (cibTotals?.outTotal ?: 0L)
            val cibLine = "CIB ${cib?.last4 ?: "5037"} — المتبقي: ${egp(cibRemaining)}"

            val credit = accounts.firstOrNull { it.id == SeedData.CREDIT_CARD_ID }
            val creditSpent = totals[SeedData.CREDIT_CARD_ID]?.outTotal ?: 0L
            // Credit is spent-only by design: no balance / remaining shown.
            val creditLine = "كريديت ${credit?.last4 ?: "7900"} — اتصرف: ${egp(creditSpent)}"

            val next = dao.allInstallments()
                .filter { !it.isDone }
                .mapNotNull { installment ->
                    runCatching {
                        installment to LocalDate.parse(installment.firstInstallmentDate)
                            .plusMonths(installment.monthsPaid.toLong())
                    }.getOrNull()
                }
                .minByOrNull { it.second }

            val installmentLine = if (next == null) {
                "مفيش أقساط جاية"
            } else {
                val (installment, dueDate) = next
                val dateText = dueDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                "القسط الجاي: ${installment.itemName} — ${egp(installment.monthlyAmount)} — $dateText"
            }

            WidgetState(cibLine, creditLine, installmentLine)
        }.getOrElse {
            WidgetState(
                cibLine = "CIB 5037 — المتبقي: —",
                creditLine = "كريديت 7900 — اتصرف: —",
                installmentLine = "افتح التطبيق عشان تشوف الأقساط",
            )
        }
    }

    @Composable
    private fun WidgetContent(state: WidgetState) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF0D120E))
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.Start,
        ) {
            Text(
                text = "متتبع المصاريف",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF2ECC8F)),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start,
                ),
                modifier = GlanceModifier.fillMaxWidth(),
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = state.cibLine,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start,
                ),
                modifier = GlanceModifier.fillMaxWidth(),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = state.creditLine,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFE8EDE9)),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Start,
                ),
                modifier = GlanceModifier.fillMaxWidth(),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = state.installmentLine,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFB9C6BC)),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Start,
                ),
                modifier = GlanceModifier.fillMaxWidth(),
                maxLines = 2,
            )
        }
    }
}

class ExpenseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpenseWidget()
}

/** Call after any data change so placed widgets refresh immediately. */
object ExpenseWidgetUpdater {
    suspend fun updateAll(context: Context) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            val widget = ExpenseWidget()
            manager.getGlanceIds(ExpenseWidget::class.java).forEach { glanceId ->
                widget.update(context, glanceId)
            }
        }
    }
}
