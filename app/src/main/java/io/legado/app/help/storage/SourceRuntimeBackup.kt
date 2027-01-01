package io.legado.app.help.storage

data class SourceRuntimeBackup(
    val version: Int = 1,
    val items: List<SourceRuntimeBackupItem> = emptyList()
)

data class SourceRuntimeBackupItem(
    val sourceType: String = "",
    val sourceKey: String = "",
    val loginInfo: Map<String, String>? = null,
    val sourceVariable: String? = null,
    val sourceValues: Map<String, String> = emptyMap(),
    /** 变量对应的过期时间（0 为永久），恢复时原样写回，避免带有效期的缓存恢复后不再过期。 */
    val sourceValueDeadlines: Map<String, Long> = emptyMap()
)
