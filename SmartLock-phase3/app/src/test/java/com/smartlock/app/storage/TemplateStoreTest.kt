package com.smartlock.app.storage

import com.smartlock.app.recognition.FaceTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TemplateStoreTest {

    /** Reversible, key-less scrambling: enough to prove the store encrypts before writing and decrypts after reading. */
    private class FakeCrypto : BlobCrypto {
        var keyDeleted = false
        var failDecrypt = false

        override fun encrypt(plain: ByteArray) = ByteArray(plain.size) { (plain[it].toInt() xor 0x5A).toByte() }

        override fun decrypt(blob: ByteArray): ByteArray {
            if (failDecrypt) throw IllegalStateException("cannot decrypt")
            return ByteArray(blob.size) { (blob[it].toInt() xor 0x5A).toByte() }
        }

        override fun deleteKey() {
            keyDeleted = true
        }
    }

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File
    private lateinit var crypto: FakeCrypto
    private lateinit var store: TemplateStore

    private val samples = listOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(0.9f, 0.1f, 0f))

    @Before
    fun setUp() {
        file = File(folder.root, "owner.bin")
        crypto = FakeCrypto()
        store = TemplateStore(file, crypto, expectedModelId = "sface_2021dec")
    }

    @Test
    fun nothingStoredMeansNotRegistered() {
        assertNull(store.load())
        assertFalse(store.isRegistered())
    }

    @Test
    fun savedTemplateIsStoredScrambledAndCanBeLoadedBack() {
        val template = FaceTemplate("sface_2021dec", samples)
        store.save(template)

        assertTrue(file.isFile)
        // The raw template bytes start with the magic number; on disk they must not.
        assertNotEquals(template.toBytes().first(), file.readBytes().first())

        val loaded = store.load()
        assertNotNull(loaded)
        assertEquals(2, loaded!!.sampleCount)
        assertEquals(template.similarity(floatArrayOf(1f, 0.05f, 0f)), loaded.similarity(floatArrayOf(1f, 0.05f, 0f)), 1e-6f)
        assertTrue(store.isRegistered())
    }

    @Test
    fun savingAgainReplacesTheOldTemplate() {
        store.save(FaceTemplate("sface_2021dec", samples))
        store.save(FaceTemplate("sface_2021dec", listOf(floatArrayOf(0f, 1f, 0f))))
        assertEquals(1, store.load()!!.sampleCount)
        assertFalse(File(folder.root, "owner.bin.tmp").exists())
    }

    @Test
    fun deleteRemovesTheFileAndTheKey() {
        store.save(FaceTemplate("sface_2021dec", samples))
        store.delete()
        assertFalse(file.exists())
        assertTrue(crypto.keyDeleted)
        assertNull(store.load())
    }

    @Test
    fun corruptOrUndecryptableDataCountsAsNotRegistered() {
        file.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        assertNull(store.load())

        store.save(FaceTemplate("sface_2021dec", samples))
        crypto.failDecrypt = true
        assertNull(store.load())
        assertFalse(store.isRegistered())
    }

    @Test
    fun aTemplateFromAnotherModelIsIgnored() {
        store.save(FaceTemplate("some_other_model", samples))
        assertNull(store.load())
    }
}
