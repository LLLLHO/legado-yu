package io.legado.app.help.config

import android.content.Context
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.putPrefBoolean

/**
 * 阅读YU：AI 功能总开关。
 * 默认开启；可在「关于 → 阅读YU → 显示 AI 功能」关闭并重启应用后隐藏全部 AI 入口。
 * 进程启动时读取一次，因此切换后需重启应用生效，避免运行中界面状态不一致。
 */
object AiFeatureGate {
    const val PREF_KEY = "read_yu_show_ai_features"

    @Volatile
    var enabled: Boolean = false
        private set

    fun init(context: Context) {
        enabled = context.getPrefBoolean(PREF_KEY, true)
    }

    fun setEnabled(context: Context, value: Boolean) {
        context.putPrefBoolean(PREF_KEY, value)
        enabled = value
    }
}
