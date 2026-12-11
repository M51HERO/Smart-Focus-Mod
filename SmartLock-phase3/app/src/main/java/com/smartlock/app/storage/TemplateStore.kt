package com.smartlock.app.storage

import android.content.Context
import com.smartlock.app.recognition.FaceTemplate
import com.smartlock.app.recognition.RecognitionModelInfo
import java.io.File
import java.io.IOException

/**
 * Keeps the owner's face template encrypted in the app's private storage (never on shared storage, never sent
 * anywhere; backups are disabled in the manifest). Photos are never stored; only the template's numbers are.
 */
class TemplateStore(
    private val file: File,
    private val crypto: BlobCrypto,
    private val expectedModelId: String = RecognitionModelInfo.SFACE_MODEL_ID,
) {
    constructor(context: Context) : this(
        File(context.applicationContext.filesDir, FILE_NAME),
        KeystoreBlobCrypto(),
    )

    /** Writes via a temporary file, so a crash never leaves a half-written template behind. */
    @Throws(IOException::class)
    fun save(template: FaceTemplate) {
        val encrypted = crypto.encrypt(template.toBytes())
        val temporary = temporaryFile()
        temporary.writeBytes(encrypted)
        if (!temporary.renameTo(file)) {
            temporary.delete()
            throw IOException("Could not store the face template")
        }
    }

    /**
     * The stored template, or null if there is none, it is unreadable or corrupt, or it was made by a different
     * model (those embeddings cannot be compared with the current model's, so the face must be registered again).
     */
    fun load(): FaceTemplate? {
        if (!file.isFile) return null
        return try {
            val template = FaceTemplate.fromBytes(crypto.decrypt(file.readBytes()))
            if (template.modelId == expectedModelId) template else null
        } catch (e: Exception) {
            null
        }
    }

    fun isRegistered(): Boolean = load() != null

    /** Deletes the template and its encryption key. */
    fun delete() {
        file.delete()
        temporaryFile().delete()
        try {
            crypto.deleteKey()
        } catch (e: Exception) {
            // The data is already gone; a leftover key protects nothing.
        }
    }

    private fun temporaryFile() = File(file.parentFile, file.name + ".tmp")

    private companion object {
        const val FILE_NAME = "owner_face_template.bin"
    }
}
