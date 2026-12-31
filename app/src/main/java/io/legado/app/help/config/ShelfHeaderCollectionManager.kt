package io.legado.app.help.config

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.Keep
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getFile
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.normalizeFileName
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.putPrefString
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 阅读YU：书架轮播图图集。与封面图集一样按「一套一套」管理，
 * 日/夜各自独立选一套；一套可含多张图片，默认显示该套第一张有效图片。
 */
object ShelfHeaderCollectionManager {

    const val NONE_ID = "__none__"
    const val DEFAULT_MAX_HEIGHT_DP = 240
    const val MIN_MAX_HEIGHT_DP = 80
    const val MAX_MAX_HEIGHT_DP = 400
    const val DEFAULT_WIDTH_PERCENT = 100
    const val MIN_WIDTH_PERCENT = 40
    const val MAX_WIDTH_PERCENT = 100
    const val MAX_FIT_HEIGHT_DP = 420
    // 阅读YU：书架顶部「书封 / 书脊」高度（控制封面/书脊尺寸，托盘宽度不变）
    const val DEFAULT_TOP_HEIGHT_DP = 150
    const val MIN_TOP_HEIGHT_DP = 96
    const val MAX_TOP_HEIGHT_DP = 280
    const val DEFAULT_TRAY_CUSTOM_COLOR = 0xFF8A6A45.toInt()

    private const val indexFileName = "collections.json"
    private const val packageFileName = "collection.json"
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "bmp", "img")

    val rootDir: File
        get() = appCtx.externalFiles.getFile("shelfHeaderCollections").apply { mkdirs() }

    private val tempDir: File
        get() = rootDir.getFile("temp").apply { mkdirs() }

    private fun typeDir(isNight: Boolean): File {
        return rootDir.getFile(if (isNight) "night" else "day").apply { mkdirs() }
    }

    private fun indexFile(isNight: Boolean): File {
        return typeDir(isNight).getFile(indexFileName)
    }

    fun load(isNight: Boolean): List<Collection> {
        val file = indexFile(isNight)
        if (!file.isFile) return emptyList()
        return GSON.fromJsonObject<CollectionList>(file.readText())
            .getOrDefault(CollectionList())
            .collections
            .sortedByDescending { it.updatedAt }
    }

    fun get(isNight: Boolean, id: String?): Collection? {
        if (id.isNullOrBlank()) return null
        return load(isNight).firstOrNull { it.id == id }
    }

    fun selectedCollectionId(isNight: Boolean): String? {
        val key = if (isNight) PreferKey.shelfHeaderCollectionNight else PreferKey.shelfHeaderCollectionDay
        return appCtx.getPrefString(key)?.takeIf { it.isNotBlank() && it != NONE_ID }
    }

    fun isExplicitlyDisabled(isNight: Boolean): Boolean {
        val key = if (isNight) PreferKey.shelfHeaderCollectionNight else PreferKey.shelfHeaderCollectionDay
        return appCtx.getPrefString(key) == NONE_ID
    }

    private fun imageIndexKey(isNight: Boolean): String {
        return if (isNight) PreferKey.shelfHeaderImageIndexNight else PreferKey.shelfHeaderImageIndexDay
    }

    fun currentImageIndex(isNight: Boolean): Int {
        return appCtx.getPrefInt(imageIndexKey(isNight), 0).coerceAtLeast(0)
    }

    fun setSelected(isNight: Boolean, collectionId: String?) {
        val key = if (isNight) PreferKey.shelfHeaderCollectionNight else PreferKey.shelfHeaderCollectionDay
        appCtx.putPrefString(key, collectionId.orEmpty())
        appCtx.putPrefInt(imageIndexKey(isNight), 0)
    }

    private fun availableImages(isNight: Boolean): List<String> {
        val id = selectedCollectionId(isNight) ?: return emptyList()
        return get(isNight, id)?.images?.filter { File(it).isFile }.orEmpty()
    }

    /** 当前日/夜模式下应当显示的轮播图路径；无绑定或明确关闭时返回 null。 */
    fun currentImage(isNight: Boolean): String? {
        val images = availableImages(isNight)
        if (images.isEmpty()) return null
        return images[currentImageIndex(isNight) % images.size]
    }

    /** 书架页点击轮播图时切换到本套的下一张，并记住当前位置。 */
    fun nextImage(isNight: Boolean): String? {
        val images = availableImages(isNight)
        if (images.isEmpty()) return null
        val next = (currentImageIndex(isNight) + 1) % images.size
        appCtx.putPrefInt(imageIndexKey(isNight), next)
        return images[next]
    }

    fun localEntryForKit(isNight: Boolean, refId: String, name: String): Collection? {
        return load(isNight).firstOrNull { it.id == refId || it.dirName == refId || it.name == name }
    }

    fun collectionDir(collection: Collection): File {
        return typeDir(collection.isNight).getFile(collection.dirName)
    }

    /** 书架顶部「书封 / 书脊」高度（dp）：调小后书籍变小、能多显示几本，托盘宽度不变。 */
    fun topHeightDp(): Int {
        return appCtx.getPrefInt(PreferKey.shelfTopHeightDp, DEFAULT_TOP_HEIGHT_DP)
            .coerceIn(MIN_TOP_HEIGHT_DP, MAX_TOP_HEIGHT_DP)
    }

    fun setTopHeightDp(value: Int) {
        appCtx.putPrefInt(
            PreferKey.shelfTopHeightDp,
            value.coerceIn(MIN_TOP_HEIGHT_DP, MAX_TOP_HEIGHT_DP)
        )
    }

    /** 托盘自定义色（记住上次选的自定义颜色，方便再次打开取色器）。 */
    fun trayCustomColor(): Int {
        return appCtx.getPrefInt(PreferKey.shelfTopTrayCustomColor, DEFAULT_TRAY_CUSTOM_COLOR)
    }

    fun setTrayCustomColor(value: Int) {
        appCtx.putPrefInt(PreferKey.shelfTopTrayCustomColor, value)
    }

    fun maxHeightDp(): Int {
        return appCtx.getPrefInt(PreferKey.shelfHeaderMaxHeightDp, DEFAULT_MAX_HEIGHT_DP)
            .coerceIn(MIN_MAX_HEIGHT_DP, MAX_MAX_HEIGHT_DP)
    }

    fun setMaxHeightDp(value: Int) {
        appCtx.putPrefInt(
            PreferKey.shelfHeaderMaxHeightDp,
            value.coerceIn(MIN_MAX_HEIGHT_DP, MAX_MAX_HEIGHT_DP)
        )
    }

    fun widthPercent(): Int {
        return appCtx.getPrefInt(PreferKey.shelfHeaderWidthPercent, DEFAULT_WIDTH_PERCENT)
            .coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT)
    }

    fun setWidthPercent(value: Int) {
        appCtx.putPrefInt(
            PreferKey.shelfHeaderWidthPercent,
            value.coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT)
        )
    }

    /** 按原图比例显示：宽度由宽度百分比决定，高度按当前图片自身比例计算（日夜各用各的图）。 */
    fun fitRatio(): Boolean {
        return appCtx.getPrefBoolean(PreferKey.shelfHeaderFitRatio, true)
    }

    fun setFitRatio(value: Boolean) {
        appCtx.putPrefBoolean(PreferKey.shelfHeaderFitRatio, value)
    }

    /** 读取原图宽高比（高 / 宽），失败返回 null。 */
    fun imageAspect(path: String): Float? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
        val w = options.outWidth
        val h = options.outHeight
        if (w <= 0 || h <= 0) return null
        return h.toFloat() / w.toFloat()
    }

    fun maxHeightPx(context: Context): Int {
        val density = context.resources.displayMetrics.density
        return (maxHeightDp() * density).roundToInt()
    }

    /**
     * 读取图片原始宽高，按最大宽度与最大高度等比缩放，保证图片完整显示、不裁切。
     * 返回 (显示宽度px, 显示高度px)，受 maxWidthPx 与 maxHeightPx 同时约束。
     */
    fun fittedSize(path: String, maxWidthPx: Int, maxHeightPx: Int): Pair<Int, Int>? {
        if (maxWidthPx <= 0 || maxHeightPx <= 0) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
        val imageWidth = options.outWidth
        val imageHeight = options.outHeight
        if (imageWidth <= 0 || imageHeight <= 0) return null
        val scale = minOf(maxWidthPx / imageWidth.toFloat(), maxHeightPx / imageHeight.toFloat())
        val width = (imageWidth * scale).roundToInt().coerceIn(1, maxWidthPx)
        val height = (imageHeight * scale).roundToInt().coerceIn(1, maxHeightPx)
        return width to height
    }

    suspend fun create(name: String, isNight: Boolean): Collection = withContext(IO) {
        val cleanName = name.trim().ifBlank { if (isNight) "夜间书架轮播图" else "日间书架轮播图" }
        val collection = Collection(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            dirName = uniqueDirName(isNight, cleanName.normalizeFileName().ifBlank { System.currentTimeMillis().toString() }),
            isNight = isNight,
            updatedAt = System.currentTimeMillis()
        )
        collectionDir(collection).mkdirs()
        saveIndex(isNight, load(isNight) + collection)
        collection
    }

    suspend fun rename(collection: Collection, name: String): Collection = withContext(IO) {
        val next = collection.copy(
            name = name.trim().ifBlank { collection.name },
            updatedAt = System.currentTimeMillis()
        )
        saveIndex(collection.isNight, load(collection.isNight).map { if (it.id == next.id) next else it })
        next
    }

    suspend fun addImages(context: Context, collection: Collection, uris: List<Uri>): Collection = withContext(IO) {
        val dir = collectionDir(collection).apply { mkdirs() }
        val added = arrayListOf<String>()
        uris.forEachIndexed { index, uri ->
            val ext = resolveExtension(context, uri)
            val file = uniqueFile(dir, "${System.currentTimeMillis()}_${index}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }
            if (file.exists() && file.length() > 0L) {
                added.add(file.absolutePath)
            } else {
                file.delete()
            }
        }
        update(collection.copy(
            images = (collection.images + added).distinct(),
            updatedAt = System.currentTimeMillis()
        ))
    }

    suspend fun deleteImage(collection: Collection, imagePath: String): Collection = withContext(IO) {
        if (imagePath !in collection.images) return@withContext collection
        val nextImages = collection.images.filterNot { it == imagePath }
        runCatching {
            val dir = collectionDir(collection).canonicalFile
            val image = File(imagePath).canonicalFile
            if (image.isFile && image.path.startsWith(dir.path + File.separator)) {
                image.delete()
            }
        }
        update(collection.copy(images = nextImages, updatedAt = System.currentTimeMillis()))
    }

    suspend fun update(collection: Collection): Collection = withContext(IO) {
        val list = load(collection.isNight).toMutableList()
        val index = list.indexOfFirst { it.id == collection.id }
        if (index >= 0) list[index] = collection else list.add(collection)
        saveIndex(collection.isNight, list)
        collection
    }

    suspend fun delete(collection: Collection) = withContext(IO) {
        val isNight = collection.isNight
        saveIndex(isNight, load(isNight).filterNot { it.id == collection.id || it.dirName == collection.dirName })
        FileUtils.delete(collectionDir(collection), deleteRootDir = true)
        clearSelectedIfNeeded(collection)
    }

    suspend fun exportZip(collection: Collection): File = withContext(IO) {
        val packageDir = tempDir.getFile("export_${collection.dirName}_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        val imagesDir = packageDir.getFile("images").apply { mkdirs() }
        val packagedImages = collection.images.mapNotNull { path ->
            val source = File(path)
            if (!source.isFile) return@mapNotNull null
            val target = uniqueFile(imagesDir, source.name.normalizeFileName().ifBlank { "image_${System.currentTimeMillis()}.${source.extension}" })
            source.copyTo(target, overwrite = true)
            "images/${target.name}"
        }
        if (packagedImages.isEmpty()) {
            FileUtils.delete(packageDir, deleteRootDir = true)
            throw IllegalArgumentException(appCtx.getString(R.string.cover_collection_no_images_to_export))
        }
        File(packageDir, packageFileName).writeText(GSON.toJson(collection.copy(images = packagedImages)))
        val zipFile = tempDir.getFile("${collection.dirName}.zip")
        if (zipFile.exists()) zipFile.delete()
        if (!ZipUtils.zipFile(packageDir, zipFile) || !zipFile.isFile || zipFile.length() <= 0L) {
            FileUtils.delete(packageDir, deleteRootDir = true)
            throw IllegalStateException(appCtx.getString(R.string.cover_collection_export_failed_simple))
        }
        FileUtils.delete(packageDir, deleteRootDir = true)
        zipFile
    }

    suspend fun importZip(zipFile: File, fallbackIsNight: Boolean): Collection = withContext(IO) {
        val unzipDir = tempDir.getFile("import_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            ZipUtils.unZipToPath(zipFile, unzipDir)
            val packageFile = unzipDir.walkTopDown().firstOrNull { it.isFile && it.name == packageFileName }
            val packageRoot = packageFile?.parentFile ?: unzipDir
            val raw = packageFile
                ?.let { GSON.fromJsonObject<Collection>(it.readText()).getOrNull() }
                ?: Collection(
                    name = zipFile.nameWithoutExtension.ifBlank { "书架轮播图" },
                    isNight = fallbackIsNight,
                    updatedAt = System.currentTimeMillis()
                )
            val isNight = raw.isNight.takeIf { packageFile != null } ?: fallbackIsNight
            val baseName = raw.name.ifBlank { zipFile.nameWithoutExtension.ifBlank { "书架轮播图" } }
            val baseDirName = raw.dirName.ifBlank { baseName.normalizeFileName() }
                .ifBlank { "shelf_header_${System.currentTimeMillis()}" }
            val dirName = uniqueDirName(isNight, baseDirName)
            val targetDir = typeDir(isNight).getFile(dirName)
            targetDir.mkdirs()
            val imagesDir = targetDir.getFile("images").apply { mkdirs() }
            val candidates = if (packageFile != null) {
                raw.images.mapNotNull { value ->
                    val file = File(value)
                    if (file.isAbsolute) file else File(packageRoot, value)
                }
            } else {
                unzipDir.walkTopDown().filter { it.isFile && it.extension.lowercase() in imageExtensions }.toList()
            }
            val images = candidates.mapNotNull { source ->
                if (!source.isFile || source.extension.lowercase() !in imageExtensions) return@mapNotNull null
                val target = uniqueFile(imagesDir, source.name.normalizeFileName().ifBlank { "image_${System.currentTimeMillis()}.${source.extension}" })
                source.copyTo(target, overwrite = true)
                target.absolutePath
            }
            if (images.isEmpty()) {
                FileUtils.delete(targetDir, deleteRootDir = true)
                throw IllegalArgumentException(appCtx.getString(R.string.cover_collection_zip_no_images))
            }
            val collection = raw.copy(
                id = UUID.randomUUID().toString(),
                name = baseName,
                dirName = dirName,
                isNight = isNight,
                images = images,
                updatedAt = System.currentTimeMillis()
            )
            saveIndex(isNight, load(isNight) + collection)
            collection
        } finally {
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    private fun saveIndex(isNight: Boolean, collections: List<Collection>) {
        val file = indexFile(isNight)
        file.parentFile?.mkdirs()
        file.writeText(GSON.toJson(CollectionList(collections)))
    }

    private fun clearSelectedIfNeeded(collection: Collection) {
        val key = if (collection.isNight) PreferKey.shelfHeaderCollectionNight else PreferKey.shelfHeaderCollectionDay
        if (appCtx.getPrefString(key) == collection.id) {
            appCtx.putPrefString(key, "")
        }
    }

    private fun uniqueDirName(isNight: Boolean, preferred: String): String {
        val clean = preferred.normalizeFileName().ifBlank { "shelf_header_${System.currentTimeMillis()}" }
        val existing = load(isNight).mapTo(hashSetOf()) { it.dirName }
        if (clean !in existing && !typeDir(isNight).getFile(clean).exists()) return clean
        var index = 1
        while (true) {
            val candidate = "${clean}_$index"
            if (candidate !in existing && !typeDir(isNight).getFile(candidate).exists()) return candidate
            index++
        }
    }

    private fun uniqueFile(dir: File, preferredName: String): File {
        val clean = preferredName.normalizeFileName().ifBlank { "image_${System.currentTimeMillis()}.jpg" }
        val base = clean.substringBeforeLast('.', clean)
        val suffix = clean.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
        var file = File(dir, clean)
        var index = 1
        while (file.exists()) {
            file = File(dir, "${base}_$index$suffix")
            index++
        }
        return file
    }

    private fun resolveExtension(context: Context, uri: Uri): String {
        val last = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        if (last in imageExtensions) return last!!
        val type = context.contentResolver.getType(uri).orEmpty()
        return when {
            type.contains("png", true) -> "png"
            type.contains("webp", true) -> "webp"
            type.contains("bmp", true) -> "bmp"
            else -> "jpg"
        }
    }

    @Keep
    private data class CollectionList(
        val collections: List<Collection> = emptyList()
    )

    @Keep
    data class Collection(
        val id: String = "",
        val name: String = "",
        val dirName: String = "",
        val isNight: Boolean = false,
        val images: List<String> = emptyList(),
        val updatedAt: Long = 0L
    )
}
