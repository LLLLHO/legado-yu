package io.legado.app.ui.book.read.config

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import com.jaredrummler.android.colorpicker.ColorPickerDialog
import com.jaredrummler.android.colorpicker.ColorPickerDialogListener
import androidx.lifecycle.lifecycleScope
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayout
import com.google.gson.Gson
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityHighlightRuleEditBinding
import io.legado.app.help.book.highlight.HighlightCssTuner
import io.legado.app.help.book.highlight.HighlightDocument
import io.legado.app.help.book.highlight.HighlightMatcher
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.help.book.highlight.HighlightStyle
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.utils.dpToPx
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeMultiChoiceDialog
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream

class HighlightRuleEditActivity : BaseActivity<ActivityHighlightRuleEditBinding>(), ColorPickerDialogListener {
    override val binding by viewBinding(ActivityHighlightRuleEditBinding::inflate)
    private var rule = HighlightRule()
    private var loaded = false
    private var saving = false
    private var selectingAsset = false
    private var cssExpanded = false
    private var moreExpanded = false
    private var tuneExpanded = false
    private var syncingTune = false
    private var syncingCanvas = false
    private var canvasBitmap: Bitmap? = null
    private var canvasAssetId: String? = null
    private var previewJob: Job? = null
    private var autoPreviewJob: Job? = null
    private var assetLabelJob: Job? = null
    private var pendingFont: String? = null
    private var pendingImage: String? = null
    private var templateIds: List<String> = emptyList()
    private val presets = listOf(
        "“[^“”]+”", "「[^「」]+」", "『[^『』]+』", "\"[^\"]+\"",
        "（[^（）]+）", "\\([^()]+\\)", "【[^【】]+】", "\\[[^\\]]+\\]",
        "《[^《》]+》", "〈[^〈〉]+〉", "‘[^‘’]+’", "'[^']+'", "\\{[^{}]+\\}"
    )
    private val presetSymbols = listOf("“”", "「」", "『』", "\"\"", "（）", "()", "【】", "[]", "《》", "〈〉", "‘’", "''", "{}")
    private val fontPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            pendingFont = result.data?.getStringExtra("assetId")
            applyAssetSelection()
        }
    }
    private val imagePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            pendingImage = result.data?.getStringExtra("assetId")
            applyAssetSelection()
        }
    }
    private val editingId get() = intent.getStringExtra("id")
    private val types = listOf("textColor", "background", "underline", "doubleLine", "wavyLine", "strikethrough")
    private val typeLabels = listOf("文字上色", "背景上色", "下划线", "双下划线", "波浪线", "删除线")
    private val colors = listOf("accent", "red", "orange", "yellow", "green", "teal", "blue", "purple", "pink", "brown", "gray")
    private val colorLabels = listOf("阅读强调色", "红色", "橙色", "黄色", "绿色", "青色", "蓝色", "紫色", "粉色", "棕色", "灰色")
    private val colorSwatches = listOf(
        "#008577", "#dc2626", "#c65d10", "#927000", "#15803d", "#0f766e",
        "#2563eb", "#9333ea", "#db2777", "#795548", "#6b7280", "#ffffff", "#222222"
    )
    private val swatchNames = listOf("阅读强调色", "红色", "橙色", "黄色", "绿色", "青色",
        "蓝色", "紫色", "粉色", "棕色", "灰色", "白色", "深色")

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        if (pendingFont == null) pendingFont = savedInstanceState?.getString("pendingFont")
        if (pendingImage == null) pendingImage = savedInstanceState?.getString("pendingImage")
        cssExpanded = savedInstanceState?.getBoolean("cssExpanded") ?: false
        moreExpanded = savedInstanceState?.getBoolean("moreExpanded") ?: false
        tuneExpanded = savedInstanceState?.getBoolean("tuneExpanded") ?: false
        binding.root.applyUiBodyTypefaceDeep(uiTypeface())
        updateEnabled()
        val accentButtons = listOf(binding.btnPreset, binding.btnType, binding.btnColor, binding.btnPreview,
            binding.btnFont, binding.btnImage, binding.btnTemplate, binding.btnCssToggle, binding.btnFontMinus,
            binding.btnFontPlus, binding.btnMoreToggle, binding.btnTuneToggle, binding.btnCanvasContent,
            binding.btnCanvasSlice)
        accentButtons.forEach {
            it.background = UiCorner.actionSelector(themeCardColorOrDefault(), themeMutedColorOrDefault(), UiCorner.actionRadius(this))
            it.setTextColor(accentColor)
        }
        binding.llColorRow.background = UiCorner.actionSelector(
            themeCardColorOrDefault(), themeMutedColorOrDefault(), UiCorner.actionRadius(this))
        applyThemeTextColors(accentButtons.toSet())
        applyCssExpanded()
        applyMoreExpanded()
        binding.btnPreset.setOnClickListener {
            if (!loaded || saving) return@setOnClickListener
            showSymbolChipDialog()
        }
        binding.btnMoreToggle.setOnClickListener {
            moreExpanded = !moreExpanded
            applyMoreExpanded()
        }
        bindCanvas()
        applyCanvasModeUi(binding.nineSliceCanvas.mode)
        binding.btnCssToggle.setOnClickListener {
            cssExpanded = !cssExpanded
            applyCssExpanded()
        }
        binding.btnTuneToggle.setOnClickListener {
            tuneExpanded = !tuneExpanded
            applyTuneExpanded()
        }
        binding.btnTemplate.setOnClickListener { if (loaded && !saving) showTemplatePicker() }
        binding.btnType.setOnClickListener {
            if (loaded && !saving) showComposeChoiceListDialog(getString(R.string.highlight_rule_type), typeLabels) {
                applyBasicStyle(types[it])
            }
        }
        binding.llColorRow.setOnClickListener { if (loaded && !saving) showTextColorDialog() }
        binding.btnPreview.setOnClickListener { preview() }
        binding.btnFont.setOnClickListener {
            if (loaded && !saving) fontPicker.launch(Intent(this, ReaderAssetManageActivity::class.java)
                .putExtra("pickKind", "font").putExtra("selectedId", ReaderAssetReferences.selectedFont(binding.etCss.text.toString())))
        }
        binding.btnImage.setOnClickListener {
            if (loaded && !saving) imagePicker.launch(Intent(this, ReaderAssetManageActivity::class.java)
                .putExtra("pickKind", "image").putExtra("selectedId", rule.asset))
        }
        listOf(binding.cbDayEnabled, binding.cbNightEnabled, binding.cbGlobal, binding.cbRegex,
            binding.cbMultiline, binding.cbTitle, binding.cbStyled).forEach { box ->
            box.setOnUserCheckedChangeListener { if (loaded) schedulePreview() }
        }
        binding.etKeyword.doAfterTextChanged {
            if (loaded) {
                updatePresetButton()
                schedulePreview()
            }
        }
        binding.etSample.doAfterTextChanged { if (loaded) schedulePreview() }
        binding.etCss.doAfterTextChanged {
            if (loaded && !syncingTune) {
                updateButtons()
                refreshTuner()
                schedulePreview()
            }
        }
        bindTuner()
        binding.preview.settings.apply {
            javaScriptEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
        }
        binding.preview.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val resource = runCatching {
                    if (request.method != "GET" && request.method != "HEAD") null
                    else if (request.url.host == "highlight-preview.epub.local")
                        HighlightRules.resource(request.url.path.orEmpty().removePrefix("/"), request.method == "HEAD")
                    else ReaderAssets.resource(request.url.toString(), request.method == "HEAD")
                }.getOrNull()
                return resource?.let { WebResourceResponse(it.mimeType, it.encoding, it.statusCode, it.reasonPhrase, it.headers, it.stream) }
                    ?: WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
            }
        }
        lifecycleScope.launch {
            try {
                val saved = savedInstanceState?.getString("draft")
                rule = if (saved != null) Gson().fromJson(saved, HighlightRule::class.java) else {
                    val id = editingId
                    if (id == null) HighlightRule() else withContext(Dispatchers.IO) {
                        HighlightRules.store.all().find { it.id == id }
                            ?: error("此高亮规则已被删除，请返回管理页刷新")
                    }
                }
                binding.run {
                    etName.setText(rule.name)
                    etGroup.setText(rule.groupName)
                    etKeyword.setText(rule.keyword)
                    etCss.setText(rule.styleCssText)
                    cbDayEnabled.isChecked = rule.dayEnabled
                    cbNightEnabled.isChecked = rule.nightEnabled
                    cbGlobal.isChecked = rule.global
                    cbRegex.isChecked = rule.isRegex
                    cbMultiline.isChecked = rule.isMultiline
                    cbTitle.isChecked = rule.titleOnly
                    cbStyled.isChecked = rule.applyToStyledBooks
                    etSample.setText(savedInstanceState?.getString("sample") ?: getString(R.string.highlight_rule_sample_text))
                }
                templateIds = rule.templateIds.orEmpty()
                loaded = true
                updateEnabled()
                updateButtons()
                refreshTuner()
                applyAssetSelection()
                loadCanvasBitmap(rule.asset)
                preview(showError = false)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            }
        }
    }

    private fun applyCssExpanded() {
        binding.llAdvancedCss.visibility = if (cssExpanded) View.VISIBLE else View.GONE
        binding.btnCssToggle.text = getString(R.string.highlight_rule_css_toggle) + if (cssExpanded) "  ▾" else "  ▸"
        applyTuneExpanded()
    }

    private fun applyTuneExpanded() {
        val hasCss = binding.etCss.text?.toString().isNullOrBlank() == false
        binding.btnTuneToggle.visibility = if (hasCss) View.VISIBLE else View.GONE
        binding.llStyleTune.visibility = if (hasCss && tuneExpanded) View.VISIBLE else View.GONE
        binding.btnTuneToggle.text = getString(R.string.highlight_rule_style_tune) + if (tuneExpanded) "  ▾" else "  ▸"
    }

    /** Keep secondary labels readable in both day and night themes. */
    private fun applyThemeTextColors(accentButtons: Set<TextView>) {
        val muted = secondaryTextColor
        fun walk(view: View) {
            if (view is TextView && view !is EditText && view !is CompoundButton && view !in accentButtons) {
                view.setTextColor(muted)
            }
            if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
        walk(binding.llContent)
    }

    private fun applyMoreExpanded() {
        binding.llMore.visibility = if (moreExpanded) View.VISIBLE else View.GONE
        binding.btnMoreToggle.text = getString(R.string.highlight_rule_more) + if (moreExpanded) "  ▾" else "  ▸"
    }

    private fun keywordTokens(): List<String> = binding.etKeyword.text.toString()
        .split('|', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    /** Symbol presets are alternation branches of one regex, joined by "|", never newlines. */
    private fun togglePreset(regex: String, enable: Boolean) {
        val raw = binding.etKeyword.text.toString()
        val next = if (enable) {
            val base = raw.trim().trimEnd('|', '\n').trimEnd()
            if (base.isEmpty()) regex else "$base|$regex"
        } else {
            raw.replace(
                Regex("(?:^|[|\\n])\\s*" + Regex.escape(regex) + "(?=\\s*(?:[|\\n]|$))"), ""
            ).trim().trim('|', '\n').trim().replace(Regex("[|\\n]{2,}"), "|").trim('|')
        }
        binding.etKeyword.setText(next)
        if (keywordTokens().any { it in presets }) binding.cbRegex.isChecked = true
    }

    private fun showSymbolChipDialog() {
        val active = presets.indices.filter { presets[it] in keywordTokens() }.toMutableSet()
        val radius = UiCorner.actionRadius(this)
        val flex = FlexboxLayout(this).apply {
            flexWrap = FlexWrap.WRAP
            setPadding(12.dpToPx(), 8.dpToPx(), 12.dpToPx(), 4.dpToPx())
        }
        fun renderChips() {
            flex.removeAllViews()
            presets.indices.forEach { index ->
                val selected = index in active
                val chip = TextView(this).apply {
                    text = presetSymbols[index]
                    gravity = android.view.Gravity.CENTER
                    textSize = 15f
                    setPadding(12.dpToPx(), 8.dpToPx(), 12.dpToPx(), 8.dpToPx())
                    isSelected = selected
                    background = UiCorner.actionSelector(
                        themeCardColorOrDefault(), accentColor, radius
                    )
                    setTextColor(if (selected) Color.WHITE else accentColor)
                    setOnClickListener {
                        if (index in active) active.remove(index) else active.add(index)
                        togglePreset(presets[index], index in active)
                        updatePresetButton()
                        renderChips()
                        schedulePreview()
                    }
                }
                flex.addView(chip, FlexboxLayout.LayoutParams(
                    FlexboxLayout.LayoutParams.WRAP_CONTENT, FlexboxLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(4.dpToPx(), 4.dpToPx(), 4.dpToPx(), 4.dpToPx()) })
            }
        }
        renderChips()
        AlertDialog.Builder(this)
            .setTitle(R.string.highlight_rule_symbol_title)
            .setView(flex)
            .setPositiveButton(R.string.highlight_rule_done, null)
            .show()
    }

    private fun currentCssColor(): String? =
        HighlightCssTuner.value(binding.etCss.text?.toString().orEmpty(), "color")
            ?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("{") }

    private fun parseHexColor(raw: String?): Int? {
        val text = raw?.trim().orEmpty()
        if (text.startsWith("#")) {
            val hex = text.removePrefix("#")
            if (hex.length == 3) {
                val r = hex[0].toString().repeat(2).toIntOrNull(16) ?: return null
                val g = hex[1].toString().repeat(2).toIntOrNull(16) ?: return null
                val b = hex[2].toString().repeat(2).toIntOrNull(16) ?: return null
                return Color.rgb(r, g, b)
            }
            if (hex.length == 6) {
                val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                return Color.rgb(r, g, b)
            }
        }
        val rgb = Regex("rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)", RegexOption.IGNORE_CASE).find(text)
            ?: return null
        return Color.rgb(
            rgb.groupValues[1].toInt().coerceIn(0, 255),
            rgb.groupValues[2].toInt().coerceIn(0, 255),
            rgb.groupValues[3].toInt().coerceIn(0, 255)
        )
    }

    private fun setColorDot(color: Int) {
        binding.colorDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(1.dpToPx(), secondaryTextColor)
        }
    }

    private fun showTextColorDialog() {
        val palette = HighlightRules.palette()
        val entries = listOf(palette.accent) + colorSwatches.drop(1)
        val names = listOf(getString(R.string.highlight_rule_color_follow)) + swatchNames.drop(1)
        val radius = UiCorner.actionRadius(this)
        val flex = FlexboxLayout(this).apply {
            flexWrap = FlexWrap.WRAP
            setPadding(14.dpToPx(), 12.dpToPx(), 14.dpToPx(), 8.dpToPx())
        }
        entries.indices.forEach { index ->
            val hex = entries[index]
            val color = parseHexColor(hex) ?: accentColor
            val swatch = View(this).apply {
                layoutParams = FlexboxLayout.LayoutParams(34.dpToPx(), 34.dpToPx()).apply {
                    setMargins(6.dpToPx(), 6.dpToPx(), 6.dpToPx(), 6.dpToPx())
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(1.dpToPx(), secondaryTextColor)
                }
                setOnClickListener {
                    if (index == 0) {
                        rule = rule.copy(styleColorType = "accent")
                        applyCssColor(null)
                    } else {
                        rule = rule.copy(styleColorType = colors.getOrNull(index) ?: "custom")
                        applyCssColor(hex)
                    }
                    colorDialog?.dismiss()
                }
            }
            swatch.contentDescription = names.getOrElse(index) { hex }
            flex.addView(swatch)
        }
        val custom = TextView(this).apply {
            text = getString(R.string.highlight_rule_custom_color)
            textSize = 14f
            setTextColor(accentColor)
            setPadding(10.dpToPx(), 10.dpToPx(), 10.dpToPx(), 10.dpToPx())
            background = UiCorner.actionSelector(themeCardColorOrDefault(), themeMutedColorOrDefault(), radius)
            setOnClickListener {
                colorDialog?.dismiss()
                val picker = ColorPickerDialog.newBuilder()
                    .setDialogId(2027)
                    .setColor(parseHexColor(currentCssColor()) ?: accentColor)
                    .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
                    .setAllowPresets(false)
                    .setShowAlphaSlider(false)
                    .setShowColorShades(true)
                    .create()
                picker.setColorPickerDialogListener(this@HighlightRuleEditActivity)
                picker.show(supportFragmentManager, "highlightTextColor")
            }
        }
        flex.addView(custom, FlexboxLayout.LayoutParams(
            FlexboxLayout.LayoutParams.WRAP_CONTENT, FlexboxLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(6.dpToPx(), 6.dpToPx(), 6.dpToPx(), 6.dpToPx()) })
        colorDialog = AlertDialog.Builder(this)
            .setTitle(R.string.highlight_rule_text_color_title)
            .setView(flex)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private var colorDialog: AlertDialog? = null

    private fun applyCssColor(hex: String?) {
        val css = binding.etCss.text?.toString().orEmpty()
        val next = if (hex.isNullOrBlank()) {
            if (css.isBlank()) css else HighlightCssTuner.removeValue(css, "color")
        } else {
            HighlightCssTuner.setValue(css, "color", hex)
        }
        if (next != css) {
            syncingTune = true
            try {
                binding.etCss.setText(next)
            } finally {
                syncingTune = false
            }
            refreshTuner()
            updateAssetLabels()
            schedulePreview(120)
        }
        updateButtons()
    }

    /** Make the basic style controls actually affect imported rules with explicit CSS. */
    private fun applyBasicStyle(type: String) {
        rule = rule.copy(styleType = type)
        val css = binding.etCss.text?.toString().orEmpty()
        if (css.isBlank()) {
            updateButtons()
            schedulePreview()
            return
        }
        val hex = currentCssColor() ?: "#" + String.format(java.util.Locale.ROOT, "%06X",
            parseHexColor(HighlightStyle.color(rule.styleColorType, HighlightRules.palette())) ?: accentColor and 0xFFFFFF)
        var next = css
        listOf("text-decoration-line", "text-decoration-style", "text-decoration-color").forEach {
            next = HighlightCssTuner.removeValue(next, it)
        }
        when (type) {
            "textColor" -> {
                next = HighlightCssTuner.removeValue(next, "background-color")
                next = HighlightCssTuner.setValue(next, "color", hex)
            }
            "background" -> {
                next = HighlightCssTuner.setValue(next, "background-color", hex)
            }
            else -> {
                next = HighlightCssTuner.removeValue(next, "background-color")
                next = HighlightCssTuner.setValue(next, "text-decoration-line",
                    if (type == "strikethrough") "line-through" else "underline")
                next = HighlightCssTuner.setValue(next, "text-decoration-style", when (type) {
                    "doubleLine" -> "double"
                    "wavyLine" -> "wavy"
                    else -> "solid"
                })
                next = HighlightCssTuner.setValue(next, "text-decoration-color", hex)
            }
        }
        syncingTune = true
        try {
            binding.etCss.setText(next)
        } finally {
            syncingTune = false
        }
        updateButtons()
        refreshTuner()
        updateAssetLabels()
        schedulePreview(120)
    }

    override fun onColorSelected(dialogId: Int, color: Int) {
        if (dialogId != 2027) return
        rule = rule.copy(styleColorType = "custom")
        applyCssColor("#" + String.format(java.util.Locale.ROOT, "%06X", color and 0xFFFFFF))
    }

    override fun onDialogDismissed(dialogId: Int) = Unit

    /** Parse the nine-slice declaration, using the actual image size for imported 4-number rules. */
    private fun parseSpec(css: String = binding.etCss.text?.toString().orEmpty()): HighlightCssTuner.NineSlice? {
        val w = rule.imageWidth.takeIf { it > 0 }?.toDouble()
            ?: canvasBitmap?.width?.toDouble() ?: 0.0
        val h = rule.imageHeight.takeIf { it > 0 }?.toDouble()
            ?: canvasBitmap?.height?.toDouble() ?: 0.0
        return HighlightCssTuner.parseNineSlice(css, w, h)
    }

    private fun bindCanvas() {
        binding.btnCanvasContent.setOnClickListener { applyCanvasMode(HighlightNineSliceCanvas.Mode.CONTENT) }
        binding.btnCanvasSlice.setOnClickListener { applyCanvasMode(HighlightNineSliceCanvas.Mode.SLICE) }
        binding.nineSliceCanvas.onModeChanged = { applyCanvasModeUi(it) }
        binding.nineSliceCanvas.onSpecChanged = canvasSpec@{ spec ->
            if (syncingCanvas || !loaded || saving || selectingAsset) return@canvasSpec
            val css = binding.etCss.text?.toString().orEmpty()
            if (css.isBlank()) return@canvasSpec
            syncingTune = true
            syncingCanvas = true
            try {
                binding.etCss.setText(HighlightCssTuner.setNineSlice(css, spec))
            } finally {
                syncingTune = false
                syncingCanvas = false
            }
            refreshTuner()
            schedulePreview(120)
        }
        bindCanvasEdge(binding.etCanvasTop) { spec, value ->
            val gap = if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.SLICE) 1.0 else 2.0
            if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.CONTENT) {
                val c = (spec.content ?: return@bindCanvasEdge null).toMutableList()
                c[1] = value.coerceIn(0.0, c[3] - gap)
                spec.copy(content = c)
            } else spec.copy(stretch = listOf(spec.stretch[0], value.coerceIn(0.0, spec.stretch[3] - gap), spec.stretch[2], spec.stretch[3]))
        }
        bindCanvasEdge(binding.etCanvasRight) { spec, value ->
            val gap = if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.SLICE) 1.0 else 2.0
            val fromRight = (spec.width - value).coerceIn(gap, spec.width)
            if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.CONTENT) {
                val c = (spec.content ?: return@bindCanvasEdge null).toMutableList()
                c[2] = fromRight.coerceIn(c[0] + gap, spec.width)
                spec.copy(content = c)
            } else {
                val s = spec.stretch.toMutableList()
                s[2] = fromRight.coerceIn(s[0] + gap, spec.width)
                spec.copy(stretch = s)
            }
        }
        bindCanvasEdge(binding.etCanvasBottom) { spec, value ->
            val gap = if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.SLICE) 1.0 else 2.0
            val fromBottom = (spec.height - value).coerceIn(gap, spec.height)
            if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.CONTENT) {
                val c = (spec.content ?: return@bindCanvasEdge null).toMutableList()
                c[3] = fromBottom.coerceIn(c[1] + gap, spec.height)
                spec.copy(content = c)
            } else {
                val s = spec.stretch.toMutableList()
                s[3] = fromBottom.coerceIn(s[1] + gap, spec.height)
                spec.copy(stretch = s)
            }
        }
        bindCanvasEdge(binding.etCanvasLeft) { spec, value ->
            val gap = if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.SLICE) 1.0 else 2.0
            if (binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.CONTENT) {
                val c = (spec.content ?: return@bindCanvasEdge null).toMutableList()
                c[0] = value.coerceIn(0.0, c[2] - gap)
                spec.copy(content = c)
            } else spec.copy(stretch = listOf(value.coerceIn(0.0, spec.stretch[2] - gap), spec.stretch[1], spec.stretch[2], spec.stretch[3]))
        }
    }

    private fun bindCanvasEdge(edit: EditText, apply: (HighlightCssTuner.NineSlice, Double) -> HighlightCssTuner.NineSlice?) {
        edit.doAfterTextChanged { editable ->
            if (!loaded || saving || selectingAsset || syncingTune || syncingCanvas) return@doAfterTextChanged
            val value = editable?.toString()?.trim()?.toDoubleOrNull() ?: return@doAfterTextChanged
            val css = binding.etCss.text?.toString().orEmpty()
            val spec = parseSpec(css) ?: return@doAfterTextChanged
            val next = apply(spec, value) ?: return@doAfterTextChanged
            if (!HighlightCssTuner.valid(next)) return@doAfterTextChanged
            syncingTune = true
            syncingCanvas = true
            try {
                binding.etCss.setText(HighlightCssTuner.setNineSlice(css, next))
            } finally {
                syncingTune = false
                syncingCanvas = false
            }
            // Never rewrite the focused EditText while typing: setText resets the
            // cursor position, which reversed digits ("57" -> "75") and swallowed
            // backspaces. Sync any clamped display only after the field loses focus.
            binding.nineSliceCanvas.spec = next
            updateCanvasReadout(next)
            schedulePreview(120)
        }
        edit.setOnFocusChangeListener { _, focused ->
            if (!focused && loaded && !saving) parseSpec()?.let { syncCanvasEdges(it) }
        }
    }

    private fun applyCanvasMode(mode: HighlightNineSliceCanvas.Mode) {
        binding.nineSliceCanvas.mode = mode
        applyCanvasModeUi(mode)
        parseSpec()?.let { syncCanvasEdges(it) }
    }

    private fun applyCanvasModeUi(mode: HighlightNineSliceCanvas.Mode) {
        val radius = UiCorner.actionRadius(this)
        val contentOn = mode == HighlightNineSliceCanvas.Mode.CONTENT
        binding.btnCanvasContent.background = UiCorner.opaqueRounded(
            if (contentOn) accentColor else themeCardColorOrDefault(), radius)
        binding.btnCanvasContent.setTextColor(if (contentOn) Color.WHITE else accentColor)
        binding.btnCanvasSlice.background = UiCorner.opaqueRounded(
            if (!contentOn) accentColor else themeCardColorOrDefault(), radius)
        binding.btnCanvasSlice.setTextColor(if (!contentOn) Color.WHITE else accentColor)
    }

    private fun syncCanvasEdges(spec: HighlightCssTuner.NineSlice) {
        val contentMode = binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.CONTENT
        val c = spec.content ?: HighlightNineSliceCanvas.defaultContent(spec.width, spec.height)
        val edges = if (contentMode) {
            listOf(c[1], spec.width - c[2], spec.height - c[3], c[0])
        } else {
            val s = spec.stretch
            listOf(s[1], spec.width - s[2], spec.height - s[3], s[0])
        }
        fun setField(edit: EditText, text: String) {
            // A focused field is being edited; replacing its text here would
            // move the cursor and make numeric input unusable.
            if (!edit.isFocused && edit.text?.toString() != text) edit.setText(text)
        }
        syncingTune = true
        syncingCanvas = true
        try {
            setField(binding.etCanvasTop, HighlightCssTuner.fmt(edges[0]))
            setField(binding.etCanvasRight, HighlightCssTuner.fmt(edges[1]))
            setField(binding.etCanvasBottom, HighlightCssTuner.fmt(edges[2]))
            setField(binding.etCanvasLeft, HighlightCssTuner.fmt(edges[3]))
            updateCanvasReadout(spec)
        } finally {
            syncingTune = false
            syncingCanvas = false
        }
    }

    private fun updateCanvasReadout(spec: HighlightCssTuner.NineSlice) {
        val contentMode = binding.nineSliceCanvas.mode == HighlightNineSliceCanvas.Mode.CONTENT
        val c = spec.content ?: HighlightNineSliceCanvas.defaultContent(spec.width, spec.height)
        val w = (if (contentMode) c[2] - c[0] else spec.stretch[2] - spec.stretch[0]).toInt()
        val h = (if (contentMode) c[3] - c[1] else spec.stretch[3] - spec.stretch[1]).toInt()
        binding.tvCanvasReadout.text = getString(
            if (contentMode) R.string.highlight_rule_canvas_readout else R.string.highlight_rule_canvas_readout_slice,
            w, h)
    }

    private fun loadCanvasBitmap(assetId: String?) {
        if (assetId == null || (assetId == canvasAssetId && canvasBitmap != null)) return
        canvasAssetId = assetId
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    // Imported .red images live in the highlight store, not ReaderAssets.
                    val file = ReaderAssets.store.file(assetId) ?: HighlightRules.store.assetFile(assetId)
                        ?: return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    file.inputStream().use { BitmapFactory.decodeStream(it, null, bounds) }
                    val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1600)
                    file.inputStream().use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }.getOrNull()
            }
            if (!isDestroyed && canvasAssetId == assetId) {
                canvasBitmap = bmp
                binding.nineSliceCanvas.setBitmap(bmp)
                refreshTuner()
            }
        }
    }

    private fun updateEnabled() {
        if (isDestroyed) return
        binding.run {
            listOf(etName, etGroup, etKeyword, etCss, etSample, cbDayEnabled, cbNightEnabled, cbGlobal,
                cbRegex, cbMultiline, cbTitle, cbStyled, btnType, btnColor, btnPreview, btnFont, btnImage,
                btnTemplate, btnPreset, btnCssToggle, btnMoreToggle, btnTuneToggle, btnCanvasContent, btnCanvasSlice,
                etCanvasTop, etCanvasRight, etCanvasBottom, etCanvasLeft,
                etFontSize, etLetterSpacing, etLineHeight,
                btnFontMinus, btnFontPlus, etSliceX1, etSliceY1, etSliceX2, etSliceY2,
                etBoxLeft, etBoxTop, etBoxRight, etBoxBottom, etPadLeft, etPadTop, etPadRight, etPadBottom)
                .forEach { it.isEnabled = loaded && !saving && !selectingAsset }
        }
    }

    private fun updatePresetButton() {
        val count = presets.count { it in keywordTokens() }
        val label = if (count == 0) getString(R.string.highlight_rule_symbol_empty)
        else getString(R.string.highlight_rule_symbol) + " ($count)"
        binding.btnPreset.text = label + "  ▾"
    }

    private fun bindTuneEdit(edit: EditText, apply: (String, String) -> String?) {
        edit.doAfterTextChanged { editable ->
            if (!loaded || syncingTune) return@doAfterTextChanged
            val text = editable?.toString().orEmpty()
            patchTune { css -> apply(css, text) }
        }
    }

    private fun patchTune(transform: (String) -> String?) {
        if (!loaded || saving || selectingAsset || syncingTune) return
        val css = binding.etCss.text?.toString().orEmpty()
        if (css.isBlank()) return
        val patched = transform(css) ?: return
        if (patched == css) return
        syncingTune = true
        try {
            binding.etCss.setText(patched)
        } finally {
            syncingTune = false
        }
        updateAssetLabels()
        schedulePreview()
    }

    private fun patchSlice(css: String, update: (HighlightCssTuner.NineSlice) -> HighlightCssTuner.NineSlice?): String? {
        val spec = parseSpec(css) ?: return null
        val next = update(spec) ?: return null
        if (!HighlightCssTuner.valid(next)) return null
        return HighlightCssTuner.setNineSlice(css, next)
    }

    private fun patchPadding(css: String, property: String, raw: String): String? {
        val value = raw.trim()
        if (!HighlightCssTuner.isLength(value)) return null
        return HighlightCssTuner.setValue(css, property, value)
    }

    private fun stepFontSize(direction: Int) {
        if (!loaded || saving || selectingAsset || syncingTune) return
        val css = binding.etCss.text?.toString().orEmpty()
        if (css.isBlank()) return
        val (numberText, unitText) = HighlightCssTuner.splitLength(
            HighlightCssTuner.value(css, "font-size")?.takeIf { it.isNotBlank() } ?: "1em")
        val current = numberText.toDoubleOrNull() ?: 1.0
        val unit = unitText.ifEmpty { "em" }
        val step = when (unit) {
            "px" -> 1.0
            "%" -> 10.0
            else -> 0.1
        }
        val next = Math.round((current + direction * step) * 100.0) / 100.0
        if (next < 0.2 || next > 20.0) return
        binding.etFontSize.setText(HighlightCssTuner.fmt(next))
    }

    private fun bindTuner() {
        binding.btnFontMinus.setOnClickListener { stepFontSize(-1) }
        binding.btnFontPlus.setOnClickListener { stepFontSize(1) }
        bindTuneEdit(binding.etFontSize) { css, text ->
            val number = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            if (number <= 0.0 || number > 20.0) return@bindTuneEdit null
            val unit = HighlightCssTuner.splitLength(HighlightCssTuner.value(css, "font-size")).second.ifEmpty { "em" }
            HighlightCssTuner.setValue(css, "font-size", HighlightCssTuner.fmt(number) + unit)
        }
        bindTuneEdit(binding.etLetterSpacing) { css, text ->
            val raw = text.trim()
            if (raw.isEmpty()) return@bindTuneEdit null
            val (numberText, unitText) = HighlightCssTuner.splitLength(raw)
            val value = numberText.toDoubleOrNull() ?: return@bindTuneEdit null
            if (value < -50.0 || value > 50.0) return@bindTuneEdit null
            val unit = unitText.ifEmpty {
                HighlightCssTuner.splitLength(HighlightCssTuner.value(css, "letter-spacing")).second.ifEmpty { "px" }
            }
            HighlightCssTuner.setValue(css, "letter-spacing", HighlightCssTuner.fmt(value) + unit)
        }
        bindTuneEdit(binding.etLineHeight) { css, text ->
            val raw = text.trim()
            if (raw.isEmpty()) return@bindTuneEdit HighlightCssTuner.removeValue(css, "line-height")
            val (numberText, unitText) = HighlightCssTuner.splitLength(raw)
            val value = numberText.toDoubleOrNull() ?: return@bindTuneEdit null
            if (value < 0.2 || value > 20.0) return@bindTuneEdit null
            val unit = unitText.ifEmpty { "em" }
            HighlightCssTuner.setValue(css, "line-height", HighlightCssTuner.fmt(value) + unit)
        }
        bindTuneEdit(binding.etSliceX1) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { it.copy(stretch = listOf(value, it.stretch[1], it.stretch[2], it.stretch[3])) }
        }
        bindTuneEdit(binding.etSliceY1) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { it.copy(stretch = listOf(it.stretch[0], value, it.stretch[2], it.stretch[3])) }
        }
        bindTuneEdit(binding.etSliceX2) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { it.copy(stretch = listOf(it.stretch[0], it.stretch[1], value, it.stretch[3])) }
        }
        bindTuneEdit(binding.etSliceY2) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { it.copy(stretch = listOf(it.stretch[0], it.stretch[1], it.stretch[2], value)) }
        }
        bindTuneEdit(binding.etBoxLeft) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { spec ->
                val content = spec.content ?: HighlightNineSliceCanvas.defaultContent(spec.width, spec.height)
                spec.copy(content = listOf(value, content[1], content[2], content[3]))
            }
        }
        bindTuneEdit(binding.etBoxTop) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { spec ->
                val content = spec.content ?: HighlightNineSliceCanvas.defaultContent(spec.width, spec.height)
                spec.copy(content = listOf(content[0], value, content[2], content[3]))
            }
        }
        bindTuneEdit(binding.etBoxRight) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { spec ->
                val content = spec.content ?: HighlightNineSliceCanvas.defaultContent(spec.width, spec.height)
                spec.copy(content = listOf(content[0], content[1], spec.width - value, content[3]))
            }
        }
        bindTuneEdit(binding.etBoxBottom) { css, text ->
            val value = text.trim().toDoubleOrNull() ?: return@bindTuneEdit null
            patchSlice(css) { spec ->
                val content = spec.content ?: HighlightNineSliceCanvas.defaultContent(spec.width, spec.height)
                spec.copy(content = listOf(content[0], content[1], content[2], spec.height - value))
            }
        }
        bindTuneEdit(binding.etPadLeft) { css, text -> patchPadding(css, "padding-left", text) }
        bindTuneEdit(binding.etPadTop) { css, text -> patchPadding(css, "padding-top", text) }
        bindTuneEdit(binding.etPadRight) { css, text -> patchPadding(css, "padding-right", text) }
        bindTuneEdit(binding.etPadBottom) { css, text -> patchPadding(css, "padding-bottom", text) }
    }

    private fun refreshTuner() {
        if (isDestroyed) return
        val css = binding.etCss.text?.toString().orEmpty()
        val hasCss = css.isNotBlank()
        applyTuneExpanded()
        if (!hasCss) return
        syncingTune = true
        try {
            val font = HighlightCssTuner.splitLength(
                HighlightCssTuner.value(css, "font-size")?.takeIf { it.isNotBlank() } ?: "1em")
            binding.etFontSize.setText(font.first.ifEmpty { "1" })
            binding.tvFontUnit.text = font.second.ifEmpty { "em" }
            val spacing = HighlightCssTuner.splitLength(HighlightCssTuner.value(css, "letter-spacing"))
            binding.etLetterSpacing.setText(spacing.first)
            binding.tvLetterUnit.text = spacing.second.ifEmpty { "px" }
            val slice = parseSpec(css)
            val lineRaw = HighlightCssTuner.value(css, "line-height")?.takeIf { it.isNotBlank() }
            if (lineRaw != null) {
                val line = HighlightCssTuner.splitLength(lineRaw)
                binding.etLineHeight.setText(line.first)
                binding.tvLineUnit.text = line.second.ifEmpty { "em" }
            } else {
                val auto = slice?.let { HighlightCssTuner.contentLineHeight(it) }
                binding.etLineHeight.setText(auto?.let { HighlightCssTuner.fmt(it) } ?: "")
                binding.tvLineUnit.text = "em"
            }
            if (slice != null) {
                binding.llNineSlice.visibility = View.VISIBLE
                binding.llPadding.visibility = View.GONE
                val stretch = slice.stretch
                binding.etSliceX1.setText(HighlightCssTuner.fmt(stretch[0]))
                binding.etSliceY1.setText(HighlightCssTuner.fmt(stretch[1]))
                binding.etSliceX2.setText(HighlightCssTuner.fmt(stretch[2]))
                binding.etSliceY2.setText(HighlightCssTuner.fmt(stretch[3]))
                val content = slice.content ?: HighlightNineSliceCanvas.defaultContent(slice.width, slice.height)
                binding.llContentEdges.visibility = View.VISIBLE
                binding.etBoxLeft.setText(HighlightCssTuner.fmt(content[0]))
                binding.etBoxTop.setText(HighlightCssTuner.fmt(content[1]))
                binding.etBoxRight.setText(HighlightCssTuner.fmt(slice.width - content[2]))
                binding.etBoxBottom.setText(HighlightCssTuner.fmt(slice.height - content[3]))
            } else {
                binding.llNineSlice.visibility = View.GONE
                binding.llPadding.visibility = View.VISIBLE
                binding.etPadLeft.setText(HighlightCssTuner.padding(css, "left"))
                binding.etPadTop.setText(HighlightCssTuner.padding(css, "top"))
                binding.etPadRight.setText(HighlightCssTuner.padding(css, "right"))
                binding.etPadBottom.setText(HighlightCssTuner.padding(css, "bottom"))
            }
            val showCanvas = slice != null && canvasBitmap != null && rule.asset != null
            binding.llCanvasWrap.visibility = if (showCanvas) View.VISIBLE else View.GONE
            if (showCanvas && slice != null) {
                binding.nineSliceCanvas.spec = slice
                syncCanvasEdges(slice)
            }
        } finally {
            syncingTune = false
        }
    }

    private fun schedulePreview(delayMs: Long = 350) {
        if (!loaded || saving || selectingAsset) return
        autoPreviewJob?.cancel()
        autoPreviewJob = lifecycleScope.launch {
            delay(delayMs)
            preview(showError = false)
        }
    }

    private fun showTemplatePicker() {
        val templates = runCatching { EpubReaderTemplateStore.list() }.getOrDefault(emptyList())
        val labels = listOf(getString(R.string.highlight_rule_template_all)) + templates.map { it.name }
        val ids = listOf("") + templates.map { it.id }
        val effectiveIds = templateIds.takeIf { it != listOf(HighlightRule.NO_TEMPLATE) }.orEmpty()
        val checked = if (effectiveIds.isEmpty()) setOf(0)
        else effectiveIds.mapNotNull { id -> ids.indexOf(id).takeIf { it > 0 } }.toSet()
        showComposeMultiChoiceDialog(
            title = getString(R.string.highlight_rule_template),
            labels = labels,
            checkedIndices = checked,
            onPositive = { selected ->
                templateIds = if (selected.firstOrNull() == true || selected.drop(1).none { it }) emptyList()
                else selected.indices.filter { it > 0 && selected[it] }.mapNotNull { ids.getOrNull(it) }
                updateButtons()
            }
        )
    }

    private fun updateButtons() {
        binding.btnType.text = getString(R.string.highlight_rule_option_label,
            getString(R.string.highlight_rule_type), typeLabels.getOrNull(types.indexOf(rule.styleType)) ?: rule.styleType)
        binding.btnColor.text = getString(R.string.highlight_rule_color)
        val dotColor = parseHexColor(currentCssColor())
            ?: parseHexColor(HighlightStyle.color(rule.styleColorType, HighlightRules.palette()))
            ?: accentColor
        setColorDot(dotColor)
        val templateName = when {
            templateIds == listOf(HighlightRule.NO_TEMPLATE) -> "不随模板"
            templateIds.isNullOrEmpty() -> getString(R.string.highlight_rule_template_all)
            templateIds.size == 1 -> EpubReaderTemplateStore.resolve(templateIds.first())?.name ?: templateIds.first()
            else -> templateIds.size.toString() + " 个模板"
        }
        binding.btnTemplate.text = getString(R.string.highlight_rule_option_label,
            getString(R.string.highlight_rule_template), templateName)
        updatePresetButton()
        updateAssetLabels()
    }

    private fun updateAssetLabels() {
        assetLabelJob?.cancel()
        val css = binding.etCss.text.toString()
        val fontId = ReaderAssetReferences.selectedFont(css)
        val imageId = rule.asset
        assetLabelJob = lifecycleScope.launch {
            val names = withContext(Dispatchers.IO) {
                runCatching { fontId?.let { ReaderAssets.store.find(it)?.name } to imageId?.let { ReaderAssets.store.find(it)?.name } }
                    .getOrDefault(null to null)
            }
            val font = names.first ?: when {
                fontId != null -> getString(R.string.reader_assets_missing)
                Regex("(?i)font-family\\s*:").containsMatchIn(css) && !css.contains("reeden-font:", true) -> "自定义 CSS 字体"
                else -> getString(R.string.reader_assets_follow_font)
            }
            binding.btnFont.text = getString(R.string.reader_assets_picker_label, getString(R.string.reader_assets_font_label), font)
            binding.btnImage.text = getString(R.string.reader_assets_picker_label, getString(R.string.reader_assets_background_label),
                names.second ?: if (imageId == null) getString(R.string.reader_assets_no_image) else "原规则背景")
        }
    }

    private fun applyAssetSelection() {
        if (!loaded || saving || selectingAsset) return
        pendingFont?.let { id ->
            pendingFont = null
            binding.etCss.setText(ReaderAssetReferences.withFont(binding.etCss.text.toString(), id.ifEmpty { null }))
            updateAssetLabels(); preview(showError = false)
        }
        pendingImage?.let { id ->
            selectingAsset = true
            updateEnabled()
            lifecycleScope.launch {
                try {
                    val asset = withContext(Dispatchers.IO) { if (id.isEmpty()) null else
                        ReaderAssets.store.find(id)?.takeIf { it.kind == "image" } ?: error(getString(R.string.reader_assets_missing)) }
                    rule = rule.copy(asset = asset?.id, imageWidth = asset?.width ?: 0, imageHeight = asset?.height ?: 0)
                    pendingImage = null
                    if (asset != null && editingId == null) {
                        val css = binding.etCss.text?.toString().orEmpty()
                        val w = asset.width.takeIf { it > 0 }?.toDouble() ?: 0.0
                        val h = asset.height.takeIf { it > 0 }?.toDouble() ?: 0.0
                        if (w > 0 && h > 0 && HighlightCssTuner.parseNineSlice(css) == null) {
                            starterCss(css, w, h)
                        }
                    }
                    updateAssetLabels()
                    loadCanvasBitmap(asset?.id)
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    toastOnUi(error.localizedMessage)
                } finally {
                    selectingAsset = false
                    updateEnabled()
                    if (!isDestroyed) {
                        refreshTuner()
                        preview(showError = false)
                    }
                }
            }
        }
    }

    /** Initialize nine-slice geometry and zero letter spacing for a brand new rule with a picked image. */
    private fun starterCss(css: String, w: Double, h: Double) {
        val starter = HighlightNineSliceCanvas.defaultSpec(w, h)
        val patched = HighlightCssTuner.setValue(
            HighlightCssTuner.setNineSlice(css, starter), "letter-spacing", "0")
        syncingTune = true
        try {
            binding.etCss.setText(patched)
        } finally {
            syncingTune = false
        }
        refreshTuner()
    }

    private fun draft(): HighlightRule = binding.run {
        val day = cbDayEnabled.isChecked
        val night = cbNightEnabled.isChecked
        rule.copy(name = etName.text.toString().trim(), groupName = etGroup.text.toString().trim(),
            keyword = etKeyword.text.toString(), styleCssText = etCss.text.toString(),
            styleMode = if (etCss.text.isNullOrBlank()) "" else "advanced",
            enabled = day || night, dayEnabled = day, nightEnabled = night,
            global = cbGlobal.isChecked,
            bookUrl = if (cbGlobal.isChecked) null else rule.bookUrl ?: intent.getStringExtra("bookUrl"),
            isRegex = cbRegex.isChecked, isMultiline = cbMultiline.isChecked,
            titleOnly = cbTitle.isChecked, applyToStyledBooks = cbStyled.isChecked,
            templateIds = templateIds.ifEmpty { null })
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, R.string.action_save).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        menu.add(0, 2, 1, R.string.highlight_rule_preview)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            1 -> save()
            2 -> preview()
            else -> return super.onCompatOptionsItemSelected(item)
        }
        return true
    }

    private fun save() {
        if (!loaded || saving || selectingAsset) return
        val value = draft()
        val invalid = HighlightMatcher.validationError(value)
        if (value.enabled && invalid != null) { toastOnUi(invalid); return }
        if (!value.global && value.bookUrl == null) { toastOnUi(R.string.highlight_rule_bind_hint); return }
        val warnings = value.importWarning.split("；").filter { it.startsWith("背景图片未导入") } +
            listOfNotNull(invalid?.let { "表达式不可用：" + it },
                if (value.styleCssText.contains("reeden-font:", true)) "未附带 Reeden 字体，使用当前阅读字体" else null)
        saving = true
        updateEnabled()
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val updated = value.copy(importWarning = warnings.joinToString("；"))
                    val id = editingId
                    if (id == null) HighlightRules.store.put(updated)
                    else HighlightRules.store.update(id) { updated }
                }
                setResult(RESULT_OK)
                finish()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                saving = false
                updateEnabled()
            }
        }
    }

    private fun preview(showError: Boolean = true) {
        if (!loaded || saving || selectingAsset) return
        previewJob?.cancel()
        val value = draft().copy(enabled = true, dayEnabled = true, nightEnabled = true)
        HighlightMatcher.validationError(value)?.let {
            if (showError) toastOnUi(it)
            return
        }
        val palette = HighlightRules.palette()
        val alignment = if (ReadBookConfig.textFullJustify) "justify" else "start"
        val title = getString(R.string.highlight_rule_sample_title)
        val sample = binding.etSample.text.toString()
        previewJob = lifecycleScope.launch {
            try {
                val html = withContext(Dispatchers.Default) {
                    val document = Document.createShell("")
                    document.head().appendElement("meta").attr("charset", "UTF-8")
                    document.head().appendElement("meta").attr("name", "viewport").attr("content", "width=device-width,initial-scale=1")
                    document.head().appendElement("style").appendText(
                        "body{--legado-highlight-room-left:20px;--legado-highlight-room-right:20px;" +
                            "font:18px/1.8 serif;padding:12px;overflow-wrap:break-word;text-align:$alignment;" +
                            "color:${palette.text};background:${palette.background}}h2{font-size:1.15em}p{margin:.8em 0}")
                    document.body().appendElement("h2").text(title)
                    sample.lineSequence().forEach { document.body().appendElement("p").text(it) }
                    HighlightDocument.apply(document.outerHtml(), listOf(value), palette, assetUrl = {
                        "https://highlight-preview.epub.local/highlight-asset/" + it
                    })
                }
                binding.preview.loadDataWithBaseURL("https://highlight-preview.epub.local/", html, "text/html", "UTF-8", null)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (showError) toastOnUi(error.localizedMessage)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingFont?.let { outState.putString("pendingFont", it) }
        pendingImage?.let { outState.putString("pendingImage", it) }
        outState.putBoolean("cssExpanded", cssExpanded)
        outState.putBoolean("moreExpanded", moreExpanded)
        outState.putBoolean("tuneExpanded", tuneExpanded)
        if (loaded) {
            outState.putString("draft", Gson().toJson(draft()))
            outState.putString("sample", binding.etSample.text.toString())
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        previewJob?.cancel()
        binding.preview.stopLoading()
        (binding.preview.parent as? ViewGroup)?.removeView(binding.preview)
        binding.preview.destroy()
        super.onDestroy()
    }
}
