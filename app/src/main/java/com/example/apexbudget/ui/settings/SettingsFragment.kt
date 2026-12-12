package com.example.apexbudget.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.apexbudget.LoginActivity
import com.example.apexbudget.databinding.FragmentSettingsBinding
import com.example.apexbudget.databinding.ItemCategoryGoalBinding
import com.example.apexbudget.ui.dashboard.CategoryProgressAdapter
import com.example.apexbudget.viewmodel.BudgetViewModel
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BudgetViewModel by activityViewModels()

    // Holds min/max EditText references keyed by category name
    private data class GoalViews(val minEt: TextInputEditText, val maxEt: TextInputEditText)
    private val goalViews = mutableMapOf<String, GoalViews>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Income
        binding.etMonthlyIncome.setText(viewModel.getMonthlyIncome().toInt().toString())

        // Inflate a category goal row for each category
        BudgetViewModel.CATEGORIES.forEach { category ->
            val item = ItemCategoryGoalBinding.inflate(layoutInflater, binding.containerCategoryGoals, false)
            val emoji = CategoryProgressAdapter.getCategoryEmoji(category)
            item.tvCategoryLabel.text = "$emoji  $category"
            item.etMinGoal.setText(viewModel.getMinGoal(category).toInt().toString())
            item.etMaxGoal.setText(viewModel.getMaxGoal(category).toInt().toString())
            binding.containerCategoryGoals.addView(item.root)
            goalViews[category] = GoalViews(item.etMinGoal, item.etMaxGoal)
        }

        // Theme toggle
        when (viewModel.getThemeMode()) {
            AppCompatDelegate.MODE_NIGHT_NO            -> binding.chipLight.isChecked = true
            AppCompatDelegate.MODE_NIGHT_YES           -> binding.chipDark.isChecked = true
            else                                       -> binding.chipSystem.isChecked = true
        }

        binding.chipGroupTheme.setOnCheckedStateChangeListener { group, _ ->
            val mode = when (group.checkedChipId) {
                binding.chipLight.id  -> AppCompatDelegate.MODE_NIGHT_NO
                binding.chipDark.id   -> AppCompatDelegate.MODE_NIGHT_YES
                else                  -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            viewModel.setThemeMode(mode)
        }

        binding.btnSaveSettings.setOnClickListener { saveSettings() }

        binding.btnLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out") { _, _ ->
                    FirebaseAuth.getInstance().signOut()
                    startActivity(Intent(requireContext(), LoginActivity::class.java))
                    requireActivity().finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun saveSettings() {
        val incomeText = binding.etMonthlyIncome.text.toString()
        val income = incomeText.toDoubleOrNull()
        if (income == null || income <= 0) {
            binding.tilMonthlyIncome.error = "Enter a valid income"
            return
        }
        binding.tilMonthlyIncome.error = null
        viewModel.setMonthlyIncome(income)

        goalViews.forEach { (category, views) ->
            val min = views.minEt.text.toString().toDoubleOrNull() ?: 0.0
            val max = views.maxEt.text.toString().toDoubleOrNull() ?: 0.0
            if (max > 0 && min > max) {
                Toast.makeText(requireContext(),
                    "Min goal for $category can't exceed Max goal", Toast.LENGTH_SHORT).show()
                return
            }
            viewModel.setMinGoal(category, min)
            viewModel.setMaxGoal(category, max)
        }

        Toast.makeText(requireContext(), "Settings saved!", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
