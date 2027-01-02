package com.example.ui.profile

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.data.AccountLink
import com.example.data.AccountProfile
import com.example.data.CareTip
import com.example.data.GOAT_ECOSYSTEM_APPS
import com.example.data.PhotoPost
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.care.CareTipCard
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.MemberAvatar
import com.example.ui.components.clearGlassCard
import com.example.ui.theme.LocalGlassTokens
import java.text.DateFormat
import java.util.Date

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    fallbackDisplayName: String,
    currentUserId: String,
    postsState: UiState<List<PhotoPost>>,
    tipsState: UiState<List<CareTip>>,
    likedPostIds: Set<String>,
    helpfulTipIds: Set<String>,
    isSubmitting: Boolean,
    onSaveProfile: (displayName: String, studioName: String, bio: String, favoriteApp: String, onDone: () -> Unit) -> Unit,
    onOpenPost: (PhotoPost) -> Unit,
    onOpenTip: (CareTip) -> Unit,
    onToggleTipHelpful: (String) -> Unit,
    onDeleteTip: (CareTip) -> Unit,
    onEditTip: (CareTip) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }

    val context = LocalContext.current
    var resumeCount by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeCount++
        onPauseOrDispose {}
    }
    val account by produceState<AccountProfile?>(initialValue = null, resumeCount) {
        value = AccountLink.readProfile(context)
    }
    val avatar = remember(account) {
        account?.avatar?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    // "Goat Member" is the placeholder used when sign-in carried no name.
    val displayName = userProfile?.displayName?.takeIf { it.isNotBlank() && it != "Goat Member" }
        ?: account?.displayName?.takeIf { it.isNotBlank() }
        ?: fallbackDisplayName
    val studioName = userProfile?.farmName.orEmpty()
    val bio = userProfile?.bio.orEmpty()
    val favoriteApp = userProfile?.favoriteBreed.orEmpty()

    val myPhotos by remember(postsState, currentUserId) {
        derivedStateOf {
            (postsState as? UiState.Success)?.data
                ?.filter { it.authorId == currentUserId }
                .orEmpty()
        }
    }
    val likedPhotos by remember(postsState, likedPostIds) {
        derivedStateOf {
            (postsState as? UiState.Success)?.data
                ?.filter { it.id in likedPostIds }
                .orEmpty()
        }
    }
    val myTips by remember(tipsState, currentUserId) {
        derivedStateOf {
            (tipsState as? UiState.Success)?.data
                ?.filter { it.authorId == currentUserId }
                .orEmpty()
        }
    }
    val totalLikesReceived by remember(myPhotos) {
        derivedStateOf { myPhotos.sumOf { it.likesCount } }
    }

    val tokens = LocalGlassTokens.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "profile_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearGlassCard(shape = RoundedCornerShape(26.dp)),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (avatar != null) {
                            Image(
                                bitmap = avatar,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape),
                            )
                        } else {
                            MemberAvatar(name = displayName, size = 64.dp)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (studioName.isNotBlank()) {
                                Text(
                                    text = studioName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (favoriteApp.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Apps,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = favoriteApp,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("edit_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit_profile),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(label = "Posts", value = myPhotos.size.toString(), modifier = Modifier.weight(1f))
                        StatTile(label = "Hub Tips", value = myTips.size.toString(), modifier = Modifier.weight(1f))
                        StatTile(label = "Likes", value = totalLikesReceived.toString(), modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ManageAccounts,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.manage_goat_account))
                    }
                }
            }
        }

        account?.let { details ->
            item(key = "account_card") { AccountCard(details) }
        }

        item(key = "profile_tabs") {
            val labels = listOf("My Posts", "My Tips", "Liked")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = labels.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = tokens.activeNavPill,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            inactiveContainerColor = tokens.chipUnselectedTint,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                            activeBorderColor = tokens.specularBorderTop,
                            inactiveBorderColor = tokens.chipBorder,
                        ),
                        modifier = Modifier.testTag("profile_tab_$index"),
                    ) {
                        Text(label)
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (myPhotos.isEmpty()) {
                    item(key = "empty_my_photos") {
                        ProfileEmptyNote("You haven't shared any app screenshots or posts yet.")
                    }
                } else {
                    items(myPhotos.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        PhotoThumbnailRow(pair = pair, onOpenPost = onOpenPost)
                    }
                }
            }

            1 -> {
                if (myTips.isEmpty()) {
                    item(key = "empty_my_tips") {
                        ProfileEmptyNote("You haven't posted any tips or questions yet.")
                    }
                } else {
                    items(myTips, key = { it.id }) { tip ->
                        CareTipCard(
                            tip = tip,
                            isHelpful = tip.id in helpfulTipIds,
                            isAuthor = true,
                            onOpen = { onOpenTip(tip) },
                            onToggleHelpful = { onToggleTipHelpful(tip.id) },
                            onEdit = { onEditTip(tip) },
                            onDeleteRequest = { onDeleteTip(tip) },
                        )
                    }
                }
            }

            2 -> {
                if (likedPhotos.isEmpty()) {
                    item(key = "empty_liked") {
                        ProfileEmptyNote("Posts you like in the Feed will show up here.")
                    }
                } else {
                    items(likedPhotos.chunked(2), key = { row -> "like_" + row.joinToString("_") { it.id } }) { pair ->
                        PhotoThumbnailRow(pair = pair, onOpenPost = onOpenPost)
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initialName = displayName,
            initialStudio = studioName,
            initialBio = bio,
            initialFavoriteApp = favoriteApp,
            isSubmitting = isSubmitting,
            onDismiss = { showEditDialog = false },
            onSave = { name, studio, newBio, favApp ->
                onSaveProfile(name, studio, newBio, favApp) { showEditDialog = false }
            },
        )
    }
}

@Composable
private fun AccountCard(account: AccountProfile) {
    val rows = listOf(
        "Name" to account.displayName,
        "Handle" to account.handle,
        "Account ID" to account.number.takeIf { it > 0L }?.toString().orEmpty(),
        "Email" to account.email,
        "Phone" to account.phone,
        "Bio" to account.bio,
        "Member since" to account.createdAt.takeIf { it > 0L }
            ?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) }
            .orEmpty(),
    ).filter { it.second.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(26.dp))
            .testTag("goat_account_card"),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Goat Account",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            rows.forEach { (label, value) ->
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.clearGlassCard(
            shape = RoundedCornerShape(16.dp),
            borderWidth = 1.dp,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PhotoThumbnailRow(
    pair: List<PhotoPost>,
    onOpenPost: (PhotoPost) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        pair.forEach { post ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    .clickable { onOpenPost(post) },
            ) {
                Base64PhotoImage(
                    base64 = post.photoBase64,
                    cacheKey = post.id,
                    contentDescription = post.goatName.ifBlank { stringResource(R.string.cd_goat_photo) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ProfileEmptyNote(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(20.dp)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialStudio: String,
    initialBio: String,
    initialFavoriteApp: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var studio by remember { mutableStateOf(initialStudio) }
    var bio by remember { mutableStateOf(initialBio) }
    var favoriteApp by remember { mutableStateOf(initialFavoriteApp) }

    val tokens = LocalGlassTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalTint,
        title = { Text("Edit Profile", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Display name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input"),
                )
                OutlinedTextField(
                    value = studio,
                    onValueChange = { studio = it.take(60) },
                    label = { Text("Handle or studio") },
                    placeholder = { Text("e.g., @goated_dev") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(240) },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Favorite Goat app",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GOAT_ECOSYSTEM_APPS.take(4).forEach { appOption ->
                        FilterChip(
                            selected = favoriteApp == appOption,
                            onClick = { favoriteApp = if (favoriteApp == appOption) "" else appOption },
                            label = { Text(appOption) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, studio, bio, favoriteApp) },
                enabled = name.trim().isNotEmpty() && !isSubmitting,
                modifier = Modifier.testTag("save_profile_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
