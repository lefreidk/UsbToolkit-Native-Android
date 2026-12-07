package com.lefreidkhalil.usbtoolkit.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class IsoInspection(
    val uri: Uri,
    val fileName: String,
    val fileSize: Long,
    val volumeId: String,
    val systemId: String,
    val publisherId: String,
    val isIso9660: Boolean,
    val isElToritoBootable: Boolean,
    val hasMbrSignature: Boolean,
    val hasGptHeader: Boolean,
    val detectedOsHint: String
)

object IsoParser {
    suspend fun inspect(context: Context, uri: Uri): IsoInspection = withContext(Dispatchers.IO) {
        var name = "image.iso"
        var size = 0L

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }

        val header = ByteArray(131072)
        var bytesRead = 0
        context.contentResolver.openInputStream(uri)?.use { stream ->
            while (bytesRead < header.size) {
                val count = stream.read(header, bytesRead, header.size - bytesRead)
                if (count <= 0) break
                bytesRead += count
            }
        }

        val hasMbr = bytesRead >= 512 &&
            (header[510].toInt() and 0xFF) == 0x55 &&
            (header[511].toInt() and 0xFF) == 0xAA

        val hasGpt = bytesRead >= 520 &&
            readAscii(header, 512, 8) == "EFI PART"

        val pvdOffset = 32768
        val isIso = bytesRead >= pvdOffset + 8 &&
            header[pvdOffset].toInt() == 0x01 &&
            readAscii(header, pvdOffset + 1, 5) == "CD001"

        val systemId = if (isIso && bytesRead >= pvdOffset + 40) readAscii(header, pvdOffset + 8, 32) else ""
        val volumeId = if (isIso && bytesRead >= pvdOffset + 72) readAscii(header, pvdOffset + 40, 32) else name.substringBeforeLast('.')
        val publisherId = if (isIso && bytesRead >= pvdOffset + 446) readAscii(header, pvdOffset + 318, 128) else "Unspecified"

        val elToritoOffset = 34816
        val isElTorito = bytesRead >= elToritoOffset + 30 &&
            header[elToritoOffset].toInt() == 0x00 &&
            readAscii(header, elToritoOffset + 1, 5) == "CD001" &&
            readAscii(header, elToritoOffset + 7, 23).contains("EL TORITO")

        val fingerprint = "$name $volumeId $publisherId $systemId".lowercase()
        val osHint = when {
            "win11" in fingerprint || "windows 11" in fingerprint -> "Microsoft Windows 11"
            "win10" in fingerprint || "windows 10" in fingerprint -> "Microsoft Windows 10"
            "windows" in fingerprint || "microsoft" in fingerprint -> "Microsoft Windows ISO"
            "ubuntu" in fingerprint -> "Ubuntu Linux"
            "fedora" in fingerprint || "bazzite" in fingerprint -> "Fedora / RHEL Derivative"
            "debian" in fingerprint -> "Debian GNU/Linux"
            "freedos" in fingerprint -> "FreeDOS"
            "uefi" in fingerprint -> "UEFI Shell"
            else -> "Bootable Disk Image"
        }

        IsoInspection(
            uri = uri,
            fileName = name,
            fileSize = size,
            volumeId = volumeId.ifBlank { name },
            systemId = systemId.ifBlank { if (hasGpt) "UEFI / GPT" else "x86 / PC" },
            publisherId = publisherId.ifBlank { "Unspecified" },
            isIso9660 = isIso,
            isElToritoBootable = isElTorito,
            hasMbrSignature = hasMbr,
            hasGptHeader = hasGpt,
            detectedOsHint = osHint
        )
    }

    private fun readAscii(buf: ByteArray, offset: Int, len: Int): String {
        val sb = StringBuilder()
        for (i in 0 until len) {
            if (offset + i >= buf.size) break
            val b = buf[offset + i].toInt() and 0xFF
            if (b in 32..126) sb.append(b.toChar())
        }
        return sb.toString().trim()
    }
}
