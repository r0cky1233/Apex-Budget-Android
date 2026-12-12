package com.example.apexbudget.ui.dashboard

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.apexbudget.data.CategorySpend
import com.example.apexbudget.databinding.ItemCategoryProgressBinding
import com.example.apexbudget.viewmodel.BudgetViewModel
import java.text.NumberFormat
import java.util.Locale

class CategoryProgressAdapter(
    private val viewModel: BudgetViewModel
) : RecyclerView.Adapter<CategoryProgressAdapter.ViewHolder>() {

    private var items: List<CategorySpend> = emptyList()
    private val fmt = NumberFormat.getCurrencyInstance(Locale("en", "ZA"))

    fun submitData(data: List<CategorySpend>, frequencyMap: Map<String, Int> = emptyMap()) {
        val map = data.associateBy { it.category }
        items = BudgetViewModel.CATEGORIES
            .map { cat -> map[cat] ?: CategorySpend(cat, 0.0) }
            .sortedWith(
                compareByDescending<CategorySpend> { frequencyMap[it.category] ?: 0 }
                    .thenByDescending { it.totalSpent }
            )
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCategoryProgressBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class ViewHolder(private val b: ItemCategoryProgressBinding) :
        RecyclerView.ViewHolder(b.root) {

        fun bind(item: CategorySpend) {
            val min = viewModel.getMinGoal(item.category)
            val max = viewModel.getMaxGoal(item.category)
            val spent = item.totalSpent
            val progress = if (max > 0) ((spent / max) * 100).toInt().coerceIn(0, 100) else 0

            val statusColor = when {
                spent > max && max > 0  -> "#C62828"
                spent >= min && min > 0 -> "#2E7D32"
                min > 0 && spent < min  -> "#E65100"
                else                    -> getCategoryColorHex(item.category)
            }

            val statusLabel = when {
                spent > max && max > 0  -> "Over limit!"
                min > 0 && spent < min  -> "Below target"
                min > 0 && spent >= min -> "On track ✓"
                else                    -> "$progress%"
            }

            b.tvCategoryIcon.text = getCategoryEmoji(item.category)
            b.tvCategoryIcon.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("${getCategoryColorHex(item.category)}26"))

            b.tvCategoryName.text = item.category
            b.tvCategoryStatus.text = statusLabel
            b.tvCategoryStatus.setTextColor(Color.parseColor(statusColor))

            b.tvSpentAmount.text = fmt.format(spent)
            b.tvMaxGoal.text = "/ ${fmt.format(max)}"

            b.tvMinGoal.text = if (min > 0) "Min: ${fmt.format(min)}" else ""

            b.progressBarCategory.progress = progress
            b.progressBarCategory.progressTintList =
                ColorStateList.valueOf(Color.parseColor(statusColor))
            b.progressBarCategory.progressBackgroundTintList =
                ColorStateList.valueOf(Color.parseColor("${statusColor}26"))
        }
    }

    companion object {
        fun getCategoryEmoji(category: String) = when (category) {
            "Groceries"     -> "🛒"
            "Transport"     -> "🚗"
            "Entertainment" -> "🎮"
            "Utilities"     -> "💡"
            "Education"     -> "📚"
            "Health"        -> "❤️"
            "Clothing"      -> "👕"
            else            -> "💰"
        }

        fun getCategoryColorHex(category: String) = when (category) {
            "Groceries"     -> "#2E7D32"
            "Transport"     -> "#1565C0"
            "Entertainment" -> "#6A1B9A"
            "Utilities"     -> "#E65100"
            "Education"     -> "#00695C"
            "Health"        -> "#B71C1C"
            "Clothing"      -> "#880E4F"
            else            -> "#37474F"
        }

        fun getCategoryColor(category: String) = getCategoryColorHex(category)
    }
}
