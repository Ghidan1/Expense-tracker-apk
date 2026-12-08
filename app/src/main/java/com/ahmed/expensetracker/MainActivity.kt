package com.ahmed.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.Repository
import com.ahmed.expensetracker.ui.ExpenseTrackerApp
import com.ahmed.expensetracker.ui.ExpenseTrackerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.get(this)
        val repo = Repository(db.dao())
        val vm = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ExpenseTrackerViewModel(repo) as T
        })[ExpenseTrackerViewModel::class.java]

        setContent {
            Surface { ExpenseTrackerApp(vm) }
        }
    }
}
