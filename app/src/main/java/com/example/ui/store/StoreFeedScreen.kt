package com.example.ui.store

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.StoreAppPost
import com.example.data.observeStorePosts
import com.example.ui.components.MemberAvatar
import com.example.ui.components.clearGlassCard
import com.example.ui.components.formatRelativeTime
import kotlinx.coroutines.flow.catch

private const val STORE_PACKAGE = "com.goat.appstore"

/** Goat Store releases, grouped by the category each app was published under. */
@Composable
fun StoreFeedScreen(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val posts by produceState<List<StoreAppPost>?>(initialValue = null, attempt) {
        failed = false
        observeStorePosts().catch { failed = true }.collect { value = it }
    }
    var category by remember { mutableStateOf<String?>(null) }
    val categories = posts.orEmpty().map { it.category }.distinct().sorted()
    // A category can disappear while selected, when its last app is taken down.
    val selected = category?.takeIf { it in categories }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (categories.isNotEmpty()) {
            item(key = "categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf<String?>(null) + categories) { name ->
                        FilterChip(
                            selected = selected == name,
                            onClick = { category = name },
                            label = { Text(name ?: "All") },
                        )
                    }
                }
            }
        }
        val shown = posts.orEmpty().filter { selected == null || it.category == selected }
        if (shown.isEmpty()) {
            item(key = "status") {
                Text(
                    text = when {
                        failed -> "Couldn't load Goat Store. Tap to retry."
                        posts == null -> "Loading Goat Store..."
                        else -> "Nothing published on Goat Store yet."
                    },
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = failed) { attempt++ }
                        .padding(24.dp),
                )
            }
        }
        items(shown, key = { it.id }) { post ->
            StorePostCard(post) { openInStore(context, post.packageName) }
        }
    }
}

@Composable
private fun StorePostCard(post: StoreAppPost, onClick: () -> Unit) {
    val icon = remember(post.iconUrl) {
        when {
            post.iconUrl.startsWith("https://") -> post.iconUrl
            post.iconUrl.startsWith("data:image/") -> runCatching {
                val bytes = Base64.decode(post.iconUrl.substringAfter(","), Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
            else -> null
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                AsyncImage(
                    model = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                MemberAvatar(name = post.name, size = 52.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = listOfNotNull(
                        post.publisher.takeIf { it.isNotBlank() },
                        "v${post.version}",
                        post.postedAt?.let { formatRelativeTime(it) },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = post.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (post.description.isNotBlank()) {
            Text(
                text = post.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (post.releaseNotes.isNotBlank()) {
            Text(
                text = "What's new: ${post.releaseNotes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Opens the app's page in Goat Store, or just the Store if it can't take the link. */
private fun openInStore(context: Context, packageName: String) {
    val link = Intent(Intent.ACTION_VIEW, Uri.parse("goatstore://app/$packageName"))
        .setPackage(STORE_PACKAGE)
    val opened = runCatching { context.startActivity(link) }.isSuccess ||
        runCatching {
            context.startActivity(context.packageManager.getLaunchIntentForPackage(STORE_PACKAGE)!!)
        }.isSuccess
    if (!opened) Toast.makeText(context, "Goat Store isn't installed.", Toast.LENGTH_SHORT).show()
}
