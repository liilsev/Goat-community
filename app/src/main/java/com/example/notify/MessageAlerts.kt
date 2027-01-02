package com.example.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Conversation
import com.example.data.buildConversationId
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * Unread tracking and new-message notifications. What has been read is remembered on this
 * phone. While the app's process is alive a listener notifies at once; otherwise
 * [MessageCheckJob] looks about every 15 minutes, the shortest Android allows.
 */
object MessageAlerts {
    const val EXTRA_OPEN_CHATS = "open_chats"
    private const val CHANNEL = "messages"
    private const val PREFS = "message_alerts"
    private const val JOB_ID = 4101

    /** Set when a notification is tapped. */
    var openChatsRequested by mutableStateOf(false)

    /** The conversation on screen right now, which needs no notification. */
    var openConversationId: String? = null

    private var readUpTo by mutableStateOf<Map<String, Long>>(emptyMap())
    private var listener: ListenerRegistration? = null
    private var listeningFor: String? = null

    fun isUnread(conversation: Conversation, userId: String): Boolean {
        val sentAt = conversation.lastMessageAt?.toDate()?.time ?: return false
        return conversation.lastSenderId.isNotBlank() &&
            conversation.lastSenderId != userId &&
            sentAt > (readUpTo["read/$userId/${conversation.id}"] ?: 0L)
    }

    fun markRead(context: Context, conversation: Conversation, userId: String) {
        val sentAt = conversation.lastMessageAt?.toDate()?.time ?: return
        val key = "read/$userId/${conversation.id}"
        prefs(context).edit().putLong(key, sentAt).apply()
        readUpTo = readUpTo + (key to sentAt)
        NotificationManagerCompat.from(context).cancel(conversation.id, 0)
    }

    fun conversationIdWith(userId: String, otherUserId: String): String =
        buildConversationId(userId, otherUserId)

    fun query(context: Context, userId: String): Query = FirebaseFirestore
        .getInstance(context.getString(R.string.firestore_database_id))
        .collection("conversations")
        .whereArrayContains("participants", userId)

    fun start(context: Context, userId: String) {
        val app = context.applicationContext
        readUpTo = prefs(app).all
            .filterKeys { it.startsWith("read/") }
            .mapValues { it.value as? Long ?: 0L }
        schedule(app)
        if (listeningFor == userId) return
        listener?.remove()
        listeningFor = userId
        listener = query(app, userId).addSnapshotListener { snapshot, _ ->
            val conversations = snapshot?.toObjects(Conversation::class.java) ?: return@addSnapshotListener
            notifyNew(app, conversations, userId)
        }
    }

    fun stop(context: Context) {
        listener?.remove()
        listener = null
        listeningFor = null
        context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        NotificationManagerCompat.from(context).cancelAll()
    }

    /** Notifies once for each new incoming message. */
    fun notifyNew(context: Context, conversations: List<Conversation>, userId: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val stored = prefs(context)
        conversations.forEach { conversation ->
            val sentAt = conversation.lastMessageAt?.toDate()?.time ?: return@forEach
            val notifiedKey = "notified/$userId/${conversation.id}"
            val readAt = stored.getLong("read/$userId/${conversation.id}", 0L)
            if (conversation.lastSenderId == userId || conversation.id == openConversationId) return@forEach
            if (sentAt <= readAt || sentAt <= stored.getLong(notifiedKey, 0L)) return@forEach
            stored.edit().putLong(notifiedKey, sentAt).apply()
            show(context, conversation, userId)
        }
    }

    private fun show(context: Context, conversation: Conversation, userId: String) {
        val manager = NotificationManagerCompat.from(context)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Messages", NotificationManager.IMPORTANCE_HIGH),
            )
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_CHATS, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle(conversation.otherUserName(userId))
            .setContentText(conversation.lastMessageText)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(conversation.id, 0, notification) }
    }

    private fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.getPendingJob(JOB_ID) != null) return
        scheduler.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, MessageCheckJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build(),
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
