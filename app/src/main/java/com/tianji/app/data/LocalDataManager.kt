package com.tianji.app.data

import android.content.Context

data class LocalCleanupOptions(
    val history: Boolean = true,
    val inputs: Boolean = true,
    val model: Boolean = true,
    val snapshots: Boolean = true,
)

object LocalDataManager {
    suspend fun clear(context: Context, options: LocalCleanupOptions) {
        if (options.history) HistoryStore.clear(context)
        if (options.inputs) InputMemoryStore.clearAll(context)
        if (options.model) {
            LlmConfigStore.clearAll(context)
            ApiKeyVault.clear()
        }
        if (options.snapshots) ResultSnapshotStore.clear(context)
    }
}
