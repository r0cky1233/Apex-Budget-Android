package com.example.apexbudget.data

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: Transaction): Long

    @Delete
    suspend fun delete(transaction: Transaction)

    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY date DESC")
    fun getAllTransactions(userId: String): LiveData<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND date >= :startDate ORDER BY date DESC")
    fun getTransactionsSince(userId: String, startDate: Long): LiveData<List<Transaction>>

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE userId = :userId
        AND strftime('%Y-%m', date / 1000, 'unixepoch') = strftime('%Y-%m', 'now')
    """)
    fun getCurrentMonthTotal(userId: String): LiveData<Double?>

    @Query("""
        SELECT category, SUM(amount) as totalSpent
        FROM transactions
        WHERE userId = :userId
        AND strftime('%Y-%m', date / 1000, 'unixepoch') = strftime('%Y-%m', 'now')
        GROUP BY category
    """)
    fun getCurrentMonthByCategory(userId: String): LiveData<List<CategorySpend>>

    @Query("""
        SELECT category, SUM(amount) as totalSpent
        FROM transactions
        WHERE userId = :userId
        GROUP BY category
    """)
    fun getCategoryTotals(userId: String): LiveData<List<CategorySpend>>

    @Query("""
        SELECT category, SUM(amount) as totalSpent
        FROM transactions
        WHERE userId = :userId AND date >= :startDate
        GROUP BY category
    """)
    fun getCategoryTotalsSince(userId: String, startDate: Long): LiveData<List<CategorySpend>>

    @Query("""
        SELECT category, COUNT(*) as count
        FROM transactions
        WHERE userId = :userId
        AND strftime('%Y-%m', date / 1000, 'unixepoch') = strftime('%Y-%m', 'now')
        GROUP BY category
    """)
    fun getCategoryFrequency(userId: String): LiveData<List<CategoryCount>>

    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND strftime('%Y-%m', date / 1000, 'unixepoch') = strftime('%Y-%m', 'now')
        ORDER BY date ASC
    """)
    fun getCurrentMonthTransactionsLive(userId: String): LiveData<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Int): Transaction?
}
