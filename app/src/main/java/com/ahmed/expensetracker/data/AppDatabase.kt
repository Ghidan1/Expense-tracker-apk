package com.ahmed.expensetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [Account::class, Expense::class, Budget::class, Subscription::class, Installment::class],
    version = 1,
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
                ).addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            get(context).dao().apply {
                                insertAccount(
                                    Account(
                                        id = SeedData.CIB_ACCOUNT_ID, name = "حساب CIB",
                                        bank = "CIB", kind = "debit", last4 = "5037",
                                        linkedCardLast4 = SeedData.LINKED_DEBIT_CARD_LAST4, openingBalance = 0.0
                                    )
                                )
                                insertAccount(
                                    Account(
                                        id = SeedData.CREDIT_CARD_ID, name = "كريديت كارد CIB",
                                        bank = "CIB", kind = "credit", last4 = "7900", openingBalance = 0.0
                                    )
                                )
                                insertAccount(
                                    Account(
                                        id = SeedData.NBE_ACCOUNT_ID, name = "حساب البنك الأهلي",
                                        bank = "NBE", kind = "debit", last4 = "0495",
                                        linkedCardLast4 = "0495", openingBalance = 0.0
                                    )
                                )
                            }
                        }
                    }
                }).build().also { INSTANCE = it }
            }
    }
}
