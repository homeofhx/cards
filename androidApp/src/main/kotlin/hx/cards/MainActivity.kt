package hx.cards

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import hx.cards.backup.AndroidBackupMediaStore
import hx.cards.backup.BACKUP_EXTENSION
import hx.cards.backup.BACKUP_MIME_TYPE
import hx.cards.backup.BackupManager
import hx.cards.data.RoomCardsRepository
import hx.cards.data.createCardsDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var pickedImagePath by mutableStateOf<String?>(null)
    private var pendingCameraPath: String? = null
    private var pendingBackupContents: String? = null
    private lateinit var backupManager: BackupManager

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val path = pendingCameraPath
        if (saved && path != null) {
            pickedImagePath = path
        } else if (path != null) {
            File(path).delete()
        }
        pendingCameraPath = null
    }

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { pickedImagePath = saveImageToInternalStorage(it) }
    }

    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launchCamera()
        }

    private val createBackupDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
    ) { uri ->
        val contents = pendingBackupContents
        pendingBackupContents = null
        if (uri != null && contents != null) {
            lifecycleScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                            writer.write(contents)
                        } ?: error("Unable to open the selected backup location.")
                    }
                }
                showResult(result, "Backup saved")
            }
        }
    }

    private val openBackupDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) restoreFrom(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val repository = RoomCardsRepository(createCardsDatabase(applicationContext))
        backupManager = BackupManager(repository, AndroidBackupMediaStore(applicationContext))

        setContent {
            App(
                repository = repository,
                pickedImagePath = pickedImagePath,
                onPickImage = ::chooseImage,
                onClearPickedImage = { pickedImagePath = null },
                onBackup = ::backupCards,
                onRestore = {
                    openBackupDocument.launch(
                        arrayOf(BACKUP_MIME_TYPE, "application/json", "application/octet-stream"),
                    )
                },
            )
        }
    }

    private fun chooseImage(isCamera: Boolean) {
        if (!isCamera) {
            pickImage.launch("image/*")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCamera() {
        val imageDirectory = File(filesDir, "card_images").apply { mkdirs() }
        val imageFile = File(imageDirectory, "card_${System.currentTimeMillis()}.jpg")
        pendingCameraPath = imageFile.absolutePath
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", imageFile)
        takePicture.launch(uri)
    }

    private fun saveImageToInternalStorage(uri: Uri): String? = runCatching {
        val imageDirectory = File(filesDir, "card_images").apply { mkdirs() }
        val extension = contentResolver.getType(uri)?.substringAfterLast('/')?.takeIf { it.length <= 5 } ?: "jpg"
        val destination = File(imageDirectory, "card_${System.currentTimeMillis()}.$extension")
        contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Unable to open selected image" }
            destination.outputStream().use(input::copyTo)
        }
        destination.absolutePath
    }.getOrNull()

    private fun backupCards() {
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.Default) { backupManager.createBackup() }
            }
            result.onSuccess { contents ->
                pendingBackupContents = contents
                createBackupDocument.launch("cards-backup-${System.currentTimeMillis()}.$BACKUP_EXTENSION")
            }.onFailure { error ->
                Toast.makeText(this@MainActivity, error.message ?: "Backup failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun restoreFrom(uri: Uri) {
        lifecycleScope.launch {
            val result = runCatching {
                val contents = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to open the selected backup file.")
                }
                withContext(Dispatchers.Default) { backupManager.restoreBackup(contents) }
            }
            showResult(result, "Restore complete")
        }
    }

    private fun showResult(result: Result<Unit>, successMessage: String) {
        val message = result.fold(
            onSuccess = { successMessage },
            onFailure = { it.message ?: "The operation failed" },
        )
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
