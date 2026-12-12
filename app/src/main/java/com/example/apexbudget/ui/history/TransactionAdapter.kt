package com.example.apexbudget.ui.history

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.apexbudget.data.Transaction
import com.example.apexbudget.databinding.ItemTransactionBinding
import com.example.apexbudget.ui.dashboard.CategoryProgressAdapter
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionAdapter(
    private val onDelete: (Transaction) -> Unit,
    private val onViewReceipt: (String) -> Unit
) : ListAdapter<Transaction, TransactionAdapter.ViewHolder>(DIFF_CALLBACK) {

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "ZA"))
    private val dateFormat = SimpleDateFormat("dd MMM yyyy  •  HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(transaction: Transaction) {
            val colorHex = CategoryProgressAdapter.getCategoryColorHex(transaction.category)
            val color = Color.parseColor(colorHex)

            binding.tvCategoryIcon.text = CategoryProgressAdapter.getCategoryEmoji(transaction.category)
            binding.tvCategoryIcon.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("${colorHex}33"))

            binding.tvTransactionCategory.text = transaction.category
            binding.tvTransactionCategory.setTextColor(color)
            binding.tvTransactionAmount.text = "- ${currencyFormat.format(transaction.amount)}"
            binding.tvTransactionDate.text = dateFormat.format(Date(transaction.date))
            binding.tvTransactionNote.text = transaction.note.ifEmpty { "No note added" }

            if (!transaction.receiptImagePath.isNullOrEmpty()) {
                binding.btnViewReceipt.visibility = View.VISIBLE
                binding.btnViewReceipt.setOnClickListener { onViewReceipt(transaction.receiptImagePath) }
            } else {
                binding.btnViewReceipt.visibility = View.GONE
            }

            binding.btnDeleteTransaction.setOnClickListener { onDelete(transaction) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Transaction>() {
            override fun areItemsTheSame(a: Transaction, b: Transaction) = a.id == b.id
            override fun areContentsTheSame(a: Transaction, b: Transaction) = a == b
        }
    }
}
