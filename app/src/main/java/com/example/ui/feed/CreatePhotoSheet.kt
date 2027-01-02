package com.example.ui.feed

import com.example.data.SecureFiles
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GOAT_ECOSYSTEM_APPS
import com.example.data.POST_TAG_CHIPS
import com.example.data.PhotoPost
import com.example.ui.components.Base64PhotoImage
import com.example.ui.theme.LocalGlassTokens

private const val MAX_ITEMS = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePhotoSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onPublish: (appName: String, tag: String, caption: String, photoBase64: String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var picked by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedApp by remember { mutableStateOf(GOAT_ECOSYSTEM_APPS.first()) }
    var customTag by remember { mutableStateOf("Showcase") }
    var caption by remember { mutableStateOf("") }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_ITEMS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            picked = (picked + uris.map { SecureFiles.picked(context, it) }).distinct().take(MAX_ITEMS)
        }
    }

    val tokens = LocalGlassTokens.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.modalTint,
        scrimColor = tokens.scrimTint,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Share an App Post",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            if (picked.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    picked.forEach { item ->
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Base64PhotoImage(
                                base64 = item,
                                cacheKey = item,
                                contentDescription = stringResource(R.string.cd_goat_photo),
                                modifier = Modifier.fillMaxSize(),
                            )
                            IconButton(
                                onClick = { picked = picked - item },
                                modifier = Modifier.align(Alignment.TopEnd),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_remove_picture))
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
                enabled = picked.size < MAX_ITEMS,
                modifier = Modifier.fillMaxWidth().testTag("pick_photo_button"),
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = stringResource(R.string.cd_pick_photo))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (picked.isEmpty()) "Add photos or videos" else "Add more (${picked.size})")
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Which Goat app?",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GOAT_ECOSYSTEM_APPS.forEach { appName ->
                        FilterChip(
                            selected = selectedApp == appName,
                            onClick = { selectedApp = appName },
                            label = { Text(appName) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tag (optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    POST_TAG_CHIPS.forEach { tag ->
                        FilterChip(
                            selected = customTag == tag,
                            onClick = { customTag = if (customTag == tag) "" else tag },
                            label = { Text(tag) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(600) },
                label = { Text("Caption") },
                placeholder = { Text("Share what you built, discovered, or love about this app...") },
                minLines = 3,
                maxLines = 5,
                supportingText = { Text("${caption.length}/600") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("photo_caption_input"),
            )

            val canPost = picked.isNotEmpty() && caption.trim().isNotEmpty() && !isSubmitting

            Button(
                onClick = {
                    onPublish(selectedApp, customTag, caption, picked.joinToString("|"))
                },
                enabled = canPost,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_photo_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Posting...")
                } else {
                    Text(stringResource(R.string.action_share_photo))
                }
            }
        }
    }
}

@Composable
fun EditPhotoPostDialog(
    post: PhotoPost,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (caption: String, appName: String, tag: String) -> Unit,
) {
    var caption by remember(post.id) { mutableStateOf(post.caption) }
    var appName by remember(post.id) { mutableStateOf(post.goatName) }
    var tag by remember(post.id) { mutableStateOf(post.breed) }

    val tokens = LocalGlassTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalTint,
        title = { Text("Edit Post", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it.take(40) },
                    label = { Text("App name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it.take(40) },
                    label = { Text("Tag") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(600) },
                    label = { Text("Caption") },
                    minLines = 3,
                    maxLines = 5,
                    supportingText = { Text("${caption.length}/600") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(caption, appName, tag) },
                enabled = caption.trim().isNotEmpty() && !isSubmitting,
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
