package io.legado.app.ui.widget.compose

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import io.legado.app.help.book.highlight.ReadMark
import io.legado.app.help.book.highlight.ReadMarkStore
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.showDialogFragment

/** 阅读YU：划线与想法分开编辑。 */
class ReadMarkComposeDialog : ComposeDialogFragment() {
    override val dialogSize: AppDialogSize = AppDialogSize.Wide

    private var onSave: ((String, String, String) -> Unit)? = null
    private var onDelete: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                androidx.compose.runtime.LaunchedEffect(onSave, onDelete) {
                    if (onSave == null && onDelete == null) dismissAllowingStateLoss()
                }
                val style = rememberAppDialogStyle()
                var color by rememberSaveable {
                    mutableStateOf(args.getString(ARG_COLOR) ?: ReadMark.COLORS.first())
                }
                var lineStyle by rememberSaveable {
                    mutableStateOf(args.getString(ARG_STYLE) ?: ReadMark.STYLES.first())
                }
                var note by rememberSaveable {
                    mutableStateOf(args.getString(ARG_NOTE).orEmpty())
                }
                val quote = args.getString(ARG_QUOTE).orEmpty()
                val canDelete = args.getBoolean(ARG_CAN_DELETE)
                val isIdea = args.getString(ARG_MODE) == "idea"
                AppDialogFrame(
                    title = if (isIdea) (if (canDelete) "编辑想法" else "写想法")
                    else (if (canDelete) "编辑划线" else "划线"),
                    message = quote.take(160),
                    content = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!isIdea) {
                                Text("线条样式", color = style.secondaryText, fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ReadMark.STYLES.forEachIndexed { index, value ->
                                        val selected = lineStyle == value
                                        Text(
                                            text = ReadMark.STYLE_NAMES[index],
                                            color = if (selected) Color.White else style.primaryText,
                                            fontSize = 13.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(style.actionRadius))
                                                .background(if (selected) style.accent else style.fieldSurface)
                                                .clickable { lineStyle = value }
                                                .padding(vertical = 10.dp)
                                        )
                                    }
                                }
                                Text("线条颜色", color = style.secondaryText, fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ReadMark.COLORS.forEach { value ->
                                        val selected = color == value
                                        Spacer(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color(android.graphics.Color.parseColor(value)))
                                                .border(
                                                    width = if (selected) 3.dp else 1.dp,
                                                    color = if (selected) style.primaryText else Color.Transparent,
                                                    shape = CircleShape
                                                )
                                                .clickable { color = value }
                                        )
                                    }
                                }
                            }
                            if (isIdea) OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("想法内容", fontSize = 13.sp) },
                                minLines = 3,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = style.primaryText,
                                    unfocusedTextColor = style.primaryText,
                                    focusedBorderColor = style.accent,
                                    unfocusedBorderColor = style.stroke,
                                    focusedLabelColor = style.accent,
                                    unfocusedLabelColor = style.secondaryText
                                )
                            )
                        }
                    },
                    actions = {
                        if (canDelete) {
                            Text(
                                text = if (isIdea) "删除想法" else "删除划线",
                                color = style.danger,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(style.actionRadius))
                                    .clickable {
                                        val callback = onDelete
                                        dismissAllowingStateLoss()
                                        callback?.invoke()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        Text(
                            text = "取消",
                            color = style.secondaryText,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(style.actionRadius))
                                .clickable { dismissAllowingStateLoss() }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                        Text(
                            text = "保存",
                            color = style.accent,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(style.actionRadius))
                                .clickable {
                                    val callback = onSave
                                    dismissAllowingStateLoss()
                                    callback?.invoke(color, lineStyle, if (isIdea) note.trim() else "")
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                )
            }
        }
    }

    companion object {
        private const val ARG_QUOTE = "quote"
        private const val ARG_COLOR = "color"
        private const val ARG_STYLE = "style"
        private const val ARG_NOTE = "note"
        private const val ARG_CAN_DELETE = "canDelete"
        private const val ARG_MODE = "mode"

        fun create(
            quote: String,
            color: String = ReadMark.COLORS.first(),
            style: String = ReadMark.STYLES.first(),
            note: String = "",
            canDelete: Boolean = false,
            mode: String = "underline",
            onSave: (String, String, String) -> Unit,
            onDelete: (() -> Unit)? = null
        ): ReadMarkComposeDialog = ReadMarkComposeDialog().apply {
            arguments = bundleOf(
                ARG_QUOTE to quote, ARG_COLOR to color, ARG_STYLE to style,
                ARG_NOTE to note, ARG_CAN_DELETE to canDelete, ARG_MODE to mode
            )
            this.onSave = onSave
            this.onDelete = onDelete
        }

        fun createUnderline(
            quote: String,
            color: String = ReadMark.COLORS.first(),
            style: String = ReadMark.STYLES.first(),
            canDelete: Boolean = false,
            onSave: (String, String) -> Unit,
            onDelete: (() -> Unit)? = null
        ): ReadMarkComposeDialog = create(
            quote = quote, color = color, style = style, canDelete = canDelete, mode = "underline",
            onSave = { c, s, _ -> onSave(c, s) }, onDelete = onDelete
        )

        fun createIdea(
            quote: String,
            note: String = "",
            canDelete: Boolean = false,
            onSave: (String) -> Unit,
            onDelete: (() -> Unit)? = null
        ): ReadMarkComposeDialog = create(
            quote = quote, note = note, canDelete = canDelete, mode = "idea",
            onSave = { _, _, n -> onSave(n) }, onDelete = onDelete
        )

        /** 点击已有划线或想法文字时，按类型打开对应编辑框。 */
        fun open(activity: AppCompatActivity, mark: ReadMark, onChanged: () -> Unit) {
            val dialog = if (mark.effectiveKind == "idea") {
                createIdea(
                    quote = mark.quote,
                    note = mark.note,
                    canDelete = true,
                    onSave = { note ->
                        ReadMarkStore.put(mark.copy(note = note))
                        onChanged()
                    },
                    onDelete = {
                        ReadMarkStore.delete(mark.id, mark.bookUrl)
                        onChanged()
                    }
                )
            } else {
                createUnderline(
                    quote = mark.quote,
                    color = mark.color,
                    style = mark.style,
                    canDelete = true,
                    onSave = { color, style ->
                        ReadMarkStore.put(mark.copy(color = color, style = style, note = ""))
                        onChanged()
                    },
                    onDelete = {
                        ReadMarkStore.delete(mark.id, mark.bookUrl)
                        onChanged()
                    }
                )
            }
            activity.showDialogFragment(dialog)
        }
    }
}
