package com.ahmed.expensetracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ahmed.expensetracker.LocaleHelper
import com.ahmed.expensetracker.MainActivity
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.displayAccountName
import com.ahmed.expensetracker.egp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val OpenAddParam = ActionParameters.Key<String>("open_add")

/**
 * Home-screen widget: first debit account's remaining balance, first credit
 * account's spent total (spent only — never a balance/remaining for credit),
 * the next installment due, and a quick '+' button to log a new movement directly.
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
        val addLabel: String,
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

            WidgetState(
                cibLine = debitLine,
                creditLine = creditLine,
                installmentLine = installmentLine,
                addLabel = context.getString(R.string.widget_add_short),
            )
        }.getOrElse {
            WidgetState(
                cibLine = context.getString(R.string.widget_open_accounts),
                creditLine = "WalletWise",
                installmentLine = context.getString(R.string.widget_open_installments),
                addLabel = context.getString(R.string.widget_add_short),
            )
        }
    }

    @Composable
    private fun WidgetContent(state: WidgetState) {
        val quickAddAction = actionStartActivity<MainActivity>(
            actionParametersOf(OpenAddParam to "true")
        )
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF0D120E), Color(0xFF0D120E))
                .cornerRadius(22.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.Start,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = "WalletWise",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF2ECC8F)),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Start,
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Box(
                    modifier = GlanceModifier
                        .background(Color(0xFF2ECC8F), Color(0xFF2ECC8F))
                        .cornerRadius(16.dp)
                        .clickable(quickAddAction)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ ${state.addLabel}",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF06281C)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            Spacer(modifier = GlanceModifier.height(8.dp))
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
            Spacer(modifier = GlanceModifier.height(8.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(Color(0xFF171E19), Color(0xFF171E19))
                    .cornerRadius(12.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = state.installmentLine,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFB9C6BC)),
                        fontSize = 12.sp,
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
