package com.lefreidkhalil.usbtoolkit.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class UsbDriveDescriptor(
    val id: String,
    val deviceName: String,
    val label: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val serialNumber: String,
    val hasPermission: Boolean,
    val isMassStorage: Boolean,
    val endpointsCount: Int,
    val blockSize: Int,
    val blockCount: Long,
    val totalBytes: Long,
    val scsiVendor: String,
    val scsiProduct: String
)

/**
 * Native Android USB Host & SCSI Bulk-Only Transport Engine
 * Developer: Lefreid Khalil
 * Loop-safe: tracks permission requests once per device and uses coroutine cancellation for writes.
 */
class RufusUsbEngine(
    private val context: Context,
    private val onHardwareChanged: () -> Unit
) {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val actionPermission = "${context.packageName}.USB_PERMISSION"
    private val pendingPermissions = HashSet<String>()
    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                actionPermission,
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    if (dev != null) {
                        pendingPermissions.remove(dev.deviceName)
                    }
                    onHardwareChanged()
                }
            }
        }
    }

    fun register() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(actionPermission)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(usbReceiver, filter)
        }
        receiverRegistered = true
    }

    fun unregister() {
        if (!receiverRegistered) return
        try {
            context.unregisterReceiver(usbReceiver)
        } catch (_: IllegalArgumentException) {
            // Safe teardown
        }
        receiverRegistered = false
    }

    fun requestPermissionOnce(deviceName: String) {
        val device = usbManager.deviceList[deviceName] ?: return
        if (usbManager.hasPermission(device) || pendingPermissions.contains(deviceName)) return
        pendingPermissions.add(deviceName)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val pi = PendingIntent.getBroadcast(
            context,
            device.deviceId,
            Intent(actionPermission),
            flags
        )
        usbManager.requestPermission(device, pi)
    }

    fun scanConnectedDrives(): List<UsbDriveDescriptor> {
        val out = mutableListOf<UsbDriveDescriptor>()
        for ((_, device) in usbManager.deviceList) {
            val intf = findMassStorageInterface(device)
            val permitted = usbManager.hasPermission(device)
            var blockSize = 512
            var blockCount = 0L
            var scsiVendor = ""
            var scsiProduct = ""

            if (permitted && intf != null) {
                val geometry = readScsiGeometry(device, intf)
                if (geometry != null) {
                    blockSize = geometry.blockSize
                    blockCount = geometry.blockCount
                    scsiVendor = geometry.vendor
                    scsiProduct = geometry.product
                }
            }

            val displayLabel = listOf(
                device.manufacturerName,
                device.productName,
                scsiVendor.takeIf { it.isNotBlank() },
                scsiProduct.takeIf { it.isNotBlank() }
            ).firstOrNull { !it.isNullOrBlank() } ?: "USB Drive (${device.deviceName})"

            out += UsbDriveDescriptor(
                id = "otg-${device.deviceId}",
                deviceName = device.deviceName,
                label = displayLabel.trim(),
                vendorIdHex = String.format("0x%04X", device.vendorId),
                productIdHex = String.format("0x%04X", device.productId),
                serialNumber = if (permitted) (device.serialNumber ?: "N/A") else "Permission needed",
                hasPermission = permitted,
                isMassStorage = intf != null,
                endpointsCount = intf?.endpointCount ?: 0,
                blockSize = blockSize,
                blockCount = blockCount,
                totalBytes = blockCount * blockSize.toLong(),
                scsiVendor = scsiVendor,
                scsiProduct = scsiProduct
            )
        }
        return out
    }

    /**
     * Streams raw image bytes onto a granted USB Mass Storage block device using SCSI WRITE(10).
     * Strictly bounded by source size with coroutine cancellation checks on every block batch.
     */
    suspend fun writeRawImageToUsb(
        deviceName: String,
        imageUri: Uri,
        imageSizeBytes: Long,
        onProgress: (writtenBytes: Long, totalBytes: Long) -> Unit
    ): Result<Long> = withContext(Dispatchers.IO) {
        val device = usbManager.deviceList[deviceName]
            ?: return@withContext Result.failure(IllegalStateException("USB device disconnected"))
        if (!usbManager.hasPermission(device)) {
            return@withContext Result.failure(SecurityException("USB permission not granted"))
        }
        val intf = findMassStorageInterface(device)
            ?: return@withContext Result.failure(IllegalStateException("No SCSI Bulk-Only interface"))

        val endpoints = resolveBulkEndpoints(intf)
            ?: return@withContext Result.failure(IllegalStateException("Missing bulk IN/OUT endpoints"))

        val conn = usbManager.openDevice(device)
            ?: return@withContext Result.failure(IllegalStateException("Failed to open USB connection"))

        if (!conn.claimInterface(intf, true)) {
            conn.close()
            return@withContext Result.failure(IllegalStateException("Failed to claim USB interface"))
        }

        try {
            val geometry = readScsiGeometryInternal(conn, endpoints.first, endpoints.second)
                ?: return@withContext Result.failure(IllegalStateException("SCSI READ CAPACITY failed"))

            val blockSize = geometry.blockSize
            val maxBytes = geometry.blockCount * blockSize.toLong()
            if (imageSizeBytes > maxBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("Image exceeds target USB capacity")
                )
            }

            val blocksPerChunk = 64 // 32 KB per SCSI WRITE(10) transfer
            val buffer = ByteArray(blocksPerChunk * blockSize)
            var currentLba = 0L
            var totalWritten = 0L
            var tag = 10

            context.contentResolver.openInputStream(imageUri)?.use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break

                    val alignedBlocks = (read + blockSize - 1) / blockSize
                    val transferBytes = alignedBlocks * blockSize
                    if (read < transferBytes) {
                        buffer.fill(0, read, transferBytes)
                    }

                    val ok = scsiWrite10(
                        conn = conn,
                        bulkIn = endpoints.first,
                        bulkOut = endpoints.second,
                        tag = tag++,
                        lba = currentLba.toInt(),
                        blockCount = alignedBlocks.toShort(),
                        payload = buffer,
                        length = transferBytes
                    )
                    if (!ok) {
                        return@withContext Result.failure(
                            IllegalStateException("SCSI WRITE(10) failed at LBA $currentLba")
                        )
                    }

                    currentLba += alignedBlocks
                    totalWritten += read
                    onProgress(totalWritten, imageSizeBytes)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Cannot open image stream"))

            Result.success(totalWritten)
        } finally {
            conn.releaseInterface(intf)
            conn.close()
        }
    }

    private fun findMassStorageInterface(device: UsbDevice): UsbInterface? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE &&
                intf.interfaceSubclass == 6 &&
                intf.interfaceProtocol == 80
            ) {
                return intf
            }
        }
        return null
    }

    private fun resolveBulkEndpoints(intf: UsbInterface): Pair<UsbEndpoint, UsbEndpoint>? {
        var bulkIn: UsbEndpoint? = null
        var bulkOut: UsbEndpoint? = null
        for (i in 0 until intf.endpointCount) {
            val ep = intf.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                if (ep.direction == UsbConstants.USB_DIR_IN) bulkIn = ep else bulkOut = ep
            }
        }
        return if (bulkIn != null && bulkOut != null) bulkIn to bulkOut else null
    }

    private data class ScsiGeometry(
        val blockSize: Int,
        val blockCount: Long,
        val vendor: String,
        val product: String
    )

    private fun readScsiGeometry(device: UsbDevice, intf: UsbInterface): ScsiGeometry? {
        val endpoints = resolveBulkEndpoints(intf) ?: return null
        val conn = usbManager.openDevice(device) ?: return null
        if (!conn.claimInterface(intf, true)) {
            conn.close()
            return null
        }
        return try {
            readScsiGeometryInternal(conn, endpoints.first, endpoints.second)
        } finally {
            conn.releaseInterface(intf)
            conn.close()
        }
    }

    private fun readScsiGeometryInternal(
        conn: UsbDeviceConnection,
        bulkIn: UsbEndpoint,
        bulkOut: UsbEndpoint
    ): ScsiGeometry? {
        // 1) SCSI INQUIRY (0x12)
        val inquiryCbw = ByteBuffer.allocate(31).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x43425355)
            putInt(1)
            putInt(36)
            put(0x80.toByte())
            put(0)
            put(6)
            put(0x12.toByte())
            put(0); put(0); put(0)
            put(36.toByte())
        }.array()

        var vendor = ""
        var product = ""
        if (conn.bulkTransfer(bulkOut, inquiryCbw, inquiryCbw.size, 1500) == 31) {
            val inqData = ByteArray(36)
            if (conn.bulkTransfer(bulkIn, inqData, inqData.size, 1500) >= 32) {
                vendor = String(inqData, 8, 8, Charsets.US_ASCII).trim()
                product = String(inqData, 16, 16, Charsets.US_ASCII).trim()
            }
            conn.bulkTransfer(bulkIn, ByteArray(13), 13, 1500)
        }

        // 2) SCSI READ CAPACITY (10) (0x25)
        val capCbw = ByteBuffer.allocate(31).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x43425355)
            putInt(2)
            putInt(8)
            put(0x80.toByte())
            put(0)
            put(10)
            put(0x25.toByte())
        }.array()

        if (conn.bulkTransfer(bulkOut, capCbw, capCbw.size, 1500) != 31) return null
        val capData = ByteArray(8)
        val read = conn.bulkTransfer(bulkIn, capData, capData.size, 1500)
        val csw = ByteArray(13)
        conn.bulkTransfer(bulkIn, csw, csw.size, 1500)
        if (read != 8) return null

        val bb = ByteBuffer.wrap(capData).order(ByteOrder.BIG_ENDIAN)
        val lastLba = bb.int.toLong() and 0xFFFFFFFFL
        val blockSize = bb.int
        return ScsiGeometry(
            blockSize = blockSize.coerceAtLeast(512),
            blockCount = lastLba + 1L,
            vendor = vendor,
            product = product
        )
    }

    private fun scsiWrite10(
        conn: UsbDeviceConnection,
        bulkIn: UsbEndpoint,
        bulkOut: UsbEndpoint,
        tag: Int,
        lba: Int,
        blockCount: Short,
        payload: ByteArray,
        length: Int
    ): Boolean {
        val cbw = ByteBuffer.allocate(31).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x43425355)
            putInt(tag)
            putInt(length)
            put(0x00.toByte()) // Data-Out
            put(0)
            put(10)
            // SCSI CDB (Big-Endian)
            put(0x2A.toByte())
            put(0)
            put((lba ushr 24).toByte())
            put((lba ushr 16).toByte())
            put((lba ushr 8).toByte())
            put(lba.toByte())
            put(0)
            put((blockCount.toInt() ushr 8).toByte())
            put(blockCount.toByte())
        }.array()

        if (conn.bulkTransfer(bulkOut, cbw, cbw.size, 5000) != 31) return false
        if (conn.bulkTransfer(bulkOut, payload, length, 15000) != length) return false
        val csw = ByteArray(13)
        if (conn.bulkTransfer(bulkIn, csw, csw.size, 5000) != 13) return false
        return csw[12].toInt() == 0
    }
}
