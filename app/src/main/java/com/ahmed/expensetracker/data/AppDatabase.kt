package com.ahmed.expensetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * ترحيل v1 -> v2: الفلوس من REAL (جنيه عشري) إلى INTEGER (قروش) بـ ROUND(amount*100)،
 * فهارس جديدة، جدول قواعد التصنيف المتعلَّمة، وميزانية واحدة لكل تصنيف.
 * ترحيل صريح من غير أي حذف مدمّر — كل البيانات بتتنقل.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // accounts
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `accounts_new` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`bank` TEXT NOT NULL, `kind` TEXT NOT NULL, `last4` TEXT NOT NULL, `linkedCardLast4` TEXT, " +
                "`openingBalance` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "INSERT INTO `accounts_new` (id, name, bank, kind, last4, linkedCardLast4, openingBalance) " +
                "SELECT id, name, bank, kind, last4, linkedCardLast4, CAST(ROUND(openingBalance * 100) AS INTEGER) FROM `accounts`"
        )
        db.execSQL("DROP TABLE `accounts`")
        db.execSQL("ALTER TABLE `accounts_new` RENAME TO `accounts`")

        // expenses
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `direction` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT NOT NULL, `date` TEXT NOT NULL, `time` TEXT NOT NULL, " +
                "`reference` TEXT NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `expenses_new` (id, accountId, amount, direction, category, note, date, time, reference) " +
                "SELECT id, accountId, CAST(ROUND(amount * 100) AS INTEGER), direction, category, note, date, time, reference FROM `expenses`"
        )
        db.execSQL("DROP TABLE `expenses`")
        db.execSQL("ALTER TABLE `expenses_new` RENAME TO `expenses`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_accountId_date` ON `expenses` (`accountId`, `date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_accountId_reference` ON `expenses` (`accountId`, `reference`)")

        // budgets — مع إزالة التكرار (نحتفظ بأحدث صف لكل حساب+تصنيف)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budgets_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `category` TEXT NOT NULL, `monthlyLimit` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `budgets_new` (id, accountId, category, monthlyLimit) " +
                "SELECT id, accountId, category, CAST(ROUND(monthlyLimit * 100) AS INTEGER) FROM `budgets` " +
                "WHERE id IN (SELECT MAX(id) FROM `budgets` GROUP BY accountId, category)"
        )
        db.execSQL("DROP TABLE `budgets`")
        db.execSQL("ALTER TABLE `budgets_new` RENAME TO `budgets`")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_budgets_accountId_category` ON `budgets` (`accountId`, `category`)")

        // subscriptions
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `subscriptions_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `name` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                "`cycle` TEXT NOT NULL, `nextRenewalDate` TEXT NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `subscriptions_new` (id, accountId, name, amount, cycle, nextRenewalDate) " +
                "SELECT id, accountId, name, CAST(ROUND(amount * 100) AS INTEGER), cycle, nextRenewalDate FROM `subscriptions`"
        )
        db.execSQL("DROP TABLE `subscriptions`")
        db.execSQL("ALTER TABLE `subscriptions_new` RENAME TO `subscriptions`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_accountId` ON `subscriptions` (`accountId`)")

        // installments
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `installments_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `itemName` TEXT NOT NULL, `monthlyAmount` INTEGER NOT NULL, " +
                "`totalMonths` INTEGER NOT NULL, `monthsPaid` INTEGER NOT NULL, " +
                "`firstInstallmentDate` TEXT NOT NULL, `note` TEXT NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO `installments_new` (id, accountId, itemName, monthlyAmount, totalMonths, monthsPaid, firstInstallmentDate, note) " +
                "SELECT id, accountId, itemName, CAST(ROUND(monthlyAmount * 100) AS INTEGER), totalMonths, monthsPaid, firstInstallmentDate, note FROM `installments`"
        )
        db.execSQL("DROP TABLE `installments`")
        db.execSQL("ALTER TABLE `installments_new` RENAME TO `installments`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_installments_accountId` ON `installments` (`accountId`)")

        // merchant_rules (جديد)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `merchant_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`merchantKey` TEXT NOT NULL, `category` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_merchant_rules_merchantKey` ON `merchant_rules` (`merchantKey`)")
    }
}

/**
 * ترحيل v2 -> v3: عمود shortName لاسم دايرة الحساب في القائمة الجانبية.
 * إضافة عمود بس — كل البيانات والأرصدة والأقساط زي ما هي.
 * الحسابات الجاهزة بتاخد أسماءها القصيرة المعروفة (CIB / Noon / NBE).
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `shortName` TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE `accounts` SET `shortName` = 'CIB' WHERE `id` = 1 AND `last4` = '5037' AND `shortName` = ''")
        db.execSQL("UPDATE `accounts` SET `shortName` = 'Noon' WHERE `id` = 2 AND `last4` = '7900' AND `kind` = 'credit' AND `shortName` = ''")
        db.execSQL("UPDATE `accounts` SET `shortName` = 'NBE' WHERE `id` = 3 AND `last4` = '0495' AND `shortName` = ''")
    }
}

/**
 * ترحيل v3 -> v4: ربط أرقام دائم (linked_digits) + وارد محتاج تصنيف
 * (pending_transactions) + عمود rawSms لنص الرسالة الأصلي. إضافة بس —
 * كل البيانات والأرصدة والأقساط زي ما هي.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `expenses` ADD COLUMN `rawSms` TEXT NOT NULL DEFAULT ''")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `linked_digits` (`last4` TEXT NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`last4`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_linked_digits_accountId` ON `linked_digits` (`accountId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`last4` TEXT NOT NULL, `amount` INTEGER NOT NULL, `direction` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT NOT NULL, `date` TEXT NOT NULL, `time` TEXT NOT NULL, " +
                "`reference` TEXT NOT NULL, `rawSms` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_transactions_last4` ON `pending_transactions` (`last4`)")
    }
}

/**
 * ترحيل v4 -> v5: دورة كشف حساب الكريديت — أعمدة أيام الكشف على الحساب
 * (إصدار 20 / دفع 15 / تأكيد 28 افتراضيًا) + جدول سداد الكشوفات.
 * إضافة بس — كل البيانات والأرصدة والأقساط زي ما هي.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `statementDay` INTEGER NOT NULL DEFAULT 20")
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `statementDueDay` INTEGER NOT NULL DEFAULT 15")
        db.execSQL("ALTER TABLE `accounts` ADD COLUMN `statementConfirmDay` INTEGER NOT NULL DEFAULT 28")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `statement_payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`accountId` INTEGER NOT NULL, `statementMonth` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                "`paidDate` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_statement_payments_accountId_statementMonth` " +
                "ON `statement_payments` (`accountId`, `statementMonth`)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_statement_payments_accountId` ON `statement_payments` (`accountId`)")
    }
}

/**
 * ترحيل v5 -> v6: جداول أهداف الادخار (savings_goals) ومتابعة ليّا وعليّا (debts).
 * إضافة بس — كل البيانات والأرصدة والأقساط زي ما هي.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `targetAmount` INTEGER NOT NULL, `savedAmount` INTEGER NOT NULL, " +
                "`targetDate` TEXT NOT NULL, `icon` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`personName` TEXT NOT NULL, `amount` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, `dueDate` TEXT NOT NULL, `settled` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
    }
}

@Database(
    entities = [
        Account::class, Expense::class, Budget::class,
        Subscription::class, Installment::class, MerchantRule::class,
        LinkedDigit::class, PendingTransaction::class, StatementPayment::class,
        SavingsGoal::class, DebtItem::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): ExpenseDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "expense_tracker.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                get(context).dao().apply {
                                    insertAccount(
                                        Account(
                                            id = SeedData.CIB_ACCOUNT_ID, name = "حساب CIB",
                                            bank = "CIB", kind = "debit", last4 = "5037",
                                            linkedCardLast4 = SeedData.LINKED_DEBIT_CARD_LAST4, openingBalance = 0L,
                                            shortName = "CIB"
                                        )
                                    )
                                    insertAccount(
                                        Account(
                                            id = SeedData.CREDIT_CARD_ID, name = "كريديت كارد CIB",
                                            bank = "CIB", kind = "credit", last4 = "7900", openingBalance = 0L,
                                            shortName = "Noon"
                                        )
                                    )
                                    insertAccount(
                                        Account(
                                            id = SeedData.NBE_ACCOUNT_ID, name = "حساب البنك الأهلي",
                                            bank = "NBE", kind = "debit", last4 = "0495",
                                            linkedCardLast4 = "0495", openingBalance = 0L,
                                            shortName = "NBE"
                                        )
                                    )
                                }
                            }
                        }
                    }).build().also { INSTANCE = it }
            }
    }
}
