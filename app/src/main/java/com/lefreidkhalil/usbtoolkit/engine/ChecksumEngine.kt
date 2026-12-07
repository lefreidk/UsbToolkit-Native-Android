package com.lefreidkhalil.usbtoolkit.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class ChecksumResult(
    val md5: String,
    val sha1: String,
    val sha256: String,
    val sha512: String,
    val elapsedMs: Long
)

object ChecksumEngine {
    suspend fun compute(
        context: Context,
        uri: Uri,
        totalBytes: Long,
        onProgress: (Int) -> Unit
    ): ChecksumResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val sha512 = MessageDigest.getInstance("SHA-512")

        val buffer = ByteArray(4 * 1024 * 1024) // 4 MB chunks
        var processed = 0L

        context.contentResolver.openInputStream(uri)?.use { stream ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = stream.read(buffer)
                if (read <= 0) break
                md5.update(buffer, 0, read)
                sha1.update(buffer, 0, read)
                sha256.update(buffer, 0, read)
                sha512.update(buffer, 0, read)
                processed += read
                if (totalBytes > 0) {
                    onProgress(((processed * 100L) / totalBytes).toInt().coerceIn(0, 100))
                }
            }
        } ?: error("Cannot open file stream for hashing")

        ChecksumResult(
            md5 = md5.digest().toHex(),
            sha1 = sha1.digest().toHex(),
            sha256 = sha256.digest().toHex(),
            sha512 = sha512.digest().toHex(),
            elapsedMs = System.currentTimeMillis() - start
        )
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
