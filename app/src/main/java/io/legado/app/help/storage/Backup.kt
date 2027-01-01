package io.legado.app.help.storage

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.google.gson.stream.JsonWriter
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.DirectLinkUpload
import io.legado.app.lib.cloud.S3CapacityFullException
import io.legado.app.lib.cloud.S3ContainerManager
import io.legado.app.lib.cloud.CloudStorageType
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.AdvancedTitlePackageManager
import io.legado.app.help.config.BubblePackageManager
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.BookCover
import io.legado.app.model.AutoTask
import io.legado.app.model.AutoTaskImport
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.HttpTTS
import io.legado.app.data.entities.RssSource
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.LogUtils
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.createFolderIfNotExist
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getFile
import io.legado.app.utils.getSharedPreferences
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.normalizeFileName
import io.legado.app.utils.openOutputStream
import io.legado.app.utils.outputStream
import io.legado.app.utils.writeToOutputStream
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import androidx.core.content.edit
import io.legado.app.model.VideoPlay.VIDEO_PREF_NAME

/**
 * 备份
 */
object Backup {

    val backupPath: String by lazy {
        appCtx.filesDir.getFile("backup").createFolderIfNotExist().absolutePath
    }
    val zipFilePath = "${appCtx.externalFiles.absolutePath}${File.separator}tmp_backup.zip"
    /** 每次备份独立的暂存目录根，防止与恢复/其它备份流程共用同一目录而互相覆盖。 */
    private val workRoot: File by lazy { File(appCtx.filesDir, "backup_work") }
    private const val MIN_BACKUP_FREE_BYTES = 32L * 1024 * 1024
    private const val BACKUP_PAGE_SIZE = 200

    private fun newWorkDir(): File {
        val dir = File(workRoot, UUID.randomUUID().toString())
        check(dir.mkdirs() || dir.isDirectory) { "无法创建备份暂存目录" }
        return dir
    }
    internal const val bookCharactersFileName = "bookCharacters.json"
    internal const val bookCharacterRelationsFileName = "bookCharacterRelations.json"
    internal const val bookCharacterAvatarsDirName = "bookCharacterAvatars"
    internal const val advancedTitlePackagesDirName = "advancedTitlePackages"
    internal const val bubblePackagesDirName = "bubblePackages"

    private const val TAG = "Backup"

    private val mutex = Mutex()

    private val backupFileNames by lazy {
        arrayOf(
            "bookshelf.json",
            "bookmark.json",
            "bookGroup.json",
            "bookSource.json",
            "rssSources.json",
            "rssStar.json",
            "replaceRule.json",
            "readRecord.json",
            "searchHistory.json",
            "sourceSub.json",
            "txtTocRule.json",
            "httpTTS.json",
            "keyboardAssists.json",
            "dictRule.json",
            bookCharactersFileName,
            bookCharacterRelationsFileName,
            "servers.json",
            "autoTask.json",
            DirectLinkUpload.ruleFileName,
            ReadBookConfig.configFileName,
            ReadBookConfig.shareConfigFileName,
            ReadBookConfig.epubConfigFileName,
            ReadBookConfig.epubShareConfigFileName,
            ThemeConfig.configFileName,
            BookCover.configFileName,
            "sourceRuntime.json",
            "config.xml",
            "videoConfig.xml"
        )
    }

    private fun getNowZipFileName(): String {
        val backupDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            .format(Date(System.currentTimeMillis()))
        val deviceName = AppConfig.webDavDeviceName
        return if (deviceName?.isNotBlank() == true) {
            "backup${backupDate}-${deviceName}.zip"
        } else {
            "backup${backupDate}.zip"
        }.normalizeFileName()
    }

    private fun shouldBackup(): Boolean {
        val lastBackup = LocalConfig.lastBackup
        return lastBackup + TimeUnit.DAYS.toMillis(1) < System.currentTimeMillis()
    }

    fun autoBack(context: Context) {
        val appContext = context.applicationContext ?: context
        Coroutine.async {
            if (shouldBackup()) {
                LogUtils.d(TAG, "auto backup delayed for foreground first frame")
                delay(5000)
            }
            mutex.withLock {
                if (shouldBackup()) {
                    AppLog.put("自动备份触发")
                    AppLog.put("Auto backup trigger")
                    LogUtils.d(TAG, "auto backup trigger")
                    backup(appContext, AppConfig.backupPath)
                } else {
                    AppLog.put("自动备份跳过: 今日已备份")
                    AppLog.put("Auto backup skipped: already backed up today")
                    LogUtils.d(TAG, "auto backup skipped by interval")
                }
            }
        }.onError {
            AppLog.put("自动备份失败\n${it.localizedMessage}", it)
        }
    }

    suspend fun backupLocked(
        context: Context,
        path: String?,
        uploadCloud: Boolean = true,
        uploadWebDavFallback: Boolean = false
    ) {
        mutex.withLock {
            withContext(IO) {
                backup(context, path, uploadCloud, uploadWebDavFallback)
            }
        }
    }

    private suspend fun backup(
        context: Context,
        path: String?,
        uploadCloud: Boolean = true,
        uploadWebDavFallback: Boolean = false
    ) {
        LogUtils.d(TAG, "开始备份 path:$path")
        val aes = BackupAES()
        // 每次备份使用独立暂存目录与临时压缩包，备份与恢复同时进行时不再互删彼此的临时文件
        val workDir = newWorkDir()
        val workPath = workDir.absolutePath
        val tmpZip = File(appCtx.externalFiles, "tmp_backup_${UUID.randomUUID()}.zip")
        try {
            check(workDir.usableSpace > MIN_BACKUP_FREE_BYTES) { "存储空间不足，无法创建备份" }
            writeBookshelfToJson(workPath)
            writePagedToJson("bookmark.json", workPath) { limit, offset ->
                appDb.bookmarkDao.getPage(limit, offset)
            }
            writeListToJson(appDb.bookGroupDao.all, "bookGroup.json", workPath)
            writePagedToJson("bookSource.json", workPath) { limit, offset ->
                appDb.bookSourceDao.getPage(limit, offset)
            }
            writeListToJson(appDb.rssSourceDao.all, "rssSources.json", workPath)
            writeListToJson(appDb.rssStarDao.all, "rssStar.json", workPath)
            writeListToJson(appDb.replaceRuleDao.all, "replaceRule.json", workPath)
            writePagedToJson("readRecord.json", workPath) { limit, offset ->
                appDb.readRecordDao.getPage(limit, offset)
            }
            writeListToJson(appDb.searchKeywordDao.all, "searchHistory.json", workPath)
            writeListToJson(appDb.ruleSubDao.all, "sourceSub.json", workPath)
            writeListToJson(appDb.txtTocRuleDao.all, "txtTocRule.json", workPath)
            writeListToJson(appDb.httpTTSDao.all, "httpTTS.json", workPath)
            writeListToJson(appDb.keyboardAssistsDao.all, "keyboardAssists.json", workPath)
            writeListToJson(appDb.dictRuleDao.all, "dictRule.json", workPath)
            writeListToJson(appDb.bookCharacterDao.allCharacters(), bookCharactersFileName, workPath)
            writeListToJson(appDb.bookCharacterDao.allRelations(), bookCharacterRelationsFileName, workPath)
            AutoTask.all().takeIf { it.isNotEmpty() }?.let { rules ->
                FileUtils.createFileIfNotExist(workPath + File.separator + "autoTask.json")
                    .writeText(AutoTaskImport.exportJson(rules), Charsets.UTF_8)
            }
            exportBookCharacterAvatars(workPath)
            exportVisualResourcePackages(workPath)
            dedupeSharedVisualAssets(workPath)
            GSON.toJson(appDb.serverDao.all).let { json ->
                aes.runCatching {
                    encryptBase64(json)
                }.getOrDefault(json).let {
                    FileUtils.createFileIfNotExist(workPath + File.separator + "servers.json")
                        .writeText(it)
                }
            }
            currentCoroutineContext().ensureActive()
            ReadBookConfig.backupLayoutFiles().forEach { (name, json) ->
                FileUtils.createFileIfNotExist(workPath + File.separator + name).writeText(json)
            }
            GSON.toJson(ThemeConfig.configList).let {
                FileUtils.createFileIfNotExist(workPath + File.separator + ThemeConfig.configFileName)
                    .writeText(it)
            }
            DirectLinkUpload.getConfig()?.let { rule ->
                DirectLinkUpload.encodeRule(rule)
                    .onSuccess { json ->
                        FileUtils.createFileIfNotExist(
                            workPath + File.separator + DirectLinkUpload.ruleFileName
                        ).writeText(json)
                    }
                    .onFailure { AppLog.put("备份直链上传规则失败", it) }
            }
            BookCover.getConfig()?.let {
                FileUtils.createFileIfNotExist(workPath + File.separator + BookCover.configFileName)
                    .writeText(GSON.toJson(it))
            }
            exportSourceRuntime(workPath)
            currentCoroutineContext().ensureActive()
            appCtx.getSharedPreferences(workPath, "config")?.let { sp ->
                val edit = sp.edit()
                appCtx.defaultSharedPreferences.all.forEach { (key, value) ->
                    if (BackupConfig.keyIsNotIgnore(key)) {
                        when (key) {
                            PreferKey.webDavPassword, PreferKey.s3SecretKey, PreferKey.s3SessionToken -> {
                                edit.putString(key, aes.runCatching {
                                    encryptBase64(value.toString())
                                }.getOrDefault(value.toString()))
                            }

                            PreferKey.s3Containers -> {
                                edit.putString(key, S3ContainerManager.toEncryptedBackupJson(aes) ?: value.toString())
                            }

                            else -> when (value) {
                                is Int -> edit.putInt(key, value)
                                is Boolean -> edit.putBoolean(key, value)
                                is Long -> edit.putLong(key, value)
                                is Float -> edit.putFloat(key, value)
                                is String -> edit.putString(key, value)
                                is Set<*> -> edit.putStringSet(
                                    key,
                                    value.mapNotNull { it?.toString() }.toSet()
                                )
                            }
                        }
                    }
                }
                edit.commit()
            }
            currentCoroutineContext().ensureActive()
            appCtx.getSharedPreferences(workPath, "videoConfig")?.let { sp ->
                sp.edit(commit = true) {
                    appCtx.getSharedPreferences(VIDEO_PREF_NAME, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                        when (value) {
                            is Int -> putInt(key, value)
                            is Boolean -> putBoolean(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is String -> putString(key, value)
                        }
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            val zipFileName = getNowZipFileName()
            val paths = arrayListOf(*backupFileNames)
            for (i in 0 until paths.size) {
                paths[i] = workPath + File.separator + paths[i]
            }
            File(workPath, bookCharacterAvatarsDirName).takeIf { it.exists() }?.let { paths.add(it.absolutePath) }
            File(workPath, advancedTitlePackagesDirName).takeIf { it.exists() }?.let { paths.add(it.absolutePath) }
            File(workPath, bubblePackagesDirName).takeIf { it.exists() }?.let { paths.add(it.absolutePath) }
            File(workPath, io.legado.app.help.book.highlight.HighlightRules.BACKUP_DIR)
                .takeIf { it.exists() }?.let { paths.add(it.absolutePath) }
            File(workPath, io.legado.app.help.reader.ReaderAssets.BACKUP_DIR)
                .takeIf { it.exists() }?.let { paths.add(it.absolutePath) }
            // 打包前按恢复端的安全上限检查文件数量与大小，避免生成无法恢复的备份包
            val policy = BackupArchivePolicy()
            val stats = measureBackupEntries(paths)
            check(stats.entries <= policy.maxEntries) {
                "备份文件数量(${stats.entries})超过恢复上限(${policy.maxEntries})"
            }
            check(stats.maxEntryBytes <= policy.maxEntryBytes) {
                "备份中存在超过恢复上限(${policy.maxEntryBytes}字节)的单个文件"
            }
            check(stats.totalBytes <= policy.maxTotalBytes) {
                "备份内容总大小超过恢复上限"
            }
            val zipParent = tmpZip.parentFile
            val requiredSpace = maxOf(policy.reservedFreeBytes / 2, stats.totalBytes / 3)
            check((zipParent?.usableSpace ?: 0L) > requiredSpace) { "存储空间不足，无法创建备份压缩包" }
            FileUtils.delete(tmpZip.absolutePath)
            val backupFileName = if (AppConfig.onlyLatestBackup) {
                "backup.zip"
            } else {
                zipFileName
            }
            if (ZipUtils.zipFiles(paths, tmpZip.absolutePath)) {
                FileUtils.delete(zipFilePath)
                tmpZip.copyTo(File(zipFilePath), overwrite = true)
                when {
                    path.isNullOrBlank() -> {
                        copyBackup(context.getExternalFilesDir(null)!!, backupFileName)
                    }

                    path.isContentScheme() -> {
                        copyBackup(context, path.toUri(), backupFileName)
                    }

                    else -> {
                        copyBackup(File(path), backupFileName)
                    }
                }
                if (uploadCloud) {
                    val cloudType = if (uploadWebDavFallback) CloudStorageType.WEBDAV else AppCloudStorage.type
                    AppLog.put("Upload cloud backup: ${cloudType.name} $zipFileName")
                    if (uploadWebDavFallback) {
                        AppCloudStorage.backupToWebDav(zipFileName)
                    } else {
                        AppCloudStorage.backup(zipFileName)
                    }
                    AppLog.put("Cloud backup finished: ${cloudType.name} $zipFileName")
                }
                LocalConfig.lastBackup = System.currentTimeMillis()
                LogUtils.d(TAG, "备份完成")
            } else {
                throw NoStackTraceException("创建备份压缩包失败")
            }
        } finally {
            // 失败时也清理未写完的暂存目录与压缩包
            FileUtils.delete(workPath)
            FileUtils.delete(tmpZip.absolutePath)
            FileUtils.delete(zipFilePath)
        }
        currentCoroutineContext().ensureActive()
        ReadBookConfig.getAllPicBgStr().map {
            if (it.contains(File.separator)) {
                File(it)
            } else {
                appCtx.externalFiles.getFile("bg", it)
            }
        }.let {
            AppCloudStorage.upBgs(it.toTypedArray())
        }
    }

    private fun exportSourceRuntime(path: String) {
        if (BackupConfig.ignoreSourceRuntime) return
        val sourceCaches = appDb.cacheDao.getSourceRuntimeCaches()
        val valueCaches = sourceCaches.filter { it.key.startsWith("v_") }
        val entries = ArrayList<Pair<String, BaseSource>>()
        appDb.bookSourceDao.all.forEach { entries.add("bookSource" to it) }
        appDb.rssSourceDao.all.forEach { entries.add("rssSource" to it) }
        appDb.httpTTSDao.all.forEach { entries.add("httpTts" to it) }
        // 书源 key 可能互为前缀（如 https://a 与 https://a/b）：
        // 按 key 从长到短匹配变量归属，避免前缀相同的书源互相认领对方的变量
        val sourceKeys = entries.map { it.second.getKey() }.distinct().sortedByDescending { it.length }
        fun ownerOf(cacheKey: String): String? =
            sourceKeys.firstOrNull { key -> cacheKey.startsWith("v_${key}_") }
        val valuesByOwner = HashMap<String, MutableList<io.legado.app.data.entities.Cache>>()
        valueCaches.forEach { cache ->
            val owner = ownerOf(cache.key) ?: return@forEach
            valuesByOwner.getOrPut(owner) { ArrayList() }.add(cache)
        }
        val file = File(path, "sourceRuntime.json")
        var itemCount = 0
        file.outputStream().buffered().use { output ->
            JsonWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { writer ->
                writer.beginObject()
                writer.name("version").value(1)
                writer.name("items").beginArray()
                entries.forEach { (sourceType, source) ->
                    val item = buildSourceRuntimeItem(sourceType, source, valuesByOwner[source.getKey()].orEmpty())
                    if (item != null) {
                        GSON.toJson(item, SourceRuntimeBackupItem::class.java, writer)
                        itemCount++
                    }
                }
                writer.endArray()
                writer.endObject()
            }
        }
        if (itemCount == 0) {
            file.delete()
        }
    }

    private fun buildSourceRuntimeItem(
        sourceType: String,
        source: BaseSource,
        sourceCaches: List<io.legado.app.data.entities.Cache>
    ): SourceRuntimeBackupItem? {
        val loginInfo = source.getLoginInfo()?.let { raw ->
            GSON.fromJsonObject<HashMap<String, String>>(raw).getOrNull()?.toMap()
        }
        val sourceVariable = source.getVariable().takeIf { it.isNotBlank() }
        val sourceValues = linkedMapOf<String, String>()
        val sourceValueDeadlines = linkedMapOf<String, Long>()
        val prefix = "v_${source.getKey()}_"
        sourceCaches.forEach { cache ->
            val value = cache.value ?: return@forEach
            val name = cache.key.removePrefix(prefix)
            sourceValues[name] = value
            if (cache.deadline > 0L) {
                sourceValueDeadlines[name] = cache.deadline
            }
        }
        if (loginInfo == null && sourceVariable == null && sourceValues.isEmpty()) {
            return null
        }
        return SourceRuntimeBackupItem(
            sourceType = sourceType,
            sourceKey = source.getKey(),
            loginInfo = loginInfo,
            sourceVariable = sourceVariable,
            sourceValues = sourceValues,
            sourceValueDeadlines = sourceValueDeadlines
        )
    }

    private fun exportBookCharacterAvatars(path: String) {
        val sourceDir = appCtx.externalFiles.getFile("bookCharacters", "avatars")
        if (!sourceDir.exists() || !sourceDir.isDirectory) {
            return
        }
        val targetDir = File(path, bookCharacterAvatarsDirName)
        sourceDir.listFiles()?.takeIf { it.isNotEmpty() } ?: return
        kotlin.runCatching {
            copyDir(sourceDir, targetDir)
        }.onFailure {
            AppLog.put("备份角色头像出错\n${it.localizedMessage}", it)
        }
    }

    private fun exportVisualResourcePackages(path: String) {
        io.legado.app.help.reader.ReaderAssets.store.backupTo(
            File(path, io.legado.app.help.reader.ReaderAssets.BACKUP_DIR)
        )
        io.legado.app.help.book.highlight.HighlightRules.store.backupTo(
            File(path, io.legado.app.help.book.highlight.HighlightRules.BACKUP_DIR)
        )
        io.legado.app.help.book.highlight.ReadMarkStore.backupTo(
            File(path, "readMarks")
        )
        AdvancedTitlePackageManager.exportPackagesTo(
            File(path, advancedTitlePackagesDirName)
        )
        copyPackageDirectories(
            BubblePackageManager.rootDir,
            File(path, bubblePackagesDirName)
        ) { name -> name !in setOf("temp", "remote_cache", BubblePackageManager.BUILTIN_DIR_NAME) }
    }

    /**
     * 素材库（readerAssets/files）与高亮规则（highlightRules/assets）按内容 sha256 命名，
     * 两边都存在的同一张图片在备份包里只保留素材库的一份，恢复时高亮规则回退引用素材库。
     */
    private fun dedupeSharedVisualAssets(path: String) {
        val readerFiles = File(File(path, io.legado.app.help.reader.ReaderAssets.BACKUP_DIR), "files")
        val ruleAssets = File(File(path, io.legado.app.help.book.highlight.HighlightRules.BACKUP_DIR), "assets")
        if (!readerFiles.isDirectory || !ruleAssets.isDirectory) return
        ruleAssets.listFiles()?.forEach { asset ->
            if (!asset.isFile) return@forEach
            val shared = File(readerFiles, asset.name)
            if (shared.isFile && shared.length() == asset.length()) {
                asset.delete()
            }
        }
    }

    private fun copyPackageDirectories(
        sourceRoot: File,
        targetRoot: File,
        include: (String) -> Boolean
    ) {
        sourceRoot.listFiles()
            ?.filter { it.isDirectory && include(it.name) }
            .orEmpty()
            .forEach { directory ->
                copyDir(directory, File(targetRoot, directory.name))
            }
    }

    private fun copyDir(source: File, target: File) {
        if (!target.exists()) {
            target.mkdirs()
        }
        source.listFiles()?.forEach { file ->
            val targetFile = File(target, file.name)
            if (file.isDirectory) {
                copyDir(file, targetFile)
            } else {
                targetFile.parentFile?.mkdirs()
                file.copyTo(targetFile, overwrite = true)
            }
        }
    }

    /** 分页读取后逐条写出 JSON 数组，避免一次性把所有书签/书源/阅读记录读进内存。 */
    private suspend fun writePagedToJson(
        fileName: String,
        path: String,
        fetchPage: (limit: Int, offset: Int) -> List<Any>
    ) {
        currentCoroutineContext().ensureActive()
        withContext(IO) {
            val file = FileUtils.createFileIfNotExist(path + File.separator + fileName)
            var total = 0
            file.outputStream().buffered().use { output ->
                JsonWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { writer ->
                    writer.beginArray()
                    var offset = 0
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val page = fetchPage(BACKUP_PAGE_SIZE, offset)
                        if (page.isEmpty()) break
                        page.forEach { GSON.toJson(it, it.javaClass, writer) }
                        total += page.size
                        offset += page.size
                        if (page.size < BACKUP_PAGE_SIZE) break
                    }
                    writer.endArray()
                }
            }
            LogUtils.d(TAG, "阅读备份 $fileName 列表大小 $total 写入大小 ${file.length()}")
        }
    }

    private data class BackupEntryStats(
        val entries: Int,
        val maxEntryBytes: Long,
        val totalBytes: Long
    )

    private fun measureBackupEntries(paths: List<String>): BackupEntryStats {
        var entries = 0
        var maxEntryBytes = 0L
        var totalBytes = 0L
        fun visit(file: File) {
            if (file.isDirectory) {
                file.listFiles()?.forEach { visit(it) }
            } else if (file.isFile) {
                entries++
                val size = file.length()
                if (size > maxEntryBytes) maxEntryBytes = size
                totalBytes += size
            }
        }
        paths.forEach { visit(File(it)) }
        return BackupEntryStats(entries, maxEntryBytes, totalBytes)
    }

    private suspend fun writeListToJson(list: List<Any>, fileName: String, path: String) {
        currentCoroutineContext().ensureActive()
        withContext(IO) {
            if (list.isNotEmpty()) {
                LogUtils.d(TAG, "阅读备份 $fileName 列表大小 ${list.size}")
                val file = FileUtils.createFileIfNotExist(path + File.separator + fileName)
                file.outputStream().buffered().use {
                    GSON.writeToOutputStream(it, list)
                }
                LogUtils.d(TAG, "阅读备份 $fileName 写入大小 ${file.length()}")
            } else {
                LogUtils.d(TAG, "阅读备份 $fileName 列表为空")
            }
        }
    }

    private suspend fun writeBookshelfToJson(path: String) {
        currentCoroutineContext().ensureActive()
        withContext(IO) {
            val bookUrls = appDb.bookDao.allBookUrls
            if (bookUrls.isEmpty()) {
                LogUtils.d(TAG, "Backup bookshelf.json list is empty")
                return@withContext
            }
            LogUtils.d(TAG, "Backup bookshelf.json list size ${bookUrls.size}")
            val file = FileUtils.createFileIfNotExist(path + File.separator + "bookshelf.json")
            file.outputStream().buffered().use { output ->
                JsonWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { writer ->
                    writer.beginArray()
                    bookUrls.chunked(50).forEach { chunk ->
                        currentCoroutineContext().ensureActive()
                        appDb.bookDao.getBooksSafe(chunk, chunkSize = 50).forEach { book ->
                            GSON.toJson(book, book.javaClass, writer)
                        }
                    }
                    writer.endArray()
                }
            }
            LogUtils.d(TAG, "Backup bookshelf.json written size ${file.length()}")
        }
    }

    @Throws(Exception::class)
    @Suppress("SameParameterValue")
    private fun copyBackup(context: Context, uri: Uri, fileName: String) {
        val treeDoc = DocumentFile.fromTreeUri(context, uri)!!
        treeDoc.findFile(fileName)?.delete()
        val fileDoc = treeDoc.createFile("", fileName)
            ?: throw NoStackTraceException("创建文件失败")
        val outputS = fileDoc.openOutputStream()
            ?: throw NoStackTraceException("打开OutputStream失败")
        outputS.use {
            FileInputStream(zipFilePath).use { inputS ->
                inputS.copyTo(outputS)
            }
        }
    }

    @Throws(Exception::class)
    @Suppress("SameParameterValue")
    private fun copyBackup(rootFile: File, fileName: String) {
        FileInputStream(File(zipFilePath)).use { inputS ->
            val file = FileUtils.createFileIfNotExist(rootFile, fileName)
            FileOutputStream(file).use { outputS ->
                inputS.copyTo(outputS)
            }
        }
    }

    fun clearCache() {
        FileUtils.delete(backupPath)
        FileUtils.delete(zipFilePath)
        FileUtils.delete(workRoot.absolutePath)
    }
}
