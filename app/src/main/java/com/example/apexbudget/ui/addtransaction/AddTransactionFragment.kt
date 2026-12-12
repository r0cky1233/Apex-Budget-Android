package com.example.apexbudget.ui.addtransaction

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.example.apexbudget.data.Transaction
import com.example.apexbudget.databinding.FragmentAddTransactionBinding
import com.example.apexbudget.viewmodel.BudgetViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AddTransactionFragment : Fragment() {

    private var _binding: FragmentAddTransactionBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BudgetViewModel by activityViewModels()
    private var currentPhotoPath: String? = null

    // Camera permission
    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else Toast.makeText(requireContext(), "Camera permission denied", Toast.LENGTH_SHORT).show()
    }

    // Gallery permission
    private val requestGalleryPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchGallery()
        else Toast.makeText(requireContext(), "Storage permission denied", Toast.LENGTH_SHORT).show()
    }

    // Camera result
    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && currentPhotoPath != null) {
            showReceiptPreview(Uri.fromFile(File(currentPhotoPath!!)))
            binding.btnCaptureReceipt.text = "Change Receipt Photo"
        }
    }

    // Gallery result
    private val pickFromGallery = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            // Copy to app private storage so URI stays valid
            val copied = copyUriToAppStorage(uri)
            if (copied != null) {
                currentPhotoPath = copied
                showReceiptPreview(Uri.fromFile(File(copied)))
                binding.btnCaptureReceipt.text = "Change Receipt Photo"
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Category adapter
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            BudgetViewModel.CATEGORIES
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerCategory.adapter = adapter

        binding.btnCaptureReceipt.setOnClickListener { showReceiptSourceDialog() }
        binding.btnSaveTransaction.setOnClickListener { saveTransaction() }
        binding.btnCancel.setOnClickListener { findNavController().navigateUp() }
    }

    private fun showReceiptSourceDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Attach Receipt")
            .setItems(arrayOf("Take a Photo", "Choose from Gallery")) { _, which ->
                if (which == 0) checkCameraPermission()
                else checkGalleryPermission()
            }
            .show()
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) launchCamera()
        else requestCameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun checkGalleryPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_MEDIA_IMAGES)
                == PackageManager.PERMISSION_GRANTED
            ) launchGallery()
            else requestGalleryPermission.launch(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED
            ) launchGallery()
            else requestGalleryPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun launchCamera() {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = requireContext().getExternalFilesDir("receipts")
        val photoFile = File(storageDir, "RECEIPT_$timeStamp.jpg")
        currentPhotoPath = photoFile.absolutePath

        val uri = FileProvider.getUriForFile(
            requireContext(), "${requireContext().packageName}.fileprovider", photoFile
        )
        takePicture.launch(uri)
    }

    private fun launchGallery() {
        pickFromGallery.launch("image/*")
    }

    private fun copyUriToAppStorage(uri: Uri): String? {
        return try {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val storageDir = requireContext().getExternalFilesDir("receipts")
            val destFile = File(storageDir, "RECEIPT_$timeStamp.jpg")
            requireContext().contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
            destFile.absolutePath
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Could not load image", Toast.LENGTH_SHORT).show()
            null
        }
    }

    private fun showReceiptPreview(uri: Uri) {
        binding.ivReceiptPreview.setImageURI(uri)
        binding.ivReceiptPreview.visibility = View.VISIBLE
        binding.cardReceiptPreview.visibility = View.VISIBLE
    }

    private fun saveTransaction() {
        val amountText = binding.etAmount.text.toString().trim()
        if (amountText.isEmpty()) { binding.tilAmount.error = "Amount is required"; return }
        val amount = amountText.toDoubleOrNull()
        if (amount == null || amount <= 0) { binding.tilAmount.error = "Enter a valid amount"; return }
        binding.tilAmount.error = null

        val transaction = Transaction(
            amount = amount,
            category = binding.spinnerCategory.selectedItem.toString(),
            date = System.currentTimeMillis(),
            note = binding.etNote.text.toString().trim(),
            receiptImagePath = currentPhotoPath
        )

        viewModel.insertTransaction(transaction)
        binding.btnSaveTransaction.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
        Toast.makeText(requireContext(), "Expense saved!", Toast.LENGTH_SHORT).show()
        findNavController().navigateUp()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
