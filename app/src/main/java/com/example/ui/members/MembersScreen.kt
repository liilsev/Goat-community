package com.example.ui.members

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CareTip
import com.example.data.GOAT_ECOSYSTEM_APPS
import com.example.data.MemberProfile
import com.example.data.PhotoPost
import com.example.data.UiState
import com.example.ui.care.CareTipCard
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.ClearBlurGlassPanel
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.GlassPill
import com.example.ui.components.MemberAvatar
import com.example.ui.components.clearGlassCard
import com.example.ui.components.glassBackdropSource
import com.example.ui.components.rememberGlassBackdropState
import com.example.ui.theme.LocalGlassTokens

@Composable
fun MembersSearchScreen(
    membersState: UiState<List<MemberProfile>>,
    currentUserId: String,
    postsState: UiState<List<PhotoPost>>,
    tipsState: UiState<List<CareTip>>,
    onVisitMember: (MemberProfile) -> Unit,
    onMessageMember: (MemberProfile) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedAppFilter by remember { mutableStateOf("All") }
    val tokens = LocalGlassTokens.current

    val postCountsByAuthor by remember(postsState) {
        derivedStateOf {
            (postsState as? UiState.Success)?.data
                .orEmpty()
                .groupingBy { it.authorId }
                .eachCount()
        }
    }
    val tipCountsByAuthor by remember(tipsState) {
        derivedStateOf {
            (tipsState as? UiState.Success)?.data
                .orEmpty()
                .groupingBy { it.authorId }
                .eachCount()
        }
    }

    val filteredMembers by remember(membersState, searchQuery, selectedAppFilter) {
        derivedStateOf {
            val all = (membersState as? UiState.Success)?.data.orEmpty()
            val q = searchQuery.trim().lowercase()
            all.filter { member ->
                val matchesQuery = q.isEmpty() ||
                    member.displayName.lowercase().contains(q) ||
                    member.farmName.lowercase().contains(q) ||
                    member.bio.lowercase().contains(q) ||
                    member.favoriteBreed.lowercase().contains(q)
                val matchesApp = selectedAppFilter == "All" ||
                    member.favoriteBreed.equals(selectedAppFilter, ignoreCase = true)
                matchesQuery && matchesApp
            }.sortedWith(
                compareBy<MemberProfile> { it.userId == currentUserId }
                    .thenBy { it.displayName.lowercase() }
            )
        }
    }

    val appFilters = remember {
        listOf("All") + GOAT_ECOSYSTEM_APPS.take(4)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "search_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearGlassCard(shape = RoundedCornerShape(24.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Find Goat Community Members",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(80) },
                        placeholder = { Text("Search by name or app...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.cd_search_members),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = tokens.pillTint,
                            unfocusedContainerColor = tokens.chipUnselectedTint,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = tokens.chipBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("members_search_input"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        appFilters.forEach { app ->
                            val selected = selectedAppFilter == app
                            FilterChip(
                                selected = selected,
                                onClick = { selectedAppFilter = app },
                                label = {
                                    Text(
                                        text = if (app == "All") "All Apps" else app.removePrefix("Goat "),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = tokens.chipUnselectedTint,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = tokens.chipBorder,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                ),
                            )
                        }
                    }
                }
            }
        }

        when (membersState) {
            is UiState.Loading -> {
                item(key = "members_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item(key = "members_error") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearGlassCard(shape = RoundedCornerShape(22.dp))
                            .padding(18.dp),
                    ) {
                        Text(
                            text = membersState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (filteredMembers.isEmpty()) {
                    item(key = "members_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearGlassCard(shape = RoundedCornerShape(24.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = if (searchQuery.isBlank() && selectedAppFilter == "All") {
                                        "No members listed yet"
                                    } else {
                                        "No matching members"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Try a different name, handle, or app filter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    item(key = "members_count") {
                        Text(
                            text = "${filteredMembers.size} ${if (filteredMembers.size == 1) "member" else "members"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    items(filteredMembers, key = { it.userId.ifBlank { it.id } }) { member ->
                        val isMe = member.userId == currentUserId
                        MemberDirectoryCard(
                            member = member,
                            isMe = isMe,
                            postCount = postCountsByAuthor[member.userId] ?: 0,
                            tipCount = tipCountsByAuthor[member.userId] ?: 0,
                            onVisit = { onVisitMember(member) },
                            onMessage = { onMessageMember(member) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberDirectoryCard(
    member: MemberProfile,
    isMe: Boolean,
    postCount: Int,
    tipCount: Int,
    onVisit: () -> Unit,
    onMessage: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(24.dp))
            .clickable(enabled = !isMe, onClick = onVisit)
            .testTag("member_card_${member.userId}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MemberAvatar(name = member.displayName.ifBlank { "Goat Member" }, size = 50.dp, userId = member.userId)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = member.displayName.ifBlank { "Goat Member" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isMe) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "You",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (member.farmName.isNotBlank()) {
                        Text(
                            text = member.farmName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!isMe) {
                    IconButton(
                        onClick = onMessage,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .testTag("member_message_${member.userId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = stringResource(R.string.cd_message_member),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (member.bio.isNotBlank()) {
                Text(
                    text = member.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (member.favoriteBreed.isNotBlank()) {
                    GlassPill(
                        tint = tokens.pillTint,
                        horizontalPadding = 10.dp,
                        verticalPadding = 4.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = member.favoriteBreed,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "$postCount ${if (postCount == 1) "post" else "posts"} · $tipCount ${if (tipCount == 1) "tip" else "tips"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun MemberProfileVisitScreen(
    member: MemberProfile,
    postsState: UiState<List<PhotoPost>>,
    tipsState: UiState<List<CareTip>>,
    helpfulTipIds: Set<String>,
    currentUserId: String,
    onBack: () -> Unit,
    onMessageClick: () -> Unit,
    onOpenPost: (PhotoPost) -> Unit,
    onOpenTip: (CareTip) -> Unit,
    onToggleTipHelpful: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val backdropState = rememberGlassBackdropState()
    val tokens = LocalGlassTokens.current

    val memberPosts by remember(postsState, member.userId) {
        derivedStateOf {
            (postsState as? UiState.Success)?.data
                .orEmpty()
                .filter { it.authorId == member.userId }
        }
    }
    val memberTips by remember(tipsState, member.userId) {
        derivedStateOf {
            (tipsState as? UiState.Success)?.data
                .orEmpty()
                .filter { it.authorId == member.userId }
        }
    }
    val totalLikes = remember(memberPosts) {
        memberPosts.sumOf { it.likesCount + it.totalReactionsCount }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Source layer: ambient backdrop + scrollable profile content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(backdropState),
        ) {
            GlassAmbientBackdrop()

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 76.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "member_hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearGlassCard(shape = RoundedCornerShape(28.dp), elevated = true),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MemberAvatar(
                                name = member.displayName.ifBlank { "Goat Member" },
                                size = 80.dp,
                                userId = member.userId,
                            )
                            Text(
                                text = member.displayName.ifBlank { "Goat Member" },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (member.farmName.isNotBlank()) {
                                Text(
                                    text = member.farmName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (member.favoriteBreed.isNotBlank()) {
                                GlassPill(
                                    tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Uses ${member.favoriteBreed}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (member.bio.isNotBlank()) {
                                Text(
                                    text = member.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MemberStatTile(
                                    value = memberPosts.size.toString(),
                                    label = "Posts",
                                    modifier = Modifier.weight(1f),
                                )
                                MemberStatTile(
                                    value = memberTips.size.toString(),
                                    label = "Hub Tips",
                                    modifier = Modifier.weight(1f),
                                )
                                MemberStatTile(
                                    value = totalLikes.toString(),
                                    label = "Love",
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            if (member.userId != currentUserId) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = onMessageClick,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("visit_message_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Message ${member.displayName.substringBefore(" ").ifBlank { "Member" }}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "member_tabs") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                inactiveContainerColor = tokens.chipUnselectedTint,
                            ),
                            label = { Text("Posts (${memberPosts.size})") },
                        )
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                inactiveContainerColor = tokens.chipUnselectedTint,
                            ),
                            label = { Text("Tips & Q&A (${memberTips.size})") },
                        )
                    }
                }

                if (selectedTab == 0) {
                    if (memberPosts.isEmpty()) {
                        item(key = "no_member_posts") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clearGlassCard(shape = RoundedCornerShape(22.dp))
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No shared posts yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        val rows = memberPosts.chunked(2)
                        items(rows, key = { row -> row.joinToString("_") { it.id } }) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { post ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clearGlassCard(shape = RoundedCornerShape(20.dp))
                                            .clickable { onOpenPost(post) }
                                            .testTag("member_post_${post.id}"),
                                    ) {
                                        Column {
                                            Base64PhotoImage(
                                                base64 = post.photoBase64,
                                                cacheKey = post.id,
                                                contentDescription = post.goatName.ifBlank { stringResource(R.string.cd_goat_photo) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(4f / 3f)
                                                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                                            )
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = post.goatName.ifBlank { "App Post" },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = post.caption,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (row.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    if (memberTips.isEmpty()) {
                        item(key = "no_member_tips") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clearGlassCard(shape = RoundedCornerShape(22.dp))
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No App Hub tips or questions yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(memberTips, key = { it.id }) { tip ->
                            CareTipCard(
                                tip = tip,
                                isHelpful = tip.id in helpfulTipIds,
                                isAuthor = tip.authorId == currentUserId,
                                onOpen = { onOpenTip(tip) },
                                onToggleHelpful = { onToggleTipHelpful(tip.id) },
                                onEdit = {},
                                onDeleteRequest = {},
                            )
                        }
                    }
                }
            }
        }

        // Sibling floating clear blur glass top bar
        ClearBlurGlassPanel(
            shape = RoundedCornerShape(24.dp),
            backdropState = backdropState,
            blurRadius = 24.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("member_visit_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Text(
                    text = member.displayName.ifBlank { "Member Profile" },
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MemberStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.pillTint)
            .border(1.dp, tokens.chipBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
