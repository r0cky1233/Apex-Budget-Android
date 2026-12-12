package com.example.apexbudget.viewmodel

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.switchMap
import androidx.lifecycle.viewModelScope
import com.example.apexbudget.data.AppDatabase
import com.example.apexbudget.data.CategoryCount
import com.example.apexbudget.data.CategorySpend
import com.example.apexbudget.data.Transaction
import android.util.Log
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import java.util.Calendar

enum class Period { TODAY, DAYS_7, DAYS_14, DAYS_30, MONTHS_3, MONTHS_6, THIS_YEAR, ALL }

class BudgetViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDatabase.getDatabase(application).transactionDao()
    private val prefs = application.getSharedPreferences("apexbudget_prefs", Context.MODE_PRIVATE)
    private val auth = FirebaseAuth.getInstance()

    private val fbRef: DatabaseReference? = try {
        FirebaseDatabase.getInstance().reference
    } catch (e: Exception) {
        Log.e("BudgetViewModel", "Firebase Database not configured yet: ${e.message}")
        null
    }

    val currentUserId: String get() = auth.currentUser?.uid ?: ""

    val currentMonthByCategory: LiveData<List<CategorySpend>> =
        dao.getCurrentMonthByCategory(currentUserId)

    val currentMonthTotal: LiveData<Double?> =
        dao.getCurrentMonthTotal(currentUserId)

    val categoryFrequency: LiveData<List<CategoryCount>> =
        dao.getCategoryFrequency(currentUserId)

    val currentMonthTransactions: LiveData<List<Transaction>> =
        dao.getCurrentMonthTransactionsLive(currentUserId)

    val remainingBalance = MediatorLiveData<Double>().apply {
        addSource(currentMonthTotal) { total ->
            value = getMonthlyIncome() - (total ?: 0.0)
        }
    }

    val burnRateForecast: MediatorLiveData<String> = MediatorLiveData<String>().also { m ->
        m.addSource(currentMonthTransactions) { txs ->
            m.value = computeForecast(txs ?: emptyList())
        }
    }

    //  History period filter
    val selectedPeriod = MutableLiveData(Period.DAYS_30)

    val filteredTransactions: LiveData<List<Transaction>> =
        selectedPeriod.switchMap { period ->
            if (period == Period.ALL) dao.getAllTransactions(currentUserId)
            else dao.getTransactionsSince(currentUserId, periodStartMillis(period))
        }

    // Reports period filter
    val selectedReportPeriod = MutableLiveData(Period.DAYS_30)

    val reportCategorySpends: LiveData<List<CategorySpend>> =
        selectedReportPeriod.switchMap { period ->
            if (period == Period.ALL) dao.getCategoryTotals(currentUserId)
            else dao.getCategoryTotalsSince(currentUserId, periodStartMillis(period))
        }

    // Goal / Income prefs (per-user)
    fun getMonthlyIncome(): Double =
        prefs.getFloat("${currentUserId}_income", 5000f).toDouble()

    fun setMonthlyIncome(amount: Double) {
        prefs.edit { putFloat("${currentUserId}_income", amount.toFloat()) }
        remainingBalance.value = amount - (currentMonthTotal.value ?: 0.0)
    }

    fun getMinGoal(category: String): Double =
        prefs.getFloat("${currentUserId}_min_$category", 0f).toDouble()

    fun setMinGoal(category: String, value: Double) =
        prefs.edit { putFloat("${currentUserId}_min_$category", value.toFloat()) }

    fun getMaxGoal(category: String): Double =
        prefs.getFloat("${currentUserId}_max_$category", 1000f).toDouble()

    fun setMaxGoal(category: String, value: Double) =
        prefs.edit { putFloat("${currentUserId}_max_$category", value.toFloat()) }

    // Theme (global)
    fun getThemeMode(): Int =
        prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

    fun setThemeMode(mode: Int) {
        prefs.edit { putInt("theme_mode", mode) }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    // Transactions
    fun insertTransaction(transaction: Transaction) = viewModelScope.launch {
        val tx = transaction.copy(userId = currentUserId)
        val id = dao.insert(tx)
        syncToFirebase(tx.copy(id = id.toInt()))
    }

    fun deleteTransaction(transaction: Transaction) = viewModelScope.launch {
        dao.delete(transaction)
        removeFromFirebase(transaction)
    }

    // Firebase sync
    fun syncFromFirebase() {
        val uid = currentUserId
        if (uid.isEmpty()) return
        fbRef?.child("users")?.child(uid)?.child("transactions")
            ?.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    viewModelScope.launch(Dispatchers.IO) {
                        snapshot.children.forEach { child ->
                            val fbId = child.key?.toIntOrNull() ?: return@forEach
                            if (dao.getById(fbId) != null) return@forEach
                            val amount = child.child("amount").getValue(Double::class.java) ?: return@forEach
                            val category = child.child("category").getValue(String::class.java) ?: return@forEach
                            val date = child.child("date").getValue(Long::class.java) ?: return@forEach
                            val note = child.child("note").getValue(String::class.java) ?: ""
                            val receiptPath = child.child("receiptImagePath").getValue(String::class.java)
                            dao.insert(Transaction(fbId, amount, category, date, note, receiptPath, uid))
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun syncToFirebase(tx: Transaction) {
        val uid = currentUserId
        if (uid.isEmpty()) return
        fbRef?.child("users")?.child(uid)?.child("transactions")?.child(tx.id.toString())
            ?.setValue(
                mapOf(
                    "amount" to tx.amount,
                    "category" to tx.category,
                    "date" to tx.date,
                    "note" to tx.note,
                    "receiptImagePath" to tx.receiptImagePath,
                    "userId" to tx.userId
                )
            )
    }

    private fun removeFromFirebase(tx: Transaction) {
        val uid = currentUserId
        if (uid.isEmpty()) return
        fbRef?.child("users")?.child(uid)?.child("transactions")?.child(tx.id.toString())?.removeValue()
    }

    //Algorithmic Goal Forecasting (linear regression)
    private fun computeForecast(transactions: List<Transaction>): String {
        val income = getMonthlyIncome()
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)

        val monthStart = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dailySpend = mutableMapOf<Int, Double>()
        transactions.filter { it.date >= monthStart }.forEach { tx ->
            val day = Calendar.getInstance().apply { timeInMillis = tx.date }.get(Calendar.DAY_OF_MONTH)
            dailySpend[day] = (dailySpend[day] ?: 0.0) + tx.amount
        }

        if (dailySpend.isEmpty()) return "No spending data yet"

        var running = 0.0
        val points = mutableListOf<Pair<Double, Double>>()
        for (day in 1..today) {
            running += dailySpend[day] ?: 0.0
            if (dailySpend.containsKey(day)) points.add(Pair(day.toDouble(), running))
        }

        if (running >= income) return "Budget already exceeded this month!"
        if (points.size < 2) return "Need more data (keep adding transactions)"

        val n = points.size.toDouble()
        val sumX = points.sumOf { it.first }
        val sumY = points.sumOf { it.second }
        val sumXY = points.sumOf { it.first * it.second }
        val sumX2 = points.sumOf { it.first * it.first }
        val divisor = n * sumX2 - sumX * sumX

        if (divisor == 0.0) return "Steady spending rate detected"

        val slope = (n * sumXY - sumX * sumY) / divisor
        val intercept = (sumY - slope * sumX) / n

        if (slope <= 0) return "Spending is decreasing — looking good!"

        val runOutDay = ((income - intercept) / slope).toInt()
        return when {
            runOutDay <= today -> "Budget risk — projected overspend!"
            runOutDay > 31    -> "On track — funds projected to last all month"
            else              -> "Projected run-out: around Day $runOutDay"
        }
    }

    //  Helpers
    fun periodStartMillis(period: Period): Long {
        val cal = Calendar.getInstance()
        return when (period) {
            Period.TODAY -> cal.apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            Period.DAYS_7   -> cal.apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
            Period.DAYS_14  -> cal.apply { add(Calendar.DAY_OF_YEAR, -14) }.timeInMillis
            Period.DAYS_30  -> cal.apply { add(Calendar.DAY_OF_YEAR, -30) }.timeInMillis
            Period.MONTHS_3 -> cal.apply { add(Calendar.MONTH, -3) }.timeInMillis
            Period.MONTHS_6 -> cal.apply { add(Calendar.MONTH, -6) }.timeInMillis
            Period.THIS_YEAR -> cal.apply {
                set(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            Period.ALL -> 0L
        }
    }

    companion object {
        val CATEGORIES = listOf(
            "Groceries", "Transport", "Entertainment", "Utilities",
            "Education", "Health", "Clothing", "Other"
        )
    }
}
