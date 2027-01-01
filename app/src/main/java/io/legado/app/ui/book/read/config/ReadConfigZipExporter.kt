package io.legado.app.ui.book.read.config

import android.content.Context
import android.net.Uri
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.utils.FileDoc
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.createFileIfNotExist
import io.legado.app.utils.createFileReplace
import io.legado.app.utils.createFolderReplace
import io.legado.app.utils.delete
import io.legado.app.utils.externalCache
import io.legado.app.utils.find
import io.legado.app.utils.getFile
import io.legado.app.utils.inputStream
import io.legado.app.utils.openInputStream
import io.legado.app.utils.openOutputStream
import java.io.File

/** Shared exporter for the current reading layout (used by layout dialog and reader menu). */
object ReadConfigZipExporter {
    private const val DEFAULT_FILE_NAME = "readConfig.zip"

    fun export(context: Context, uri: Uri): String {
        val exportFileName = if (ReadBookConfig.config.name.isBlank()) {
            DEFAULT_FILE_NAME
        } else {
            "${ReadBookConfig.config.name}.zip"
        }
        val exportFiles = arrayListOf<File>()
        val configDir = context.externalCache.getFile("readConfig")
        configDir.createFolderReplace()
        val configFile = configDir.getFile("readConfig.json")
        configFile.createFileReplace()
        val config = ReadBookConfig.getExportConfig()
        if (config.readerTemplateId.isNotEmpty()) {
            val templateFile = configDir.getFile(EpubReaderTemplateStore.singleTemplateFileName)
            templateFile.writeText(EpubReaderTemplateStore.exportJson(config.readerTemplateId), Charsets.UTF_8)
            exportFiles.add(templateFile)
        }
        val fontPath = ReadBookConfig.textFont
        if (fontPath.isNotEmpty()) {
            val fontDoc = FileDoc.fromFile(fontPath)
            val fontName = fontDoc.name
            val fontInputStream = fontDoc.openInputStream().getOrNull()
            fontInputStream?.use {
                val fontExportFile = FileUtils.createFileIfNotExist(configDir, fontName)
                fontExportFile.outputStream().use { out -> it.copyTo(out) }
                config.textFont = fontName
                exportFiles.add(fontExportFile)
            }
        }
        configFile.writeText(GSON.toJson(config))
        exportFiles.add(configFile)
        repeat(3) { index ->
            val path = ReadBookConfig.durConfig.getBgPath(index) ?: return@repeat
            val bgExportFile = copyBgImage(path, configDir) ?: return@repeat
            exportFiles.add(bgExportFile)
        }
        val configZipPath = FileUtils.getPath(context.externalCache, DEFAULT_FILE_NAME)
        check(ZipUtils.zipFiles(exportFiles, File(configZipPath))) { "打包排版文件失败" }
        val exportDir = FileDoc.fromDir(uri)
        exportDir.find(exportFileName)?.delete()
        val exportFileDoc = exportDir.createFileIfNotExist(exportFileName)
        exportFileDoc.openOutputStream().getOrThrow().use { out ->
            File(configZipPath).inputStream().use { it.copyTo(out) }
        }
        return exportFileName
    }

    private fun copyBgImage(path: String, configDir: File): File? {
        val bgName = FileUtils.getName(path)
        val bgFile = File(path)
        if (bgFile.exists()) {
            val bgExportFile = File(FileUtils.getPath(configDir, bgName))
            if (!bgExportFile.exists()) {
                bgFile.copyTo(bgExportFile)
                return bgExportFile
            }
        }
        return null
    }
}
