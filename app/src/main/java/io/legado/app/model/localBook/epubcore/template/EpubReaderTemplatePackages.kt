package io.legado.app.model.localBook.epubcore.template

import com.google.gson.Gson
import com.google.gson.JsonParser
import io.legado.app.help.book.highlight.HighlightPackageParser
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.help.reader.ReaderAssetLibrary
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssetStore
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.utils.compress.SafeZipExtractor
import io.legado.app.utils.compress.SafeZipLimits
import io.legado.app.utils.readBytesLimited
import splitties.init.appCtx
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Rules and their images optionally travel inside a template zip. */
data class TemplateHighlightBundle(
    val templateId: String = "",
    val rules: List<HighlightRule> = emptyList(),
    val assets: Map<String, ByteArray> = emptyMap()
)

/** 阅读YU：可选随阅读模板一起携带的 Lottie 高级标题。 */
data class TemplateAdvancedTitleBundle(
    val name: String = "",
    val json: String = ""
)

data class TemplateImportResult(
    val templates: List<EpubReaderTemplate>,
    val importedHighlightRules: Int = 0,
    val importedAdvancedTitle: String = ""
)

internal data class TemplatePackageContent(
    val library: EpubReaderTemplateLibrary,
    val highlights: TemplateHighlightBundle? = null,
    val advancedTitle: TemplateAdvancedTitleBundle? = null
)

/** SAF callers supply streams; package parsing and library commits run on their IO dispatcher. */
object EpubReaderTemplatePackages {
    const val mimeType = "application/zip"

    fun exportTemplate(id: String, output: OutputStream, highlights: TemplateHighlightBundle? = null,
                       advancedTitle: TemplateAdvancedTitleBundle? = null) {
        val template = requireNotNull(EpubReaderTemplateStore.resolve(id)) { "模板不存在" }
        EpubReaderTemplatePackageArchive.writeTemplate(template, output, ReaderAssets.store, highlights, advancedTitle)
    }

    fun exportBackup(output: OutputStream) {
        EpubReaderTemplatePackageArchive.writeLibrary(EpubReaderTemplateStore.exportLibrary(), output, ReaderAssets.store)
    }

    fun importPackage(input: InputStream): TemplateImportResult {
        val content = EpubReaderTemplatePackageArchive.read(input, appCtx.cacheDir, ReaderAssets.store)
        val imported = EpubReaderTemplateStore.importLibrary(content.library)
        val bundle = content.highlights
        val count = if (bundle == null || bundle.rules.isEmpty() || imported.isEmpty()) 0 else {
            val targetId = imported.first().id
            val remapped = bundle.rules.map { rule ->
                rule.copy(templateIds = rule.templateIds?.map {
                    if (it == bundle.templateId || it.isEmpty()) targetId else it
                }?.distinct()?.ifEmpty { null })
            }
            HighlightRules.store.importTemplateRules(remapped, bundle.assets)
        }
        val advancedTitle = content.advancedTitle
        val titleName = if (advancedTitle == null || advancedTitle.json.isBlank() || imported.isEmpty()) "" else
            runCatching {
                val entry = io.legado.app.help.config.AdvancedTitlePackageManager.addOrUpdate(
                    advancedTitle.name.ifBlank { "模板 · 高级标题" }, advancedTitle.json)
                io.legado.app.help.config.AdvancedTitlePackageManager.apply(entry)
                entry.name
            }.getOrDefault("")
        return TemplateImportResult(imported, count, titleName)
    }
}

/** Author strings remain unchanged; referenced images/fonts travel beside the JSON document. */
internal object EpubReaderTemplatePackageArchive {
    const val MAX_PACKAGE_BYTES = 64L * 1024L * 1024L
    const val MAX_MANIFEST_BYTES = 32L * 1024L * 1024L
    private const val MAX_TEMPLATES = 512
    private const val SINGLE_FILE = "readerTemplate.json"
    private const val LIBRARY_FILE = "readerTemplates.json"
    private const val HIGHLIGHT_RULES_FILE = "highlightRules.json"
    private const val HIGHLIGHT_ASSET_DIR = "highlightAssets"
    private const val ADVANCED_TITLE_FILE = "advancedTitle.json"
    private val limits = SafeZipLimits(
        maxEntries = 512,
        maxEntryBytes = MAX_PACKAGE_BYTES,
        maxTotalBytes = MAX_PACKAGE_BYTES,
        maxCompressionRatio = 250L
    )

    fun read(input: InputStream, temporaryRoot: File, assets: ReaderAssetStore? = null): TemplatePackageContent {
        val directory = File(temporaryRoot, "reader-template-import-" + UUID.randomUUID())
        check(directory.mkdirs()) { "无法创建导入目录" }
        try {
            val incoming = File(directory, "incoming")
            input.use { source ->
                incoming.outputStream().use { target ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var size = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        size += count
                        require(size <= MAX_PACKAGE_BYTES) { "模板文件超过 64 MiB" }
                        target.write(buffer, 0, count)
                    }
                }
            }
            val zip = incoming.inputStream().use { it.read() == 0x50 && it.read() == 0x4b }
            val content = if (zip) readArchive(incoming, File(directory, "content")) else
                ArchiveContent(incoming.inputStream().use { it.readBytesLimited(MAX_MANIFEST_BYTES) }, null)
            val bytes = content.bytes
            val raw = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
            val root = EpubReaderTemplate.parseObject(raw)
            val library = if (root.has("templates")) EpubReaderTemplateLibrary.fromJsonObject(root) else {
                EpubReaderTemplateLibrary(listOf(EpubReaderTemplate.fromJsonObject(root)))
            }
            validateSize(library)
            val referenced = referencedAssets(library)
            val incomingAssets = content.assets?.let(::ReaderAssetStore)
            val attached = incomingAssets?.library()?.assets.orEmpty()
            require(attached.size <= 128 && incomingAssets?.library()?.folders.orEmpty().isEmpty()) { "模板素材列表无效" }
            attached.forEach { incomingAssets!!.verifiedBytes(it.id) }
            if (referenced.isNotEmpty()) {
                val destination = requireNotNull(assets) { "此模板包含阅读素材，请从页面管理导入" }
                require(referenced.all { id -> attached.any { it.id == id } || destination.file(id) != null }) {
                    "模板引用的素材未附带且本地不存在，请重新导出完整模板包"
                }
            }
            if (attached.isNotEmpty()) requireNotNull(assets) { "无法保存模板素材" }.restoreFrom(requireNotNull(content.assets))
            return TemplatePackageContent(library, content.highlights, content.advancedTitle)
        } finally {
            // This directory is freshly generated here and never derived from a ZIP entry.
            directory.deleteRecursively()
        }
    }

    fun writeTemplate(template: EpubReaderTemplate, output: OutputStream, assets: ReaderAssetStore? = null,
                      highlights: TemplateHighlightBundle? = null,
                      advancedTitle: TemplateAdvancedTitleBundle? = null) {
        val library = EpubReaderTemplateLibrary(listOf(template))
        library.validate()
        write(SINGLE_FILE, template.toJson(), library, output, assets, highlights, advancedTitle)
    }

    fun writeLibrary(library: EpubReaderTemplateLibrary, output: OutputStream, assets: ReaderAssetStore? = null) {
        validateSize(library)
        write(LIBRARY_FILE, library.toJson(), library, output, assets)
    }

    private data class ArchiveContent(val bytes: ByteArray, val assets: File?,
                                      val highlights: TemplateHighlightBundle? = null,
                                      val advancedTitle: TemplateAdvancedTitleBundle? = null)

    private fun readArchive(file: File, destination: File): ArchiveContent {
        val files = SafeZipExtractor.extract(file, destination, limits)
        // The extractor returns canonical files; Android cache paths may traverse /data/user/0.
        val extractionRoot = destination.canonicalFile
        val manifests = files.filter { it.name in setOf(SINGLE_FILE, LIBRARY_FILE) }
        require(manifests.size == 1) {
            "请选择模板文件或模板备份"
        }
        val manifest = manifests.single()
        val bytes = manifest.inputStream().use { it.readBytesLimited(MAX_MANIFEST_BYTES) }
        val assetDirectory = File(manifest.parentFile, ReaderAssets.BACKUP_DIR)
        val assetIndex = File(assetDirectory, "library.json")
        val incoming = assetIndex.takeIf { it.isFile }?.let { ReaderAssetStore(assetDirectory).library() }
        val highlightFile = files.firstOrNull { it.name == HIGHLIGHT_RULES_FILE }
        val advancedTitleFile = files.firstOrNull { it.name == ADVANCED_TITLE_FILE }
        val highlightDir = File(manifest.parentFile, HIGHLIGHT_ASSET_DIR)
        val highlightAssetFiles = highlightDir.takeIf { it.isDirectory }?.listFiles()?.filter { it.isFile }.orEmpty()
        require(highlightAssetFiles.size <= 256) { "随模板附带的高亮图片过多" }
        val allowed = setOf(manifest, assetIndex, highlightFile, advancedTitleFile) +
            incoming?.assets.orEmpty().map { File(assetDirectory, "files/${it.id}") } + highlightAssetFiles
        require(files.all { it in allowed } &&
            (incoming != null || highlightFile != null || advancedTitleFile != null || files.size == 1)) {
            "模板包包含未知文件"
        }
        ZipFile(file).use { zip ->
            files.forEach { extracted ->
                val entry = requireNotNull(zip.getEntry(extracted.relativeTo(extractionRoot).invariantSeparatorsPath)) { "模板文件不完整" }
                val crc = CRC32()
                extracted.inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) { val count = input.read(buffer); if (count < 0) break; crc.update(buffer, 0, count) }
                }
                if (entry.size != extracted.length() || entry.crc != crc.value) throw IOException("模板文件已损坏")
            }
        }
        val highlights = highlightFile?.let { parseHighlightBundle(it, highlightAssetFiles) }
        val advancedTitle = advancedTitleFile?.let(::parseAdvancedTitle)
        return ArchiveContent(bytes, assetDirectory.takeIf { incoming != null }, highlights, advancedTitle)
    }

    private fun parseAdvancedTitle(file: File): TemplateAdvancedTitleBundle {
        val raw = file.inputStream().use { it.readBytesLimited(8 * 1024 * 1024) }.toString(Charsets.UTF_8)
        val obj = JsonParser.parseString(raw.removePrefix("\uFEFF")).asJsonObject
        val name = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty().take(512)
        val json = obj.get("json")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        require(json.length <= 8 * 1024 * 1024) { "随模板附带的高级标题过大" }
        return TemplateAdvancedTitleBundle(name, json)
    }

    private fun parseHighlightBundle(file: File, assetFiles: List<File>): TemplateHighlightBundle {
        val raw = file.inputStream().use { it.readBytesLimited(4 * 1024 * 1024) }.toString(Charsets.UTF_8)
        val obj = JsonParser.parseString(raw.removePrefix("\uFEFF")).asJsonObject
        val elements = requireNotNull(obj.getAsJsonArray("rules")) { "随模板附带的高亮规则格式无效" }
        require(elements.size() in 1..2048) { "随模板附带的高亮规则数量无效" }
        val gson = Gson()
        val tree = gson.toJsonTree(elements).asJsonArray
        val rules = elements.mapIndexedNotNull { index, element ->
            runCatching {
                val parsed = gson.fromJson(element, HighlightRule::class.java)
                val entry = tree.takeIf { it.size() > index }?.get(index)?.asJsonObject
                var result = parsed
                if (entry?.has("dayEnabled") != true) result = result.copy(dayEnabled = true)
                if (entry?.has("nightEnabled") != true) result = result.copy(nightEnabled = true)
                result
            }.getOrNull()
        }
        require(rules.isNotEmpty()) { "随模板附带的高亮规则无法读取" }
        val assets = linkedMapOf<String, ByteArray>()
        assetFiles.forEach { asset ->
            require(Regex("[a-f0-9]{64}").matches(asset.name)) { "随模板附带的高亮图片标识无效" }
            val bytes = asset.inputStream().use {
                it.readBytesLimited(HighlightPackageParser.MAX_IMAGE_BYTES.toLong())
            }
            require(HighlightPackageParser.sha256(bytes) == asset.name &&
                HighlightPackageParser.imageMime(bytes) != null) { "随模板附带的高亮图片已损坏" }
            assets[asset.name] = bytes
        }
        val templateId = obj.get("templateId")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        return TemplateHighlightBundle(templateId, rules, assets)
    }

    private fun write(name: String, raw: String, library: EpubReaderTemplateLibrary, output: OutputStream,
                      assets: ReaderAssetStore?, highlights: TemplateHighlightBundle? = null,
                      advancedTitle: TemplateAdvancedTitleBundle? = null) {
        val bytes = raw.toByteArray(Charsets.UTF_8)
        require(bytes.size.toLong() <= MAX_MANIFEST_BYTES) { "模板内容超过 32 MiB" }
        val referenced = referencedAssets(library)
        require(referenced.size <= 128) { "模板包最多引用 128 个素材，请分批导出" }
        val selected = referenced.map { id -> requireNotNull(assets?.find(id)) { "模板引用的素材已丢失，请重新导入：$id" } }
        val assetIndex = Gson().toJson(ReaderAssetLibrary(assets = selected)).toByteArray(Charsets.UTF_8)
        val bundle = highlights?.takeIf { it.rules.isNotEmpty() }
        val highlightsBytes = bundle?.let {
            require(it.rules.size <= 2048) { "随模板导出的高亮规则过多" }
            Gson().toJson(mapOf("version" to 1, "templateId" to it.templateId, "rules" to it.rules))
                .toByteArray(Charsets.UTF_8)
        }
        val bundleAssets = bundle?.assets.orEmpty()
        bundleAssets.forEach { (id, data) ->
            require(Regex("[a-f0-9]{64}").matches(id) && HighlightPackageParser.sha256(data) == id &&
                HighlightPackageParser.imageMime(data) != null) { "随模板导出的高亮图片无效" }
        }
        val advancedTitleBytes = advancedTitle?.takeIf { it.json.isNotBlank() }?.let {
            require(it.json.length <= 8 * 1024 * 1024) { "高级标题 JSON 超过 8 MB 上限" }
            Gson().toJson(mapOf("version" to 1, "name" to it.name, "json" to it.json)).toByteArray(Charsets.UTF_8)
        }
        require(bytes.size + assetIndex.size + selected.sumOf { it.size } +
            (highlightsBytes?.size ?: 0) + bundleAssets.values.sumOf { it.size } +
            (advancedTitleBytes?.size ?: 0) +
            (selected.size + bundleAssets.size + 3) * 400L <= MAX_PACKAGE_BYTES) {
            "模板和素材总量超过 64 MiB，请分批导出"
        }
        selected.forEach { assets!!.verifiedBytes(it.id) }
        ZipOutputStream(output).use { zip ->
            // Stored entries remain importable even for highly repetitive author code;
            // the importer's decompression-ratio guard can stay enabled for outside ZIPs.
            writeEntry(zip, name, bytes)
            if (selected.isNotEmpty()) {
                writeEntry(zip, "${ReaderAssets.BACKUP_DIR}/library.json", assetIndex)
                selected.forEach { writeEntry(zip, "${ReaderAssets.BACKUP_DIR}/files/${it.id}", assets!!.verifiedBytes(it.id)) }
            }
            if (highlightsBytes != null) {
                writeEntry(zip, HIGHLIGHT_RULES_FILE, highlightsBytes)
                bundleAssets.forEach { (id, data) -> writeEntry(zip, "$HIGHLIGHT_ASSET_DIR/$id", data) }
            }
            if (advancedTitleBytes != null) writeEntry(zip, ADVANCED_TITLE_FILE, advancedTitleBytes)
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name).apply {
            method = ZipEntry.STORED; size = bytes.size.toLong(); compressedSize = size
            crc = CRC32().apply { update(bytes) }.value
        })
        zip.write(bytes); zip.closeEntry()
    }

    private fun referencedAssets(library: EpubReaderTemplateLibrary): Set<String> = library.templates.flatMap {
        ReaderAssetReferences.ids(it.resourceSource())
    }.toSet()

    private fun validateSize(library: EpubReaderTemplateLibrary) {
        library.validate()
        require(library.templates.size <= MAX_TEMPLATES && library.hiddenBuiltInIds.size <= MAX_TEMPLATES) {
            "模板备份最多包含 512 项"
        }
    }
}
