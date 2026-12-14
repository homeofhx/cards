package hx.cards.backup

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSMutableData
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDomainMask
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class)
class IosBackupMediaStore : BackupMediaStore {
    private val fileManager = NSFileManager.defaultManager
    private val imageDirectory: String by lazy {
        val documents = fileManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )?.path ?: error("The app's Documents directory is unavailable.")
        "$documents/card_images".also { directory ->
            fileManager.createDirectoryAtPath(
                path = directory,
                withIntermediateDirectories = true,
                attributes = null,
                error = null,
            )
        }
    }

    override fun readBytes(path: String): ByteArray? {
        val data = fileManager.contentsAtPath(path) ?: return null
        return ByteArray(data.length.toInt()).also { bytes ->
            if (bytes.isNotEmpty()) {
                bytes.usePinned { pinned -> memcpy(pinned.addressOf(0), data.bytes, data.length) }
            }
        }
    }

    override fun writeImage(originalFileName: String, bytes: ByteArray): String {
        val extension = originalFileName.substringAfterLast('.', "jpg")
            .filter(Char::isLetterOrDigit)
            .take(5)
            .ifBlank { "jpg" }
        val path = "$imageDirectory/restored_${NSUUID().UUIDString}.$extension"
        val data = NSMutableData()
        if (bytes.isNotEmpty()) {
            data.setLength(bytes.size.toULong())
            bytes.usePinned { pinned ->
                memcpy(data.mutableBytes, pinned.addressOf(0), bytes.size.toULong())
            }
        }
        check(fileManager.createFileAtPath(path, contents = data, attributes = null)) {
            "Unable to restore an image from the backup."
        }
        return path
    }
}
