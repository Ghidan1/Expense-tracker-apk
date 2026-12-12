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
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.background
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
import com.ahmed.expensetracker.AppLanguage
import com.ahmed.expensetracker.LocaleHelper
import com.ahmed.expensetracker.MainActivity
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.displayAccountName
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.ui.egp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Home-screen widget: first debit account's remaining balance, first credit
 * account's spent total (spent only — never a balance/remaining for credit),
 * and the next installment due. Deleted accounts degrade gracefully to a
 * placeholder. Tap opens the app.
 */
class ExpenseWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent {
            WidgetContent(state)
        }
    }

    private data class WidgetState(
        val cibLine: String,
        val creditLine: String,
        val installmentLine: String,
    )

    private suspend fun loadState(rawContext: Context): WidgetState {
        // Follow the in-app language choice, not just the device locale.
        val context = LocaleHelper.wrap(rawContext)
        return runCatching {
            val dao = AppDatabase.get(context).dao()
            val accounts = dao.accountsList()
            val totals = dao.accountTotalsList().associateBy { it.accountId }

            // أول حساب خصم وأول حساب كريديت موجودين فعلًا — لو حساب اتحذف
            // الويدجت بيوري اللي بعده، ولو مفيش خالص بيوري مكان فاضي بدل بيانات قديمة.
            val debit = accounts.firstOrNull { !it.isCredit }
            val debitLine = if (debit == null) {
                context.getString(R.string.widget_no_debit)
            } else {
                val t = totals[debit.id]
                val remaining = debit.openingBalance + (t?.inTotal ?: 0L) - (t?.outTotal ?: 0L)
                context.getString(
                    R.string.widget_debit_line,
                    displayAccountName(debit.name), debit.last4, egp(remaining)
                )
            }

            val credit = accounts.firstOrNull { it.isCredit }
            // Credit is spent-only by design: no balance / remaining shown.
            val creditLine = if (credit == null) {
                context.getString(R.string.widget_no_credit)
            } else {
                val creditSpent = totals[credit.id]?.outTotal ?: 0L
                context.getString(
                    R.string.widget_credit_line,
                    displayAccountName(credit.name), credit.last4, egp(creditSpent)
                )
            }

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
                context.getString(R.string.widget_no_installments)
            } else {
                val (installment, dueDate) = next
                val dateText = dueDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                context.getString(
                    R.string.widget_next_installment,
                    installment.itemName, egp(installment.monthlyAmount), dateText
                )
            }

            WidgetState(debitLine, creditLine, installmentLine)
        }.getOrElse {
            WidgetState(
                cibLine = context.getString(R.string.widget_open_accounts),
                creditLine = "WalletWise",
                installmentLine = context.getString(R.string.widget_open_installments),
            )
        }
    }

    @Composable
    private fun WidgetContent(state: WidgetState) {
      CompositionLocalProvider(
        androidx.glance.LocalLayoutDirection provides
            if (AppLanguage.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
      ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF0D120E), Color(0xFF0D120E))
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.Start,
        ) {
            Text(
                text = "WalletWise",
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
