package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val COMMUNITY_VISIBILITY = "community"
const val MAX_PHOTO_BASE64_LENGTH = 450_000

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CarePostType(val displayLabel: String) {
    ADVICE("Tip / Guide"),
    QUESTION("Question");

    companion object {
        fun fromRaw(raw: String): CarePostType =
            entries.firstOrNull { it.name == raw } ?: ADVICE
    }
}

enum class CareCategory(val displayLabel: String, val shortTip: String) {
    APP_STORE("App Store", "Goat App Store releases, reviews & discovery"),
    GOATED_TV("Goated TV", "Streaming tips, channels & watchlist setups"),
    KEYBOARD("Goat Keyboard", "Themes, shortcuts, typing & layouts"),
    BROWSER("Goat Browser", "Speed, privacy, extensions & tab tips"),
    TIPS_TRICKS("Tips & Tricks", "General power-user setups & guides"),
    REQUESTS("Feature Ideas", "Suggest new features for the Goat suite");

    companion object {
        fun fromRaw(raw: String): CareCategory =
            entries.firstOrNull { it.name == raw } ?: APP_STORE
    }
}

val GOAT_ECOSYSTEM_APPS = listOf(
    "Goat App Store",
    "Goated TV",
    "Goat Keyboard",
    "Goat Browser",
    "Other Goat App",
)

val POST_TAG_CHIPS = listOf(
    "Showcase",
    "Screenshot",
    "Setup",
    "Update",
    "Theme",
    "Review",
)

enum class PostReaction(
    val key: String,
    val emoji: String,
    val label: String,
    val countField: String,
) {
    FIRE("fire", "🔥", "Fire", "reactFireCount"),
    GOAT("goat", "👑", "GOAT", "reactGoatCount"),
    LOVE("love", "❤️", "Love", "reactLoveCount"),
    LAUGH("laugh", "😂", "Haha", "reactLaughCount"),
    CLAP("clap", "👏", "Props", "reactClapCount");

    companion object {
        fun fromKey(key: String?): PostReaction? =
            entries.firstOrNull { it.key == key }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val farmName: String = "", // Used as user handle / studio name
    val bio: String = "",
    val favoriteBreed: String = "", // Used as favorite Goat app
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemberProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val farmName: String = "", // Handle / studio name
    val bio: String = "",
    val favoriteBreed: String = "", // Favorite Goat app
    val visibility: String = COMMUNITY_VISIBILITY,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val avatarBase64: String = "", // Small copy of the Goat Account picture
)

@Keep
@IgnoreExtraProperties
data class PhotoPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorFarm: String = "", // Handle / studio
    val goatName: String = "",   // App name (e.g., Goated TV, Goat Browser)
    val breed: String = "",      // Post tag (e.g., Showcase, Screenshot, Theme)
    val caption: String = "",
    val photoBase64: String = "",
    val visibility: String = COMMUNITY_VISIBILITY,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val reactFireCount: Long = 0L,
    val reactGoatCount: Long = 0L,
    val reactLoveCount: Long = 0L,
    val reactLaughCount: Long = 0L,
    val reactClapCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun reactionCount(reaction: PostReaction): Long = when (reaction) {
        PostReaction.FIRE -> reactFireCount
        PostReaction.GOAT -> reactGoatCount
        PostReaction.LOVE -> reactLoveCount
        PostReaction.LAUGH -> reactLaughCount
        PostReaction.CLAP -> reactClapCount
    }

    val totalReactionsCount: Long
        get() = reactFireCount + reactGoatCount + reactLoveCount + reactLaughCount + reactClapCount
}

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val visibility: String = COMMUNITY_VISIBILITY,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CareTip(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorFarm: String = "",
    val postType: String = CarePostType.ADVICE.name,
    val category: String = CareCategory.APP_STORE.name,
    val title: String = "",
    val body: String = "",
    val visibility: String = COMMUNITY_VISIBILITY,
    val helpfulCount: Long = 0L,
    val repliesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: CarePostType get() = CarePostType.fromRaw(postType)
    val parsedCategory: CareCategory get() = CareCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class CareReply(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val visibility: String = COMMUNITY_VISIBILITY,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantHandles: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun otherUserId(myUid: String): String =
        participants.firstOrNull { it != myUid }.orEmpty()

    fun otherUserName(myUid: String): String {
        val otherId = otherUserId(myUid)
        return participantNames[otherId]?.takeIf { it.isNotBlank() } ?: "Goat Member"
    }

    fun otherUserHandle(myUid: String): String {
        val otherId = otherUserId(myUid)
        return participantHandles[otherId].orEmpty()
    }
}

enum class DirectMessageType {
    TEXT,
    IMAGE,
    VOICE;

    companion object {
        fun fromRaw(raw: String?): DirectMessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val messageType: String = DirectMessageType.TEXT.name,
    val text: String = "",
    val imageBase64: String = "",
    val audioBase64: String = "",
    val audioDurationSec: Int = 0,
    val audioChunkCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedType: DirectMessageType
        get() = DirectMessageType.fromRaw(messageType)
}

fun buildConversationId(uidA: String, uidB: String): String =
    listOf(uidA, uidB).sorted().joinToString("_")

data class EssentialGuide(
    val id: String,
    val category: CareCategory,
    val title: String,
    val summary: String,
    val readTime: String,
    @DrawableRes val imageRes: Int,
    val checklist: List<String>,
)

val BUNDLED_ESSENTIAL_GUIDES = listOf(
    EssentialGuide(
        id = "guide_app_store",
        category = CareCategory.APP_STORE,
        title = "Inside Goat App Store",
        summary = "Discover releases, share screenshots, and swap feedback across the Goat suite.",
        readTime = "2 min overview",
        imageRes = R.drawable.img_hub_appstore_1798720982174,
        checklist = listOf(
            "Use the Feed tab to post clean screenshots of your favorite Goat apps, custom layouts, and theme setups.",
            "Tag each post with the app name (Goat App Store, Goated TV, Goat Keyboard, or Goat Browser) so others can filter easily.",
            "Jump into Tips, Updates & Q&A to drop feedback, report bugs, or upvote feature ideas you want built next.",
            "Keep screenshots clear and captions helpful so other users can discover hidden features quickly.",
            "Support fellow community members with likes and thoughtful comments on their posts.",
        ),
    ),
    EssentialGuide(
        id = "guide_goated_suite",
        category = CareCategory.GOATED_TV,
        title = "Goated TV, Keyboard & Browser",
        summary = "Get the most out of streaming, typing themes, and fast browsing together.",
        readTime = "2 min overview",
        imageRes = R.drawable.img_hub_tools_1798720982377,
        checklist = listOf(
            "Goated TV: Share your favorite channel lineups, dark-room display tweaks, and remote shortcut tips.",
            "Goat Keyboard: Post screenshots of your key themes, swipe layouts, and custom emoji/shortcut setups.",
            "Goat Browser: Swap tips on fast tab organization, privacy filters, reader mode, and quick bookmarks.",
            "Use the Feature Ideas category whenever you think of a cool integration linking two Goat apps together.",
            "Mark helpful community answers so the best tips rise to everyone's attention.",
        ),
    ),
    EssentialGuide(
        id = "guide_community",
        category = CareCategory.REQUESTS,
        title = "Posting Great Feature Ideas",
        summary = "How to pitch upgrades and get feedback fast from Goat Community.",
        readTime = "1 min guide",
        imageRes = R.drawable.img_goat_hub_hero_1798720983028,
        checklist = listOf(
            "Pick the matching app category (App Store, Goated TV, Goat Keyboard, or Goat Browser) before posting.",
            "Write a short, punchy title describing what problem your idea solves.",
            "Explain how you'd use it day to day and which screen or workflow it improves.",
            "Attach a mockup or screenshot in the Feed tab if visuals help tell the story!",
        ),
    ),
)
