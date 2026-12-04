package com.project.course.myfinance

import android.content.ClipData
import androidx.core.content.FileProvider
import java.io.File
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Base64
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.project.course.myfinance.models.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import android.os.Build
import android.provider.OpenableColumns

class ProfileActivity : BaseNetworkActivity() {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private lateinit var tvBigProfileLetter: TextView
    private lateinit var ivBigProfile: ImageView
    private lateinit var tvEmailDisplay: TextView
    private lateinit var tvNameDisplay: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var layoutAccount: LinearLayout
    private lateinit var layoutData: LinearLayout
    private lateinit var layoutSystem: LinearLayout
    private var currentExportFormat: String = "csv"
    private val gson = Gson()
    private lateinit var googleSignInClient: GoogleSignInClient
    private var onGoogleReAuthSuccess: (() -> Unit)? = null
    private lateinit var cvBigProfile: CardView
    private var defaultAvatarBgColor: android.content.res.ColorStateList? = null
    private var defaultLetterTextColor: android.content.res.ColorStateList? = null
    private var currentAvatarBgColor: String? = null

    private var tempCameraUri: Uri? = null

    private val avatarEditorLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { saveAvatarToFirestoreAsBase64(it) }
            }
        }

    private val pickGalleryAvatarLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let { openAvatarEditor(it) }
        }

    private val takeCameraAvatarLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            if (success) {
                tempCameraUri?.let { openAvatarEditor(it) }
            }
        }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
            uri?.let { performExport(it) }
        }

    private val openDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let { performImport(it) }
        }

    private val externalAppImportLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri -> performImport(uri) }
            }
        }

    private val googleReAuthLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            setLoading(false)
            if (result.resultCode == Activity.RESULT_OK) {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                try {
                    val account = task.getResult(ApiException::class.java)
                    val idToken = account?.idToken
                    if (idToken != null) {
                        setLoading(true)
                        val credential = GoogleAuthProvider.getCredential(idToken, null)
                        auth.currentUser?.reauthenticate(credential)
                            ?.addOnCompleteListener { reAuthTask ->
                                if (reAuthTask.isSuccessful) {
                                    onGoogleReAuthSuccess?.invoke()
                                } else {
                                    setLoading(false)
                                    Toast.makeText(
                                        this,
                                        "Помилка перевірки акаунта",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                    }
                } catch (e: ApiException) {
                    Toast.makeText(this, "Вхід скасовано або помилка", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        val btnSetPin = findViewById<Button>(R.id.btnSetPin)
        val btnRemovePin = findViewById<Button>(R.id.btnRemovePin)

        fun updatePinButtons() {
            val prefs = getSharedPreferences("pin_prefs", android.content.Context.MODE_PRIVATE)
            if (prefs.getString("app_pin", null) != null) {
                btnSetPin.text = "Змінити PIN-код"
                btnRemovePin.visibility = View.VISIBLE
            } else {
                btnSetPin.text = "Встановити PIN-код"
                btnRemovePin.visibility = View.GONE
            }
        }

        updatePinButtons()

        val btnTheme = findViewById<Button>(R.id.btnTheme)
        val themeOptions = arrayOf("За умовчанням", "Світла", "Темна")
        val currentThemeMode = ThemeManager.getSavedThemeMode(this)
        btnTheme.text = "Тема: ${themeOptions.getOrElse(currentThemeMode) { "За умовчанням" }}"

        btnTheme.setOnClickListener {
            showThemeSelectionDialog()
        }

        findViewById<Button>(R.id.btnAppUpdate).setOnClickListener {
            AppUpdateManager.openUpdateSettingsDialog(this)
        }

        btnSetPin.setOnClickListener {
            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(64, 40, 64, 10)
            }

            val til1 = com.google.android.material.textfield.TextInputLayout(this).apply {
                hint = "Новий PIN (4 цифри)"
                endIconMode =
                    com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 16) }
            }
            val input1 = com.google.android.material.textfield.TextInputEditText(this).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                transformationMethod =
                    android.text.method.PasswordTransformationMethod.getInstance()
                filters = arrayOf(android.text.InputFilter.LengthFilter(4))
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            }
            til1.addView(input1)

            val til2 = com.google.android.material.textfield.TextInputLayout(this).apply {
                hint = "Повторіть PIN"
                endIconMode =
                    com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val input2 = com.google.android.material.textfield.TextInputEditText(this).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                transformationMethod =
                    android.text.method.PasswordTransformationMethod.getInstance()
                filters = arrayOf(android.text.InputFilter.LengthFilter(4))
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            }
            til2.addView(input2)

            layout.addView(til1)
            layout.addView(til2)

            val dialog = AlertDialog.Builder(this)
                .setTitle("PIN-код")
                .setView(layout)
                .setPositiveButton("Зберегти", null)
                .setNegativeButton("Скасувати", null)
                .create()

            dialog.setOnShowListener {
                val btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                btnSave.setOnClickListener {
                    val pin1 = input1.text.toString()
                    val pin2 = input2.text.toString()

                    if (pin1.isEmpty() || pin2.isEmpty()) {
                        Toast.makeText(this, "Поля не можуть бути порожніми", Toast.LENGTH_SHORT)
                            .show()
                    } else if (pin1.length < 4) {
                        Toast.makeText(
                            this,
                            "PIN-код має містити 4 цифри",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (pin1 != pin2) {
                        Toast.makeText(this, "PIN-коди не співпадають", Toast.LENGTH_SHORT).show()
                        input2.text?.clear()
                    } else {
                        val prefs =
                            getSharedPreferences("pin_prefs", android.content.Context.MODE_PRIVATE)
                        val isChanging = prefs.getString("app_pin", null) != null
                        prefs.edit().putString("app_pin", pin1).apply()
                        val message =
                            if (isChanging) "PIN-код успішно змінено" else "PIN-код успішно встановлено"
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                        updatePinButtons()
                        dialog.dismiss()
                    }
                }
            }
            dialog.show()
        }

        btnRemovePin.setOnClickListener {
            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(64, 40, 64, 10)
            }

            val til = com.google.android.material.textfield.TextInputLayout(this).apply {
                hint = "Поточний PIN"
                endIconMode =
                    com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val input = com.google.android.material.textfield.TextInputEditText(this).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER

                transformationMethod =
                    android.text.method.PasswordTransformationMethod.getInstance()
                filters = arrayOf(android.text.InputFilter.LengthFilter(4))
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            }
            til.addView(input)
            layout.addView(til)

            val dialog = AlertDialog.Builder(this)
                .setTitle("Видалення PIN-коду")
                .setView(layout)
                .setPositiveButton("Видалити", null)
                .setNegativeButton("Скасувати", null)
                .create()

            dialog.setOnShowListener {
                val btnDelete = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                btnDelete.setOnClickListener {
                    val enteredPin = input.text.toString()
                    val prefs =
                        getSharedPreferences("pin_prefs", android.content.Context.MODE_PRIVATE)

                    if (enteredPin.isEmpty()) {
                        Toast.makeText(this, "Заповніть поле", Toast.LENGTH_SHORT).show()
                    } else if (enteredPin == prefs.getString("app_pin", "")) {
                        prefs.edit().remove("app_pin").apply()
                        Toast.makeText(this, "PIN-код видалено", Toast.LENGTH_SHORT).show()
                        updatePinButtons()
                        dialog.dismiss()
                    } else {
                        Toast.makeText(this, "Невірний PIN-код", Toast.LENGTH_SHORT).show()
                        input.text?.clear()
                    }
                }
            }
            dialog.show()
        }

        val btnBack = findViewById<ImageView>(R.id.btnBack)
        tvBigProfileLetter = findViewById(R.id.tvBigProfileLetter)
        ivBigProfile = findViewById(R.id.ivBigProfile)
        tvEmailDisplay = findViewById(R.id.tvEmailDisplay)
        tvNameDisplay = findViewById(R.id.tvNameDisplay)
        progressBar = findViewById(R.id.progressBar)

        cvBigProfile = findViewById(R.id.cvBigProfile)
        defaultAvatarBgColor = cvBigProfile.cardBackgroundColor
        defaultLetterTextColor = tvBigProfileLetter.textColors
        val btnChangeName = findViewById<Button>(R.id.btnChangeName)
        val btnChangeEmail = findViewById<Button>(R.id.btnChangeEmail)
        val btnChangePassword = findViewById<Button>(R.id.btnChangePassword)

        val cardCsvFile = findViewById<LinearLayout>(R.id.cardCsvFile)
        val cardJsonFile = findViewById<LinearLayout>(R.id.cardJsonFile)
        val tvCsvFileName = findViewById<TextView>(R.id.tvCsvFileName)
        val tvJsonFileName = findViewById<TextView>(R.id.tvJsonFileName)

        fun refreshFileNamesUI() {
            tvCsvFileName.text = LocalBackupManager.getFullFileName(this, "csv")
            tvJsonFileName.text = LocalBackupManager.getFullFileName(this, "json")
        }
        refreshFileNamesUI()
        LocalBackupManager.syncFilesAsync(this)

        cardCsvFile.setOnLongClickListener {
            showRenameFileDialog("csv") { refreshFileNamesUI() }
            true
        }
        cardJsonFile.setOnLongClickListener {
            showRenameFileDialog("json") { refreshFileNamesUI() }
            true
        }

        findViewById<android.widget.ImageButton>(R.id.btnShareCsv).setOnClickListener {
            sharePreparedFile(
                "csv"
            )
        }
        findViewById<android.widget.ImageButton>(R.id.btnExportCsv).setOnClickListener {
            currentExportFormat = "csv"
            exportLauncher.launch(LocalBackupManager.getFullFileName(this, "csv"))
        }
        findViewById<android.widget.ImageButton>(R.id.btnImportCsv).setOnClickListener {
            showImportDialog(
                "CSV"
            )
        }

        findViewById<android.widget.ImageButton>(R.id.btnShareJson).setOnClickListener {
            sharePreparedFile(
                "json"
            )
        }
        findViewById<android.widget.ImageButton>(R.id.btnExportJson).setOnClickListener {
            currentExportFormat = "json"
            exportLauncher.launch(LocalBackupManager.getFullFileName(this, "json"))
        }
        findViewById<android.widget.ImageButton>(R.id.btnImportJson).setOnClickListener {
            showImportDialog(
                "JSON"
            )
        }

        val btnLogout = findViewById<Button>(R.id.btnLogout)
        val btnDeleteAccount = findViewById<Button>(R.id.btnDeleteAccount)

        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)
        layoutAccount = findViewById(R.id.layoutAccount)
        layoutData = findViewById(R.id.layoutData)
        layoutSystem = findViewById(R.id.layoutSystem)

        val user = auth.currentUser
        val hasPassword =
            user?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true
        btnChangePassword.text = if (hasPassword) "Змінити пароль" else "Створити пароль"

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                layoutAccount.visibility = if (tab?.position == 0) View.VISIBLE else View.GONE
                layoutData.visibility = if (tab?.position == 1) View.VISIBLE else View.GONE
                layoutSystem.visibility = if (tab?.position == 2) View.VISIBLE else View.GONE
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        handleIncomingFileIntent(intent, tabLayout)
        btnBack.setOnClickListener { finish() }

        findViewById<ImageView>(R.id.btnAbout).setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        updateUI()
        loadAvatarFromFirestore()

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var isLongPress = false
        val longClickRunnable = Runnable {
            isLongPress = true
            if (ivBigProfile.visibility == View.VISIBLE) {
                showZoomedAvatar()
            }
        }

        cvBigProfile.setOnTouchListener { _, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    isLongPress = false
                    handler.postDelayed(longClickRunnable, 500)
                    true
                }

                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longClickRunnable)
                    if (!isLongPress && event.action == android.view.MotionEvent.ACTION_UP) {
                        showAvatarOptionsDialog()
                    }
                    true
                }

                else -> false
            }
        }

        btnChangeName.setOnClickListener { showChangeNameDialog() }
        btnChangeEmail.setOnClickListener { showChangeEmailDialog() }
        btnChangePassword.setOnClickListener { showChangePasswordDialog() }

        btnLogout.setOnClickListener { showLogoutDialog() }
        btnDeleteAccount.setOnClickListener { showDeleteAccountDialog() }
    }

    override fun onResume() {
        super.onResume()
        AppUpdateManager.resumePendingInstallIfPermitted(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)
        handleIncomingFileIntent(intent, tabLayout)
    }

    private fun handleIncomingFileIntent(incomingIntent: Intent?, tabLayout: TabLayout) {
        val action = incomingIntent?.action ?: return
        if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND) return

        if (auth.currentUser == null) {
            goToLogin()
            return
        }

        val uri: Uri? = when (action) {
            Intent.ACTION_VIEW -> incomingIntent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    incomingIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    incomingIntent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }

            else -> null
        }

        if (uri != null) {
            tabLayout.getTabAt(1)?.select()
            val fileName = getFileNameFromUri(uri)
            AlertDialog.Builder(this)
                .setTitle("Імпорт отриманого файлу")
                .setMessage("Імпортувати транзакції з файлу «$fileName»?")
                .setPositiveButton("Імпортувати") { _, _ -> performImport(uri) }
                .setNegativeButton("Скасувати", null)
                .show()
        }
    }

    private fun getFileNameFromUri(uri: Uri): String {
        var name: String? = null
        if (uri.scheme == "content") {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = cursor.getString(idx)
                    }
                }
        }
        return name ?: uri.lastPathSegment ?: "файл"
    }

    private fun showThemeSelectionDialog() {
        val options = arrayOf("За умовчанням", "Світла", "Темна")
        val currentMode = ThemeManager.getSavedThemeMode(this)

        AlertDialog.Builder(this)
            .setTitle("Тема застосунку")
            .setSingleChoiceItems(options, currentMode) { dialog, which ->
                dialog.dismiss()
                if (which != currentMode) {
                    Toast.makeText(this, "Тему змінено: ${options[which]}", Toast.LENGTH_SHORT)
                        .show()
                    ThemeManager.saveAndApplyTheme(this, which)
                }
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun showZoomedAvatar() {
        val dialog = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)

        val layout = android.widget.RelativeLayout(this).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#CC000000"))
            setOnClickListener { dialog.dismiss() }
        }

        val metrics = resources.displayMetrics
        val marginPx = (32 * metrics.density).toInt()
        val size = metrics.widthPixels - (2 * marginPx)

        val cardView = androidx.cardview.widget.CardView(this).apply {
            layoutParams = android.widget.RelativeLayout.LayoutParams(size, size).apply {
                addRule(android.widget.RelativeLayout.CENTER_IN_PARENT)
            }
            radius = size / 2f
            setCardBackgroundColor(android.graphics.Color.parseColor("#1B5E20"))
            cardElevation = 0f
        }

        val imageView = android.widget.ImageView(this).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            setImageDrawable(ivBigProfile.drawable)
        }

        cardView.addView(imageView)
        layout.addView(cardView)
        dialog.setContentView(layout)
        dialog.show()
    }

    private fun showRenameFileDialog(format: String, onRenamed: () -> Unit) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 40, 64, 10)
        }
        val input = EditText(this).apply {
            hint = "Назва файлу"
            setText(LocalBackupManager.getBaseFileName(this@ProfileActivity, format))
            setSelection(text.length)
        }
        layout.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Перейменувати ${format.uppercase()}")
            .setView(layout)
            .setPositiveButton("Зберегти") { _, _ ->
                if (LocalBackupManager.renameFile(this, format, input.text.toString())) {
                    onRenamed()
                    Toast.makeText(this, "Назву файлу оновлено", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Некоректна назва файлу", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun showImportDialog(formatLabel: String) {
        val sources = arrayOf(
            "Пристрій або Google Диск",
            "Обрати через іншу програму"
        )

        AlertDialog.Builder(this)
            .setTitle("Імпорт $formatLabel")
            .setItems(sources) { _, which ->
                when (which) {
                    0 -> openDocumentLauncher.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "text/plain",
                            "application/json",
                            "application/octet-stream",
                            "*/*"
                        )
                    )

                    1 -> {
                        val pickIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                            type = "*/*"
                            addCategory(Intent.CATEGORY_OPENABLE)
                        }
                        externalAppImportLauncher.launch(
                            Intent.createChooser(pickIntent, "Оберіть програму з файлом")
                        )
                    }
                }
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun sharePreparedFile(format: String) {
        setLoading(true)
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val file = LocalBackupManager.getBackupFile(this@ProfileActivity, format)
                if (!file.exists()) {
                    LocalBackupManager.syncFilesSuspend(this@ProfileActivity)
                }
                val uri = FileProvider.getUriForFile(
                    this@ProfileActivity,
                    "${packageName}.fileprovider",
                    file
                )
                val mimeType = if (format == "json") "application/json" else "text/csv"

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Транзакції MyFinances: ${file.name}")
                    clipData = ClipData.newRawUri(file.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                withContext(Dispatchers.Main) {
                    setLoading(false)
                    startActivity(Intent.createChooser(shareIntent, "Надіслати файл через"))
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    setLoading(false)
                    Toast.makeText(this@ProfileActivity, "Помилка: ${e.message}", Toast.LENGTH_LONG)
                        .show()
                }
            }
        }
    }

    private fun performExport(uri: Uri) {
        val user = auth.currentUser ?: return
        setLoading(true)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val snapshot = db.collection("users").document(user.uid)
                    .collection("transactions").get().await()

                val transactions = snapshot.toObjects(Transaction::class.java)

                val content = if (currentExportFormat == "json") {
                    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    sdf.timeZone = TimeZone.getTimeZone("Europe/Kyiv")

                    val jsonList = transactions.map { t ->
                        mapOf(
                            "id" to t.id,
                            "type" to t.type,
                            "category" to t.category,
                            "amount" to t.amount,
                            "date" to sdf.format(Date(t.date)),
                            "comment" to t.comment
                        )
                    }
                    gson.toJson(jsonList)
                } else {
                    buildCsvString(transactions)
                }

                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    if (currentExportFormat == "csv") {
                        outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    }
                    outputStream.write(content.toByteArray(Charsets.UTF_8))
                }

                withContext(Dispatchers.Main) {
                    setLoading(false)
                    Toast.makeText(
                        this@ProfileActivity,
                        "Дані успішно експортовано",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    setLoading(false)
                    Toast.makeText(
                        this@ProfileActivity,
                        "Помилка експорту: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun performImport(uri: Uri) {
        setLoading(true)
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val content =
                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (content.isNullOrBlank()) throw Exception("Файл порожній або його неможливо прочитати")

                val cleanContent =
                    if (content.startsWith("\uFEFF")) content.substring(1) else content
                val isJson = cleanContent.trimStart().startsWith("[")

                val importedTransactions = if (isJson) {
                    val type = object : TypeToken<List<Map<String, Any>>>() {}.type
                    val jsonList: List<Map<String, Any>> = gson.fromJson(cleanContent, type)

                    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    sdf.timeZone = TimeZone.getTimeZone("Europe/Kyiv")

                    jsonList.map { map ->
                        val dateVal = map["date"]
                        val parsedDateLong = when (dateVal) {
                            is String -> try {
                                sdf.parse(dateVal)?.time ?: System.currentTimeMillis()
                            } catch (e: Exception) {
                                System.currentTimeMillis()
                            }

                            is Number -> dateVal.toLong()
                            else -> System.currentTimeMillis()
                        }

                        Transaction(
                            id = (map["id"] as? String)?.trim().orEmpty()
                                .ifBlank { UUID.randomUUID().toString() },
                            type = map["type"] as? String ?: "",
                            category = map["category"] as? String ?: "",
                            amount = (map["amount"] as? Number)?.toDouble()
                                ?: (map["amount"] as? String)?.replace(",", ".")?.toDoubleOrNull()
                                ?: 0.0,
                            date = parsedDateLong,
                            comment = map["comment"] as? String ?: ""
                        )
                    }
                } else {
                    parseCsvString(cleanContent)
                }

                if (importedTransactions.isEmpty()) {
                    throw Exception("Не знайдено коректних даних у файлі")
                }

                val user = auth.currentUser ?: return@launch
                val chunks = importedTransactions.chunked(500)

                for (chunk in chunks) {
                    val batch = db.batch()
                    for (t in chunk) {
                        val docRef = db.collection("users").document(user.uid)
                            .collection("transactions").document(t.id)
                        batch.set(docRef, t)
                    }
                    batch.commit().await()
                }

                LocalBackupManager.syncFilesSuspend(this@ProfileActivity)

                withContext(Dispatchers.Main) {
                    setLoading(false)
                    Toast.makeText(
                        this@ProfileActivity,
                        "Успішно імпортовано ${importedTransactions.size} транзакцій",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    setLoading(false)
                    Toast.makeText(
                        this@ProfileActivity,
                        "Помилка імпорту: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun buildCsvString(transactions: List<Transaction>): String {
        val builder = java.lang.StringBuilder()
        builder.append("id,type,category,amount,date,comment\n")

        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        sdf.timeZone = TimeZone.getTimeZone("Europe/Kyiv")

        transactions.forEach { t ->
            val safeCategory = t.category.replace("\"", "\"\"").let { "\"$it\"" }
            val safeComment = t.comment.replace("\"", "\"\"").let { "\"$it\"" }
            val formattedDate = sdf.format(Date(t.date))

            builder.append("${t.id},${t.type},$safeCategory,${t.amount},$formattedDate,$safeComment\n")
        }
        return builder.toString()
    }

    private fun parseCsvString(csv: String): List<Transaction> {
        val list = mutableListOf<Transaction>()
        val lines = csv.lines()
        if (lines.size <= 1) return list

        val csvRegex = ",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)".toRegex()
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        sdf.timeZone = TimeZone.getTimeZone("Europe/Kyiv")

        for (i in 1 until lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue

            val tokens = line.split(csvRegex).map { it.trim('\"').replace("\"\"", "\"") }
            if (tokens.size >= 5) {
                try {
                    val parsedDateLong = try {
                        sdf.parse(tokens[4])?.time ?: System.currentTimeMillis()
                    } catch (e: Exception) {
                        tokens[4].toLongOrNull() ?: System.currentTimeMillis()
                    }

                    list.add(
                        Transaction(
                            id = tokens[0].trim().ifBlank { UUID.randomUUID().toString() },
                            type = tokens[1],
                            category = tokens[2],
                            amount = tokens[3].toDoubleOrNull() ?: 0.0,
                            date = parsedDateLong,
                            comment = if (tokens.size > 5) tokens[5] else ""
                        )
                    )
                } catch (e: Exception) {
                }
            }
        }
        return list
    }

    private fun updateUI() {
        val user = auth.currentUser ?: return
        tvEmailDisplay.text = user.email

        val name = user.displayName
        if (!name.isNullOrBlank()) {
            tvNameDisplay.text = name
            tvBigProfileLetter.text = name.first().uppercase()
        } else {
            tvNameDisplay.text = "Ім'я не вказано"
            tvBigProfileLetter.text = user.email?.first()?.uppercase() ?: "U"
        }
    }

    private fun showAvatarOptionsDialog() {
        val hasPhoto = ivBigProfile.visibility == View.VISIBLE
        val options = if (hasPhoto) {
            arrayOf("Редагувати поточне", "Обрати нове фото", "Видалити")
        } else {
            arrayOf("Встановити фото", "Колір фону")
        }

        AlertDialog.Builder(this)
            .setTitle(if (hasPhoto) "Фото профілю" else "Аватар профілю")
            .setItems(options) { _, which ->
                if (hasPhoto) {
                    when (which) {
                        0 -> editCurrentAvatar()
                        1 -> showImageSourceDialog()
                        2 -> deleteAvatar()
                    }
                } else {
                    when (which) {
                        0 -> showImageSourceDialog()
                        1 -> showAvatarColorPickerDialog()
                    }
                }
            }
            .show()
    }

    private fun showAvatarColorPickerDialog() {
        val palette = listOf(
            "#FFF700",
            "#00FFAC",
            "#00CAFF",
            "#CF00FF",
            "#FF0600"
        )

        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(
                (20 * density).toInt(),
                (20 * density).toInt(),
                (20 * density).toInt(),
                (8 * density).toInt()
            )
        }

        val swatchesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Колір фону аватарки")
            .setView(container)
            .setNeutralButton("За умовчанням") { _, _ ->
                saveAvatarBackgroundColor(null)
            }
            .setNegativeButton("Скасувати", null)
            .create()

        val circleSize = (46 * density).toInt()
        val circleMargin = (6 * density).toInt()

        palette.forEach { hex ->
            val colorInt = android.graphics.Color.parseColor(hex)
            val isSelected = currentAvatarBgColor.equals(hex, ignoreCase = true)
            val isLightBg = androidx.core.graphics.ColorUtils.calculateLuminance(colorInt) > 0.45

            val swatch = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(circleSize, circleSize).apply {
                    setMargins(circleMargin, 0, circleMargin, 0)
                }
                gravity = android.view.Gravity.CENTER
                text = if (isSelected) "✓" else ""
                textSize = 18f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(if (isLightBg) android.graphics.Color.parseColor("#121212") else android.graphics.Color.WHITE)

                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(colorInt)
                    val strokeWidth = if (isSelected) (3 * density).toInt() else (1.5f * density).toInt()
                    val strokeColor = if (isSelected) {
                        androidx.core.content.ContextCompat.getColor(this@ProfileActivity, R.color.text_primary)
                    } else {
                        android.graphics.Color.parseColor("#33000000")
                    }
                    setStroke(strokeWidth, strokeColor)
                }

                setOnClickListener {
                    dialog.dismiss()
                    saveAvatarBackgroundColor(hex)
                }
            }
            swatchesRow.addView(swatch)
        }

        container.addView(swatchesRow)
        dialog.show()
    }

    private fun saveAvatarBackgroundColor(hexColor: String?) {
        val user = auth.currentUser ?: return
        setLoading(true)

        val updateValue: Any = hexColor ?: FieldValue.delete()
        val data = hashMapOf("avatarBgColor" to updateValue)

        db.collection("users").document(user.uid)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                setLoading(false)
                currentAvatarBgColor = hexColor
                applyAvatarBackgroundColor(hexColor)
                val msg = if (hexColor != null) "Колір фону оновлено" else "Колір фону скинуто"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                setLoading(false)
                Toast.makeText(this, "Помилка збереження: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun applyAvatarBackgroundColor(hexColor: String?) {
        if (hexColor.isNullOrBlank()) {
            defaultAvatarBgColor?.let { cvBigProfile.setCardBackgroundColor(it) }
            defaultLetterTextColor?.let { tvBigProfileLetter.setTextColor(it) }
            return
        }

        try {
            val colorInt = android.graphics.Color.parseColor(hexColor)
            cvBigProfile.setCardBackgroundColor(colorInt)
            val isLightBg = androidx.core.graphics.ColorUtils.calculateLuminance(colorInt) > 0.45
            tvBigProfileLetter.setTextColor(
                if (isLightBg) android.graphics.Color.parseColor("#121212") else android.graphics.Color.WHITE
            )
        } catch (_: Exception) {
            defaultAvatarBgColor?.let { cvBigProfile.setCardBackgroundColor(it) }
            defaultLetterTextColor?.let { tvBigProfileLetter.setTextColor(it) }
        }
    }

    private fun showImageSourceDialog() {
        val sources = arrayOf("Галерея", "Камера")
        AlertDialog.Builder(this)
            .setTitle("Оберіть джерело фото")
            .setItems(sources) { _, which ->
                when (which) {
                    0 -> pickGalleryAvatarLauncher.launch("image/*")
                    1 -> {
                        val tempFile = File(filesDir, "camera_avatar_temp.jpg")
                        val uri = FileProvider.getUriForFile(
                            this,
                            "${packageName}.fileprovider",
                            tempFile
                        )
                        tempCameraUri = uri
                        takeCameraAvatarLauncher.launch(uri)
                    }
                }
            }
            .show()
    }

    private fun editCurrentAvatar() {
        val drawable = ivBigProfile.drawable as? android.graphics.drawable.BitmapDrawable
        val bitmap = drawable?.bitmap
        if (bitmap == null) {
            showImageSourceDialog()
            return
        }

        val tempFile = File(filesDir, "current_avatar_edit.jpg")
        val isSaved = runCatching {
            tempFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
            }
        }.isSuccess

        if (isSaved) {
            val uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                tempFile
            )
            openAvatarEditor(uri)
        } else {
            showImageSourceDialog()
        }
    }

    private fun openAvatarEditor(sourceUri: Uri) {
        val intent = Intent(this, AvatarEditorActivity::class.java).apply {
            putExtra(AvatarEditorActivity.EXTRA_IMAGE_URI, sourceUri)
        }
        avatarEditorLauncher.launch(intent)
    }

    private fun saveAvatarToFirestoreAsBase64(imageUri: Uri) {
        setLoading(true)
        try {
            val inputStream = contentResolver.openInputStream(imageUri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            val size = 800
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, size, size, true)
            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            val byteArray = outputStream.toByteArray()
            val base64String = Base64.encodeToString(byteArray, Base64.DEFAULT)
            val user = auth.currentUser ?: return
            val data = hashMapOf("avatarBase64" to base64String)

            db.collection("users").document(user.uid)
                .set(data, SetOptions.merge())
                .addOnSuccessListener {
                    setLoading(false)
                    Toast.makeText(this, "Фото оновлено", Toast.LENGTH_SHORT).show()
                    loadAvatarFromFirestore()
                }
                .addOnFailureListener {
                    setLoading(false)
                    Toast.makeText(this, "Помилка збереження", Toast.LENGTH_SHORT).show()
                }

        } catch (e: Exception) {
            setLoading(false)
            Toast.makeText(this, "Помилка обробки фото", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadAvatarFromFirestore() {
        val user = auth.currentUser ?: return
        db.collection("users").document(user.uid).get()
            .addOnSuccessListener { document ->
                currentAvatarBgColor = document?.getString("avatarBgColor")
                val base64String = document?.getString("avatarBase64")

                if (!base64String.isNullOrEmpty()) {
                    try {
                        val decodedBytes = Base64.decode(base64String, Base64.DEFAULT)
                        val decodedBitmap =
                            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                        ivBigProfile.setImageBitmap(decodedBitmap)
                        ivBigProfile.visibility = View.VISIBLE
                        tvBigProfileLetter.visibility = View.GONE
                        applyAvatarBackgroundColor(null)
                    } catch (e: Exception) {
                        ivBigProfile.visibility = View.GONE
                        tvBigProfileLetter.visibility = View.VISIBLE
                        applyAvatarBackgroundColor(currentAvatarBgColor)
                    }
                } else {
                    ivBigProfile.visibility = View.GONE
                    tvBigProfileLetter.visibility = View.VISIBLE
                    applyAvatarBackgroundColor(currentAvatarBgColor)
                }
            }
    }

    private fun deleteAvatar() {
        val user = auth.currentUser ?: return
        setLoading(true)

        val updates = hashMapOf<String, Any>("avatarBase64" to FieldValue.delete())

        db.collection("users").document(user.uid)
            .update(updates)
            .addOnSuccessListener {
                setLoading(false)
                Toast.makeText(this, "Фото видалено", Toast.LENGTH_SHORT).show()
                ivBigProfile.visibility = View.GONE
                tvBigProfileLetter.visibility = View.VISIBLE
                applyAvatarBackgroundColor(currentAvatarBgColor) // <--- ДОДАТИ ЦЕЙ РЯДОК
            }
            .addOnFailureListener { e ->
                setLoading(false)
                Toast.makeText(this, "Помилка видалення фото: ${e.message}", Toast.LENGTH_LONG)
                    .show()
            }
    }

    private fun showChangeNameDialog() {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(50, 40, 50, 10)

        val input = EditText(this)
        input.hint = "Нове ім'я"
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        input.setText(auth.currentUser?.displayName)
        layout.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Змінити ім'я")
            .setView(layout)
            .setPositiveButton("Зберегти") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    setLoading(true)
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(newName)
                        .build()

                    auth.currentUser?.updateProfile(profileUpdates)
                        ?.addOnCompleteListener { task ->
                            setLoading(false)
                            if (task.isSuccessful) {
                                Toast.makeText(this, "Ім'я оновлено", Toast.LENGTH_SHORT).show()
                                updateUI()
                            } else {
                                Toast.makeText(
                                    this,
                                    "Помилка: ${task.exception?.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                } else {
                    Toast.makeText(this, "Ім'я не може бути порожнім", Toast.LENGTH_SHORT).show()
                }

            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun showChangeEmailDialog() {
        val user = auth.currentUser ?: return
        val hasPassword =
            user.providerData.any { it.providerId == com.google.firebase.auth.EmailAuthProvider.PROVIDER_ID }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 40, 64, 10)
        }

        val tilEmail = com.google.android.material.textfield.TextInputLayout(this).apply {
            hint = "Новий email"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
        }
        val emailInput = com.google.android.material.textfield.TextInputEditText(this).apply {
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        tilEmail.addView(emailInput)
        layout.addView(tilEmail)

        var passInput: com.google.android.material.textfield.TextInputEditText? = null
        if (hasPassword) {
            val tilPass = com.google.android.material.textfield.TextInputLayout(this).apply {
                hint = "Поточний пароль"
                endIconMode =
                    com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            passInput = com.google.android.material.textfield.TextInputEditText(this).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            tilPass.addView(passInput)
            layout.addView(tilPass)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Змінити email")
            .setView(layout)
            .setPositiveButton("Зберегти", null)
            .setNegativeButton("Скасувати", null)
            .create()

        dialog.setOnShowListener {
            val btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            btnSave.setOnClickListener {
                val newEmail = emailInput.text.toString().trim()
                if (newEmail.isEmpty()) {
                    Toast.makeText(this, "Введіть новий email", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (hasPassword) {
                    val password = passInput?.text.toString().trim()
                    if (password.isNotEmpty()) {
                        reAuthenticateAndExecute(password, { u ->
                            updateEmail(u, newEmail, dialog)
                        }, {})
                    } else {
                        Toast.makeText(this, "Введіть пароль", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    setLoading(true)
                    onGoogleReAuthSuccess = {
                        updateEmail(user, newEmail, dialog)
                    }
                    googleSignInClient.signOut().addOnCompleteListener {
                        googleReAuthLauncher.launch(googleSignInClient.signInIntent)
                    }
                }
            }
        }
        dialog.show()
    }

    private fun updateEmail(user: FirebaseUser, newEmail: String, dialog: AlertDialog) {
        user.verifyBeforeUpdateEmail(newEmail).addOnCompleteListener { task ->
            setLoading(false)
            if (task.isSuccessful) {
                Toast.makeText(
                    this,
                    "Лист для підтвердження відправлено на новий email. Перезайдіть після підтвердження.",
                    Toast.LENGTH_LONG
                ).show()
                dialog.dismiss()
                auth.signOut()
                goToLogin()
            } else {
                Toast.makeText(this, "Помилка: ${task.exception?.message}", Toast.LENGTH_LONG)
                    .show()
            }
        }
    }

    private fun showChangePasswordDialog() {
        val user = auth.currentUser ?: return
        val hasPassword =
            user.providerData.any { it.providerId == com.google.firebase.auth.EmailAuthProvider.PROVIDER_ID }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 40, 64, 10)
        }

        var oldPassInput: com.google.android.material.textfield.TextInputEditText? = null
        if (hasPassword) {
            val tilOldPass = com.google.android.material.textfield.TextInputLayout(this).apply {
                hint = "Поточний пароль"
                endIconMode =
                    com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 16) }
            }
            oldPassInput = com.google.android.material.textfield.TextInputEditText(this).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            tilOldPass.addView(oldPassInput)
            layout.addView(tilOldPass)
        }

        val tilNewPass = com.google.android.material.textfield.TextInputLayout(this).apply {
            hint = if (hasPassword) "Новий пароль" else "Створіть пароль"
            endIconMode =
                com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
        }
        val newPassInput = com.google.android.material.textfield.TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        tilNewPass.addView(newPassInput)
        layout.addView(tilNewPass)

        val tilConfirmPass = com.google.android.material.textfield.TextInputLayout(this).apply {
            hint = "Підтвердіть пароль"
            endIconMode =
                com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val confirmPassInput = com.google.android.material.textfield.TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        tilConfirmPass.addView(confirmPassInput)
        layout.addView(tilConfirmPass)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (hasPassword) "Змінити пароль" else "Створити пароль")
            .setView(layout)
            .setPositiveButton("Зберегти", null)
            .setNegativeButton("Скасувати", null)
            .create()

        dialog.setOnShowListener {
            val btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            btnSave.setOnClickListener {
                val oldPass = oldPassInput?.text?.toString()?.trim() ?: ""
                val newPass = newPassInput.text.toString().trim()
                val confirmPass = confirmPassInput.text.toString().trim()

                if ((hasPassword && oldPass.isEmpty()) || newPass.isEmpty() || confirmPass.isEmpty()) {
                    Toast.makeText(this, "Заповніть всі поля", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (newPass.length < 6) {
                    Toast.makeText(this, "Пароль має бути від 6 символів", Toast.LENGTH_SHORT)
                        .show()
                    return@setOnClickListener
                }
                if (newPass != confirmPass) {
                    Toast.makeText(this, "Паролі не співпадають", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (hasPassword) {
                    reAuthenticateAndExecute(oldPass, { u ->
                        u.updatePassword(newPass).addOnCompleteListener { task ->
                            setLoading(false)
                            if (task.isSuccessful) {
                                Toast.makeText(
                                    this,
                                    "Пароль оновлено! Увійдіть знову.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                dialog.dismiss()
                                auth.signOut()
                                goToLogin()
                            } else {
                                Toast.makeText(
                                    this,
                                    "Помилка: ${task.exception?.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }, {})
                } else {
                    setLoading(true)
                    onGoogleReAuthSuccess = {
                        user.updatePassword(newPass).addOnCompleteListener { task ->
                            setLoading(false)
                            if (task.isSuccessful) {
                                Toast.makeText(
                                    this,
                                    "Пароль створено! Тепер можна входити і за паролем.",
                                    Toast.LENGTH_LONG
                                ).show()
                                findViewById<Button>(R.id.btnChangePassword).text = "Змінити пароль"
                                dialog.dismiss()
                            } else {
                                Toast.makeText(
                                    this,
                                    "Помилка: ${task.exception?.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                    googleSignInClient.signOut().addOnCompleteListener {
                        googleReAuthLauncher.launch(googleSignInClient.signInIntent)
                    }
                }
            }
        }
        dialog.show()
    }

    private fun showLogoutDialog() {
        AlertDialog.Builder(this)
            .setTitle("Вихід")
            .setMessage("Ви впевнені, що хочете вийти з акаунта?")
            .setPositiveButton("Вийти") { _, _ ->
                auth.signOut()
                googleSignInClient.signOut()
                Toast.makeText(this, "Ви вийшли з акаунта", Toast.LENGTH_SHORT).show()
                goToLogin()
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun showDeleteAccountDialog() {
        val user = auth.currentUser ?: return
        val hasPassword =
            user.providerData.any { it.providerId == com.google.firebase.auth.EmailAuthProvider.PROVIDER_ID }

        if (hasPassword) {
            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(64, 40, 64, 10)
            }

            val tilPass = com.google.android.material.textfield.TextInputLayout(this).apply {
                hint = "Введіть пароль для підтвердження"
                endIconMode =
                    com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val input = com.google.android.material.textfield.TextInputEditText(this).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            tilPass.addView(input)
            layout.addView(tilPass)

            val dialog = AlertDialog.Builder(this)
                .setTitle("Видалити акаунт")
                .setMessage("Увага! Це назавжди видалить ваш акаунт та всі ваші транзакції.")
                .setView(layout)
                .setPositiveButton("Видалити", null)
                .setNegativeButton("Скасувати", null)
                .create()

            dialog.setOnShowListener {
                val btnDelete = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                btnDelete.setOnClickListener {
                    val password = input.text.toString().trim()
                    if (password.isNotEmpty()) {
                        reAuthenticateAndExecute(password, { _ ->
                            deleteUserDataAndAccount()
                            dialog.dismiss()
                        }, {})
                    } else {
                        Toast.makeText(this, "Пароль обов'язковий", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            dialog.show()
        } else {
            AlertDialog.Builder(this)
                .setTitle("Видалити акаунт")
                .setMessage("Увага! Це назавжди видалить ваш акаунт та всі ваші транзакції.\n\nДля підтвердження необхідно буде вибрати ваш Google акаунт.")
                .setPositiveButton("Підтвердити") { _, _ ->
                    setLoading(true)
                    onGoogleReAuthSuccess = {
                        deleteUserDataAndAccount()
                    }
                    googleSignInClient.signOut().addOnCompleteListener {
                        googleReAuthLauncher.launch(googleSignInClient.signInIntent)
                    }
                }
                .setNegativeButton("Скасувати", null)
                .show()
        }
    }

    private fun reAuthenticateAndExecute(
        password: String,
        onSuccess: (FirebaseUser) -> Unit,
        onFailure: () -> Unit
    ) {
        val user = auth.currentUser
        if (user != null && user.email != null) {
            setLoading(true)
            val credential = EmailAuthProvider.getCredential(user.email!!, password)
            user.reauthenticate(credential).addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onSuccess(user)
                } else {
                    setLoading(false)
                    Toast.makeText(this, "Помилка авторизації: невірний пароль", Toast.LENGTH_LONG)
                        .show()
                    onFailure()
                }
            }
        }
    }

    private fun deleteUserDataAndAccount() {
        val user = auth.currentUser ?: return
        val uid = user.uid
        setLoading(true)

        db.collection("users").document(uid).collection("transactions").get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()
                for (doc in snapshot.documents) {
                    batch.delete(doc.reference)
                }

                batch.delete(db.collection("users").document(uid))

                batch.commit().addOnCompleteListener {
                    user.delete().addOnCompleteListener { task ->
                        setLoading(false)
                        if (task.isSuccessful) {
                            Toast.makeText(this, "Акаунт успішно видалено", Toast.LENGTH_SHORT)
                                .show()
                            googleSignInClient.signOut()
                            goToLogin()
                        } else {
                            Toast.makeText(
                                this,
                                "Помилка видалення акаунта: ${task.exception?.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
            .addOnFailureListener { e ->
                setLoading(false)
                Toast.makeText(this, "Помилка доступу: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun setLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }
}