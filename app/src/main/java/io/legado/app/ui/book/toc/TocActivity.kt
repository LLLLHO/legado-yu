package io.legado.app.ui.book.toc

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import io.legado.app.constant.EventBus
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ActivityChapterListBinding
import io.legado.app.help.book.highlight.ReadMark
import io.legado.app.help.book.isVideo
import io.legado.app.model.ReadBook
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.bookmark.BookmarkDialog
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.toc.rule.TxtTocRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.observeEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 目录
 */
class TocActivity : VMBaseActivity<ActivityChapterListBinding, TocViewModel>(),
    TxtTocRuleDialog.CallBack {

    override val binding by viewBinding(ActivityChapterListBinding::inflate)
    override val viewModel by viewModels<TocViewModel>()

    private val waitDialog by lazy { WaitDialog(this) }
    private var cacheRefreshTick = mutableIntStateOf(0)
    private var contentRefreshTick = mutableIntStateOf(0)
    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                1 -> viewModel.saveBookmark(uri)
                2 -> viewModel.saveBookmarkMd(uri)
                3 -> viewModel.saveReadMarks(uri, "underline", false)
                4 -> viewModel.saveReadMarks(uri, "underline", true)
                5 -> viewModel.saveReadMarks(uri, "idea", false)
                6 -> viewModel.saveReadMarks(uri, "idea", true)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val bookUrl = intent.getStringExtra("bookUrl").orEmpty()
        if (bookUrl.isNotBlank()) {
            viewModel.initBook(bookUrl)
        }
        binding.composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeView.setContent {
            TocComposeScreen(
                bookUrl = bookUrl,
                contentRefreshTick = contentRefreshTick.intValue,
                cacheRefreshTick = cacheRefreshTick.intValue,
                viewModel = viewModel,
                onBack = { finish() },
                onBookLoaded = { book ->
                    viewModel.bookData.value = book
                },
                onOpenChapter = ::openChapter,
                onEditBookmark = ::editBookmark,
                onShowTocRule = { book ->
                    showDialogFragment(TxtTocRuleDialog(book?.tocUrl ?: viewModel.bookData.value?.tocUrl))
                },
                onUpdateToc = ::upBookAndToc,
                onExportBookmark = {
                    exportDir.launch { requestCode = 1 }
                },
                onExportBookmarkMd = {
                    exportDir.launch { requestCode = 2 }
                },
                onExportUnderline = {
                    exportDir.launch { requestCode = 3 }
                },
                onExportUnderlineMd = {
                    exportDir.launch { requestCode = 4 }
                },
                onExportIdea = {
                    exportDir.launch { requestCode = 5 }
                },
                onExportIdeaMd = {
                    exportDir.launch { requestCode = 6 }
                },
                onShareMark = ::shareMark,
                onShowLog = {
                    showDialogFragment<AppLogDialog>()
                }
            )
        }
    }

    override fun observeLiveBus() {
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, _) ->
            if (book.bookUrl == viewModel.bookUrl) {
                cacheRefreshTick.intValue++
            }
        }
    }

    override fun onResume() {
        super.onResume()
        contentRefreshTick.intValue++
    }

    override fun onTocRegexDialogResult(tocRegex: String) {
        viewModel.bookData.value?.let { book ->
            book.tocUrl = tocRegex
            upBookAndToc(book)
        }
    }

    private fun upBookAndToc(book: Book) {
        waitDialog.show()
        viewModel.upBookTocRule(book) {
            waitDialog.dismiss()
            contentRefreshTick.intValue++
            if (ReadBook.book == book) {
                if (it == null) {
                    ReadBook.upMsg(null)
                } else {
                    ReadBook.upMsg("LoadTocError:${it.localizedMessage}")
                }
            }
        }
    }

    private fun editBookmark(bookmark: Bookmark, position: Int) {
        showDialogFragment(BookmarkDialog(bookmark, position))
    }

    /** 阅读YU：长按划线/想法后沿用正文选区的摘录分享模板。 */
    private fun shareMark(mark: ReadMark) {
        val text = if (mark.effectiveKind == "idea" && mark.note.isNotBlank()) {
            "「${mark.quote}」\n\n想法：${mark.note}"
        } else mark.quote
        startActivity(Intent(this, ReadBookActivity::class.java)
            .putExtra("bookUrl", viewModel.bookUrl)
            .putExtra("shareNoteQuote", text)
            .putExtra("shareNoteChapter", mark.chapterName)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }

    private fun openChapter(book: Book, chapterList: List<BookChapter>, bookChapter: BookChapter) {
        if (book.isVideo) {
            val volumes = chapterList.filter { it.isVolume }
            var chapterInVolumeIndex = 0
            var durVolumeIndex = 0
            if (volumes.isNotEmpty()) {
                for ((index, volume) in volumes.reversed().withIndex()) {
                    val first = bookChapter.index
                    if (volume.index < first) {
                        chapterInVolumeIndex = first - volume.index - 1
                        durVolumeIndex = volumes.size - index - 1
                        break
                    } else if (volume.index == first) {
                        chapterInVolumeIndex = 0
                        durVolumeIndex = volumes.size - index - 1
                        break
                    }
                }
            } else {
                chapterInVolumeIndex = bookChapter.index
            }
            setResult(
                RESULT_OK, Intent()
                    .putExtra("index", bookChapter.index)
                    .putExtra("chapterChanged", bookChapter.index != book.durChapterIndex)
                    .putExtra("chapterUrl", bookChapter.url)
                    .putExtra("chapterStartFragmentId", bookChapter.startFragmentId.orEmpty())
                    .putExtra("durVolumeIndex", durVolumeIndex)
                    .putExtra("chapterInVolumeIndex", chapterInVolumeIndex)
            )
            finish()
            return
        }
        setResult(
            RESULT_OK, Intent()
                .putExtra("index", bookChapter.index)
                .putExtra("chapterChanged", bookChapter.index != book.durChapterIndex)
                .putExtra("chapterUrl", bookChapter.url)
                .putExtra("chapterStartFragmentId", bookChapter.startFragmentId.orEmpty())
        )
        finish()
    }
}
