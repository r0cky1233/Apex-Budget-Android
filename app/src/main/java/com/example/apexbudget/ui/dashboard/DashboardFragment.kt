package com.example.apexbudget.ui.dashboard

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.apexbudget.R
import com.example.apexbudget.databinding.FragmentDashboardBinding
import com.example.apexbudget.viewmodel.BudgetViewModel
import java.text.NumberFormat
import java.util.Locale

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BudgetViewModel by activityViewModels()
    private lateinit var adapter: CategoryProgressAdapter

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "ZA"))

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = CategoryProgressAdapter(viewModel)
        binding.recyclerViewCategories.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewCategories.adapter = adapter

        viewModel.syncFromFirebase()

        viewModel.remainingBalance.observe(viewLifecycleOwner) { balance ->
            val income = viewModel.getMonthlyIncome()
            val spent = income - (balance ?: 0.0)
            val progressPct = if (income > 0) ((spent / income) * 100).toInt().coerceIn(0, 100) else 0

            binding.tvRemainingBalance.text = currencyFormat.format(balance ?: 0.0)
            binding.tvMonthlyIncome.text = currencyFormat.format(income)
            binding.tvTotalSpent.text = currencyFormat.format(spent)
            binding.progressBarOverall.progress = progressPct
            binding.tvBudgetUsedPercent.text = "$progressPct% of budget used"
        }

        viewModel.burnRateForecast.observe(viewLifecycleOwner) { forecast ->
            binding.tvForecast.text = forecast
            val color = when {
                forecast.contains("exceeded") || forecast.contains("risk") || forecast.contains("Day") ->
                    Color.parseColor("#C62828")
                forecast.contains("looking good") || forecast.contains("last all month") ->
                    Color.parseColor("#2E7D32")
                else -> binding.tvForecast.currentTextColor
            }
            binding.tvForecast.setTextColor(color)
        }

        // Observe both category data and frequency together for adaptive sorting
        viewModel.currentMonthByCategory.observe(viewLifecycleOwner) { categorySpends ->
            val freqMap = viewModel.categoryFrequency.value
                ?.associateBy({ it.category }, { it.count })
                ?: emptyMap()
            adapter.submitData(categorySpends ?: emptyList(), freqMap)
        }

        viewModel.categoryFrequency.observe(viewLifecycleOwner) { freqList ->
            val freqMap = freqList?.associateBy({ it.category }, { it.count }) ?: emptyMap()
            val current = viewModel.currentMonthByCategory.value ?: emptyList()
            adapter.submitData(current, freqMap)
        }

        binding.fabAddTransaction.setOnClickListener {
            findNavController().navigate(R.id.action_dashboard_to_addTransaction)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
