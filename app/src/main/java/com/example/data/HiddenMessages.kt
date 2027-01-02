package com.example.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Messages this member deleted just for themselves. Kept on this phone. */
object HiddenMessages {
    private var ids by mutableStateOf<Set<String>>(emptySet())

    fun load(context: Context) {
        ids = prefs(context).getStringSet("ids", emptySet()).orEmpty().toSet()
    }

    fun isHidden(userId: String, convId: String, messageId: String) = "$userId/$convId/$messageId" in ids

    /** True when the newest message of a chat was hidden, so its preview must not show it. */
    fun isPreviewHidden(userId: String, convId: String, sentAt: Long) = "$userId/$convId/at/$sentAt" in ids

    fun hide(context: Context, userId: String, convId: String, messageId: String, latestSentAt: Long?) {
        var updated = ids + "$userId/$convId/$messageId"
        if (latestSentAt != null) updated = updated + "$userId/$convId/at/$latestSentAt"
        ids = updated
        prefs(context).edit().putStringSet("ids", updated).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("hidden_messages", Context.MODE_PRIVATE)
}
