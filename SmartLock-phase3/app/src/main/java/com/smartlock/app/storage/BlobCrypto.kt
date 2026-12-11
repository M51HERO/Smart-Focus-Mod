package com.smartlock.app.storage

/** Encrypts and decrypts small blobs (the face template) before they are written to disk. */
interface BlobCrypto {
    fun encrypt(plain: ByteArray): ByteArray

    /** @throws Exception if [blob] cannot be decrypted (wrong key, tampered or corrupt data). */
    fun decrypt(blob: ByteArray): ByteArray

    /** Removes the key itself, so any copy of the encrypted data becomes permanently unreadable. */
    fun deleteKey()
}
