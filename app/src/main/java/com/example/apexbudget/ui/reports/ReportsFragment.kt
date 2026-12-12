package com.example.apexbudget.ui.reports

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.apexbudget.R
import com.example.apexbudget.data.CategorySpend
import com.example.apexbudget.databinding.FragmentReportsBinding
import com.example.apexbudget.ui.dashboard.CategoryProgressAdapter
import com.example.apexbudget.viewmodel.BudgetViewModel
import com.example.apexbudget.viewmodel.Period
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.CombinedData
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import java.text.NumberFormat
import java.util.Locale

class ReportsFragment : Fragment() {

    private var _binding: FragmentReportsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BudgetViewModel by activityViewModels()
    private val fmt = NumberFormat.getCurrencyInstance(Locale("en", "ZA"))

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReportsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupChart()

        binding.chipGroupReportPeriod.setOnCheckedStateChangeListener { group, _ ->
            viewModel.selectedReportPeriod.value = when (group.checkedChipId) {
                R.id.chip_report_7days   -> Period.DAYS_7
                R.id.chip_report_14days  -> Period.DAYS_14
                R.id.chip_report_30days  -> Period.DAYS_30
                R.id.chip_report_3months -> Period.MONTHS_3
                R.id.chip_report_6months -> Period.MONTHS_6
                R.id.chip_report_year    -> Period.THIS_YEAR
                else                     -> Period.ALL
            }
        }
        binding.chipReport30days.isChecked = true

        viewModel.reportCategorySpends.observe(viewLifecycleOwner) { spends ->
            updateChart(spends ?: emptyList())
        }

        // Goal adherence always reflects the current calendar month, regardless of period selector
        viewModel.currentMonthByCategory.observe(viewLifecycleOwner) { spends ->
            updateAdherence(spends ?: emptyList())
        }
    }

    private val categoryLabels = mapOf(
        "Groceries"     to "Grocery",
        "Transport"     to "Travel",
        "Entertainment" to "Fun",
        "Utilities"     to "Bills",
        "Education"     to "Edu",
        "Health"        to "Health",
        "Clothing"      to "Style",
        "Other"         to "Other"
    )

    private fun setupChart() {
        binding.combinedChart.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setDrawGridBackground(false)
            setDrawBarShadow(false)
            isHighlightFullBarEnabled = false
            setExtraOffsets(8f, 16f, 8f, 8f)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                granularity = 1f
                labelRotationAngle = -40f
                textSize = 11f
                yOffset = 4f
                // Push first bar away from y-axis
                axisMinimum = -0.5f
                axisMaximum = BudgetViewModel.CATEGORIES.size - 0.5f
            }

            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#1A000000")
                axisMinimum = 0f
                textSize = 10f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float) =
                        if (value >= 1000f) "R${(value / 1000).toInt()}k" else "R${value.toInt()}"
                }
            }

            axisRight.isEnabled = false
        }
    }

    private fun updateChart(categorySpends: List<CategorySpend>) {
        val categories = BudgetViewModel.CATEGORIES
        val spendMap = categorySpends.associateBy { it.category }
        val labels = categories.map { categoryLabels[it] ?: it }

        val barEntries = categories.mapIndexed { i, cat ->
            BarEntry(i.toFloat(), (spendMap[cat]?.totalSpent ?: 0.0).toFloat())
        }
        val minEntries = categories.mapIndexed { i, cat ->
            Entry(i.toFloat(), viewModel.getMinGoal(cat).toFloat())
        }
        val maxEntries = categories.mapIndexed { i, cat ->
            Entry(i.toFloat(), viewModel.getMaxGoal(cat).toFloat())
        }

        val barColors = categories.map { cat ->
            val spent = spendMap[cat]?.totalSpent ?: 0.0
            val min = viewModel.getMinGoal(cat)
            val max = viewModel.getMaxGoal(cat)
            when {
                max > 0 && spent > max -> Color.parseColor("#C62828")
                min > 0 && spent < min -> Color.parseColor("#E65100")
                else -> Color.parseColor(CategoryProgressAdapter.getCategoryColorHex(cat))
            }
        }

        val barDataSet = BarDataSet(barEntries, "Actual Spend").apply {
            colors = barColors
            setDrawValues(true)
            valueTextSize = 9f
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float) =
                    if (value >= 1000f) "R${(value / 1000).toInt()}k"
                    else if (value > 0f) "R${value.toInt()}"
                    else ""
            }
        }

        val minDataSet = LineDataSet(minEntries, "Min Goal").apply {
            color = Color.parseColor("#43A047")
            setCircleColor(Color.parseColor("#43A047"))
            lineWidth = 2f
            circleRadius = 5f
            circleHoleRadius = 2.5f
            setDrawValues(false)
            enableDashedLine(12f, 6f, 0f)
            mode = LineDataSet.Mode.LINEAR
        }

        val maxDataSet = LineDataSet(maxEntries, "Max Goal").apply {
            color = Color.parseColor("#E53935")
            setCircleColor(Color.parseColor("#E53935"))
            lineWidth = 2f
            circleRadius = 5f
            circleHoleRadius = 2.5f
            setDrawValues(false)
            enableDashedLine(12f, 6f, 0f)
            mode = LineDataSet.Mode.LINEAR
        }

        val combinedData = CombinedData()
        combinedData.setData(BarData(barDataSet).also { it.barWidth = 0.5f })
        combinedData.setData(LineData(minDataSet, maxDataSet))

        binding.combinedChart.apply {
            data = combinedData
            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            animateY(500)
            invalidate()
        }
    }

    private fun updateAdherence(spends: List<CategorySpend>) {
        val container = binding.containerAdherence
        container.removeAllViews()
        val spendMap = spends.associateBy { it.category }

        BudgetViewModel.CATEGORIES.forEach { cat ->
            val spent = spendMap[cat]?.totalSpent ?: 0.0
            val min = viewModel.getMinGoal(cat)
            val max = viewModel.getMaxGoal(cat)

            val (statusText, statusColor) = when {
                max > 0 && spent > max  -> "Over limit" to "#C62828"
                min > 0 && spent < min  -> "Below target" to "#E65100"
                min > 0 && spent >= min -> "On track" to "#2E7D32"
                else                    -> "No goal set" to "#78909C"
            }

            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 8, 0, 8)
            }

            val emoji = TextView(requireContext()).apply {
                text = CategoryProgressAdapter.getCategoryEmoji(cat)
                textSize = 18f
                minimumWidth = (48 * resources.displayMetrics.density).toInt()
            }

            val nameView = TextView(requireContext()).apply {
                text = cat
                textSize = 14f
                setTextColor(
                    ContextCompat.getColor(requireContext(), android.R.color.tab_indicator_text)
                )
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val amountView = TextView(requireContext()).apply {
                text = fmt.format(spent)
                textSize = 13f
                setTextColor(Color.parseColor(CategoryProgressAdapter.getCategoryColorHex(cat)))
                setPadding(0, 0, 16, 0)
            }

            val statusView = TextView(requireContext()).apply {
                text = statusText
                textSize = 12f
                setTextColor(Color.parseColor(statusColor))
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                minWidth = (80 * resources.displayMetrics.density).toInt()
                gravity = android.view.Gravity.END
            }

            row.addView(emoji)
            row.addView(nameView)
            row.addView(amountView)
            row.addView(statusView)

            val divider = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1
                ).also { it.topMargin = 4 }
                setBackgroundColor(Color.parseColor("#1A000000"))
            }

            container.addView(row)
            container.addView(divider)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
