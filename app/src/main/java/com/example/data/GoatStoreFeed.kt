package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await

/** One app published on Goat Store, shown in Community as a post. */
data class StoreAppPost(
    val id: String,
    val name: String,
    val packageName: String,
    val publisher: String,
    val category: String,
    val version: String,
    val description: String,
    val releaseNotes: String,
    val iconUrl: String,
    val postedAt: Timestamp?,
)

/**
 * Reads Goat Store's live apps straight from its database (the project's default one, which is
 * not the Community database), so publishing or updating in the Store shows up here by itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun observeStorePosts(): Flow<List<StoreAppPost>> {
    val store = FirebaseFirestore.getInstance()
    // An app's updatedAt also changes on every download, so posts are dated by their newest release.
    val releaseDates = mutableMapOf<String, Timestamp?>()
    return store.collection("apps")
        .whereEqualTo("visibility", "STORE")
        .snapshots()
        .mapLatest { snapshot ->
            snapshot.documents.map { doc ->
                fun text(field: String) = doc.getString(field).orEmpty()
                val key = "${doc.id}:${doc.getLong("latestVersionCode")}:${text("latestVersionName")}"
                if (key !in releaseDates) {
                    runCatching {
                        doc.reference.collection("releases")
                            .whereEqualTo("visibility", "STORE")
                            .get()
                            .await()
                            .documents
                            .mapNotNull { it.getTimestamp("createdAt") }
                            .maxOrNull()
                    }.onSuccess { releaseDates[key] = it }
                }
                StoreAppPost(
                    id = doc.id,
                    name = text("name"),
                    packageName = text("packageName"),
                    publisher = text("publisherName"),
                    category = text("category").lowercase().replaceFirstChar { it.uppercase() }
                        .let { if (it == "Devtools") "DevTools" else it }
                        .ifBlank { "Utilities" },
                    version = text("latestVersionName"),
                    description = text("description"),
                    releaseNotes = text("releaseNotes"),
                    iconUrl = text("iconUrl"),
                    postedAt = releaseDates[key] ?: doc.getTimestamp("createdAt"),
                )
            }.sortedByDescending { it.postedAt?.seconds ?: 0L }
        }
}
