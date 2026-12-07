package com.lefreidkhalil.usbtoolkit.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class VentoyIsoEntry(
    val id: String,
    val fileName: String,
    val sizeLabel: String,
    val osHint: String,
    val alias: String
)

data class VentoyBootConfig(
    val title: String = "UsbToolkit Ventoy Boot Manager",
    val gfxMode: String = "1920x1080",
    val menuMode: String = "list",
    val secureBoot: Boolean = true,
    val partitionStyle: String = "GPT",
    val dataFileSystem: String = "exFAT",
    val selectedPresetIndex: Int = 0,
    val customBgUri: Uri? = null,
    val accentHex: String = "#c1f477",
    val bindWueUnattend: Boolean = true,
    val isoQueue: List<VentoyIsoEntry> = listOf(
        VentoyIsoEntry("v1", "Windows_11_24H2_x64.iso", "6.42 GB", "Microsoft Windows 11", "Windows 11 Pro (WUE)"),
        VentoyIsoEntry("v2", "ubuntu-24.04.1-desktop-amd64.iso", "5.84 GB", "Ubuntu Linux", "Ubuntu 24.04 LTS Live")
    )
)

object VentoyBuilder {
    fun buildVentoyJson(config: VentoyBootConfig): String {
        val control = JSONArray().apply {
            put(JSONObject().put("VTOY_DEFAULT_MENU_MODE", if (config.menuMode == "tree") "1" else "0"))
            put(JSONObject().put("VTOY_FILT_DOT_UNDERSCORE_FILE", "1"))
            put(JSONObject().put("VTOY_DEFAULT_SEARCH_ROOT", "/"))
        }

        val theme = JSONObject().apply {
            put("file", "/ventoy/theme/theme.txt")
            put("gfxmode", config.gfxMode)
            put("display_mode", "GUI")
            put("ventoy_left", "5%")
            put("ventoy_top", "94%")
            put("ventoy_color", config.accentHex)
        }

        val root = JSONObject().apply {
            put("control", control)
            put("theme", theme)
        }

        val aliases = JSONArray()
        config.isoQueue.filter { it.alias.isNotBlank() }.forEach { item ->
            aliases.put(JSONObject().put("image", "/${item.fileName}").put("alias", item.alias))
        }
        if (aliases.length() > 0) root.put("menu_alias", aliases)

        if (config.bindWueUnattend) {
            val autoInstall = JSONArray()
            config.isoQueue.filter { it.osHint.contains("windows", ignoreCase = true) }.forEach { win ->
                autoInstall.put(
                    JSONObject()
                        .put("image", "/${win.fileName}")
                        .put("template", JSONArray().put("/ventoy/autounattend.xml"))
                )
            }
            if (autoInstall.length() > 0) root.put("auto_install", autoInstall)
        }

        return root.toString(2)
    }

    fun buildGrubThemeTxt(config: VentoyBootConfig): String {
        val safeTitle = config.title.replace("\"", "'").ifBlank { "UsbToolkit Ventoy Boot Manager" }
        return """# UsbToolkit Ventoy GRUB2 Theme
# Developer: Lefreid Khalil

title-text: "$safeTitle"
title-color: "#f0f4f6"
desktop-image: "background.png"
desktop-color: "#0b0f12"

+ boot_menu {
    left = 10%
    top = 22%
    width = 80%
    height = 56%
    item_color = "#8795a1"
    selected_item_color = "${config.accentHex}"
    item_height = 36
    item_spacing = 6
}

+ hbox {
    left = 10%
    top = 84%
    width = 80%
    + label {
        text = "Enter: Boot   F1: Memdisk   F2: Power   F3: TreeView"
        color = "#8795a1"
    }
}
"""
    }

    suspend fun exportThemePackToUri(
        context: Context,
        outputUri: Uri,
        config: VentoyBootConfig,
        wueConfig: WueConfig,
        presetDrawableResId: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val parts = config.gfxMode.split("x")
            val w = parts.getOrNull(0)?.toIntOrNull() ?: 1920
            val h = parts.getOrNull(1)?.toIntOrNull() ?: 1080

            val sourceBitmap = if (config.customBgUri != null) {
                context.contentResolver.openInputStream(config.customBgUri)?.use {
                    BitmapFactory.decodeStream(it)
                }
            } else {
                BitmapFactory.decodeResource(context.resources, presetDrawableResId)
            } ?: error("Failed to decode boot background bitmap")

            val scaled = Bitmap.createScaledBitmap(sourceBitmap, w, h, true)
            val pngStream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, pngStream)
            val pngBytes = pngStream.toByteArray()

            context.contentResolver.openOutputStream(outputUri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("ventoy/ventoy.json"))
                    zip.write(buildVentoyJson(config).toByteArray())
                    zip.closeEntry()

                    zip.putNextEntry(ZipEntry("ventoy/theme/theme.txt"))
                    zip.write(buildGrubThemeTxt(config).toByteArray())
                    zip.closeEntry()

                    zip.putNextEntry(ZipEntry("ventoy/theme/background.png"))
                    zip.write(pngBytes)
                    zip.closeEntry()

                    if (config.bindWueUnattend) {
                        zip.putNextEntry(ZipEntry("ventoy/autounattend.xml"))
                        zip.write(WueXmlBuilder.build(wueConfig).toByteArray())
                        zip.closeEntry()
                    }
                }
            } ?: error("Unable to open output stream")
        }
    }
}
