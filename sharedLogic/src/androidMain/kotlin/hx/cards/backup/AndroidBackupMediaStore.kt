package hx.cards.backup

import android.content.Context
import java.io.File

class AndroidBackupMediaStore(context: Context) : BackupMediaStore {
    private val imageDirectory = File(context.applicationContext.filesDir, "card_images")
        .apply { mkdirs() }

    override fun readBytes(path: String): ByteArray? =
        File(path).takeIf(File::isFile)?.readBytes()

    override fun writeImage(originalFileName: String, bytes: ByteArray): String {
        val extension = originalFileName.substringAfterLast('.', "jpg")
            .filter(Char::isLetterOrDigit)
            .take(5)
            .ifBlank { "jpg" }
        val destination = File(
            imageDirectory,
            "restored_${System.currentTimeMillis()}_${bytes.contentHashCode()}.$extension",
        )
        destination.writeBytes(bytes)
        return destination.absolutePath
    }
}
