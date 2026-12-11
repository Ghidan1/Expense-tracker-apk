# Expense Tracker v2.0.0 R8 rules
# Room / Compose / Glance / WorkManager ship consumer rules; keep our
# reflection-instantiated workers and widget receiver explicitly.
-keep class com.ahmed.expensetracker.work.** { *; }
-keep class com.ahmed.expensetracker.widget.** { *; }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
