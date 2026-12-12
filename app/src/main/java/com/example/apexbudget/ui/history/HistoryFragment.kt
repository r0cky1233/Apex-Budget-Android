package com.example.apexbudget.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.apexbudget.R
import com.example.apexbudget.databinding.FragmentHistoryBinding
import com.example.apexbudget.viewmodel.BudgetViewModel
import com.example.apexbudget.viewmodel.Period

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BudgetViewModel by activityViewModels()
    private lateinit var adapter: TransactionAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = TransactionAdapter(
            onDelete = { viewModel.deleteTransaction(it) },
            onViewReceipt = { imagePath ->
                val bundle = android.os.Bundle().apply { putString("imagePath", imagePath) }
                findNavController().navigate(R.id.action_history_to_receiptViewer, bundle)
            }
        )

        binding.recyclerViewTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewTransactions.adapter = adapter

        binding.chipGroupPeriod.setOnCheckedStateChangeListener { group, _ ->
            viewModel.selectedPeriod.value = when (group.checkedChipId) {
                R.id.chip_today    -> Period.TODAY
                R.id.chip_7days    -> Period.DAYS_7
                R.id.chip_14days   -> Period.DAYS_14
                R.id.chip_30days   -> Period.DAYS_30
                R.id.chip_3months  -> Period.MONTHS_3
                R.id.chip_6months  -> Period.MONTHS_6
                R.id.chip_year     -> Period.THIS_YEAR
                else               -> Period.ALL
            }
        }

        binding.chip30days.isChecked = true

        viewModel.filteredTransactions.observe(viewLifecycleOwner) { transactions ->
            adapter.submitList(transactions)
            val empty = transactions.isEmpty()
            binding.layoutEmptyState.visibility = if (empty) View.VISIBLE else View.GONE
            binding.recyclerViewTransactions.visibility = if (empty) View.GONE else View.VISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
