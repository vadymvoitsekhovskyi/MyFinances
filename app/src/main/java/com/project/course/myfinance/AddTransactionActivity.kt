package com.project.course.myfinance

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.course.myfinance.models.Transaction
import java.util.UUID
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

class AddTransactionActivity : BaseNetworkActivity() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var editingTransactionId: String? = null
    private var originalDate: Long = 0L
    private var existingColorIndex: Int = -1

    private val categories = arrayOf(
        "Інше", "Кава", "Кав'ярня", "Продукти", "Зарплата", "Надходження", "Витрати", "Дім",
        "Подарунки", "Аптека", "Техніка", "Краса та здоров'я", "Транспорт",
        "Борг", "Повернення", "Одяг", "Ресторан", "Розваги", "ТБ/Кіно"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_transaction)

        val tvTitle = findViewById<TextView>(R.id.tvTitle)
        val btnBack = findViewById<ImageView>(R.id.btnBack)
        val radioGroupType = findViewById<RadioGroup>(R.id.radioGroupType)
        val rbExpense = findViewById<RadioButton>(R.id.rbExpense)
        val rbIncome = findViewById<RadioButton>(R.id.rbIncome)
        val etAmount = findViewById<EditText>(R.id.etAmount)
        val etCategory = findViewById<AutoCompleteTextView>(R.id.etCategory)
        val tilCustomCategory = findViewById<TextInputLayout>(R.id.tilCustomCategory)
        val etCustomCategory = findViewById<EditText>(R.id.etCustomCategory)
        val etComment = findViewById<EditText>(R.id.etComment)
        val btnSave = findViewById<Button>(R.id.btnSaveTransaction)
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)

        btnBack.setOnClickListener { finish() }

        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        etCategory.setAdapter(adapter)

        etCategory.setOnItemClickListener { _, _, position, _ ->
            val selectedItem = adapter.getItem(position).toString()
            if (selectedItem == "Інше") {
                tilCustomCategory.visibility = View.VISIBLE
            } else {
                tilCustomCategory.visibility = View.GONE
                etCustomCategory.setText("")
            }
        }

        val chipGroupQuickCategories =
            findViewById<com.google.android.material.chip.ChipGroup>(R.id.chipGroupQuickCategories)

        val defaultQuickCategories = listOf(
            "Кава",
            "Кав'ярня",
            "Продукти",
            "Зарплата",
            "Надходження",
            "Витрати",
            "Дім",
            "Подарунки",
            "Аптека",
            "Техніка",
            "Краса та здоров'я",
            "Транспорт",
            "Борг",
            "Повернення",
            "Одяг",
            "Ресторан",
            "Розваги",
            "ТБ/Кіно",
            "Інше"
        )

        renderQuickCategoryChips(
            chipGroupQuickCategories,
            defaultQuickCategories,
            etCategory,
            tilCustomCategory,
            etCustomCategory
        )
        loadPopularCategories(
            chipGroupQuickCategories,
            defaultQuickCategories,
            etCategory,
            tilCustomCategory,
            etCustomCategory
        )

        editingTransactionId = intent.getStringExtra("EXTRA_ID")
        if (editingTransactionId != null) {
            tvTitle.text = "Редагування"
            btnSave.text = "Зберегти зміни"

            val type = intent.getStringExtra("EXTRA_TYPE") ?: "expense"
            val amount = intent.getDoubleExtra("EXTRA_AMOUNT", 0.0)
            val category = intent.getStringExtra("EXTRA_CATEGORY") ?: ""
            val comment = intent.getStringExtra("EXTRA_COMMENT") ?: ""
            originalDate = intent.getLongExtra("EXTRA_DATE", System.currentTimeMillis())
            existingColorIndex = intent.getIntExtra("EXTRA_COLOR_INDEX", -1)

            if (type == "income") rbIncome.isChecked = true else rbExpense.isChecked = true
            etAmount.setText(amount.toString())
            etComment.setText(comment)

            if (!categories.contains(category) && category.isNotEmpty()) {
                etCategory.setText("Інше", false)
                tilCustomCategory.visibility = View.VISIBLE
                etCustomCategory.setText(category)
            } else {
                etCategory.setText(category, false)
            }
        }

        btnSave.setOnClickListener {
            val amountText = etAmount.text.toString().trim()
            var category = etCategory.text.toString().trim()
            val comment = etComment.text.toString().trim()
            val type = if (rbExpense.isChecked) "expense" else "income"

            if (category == "Інше") {
                category = etCustomCategory.text.toString().trim()
                if (category.isBlank()) {
                    Toast.makeText(this, "Введіть власну назву категорії", Toast.LENGTH_SHORT)
                        .show()
                    return@setOnClickListener
                }
            }

            if (amountText.isBlank() || category.isBlank()) {
                Toast.makeText(this, "Введіть суму та оберіть категорію", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = amountText.replace(",", ".").toDoubleOrNull()
            if (amount == null || amount <= 0) {
                Toast.makeText(this, "Введіть коректну суму", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            AlertDialog.Builder(this)
                .setTitle("Збереження")
                .setMessage(if (editingTransactionId != null) "Зберегти внесені зміни?" else "Додати нову транзакцію?")
                .setPositiveButton("Так") { _, _ ->
                    saveTransactionToFirebase(type, amount, category, comment, progressBar, btnSave)
                }
                .setNegativeButton("Ні", null)
                .show()
        }
    }

    private fun saveTransactionToFirebase(
        type: String, amount: Double, category: String, comment: String,
        progressBar: ProgressBar, btnSave: Button
    ) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Toast.makeText(this, "Користувач не авторизований", Toast.LENGTH_SHORT).show()
            return
        }

        progressBar.visibility = View.VISIBLE
        btnSave.isEnabled = false

        val transactionId = editingTransactionId ?: UUID.randomUUID().toString()
        val transactionDate =
            if (editingTransactionId != null) originalDate else System.currentTimeMillis()

        val colorIndex = if (editingTransactionId != null && existingColorIndex in 0..6) {
            existingColorIndex
        } else {
            (0 until 7).random()
        }

        val transaction = Transaction(
            id = transactionId,
            type = type,
            category = category,
            amount = amount,
            date = transactionDate,
            comment = comment,
            iconColorIndex = colorIndex
        )

        db.collection("users").document(currentUser.uid)
            .collection("transactions").document(transactionId)
            .set(transaction)
            .addOnSuccessListener {
                progressBar.visibility = View.GONE
                val msg =
                    if (editingTransactionId != null) "Зміни успішно збережено" else "Транзакцію успішно додано"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                LocalBackupManager.syncFilesAsync(applicationContext)
                finish()
            }
            .addOnFailureListener { e ->
                progressBar.visibility = View.GONE
                btnSave.isEnabled = true
                Toast.makeText(this, "Помилка: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun renderQuickCategoryChips(
        chipGroup: ChipGroup,
        items: List<String>,
        etCategory: AutoCompleteTextView,
        tilCustomCategory: TextInputLayout,
        etCustomCategory: EditText
    ) {
        chipGroup.removeAllViews()
        items.forEach { catName ->
            val chip = Chip(this).apply {
                text = catName
                isCheckable = false
                setChipBackgroundColorResource(R.color.chip_background)
                setChipStrokeColorResource(R.color.chip_stroke)
                chipStrokeWidth = resources.displayMetrics.density * 1f
                setTextColor(
                    androidx.core.content.ContextCompat.getColor(
                        this@AddTransactionActivity,
                        R.color.text_primary
                    )
                )
                setOnClickListener {
                    etCategory.setText(catName, false)
                    if (catName == "Інше") {
                        tilCustomCategory.visibility = View.VISIBLE
                    } else {
                        tilCustomCategory.visibility = View.GONE
                        etCustomCategory.setText("")
                    }
                }
            }
            chipGroup.addView(chip)
        }
    }

    private fun loadPopularCategories(
        chipGroup: ChipGroup,
        fallbackCategories: List<String>,
        etCategory: AutoCompleteTextView,
        tilCustomCategory: TextInputLayout,
        etCustomCategory: EditText
    ) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).collection("transactions")
            .get()
            .addOnSuccessListener { snapshot ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener

                val topUsed = snapshot.toObjects(Transaction::class.java)
                    .map { it.category.trim() }
                    .filter { it.isNotBlank() && !it.equals("Інше", ignoreCase = true) }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key }
                    .take(7)

                if (topUsed.isEmpty()) return@addOnSuccessListener

                val merged = (topUsed + fallbackCategories.filter { it != "Інше" })
                    .distinct()
                    .take(7) + "Інше"

                renderQuickCategoryChips(
                    chipGroup,
                    merged,
                    etCategory,
                    tilCustomCategory,
                    etCustomCategory
                )
            }
    }
}