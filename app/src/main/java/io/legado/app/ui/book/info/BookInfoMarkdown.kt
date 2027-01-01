package io.legado.app.ui.book.info

import android.content.Context
import android.graphics.drawable.Drawable
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.RequestManager
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.help.glide.OkHttpModelLoader
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.AsyncDrawable
import io.noties.markwon.image.glide.GlideImagesPlugin

internal fun createBookInfoMarkwon(context: Context, sourceUrl: String, imageMaxWidth: Int): Markwon {
    return Markwon.builder(context)
        .usePlugin(GlideImagesPlugin.create(BookInfoIntroImageStore(Glide.with(context), sourceUrl, imageMaxWidth)))
        .usePlugin(HtmlPlugin.create())
        .usePlugin(TablePlugin.create(context))
        .build()
}

/** Request options belong to intro images, never to the shared Activity RequestManager. */
internal class BookInfoIntroImageStore(
    private val requestManager: RequestManager,
    sourceUrl: String,
    imageMaxWidth: Int
) : GlideImagesPlugin.GlideStore {
    private val baseOptions = RequestOptions()
        .encodeQuality(88)
        .set(OkHttpModelLoader.sourceOriginOption, sourceUrl)
    private val maxWidth = imageMaxWidth.coerceAtLeast(1)
    /** 记录每张简介图首次出现的顺序，同一地址重复出现时沿用同一分辨率、复用缓存结果。 */
    private val destinationOrder = HashMap<String, Int>()

    override fun load(drawable: AsyncDrawable): RequestBuilder<Drawable> =
        load(drawable.destination)

    internal fun load(destination: String): RequestBuilder<Drawable> {
        val ordinal = synchronized(destinationOrder) {
            destinationOrder.getOrPut(destination) { destinationOrder.size }
        }
        // 靠后的预览图逐步降低解码分辨率，减少多图简介同时占用的内存
        val decodeWidth = when {
            ordinal < 6 -> maxWidth
            ordinal < 16 -> (maxWidth * 3 / 4).coerceAtLeast(1)
            else -> (maxWidth / 2).coerceAtLeast(1)
        }
        return requestManager.load(destination)
            .apply(baseOptions.clone().override(decodeWidth))
    }

    override fun cancel(target: Target<*>) {
        requestManager.clear(target)
    }
}
