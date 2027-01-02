package com.example.data

import android.util.Base64
import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.tasks.await

class CapraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please connect with Goat Account before accessing Goat Community.")

    // --- User Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Profile stream must match signed-in user." }
        val docRef = db.collection("community_users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(defaultDisplayName: String): Result<UserProfile> {
        var docPath = "community_users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("community_users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserProfile(id = uid, userId = uid, displayName = safeName(defaultDisplayName))
                syncPublicMemberCard(
                    uid = uid,
                    displayName = profile.displayName.ifBlank { safeName(defaultDisplayName) },
                    farmName = profile.farmName,
                    bio = profile.bio,
                    favoriteBreed = profile.favoriteBreed,
                )
                return Result.success(profile)
            }
            val cleanName = safeName(defaultDisplayName)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "farmName" to "",
                "bio" to "",
                "favoriteBreed" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            syncPublicMemberCard(uid, cleanName, "", "", "")
            Result.success(UserProfile(id = uid, userId = uid, displayName = cleanName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        farmName: String,
        bio: String,
        favoriteBreed: String,
    ): Result<Unit> {
        var docPath = "community_users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val cleanFarm = farmName.trim().take(60)
            val cleanBio = bio.trim().take(240)
            val cleanFav = favoriteBreed.trim().take(40)
            val docRef = db.collection("community_users").document(uid)
            docPath = docRef.path
            val updates = mapOf(
                "displayName" to cleanName,
                "farmName" to cleanFarm,
                "bio" to cleanBio,
                "favoriteBreed" to cleanFav,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val publicCardRef = db.collection("member_profiles").document(uid)
            val publicCard = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "farmName" to cleanFarm,
                "bio" to cleanBio,
                "favoriteBreed" to cleanFav,
                "visibility" to COMMUNITY_VISIBILITY,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            batch.update(docRef, updates)
            batch.set(publicCardRef, publicCard, SetOptions.merge())
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncPublicMemberCard(
        uid: String,
        displayName: String,
        farmName: String,
        bio: String,
        favoriteBreed: String,
    ) {
        val publicCard = mapOf(
            "userId" to uid,
            "displayName" to safeName(displayName),
            "farmName" to farmName.trim().take(60),
            "bio" to bio.trim().take(240),
            "favoriteBreed" to favoriteBreed.trim().take(40),
            "visibility" to COMMUNITY_VISIBILITY,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        runCatching {
            db.collection("member_profiles").document(uid).set(publicCard, SetOptions.merge()).await()
        }
    }

    /** Puts the member's picture on their public card, so others see it next to their posts. */
    suspend fun publishAvatar(displayName: String, avatarBase64: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("member_profiles").document(uid).set(
            mapOf(
                "userId" to uid,
                "displayName" to safeName(displayName),
                "avatarBase64" to avatarBase64,
                "visibility" to COMMUNITY_VISIBILITY,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        ).await()
        Unit
    }

    // --- Public Member Directory & Search ---

    fun observeMemberDirectory(): Flow<List<MemberProfile>> = flow {
        val uid = requireUserId()
        val path = "member_profiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", COMMUNITY_VISIBILITY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- Photo Posts Feed ---

    fun observePhotoPosts(): Flow<List<PhotoPost>> = flow {
        val uid = requireUserId()
        val path = "photo_posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", COMMUNITY_VISIBILITY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PhotoPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "community_users/$userId/liked_posts"
        emitAll(
            db.collection("community_users").document(userId).collection("liked_posts")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createPhotoPost(
        authorName: String,
        authorFarm: String,
        goatName: String,
        breed: String,
        caption: String,
        photoBase64: String,
        onProgress: (Int) -> Unit = {},
    ): Result<String> {
        var docPath = "photo_posts"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim()
            require(cleanCaption.isNotEmpty() && cleanCaption.length <= 600) {
                "Caption must be between 1 and 600 characters."
            }
            require(photoBase64.isNotBlank()) {
                "Please choose a photo or video to share."
            }
            val docRef = db.collection("photo_posts").document()
            docPath = docRef.path
            val picks = MediaRef.items(photoBase64)
            val stored = mutableListOf<String>()
            try {
                picks.forEachIndexed { index, pick ->
                    stored += SecureFiles.store(pick) { onProgress((index * 100 + it) / picks.size) }
                }
            } catch (e: Exception) {
                SecureFiles.delete(stored.joinToString("|"))
                throw e
            }
            val file = stored.joinToString("|")
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to safeName(authorName),
                "caption" to cleanCaption,
                "photoBase64" to file,
                "visibility" to COMMUNITY_VISIBILITY,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "reactFireCount" to 0L,
                "reactGoatCount" to 0L,
                "reactLoveCount" to 0L,
                "reactLaughCount" to 0L,
                "reactClapCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (authorFarm.isNotBlank()) payload["authorFarm"] = authorFarm.trim().take(60)
            if (goatName.isNotBlank()) payload["goatName"] = goatName.trim().take(40)
            if (breed.isNotBlank()) payload["breed"] = breed.trim().take(40)

            try {
                docRef.set(payload).await()
            } catch (e: Exception) {
                SecureFiles.delete(file)
                throw e
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePhotoPost(
        postId: String,
        caption: String,
        goatName: String,
        breed: String,
    ): Result<Unit> {
        val docPath = "photo_posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "Post ID is missing." }
            val cleanCaption = caption.trim()
            require(cleanCaption.isNotEmpty() && cleanCaption.length <= 600) {
                "Caption must be between 1 and 600 characters."
            }
            val updates = mapOf(
                "caption" to cleanCaption,
                "goatName" to goatName.trim().take(40),
                "breed" to breed.trim().take(40),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("photo_posts").document(postId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePhotoPost(postId: String): Result<Unit> {
        val docPath = "photo_posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "Post ID is missing." }
            val postRef = db.collection("photo_posts").document(postId)
            val file = postRef.get().await().getString("photoBase64").orEmpty()
            postRef.delete().await()
            SecureFiles.delete(file)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePostLike(postId: String, currentlyLiked: Boolean): Result<Unit> {
        val docPath = "photo_posts/$postId"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("photo_posts").document(postId)
            val markerRef = db.collection("community_users").document(uid).collection("liked_posts").document(postId)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(markerRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    markerRef,
                    mapOf(
                        "userId" to uid,
                        "targetId" to postId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Post Emoji Reactions ---

    fun observePostReactions(userId: String): Flow<Map<String, PostReaction>> = flow {
        val uid = requireUserId()
        val path = "community_users/$userId/post_reactions"
        emitAll(
            db.collection("community_users").document(userId).collection("post_reactions")
                .snapshots()
                .map { snapshot ->
                    buildMap {
                        for (doc in snapshot.documents) {
                            val reaction = PostReaction.fromKey(doc.getString("emoji"))
                            if (reaction != null) put(doc.id, reaction)
                        }
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun setPostReaction(
        postId: String,
        currentReaction: PostReaction?,
        selectedReaction: PostReaction,
    ): Result<Unit> {
        val docPath = "photo_posts/$postId"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("photo_posts").document(postId)
            val markerRef = db.collection("community_users").document(uid).collection("post_reactions").document(postId)
            val batch = db.batch()
            val postUpdates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            when {
                currentReaction == selectedReaction -> {
                    // Toggle off
                    batch.delete(markerRef)
                    postUpdates[selectedReaction.countField] = FieldValue.increment(-1L)
                }
                currentReaction != null -> {
                    // Switch reaction atomically
                    batch.set(
                        markerRef,
                        mapOf(
                            "userId" to uid,
                            "targetId" to postId,
                            "emoji" to selectedReaction.key,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    postUpdates[currentReaction.countField] = FieldValue.increment(-1L)
                    postUpdates[selectedReaction.countField] = FieldValue.increment(1L)
                }
                else -> {
                    // Add fresh reaction
                    batch.set(
                        markerRef,
                        mapOf(
                            "userId" to uid,
                            "targetId" to postId,
                            "emoji" to selectedReaction.key,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    postUpdates[selectedReaction.countField] = FieldValue.increment(1L)
                }
            }
            batch.update(postRef, postUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Photo Comments ---

    fun observePostComments(postId: String): Flow<List<PostComment>> = flow {
        val uid = requireUserId()
        val path = "photo_posts/$postId/comments"
        emitAll(
            db.collection("photo_posts").document(postId).collection("comments")
                .whereEqualTo("visibility", COMMUNITY_VISIBILITY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addPostComment(postId: String, authorName: String, text: String): Result<Unit> {
        val path = "photo_posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 500) {
                "Comment must be between 1 and 500 characters."
            }
            val postRef = db.collection("photo_posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to safeName(authorName),
                    "text" to cleanText,
                    "visibility" to COMMUNITY_VISIBILITY,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePostComment(postId: String, commentId: String): Result<Unit> {
        val path = "photo_posts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val postRef = db.collection("photo_posts").document(postId)
            val commentRef = postRef.collection("comments").document(commentId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Care Tips & Q&A ---

    fun observeCareTips(): Flow<List<CareTip>> = flow {
        val uid = requireUserId()
        val path = "care_tips"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", COMMUNITY_VISIBILITY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CareTip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeHelpfulTipIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "community_users/$userId/helpful_tips"
        emitAll(
            db.collection("community_users").document(userId).collection("helpful_tips")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createCareTip(
        authorName: String,
        authorFarm: String,
        postType: CarePostType,
        category: CareCategory,
        title: String,
        body: String,
    ): Result<String> {
        var docPath = "care_tips"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            require(cleanTitle.length in 3..120) {
                "Title must be between 3 and 120 characters."
            }
            require(cleanBody.length in 10..2000) {
                "Details must be between 10 and 2000 characters."
            }
            val docRef = db.collection("care_tips").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to safeName(authorName),
                "postType" to postType.name,
                "category" to category.name,
                "title" to cleanTitle,
                "body" to cleanBody,
                "visibility" to COMMUNITY_VISIBILITY,
                "helpfulCount" to 0L,
                "repliesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (authorFarm.isNotBlank()) payload["authorFarm"] = authorFarm.trim().take(60)
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCareTip(
        tipId: String,
        postType: CarePostType,
        category: CareCategory,
        title: String,
        body: String,
    ): Result<Unit> {
        val docPath = "care_tips/$tipId"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            require(cleanTitle.length in 3..120) {
                "Title must be between 3 and 120 characters."
            }
            require(cleanBody.length in 10..2000) {
                "Details must be between 10 and 2000 characters."
            }
            db.collection("care_tips").document(tipId).update(
                mapOf(
                    "postType" to postType.name,
                    "category" to category.name,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCareTip(tipId: String): Result<Unit> {
        val docPath = "care_tips/$tipId"
        return try {
            requireUserId()
            db.collection("care_tips").document(tipId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTipHelpful(tipId: String, currentlyHelpful: Boolean): Result<Unit> {
        val docPath = "care_tips/$tipId"
        return try {
            val uid = requireUserId()
            val tipRef = db.collection("care_tips").document(tipId)
            val markerRef = db.collection("community_users").document(uid).collection("helpful_tips").document(tipId)
            val batch = db.batch()
            if (currentlyHelpful) {
                batch.delete(markerRef)
                batch.update(
                    tipRef,
                    mapOf(
                        "helpfulCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    markerRef,
                    mapOf(
                        "userId" to uid,
                        "targetId" to tipId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(
                    tipRef,
                    mapOf(
                        "helpfulCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Care Tip Replies ---

    fun observeCareReplies(tipId: String): Flow<List<CareReply>> = flow {
        val uid = requireUserId()
        val path = "care_tips/$tipId/replies"
        emitAll(
            db.collection("care_tips").document(tipId).collection("replies")
                .whereEqualTo("visibility", COMMUNITY_VISIBILITY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CareReply::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addCareReply(tipId: String, authorName: String, text: String): Result<Unit> {
        val path = "care_tips/$tipId/replies"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 800) {
                "Reply must be between 1 and 800 characters."
            }
            val tipRef = db.collection("care_tips").document(tipId)
            val replyRef = tipRef.collection("replies").document()
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to safeName(authorName),
                    "text" to cleanText,
                    "visibility" to COMMUNITY_VISIBILITY,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                tipRef,
                mapOf(
                    "repliesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCareReply(tipId: String, replyId: String): Result<Unit> {
        val path = "care_tips/$tipId/replies/$replyId"
        return try {
            requireUserId()
            val tipRef = db.collection("care_tips").document(tipId)
            val replyRef = tipRef.collection("replies").document(replyId)
            val batch = db.batch()
            batch.delete(replyRef)
            batch.update(
                tipRef,
                mapOf(
                    "repliesCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Direct Messaging (1:1 Real-time Chat) ---

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participants", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMessages(convId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$convId/messages"
        emitAll(
            db.collection("conversations").document(convId).collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun sendDirectMessage(
        otherUserId: String,
        otherUserName: String,
        otherUserHandle: String,
        myDisplayName: String,
        myHandle: String,
        text: String,
        messageType: DirectMessageType = DirectMessageType.TEXT,
        imageBase64: String = "",
        audioBase64: String = "",
        audioDurationSec: Int = 0,
        onProgress: (Int) -> Unit = {},
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(otherUserId.isNotBlank() && otherUserId != uid) {
                "Choose another member to message."
            }
            val cleanText = text.trim().take(1000)
            when (messageType) {
                DirectMessageType.TEXT -> require(cleanText.isNotEmpty()) {
                    "Message cannot be empty."
                }
                DirectMessageType.IMAGE -> require(
                    imageBase64.isNotBlank()
                ) {
                    "Please choose a valid picture to send."
                }
                DirectMessageType.VOICE -> require(SecureFiles.isRecording(audioBase64) && audioDurationSec >= 1) {
                    "No audio was captured. Please try again."
                }
            }
            val convId = buildConversationId(uid, otherUserId)
            val convRef = db.collection("conversations").document(convId)
            path = convRef.path
            val participants = listOf(uid, otherUserId).sorted()
            val names = mapOf(
                uid to safeName(myDisplayName),
                otherUserId to safeName(otherUserName),
            )
            val handles = mapOf(
                uid to myHandle.trim().take(60),
                otherUserId to otherUserHandle.trim().take(60),
            )
            // The rules refuse to read a conversation that doesn't exist yet, so a refusal means it's new.
            // (It is always one of ours: the id is built from both members.)
            val conversationExists = try {
                convRef.get().await().exists()
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
                false
            }
            val msgRef = convRef.collection("messages").document()
            val file = when (messageType) {
                DirectMessageType.TEXT -> ""
                DirectMessageType.IMAGE -> SecureFiles.store(imageBase64, onProgress)
                DirectMessageType.VOICE -> SecureFiles.store(audioBase64, onProgress)
            }
            val preview = when (messageType) {
                DirectMessageType.TEXT -> cleanText.take(500)
                DirectMessageType.IMAGE -> {
                    val video = SecureFiles.isVideo(file)
                    val icon = if (video) "🎬" else "📷"
                    val kind = if (video) "Video" else "Photo"
                    "$icon ${cleanText.ifEmpty { kind }}".take(500)
                }
                DirectMessageType.VOICE -> "🎤 Voice note (${formatDurationSec(audioDurationSec)})"
            }
            val messagePayload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "senderName" to safeName(myDisplayName),
                "messageType" to messageType.name,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (messageType == DirectMessageType.IMAGE) {
                messagePayload["imageBase64"] = file
            } else if (messageType == DirectMessageType.VOICE) {
                messagePayload["audioDurationSec"] = audioDurationSec
                messagePayload["audioChunkCount"] = 0
                messagePayload["audioBase64"] = file
            }
            val batch = db.batch()
            if (conversationExists) {
                batch.update(
                    convRef,
                    mapOf(
                        "participantNames" to names,
                        "participantHandles" to handles,
                        "lastMessageText" to preview,
                        "lastSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    convRef,
                    mapOf(
                        "participants" to participants,
                        "participantNames" to names,
                        "participantHandles" to handles,
                        "lastMessageText" to preview,
                        "lastSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.set(msgRef, messagePayload)
            try {
                batch.commit().await()
            } catch (e: Exception) {
                SecureFiles.delete(file)
                throw e
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** Removes one of my messages from both sides, along with its file. */
    suspend fun deleteMessageForEveryone(
        otherUserId: String,
        message: DirectMessage,
        isLatest: Boolean,
    ): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(message.senderId == uid) { "You can only delete your own messages for everyone." }
            val convRef = db.collection("conversations").document(buildConversationId(uid, otherUserId))
            val msgRef = convRef.collection("messages").document(message.id)
            path = msgRef.path
            val batch = db.batch()
            batch.delete(msgRef)
            if (isLatest) batch.update(convRef, "lastMessageText", "Message deleted")
            batch.commit().await()
            SecureFiles.delete(message.imageBase64)
            SecureFiles.delete(message.audioBase64)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchVoiceAudioBase64(otherUserId: String, message: DirectMessage): Result<String> {
        if (SecureFiles.isRef(message.audioBase64)) {
            return runCatching { "file:" + SecureFiles.open(message.audioBase64).absolutePath }
        }
        if (message.audioBase64.isNotBlank()) return Result.success(message.audioBase64)
        if (message.audioChunkCount <= 0) {
            return Result.failure(IllegalStateException("Voice note audio is missing."))
        }
        val uid = requireUserId()
        val convId = buildConversationId(uid, otherUserId)
        val path = "conversations/$convId/messages/${message.id}/audio_chunks"
        return try {
            val snap = db.collection("conversations")
                .document(convId)
                .collection("messages")
                .document(message.id)
                .collection("audio_chunks")
                .get()
                .await()
            val combined = snap.documents
                .mapNotNull { doc ->
                    val idx = doc.getLong("index")?.toInt()
                    val data = doc.getString("data")
                    if (idx != null && !data.isNullOrEmpty()) idx to data else null
                }
                .sortedBy { it.first }
                .joinToString(separator = "") { it.second }
            if (combined.length < 20) {
                Result.failure(IllegalStateException("Voice note could not be assembled."))
            } else {
                Result.success(combined)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private fun safeName(raw: String): String =
        raw.trim().take(60).ifEmpty { "Goat Member" }

    private fun logStreamErrorIfActive(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
