package io.legado.app.help

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.compressPreservingAlpha
import io.legado.app.utils.preferredCoverExtension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicInteger

object CoverThumbnailCache {

    private const val thumbWidth = 240
    private const val thumbHeight = 320
    private const val dirName = "cover_thumbs_v2"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tempSeq = AtomicInteger(0)
    private val pngEnd = byteArrayOf(
        0, 0, 0, 0, 0x49, 0x45, 0x4E, 0x44,
        0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
    )

    private fun file(context: Context, key: String?, extension: String): File? {
        if (key.isNullOrBlank()) return null
        val dir = File(context.cacheDir, dirName)
        return File(dir, "${MD5Utils.md5Encode(key)}.$extension")
    }

    fun existing(context: Context, key: String?): File? {
        if (key.isNullOrBlank()) return null
        return listOf("png", "jpg")
            .asSequence()
            .mapNotNull { file(context, key, it) }
            .firstOrNull { candidate ->
                // 阅读YU：残缺缩略图会让 Glide 只解码出封面顶部一条，这里按文件尾标记剔除。
                if (isCompleteThumbnail(candidate)) true
                else {
                    runCatching { candidate.delete() }
                    false
                }
            }
    }

    /** JPEG 必须以 EOI(FF D9) 结尾，PNG 必须以 IEND 块结尾，否则是写了一半的残缺文件。 */
    private fun isCompleteThumbnail(file: File): Boolean {
        if (!file.exists() || file.length() <= 64L) return false
        return runCatching {
            val tail = RandomAccessFile(file, "r").use { raf ->
                val len = minOf(raf.length(), 16L).toInt()
                raf.seek(raf.length() - len)
                ByteArray(len).also { raf.readFully(it) }
            }
            when (file.extension.lowercase()) {
                "jpg", "jpeg" -> tail.size >= 2 &&
                    tail[tail.size - 2] == 0xFF.toByte() && tail[tail.size - 1] == 0xD9.toByte()
                "png" -> tail.size >= pngEnd.size &&
                    tail.copyOfRange(tail.size - pngEnd.size, tail.size).contentEquals(pngEnd)
                else -> true
            }
        }.getOrDefault(false)
    }

    fun saveAsync(context: Context, key: String?, drawable: Drawable) {
        val cacheKey = key?.takeIf { it.isNotBlank() } ?: return
        val source = (drawable as? BitmapDrawable)?.bitmap ?: return
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return
        // 阅读YU：必须在调用线程同步拷贝。Glide 请求结束后会把 source 放回 BitmapPool
        // 复用或回收，协程里再读它会写出残缺甚至别的书的缩略图并永久缓存。
        val copy = runCatching { source.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        val appContext = context.applicationContext
        scope.launch {
            try {
                saveBitmap(appContext, cacheKey, copy)
            } finally {
                copy.recycle()
            }
        }.invokeOnCompletion { runCatching { copy.recycle() } }
    }

    fun saveBlocking(context: Context, key: String?, drawable: Drawable) {
        val cacheKey = key?.takeIf { it.isNotBlank() } ?: return
        val source = (drawable as? BitmapDrawable)?.bitmap ?: return
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return
        val copy = runCatching { source.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        try {
            saveBitmap(context.applicationContext, cacheKey, copy)
        } finally {
            copy.recycle()
        }
    }

    private fun saveBitmap(context: Context, key: String, source: Bitmap) {
        val thumb = runCatching {
            if (source.width == thumbWidth && source.height == thumbHeight) source
            else Bitmap.createScaledBitmap(source, thumbWidth, thumbHeight, true)
        }.getOrNull() ?: return
        var temp: File? = null
        try {
            val extension = thumb.preferredCoverExtension()
            val target = file(context, key, extension) ?: return
            if (isCompleteThumbnail(target)) return
            val dir = target.parentFile ?: return
            dir.mkdirs()
            // 阅读YU：先写临时文件再原子替换，避免并发加载同一封面时读到半截文件。
            val candidate = File(dir, "${target.name}.tmp_${Process.myPid()}_${tempSeq.incrementAndGet()}")
            temp = candidate
            FileOutputStream(candidate).use { out ->
                if (!thumb.compressPreservingAlpha(out, 86)) return
            }
            if (!candidate.renameTo(target)) {
                if (target.exists()) target.delete()
                if (!candidate.renameTo(target)) return
            }
            temp = null
        } finally {
            if (thumb !== source) runCatching { thumb.recycle() }
            temp?.let { runCatching { it.delete() } }
        }
    }
}
