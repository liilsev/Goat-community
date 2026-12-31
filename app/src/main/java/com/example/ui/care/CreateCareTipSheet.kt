package com.example.ui.care

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CareCategory
import com.example.data.CarePostType
import com.example.data.CareTip
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalGlassTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateCareTipSheet(
    initialPostType: CarePostType,
    editingTip: CareTip? = null,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CarePostType, CareCategory, String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var postType by remember(editingTip?.id, initialPostType) {
        mutableStateOf(editingTip?.parsedType ?: initialPostType)
    }
    var category by remember(editingTip?.id) {
        mutableStateOf(editingTip?.parsedCategory ?: CareCategory.APP_STORE)
    }
    var title by remember(editingTip?.id) {
        mutableStateOf(editingTip?.title.orEmpty())
    }
    var body by remember(editingTip?.id) {
        mutableStateOf(editingTip?.body.orEmpty())
    }

    val isTitleValid = title.trim().length in 3..120
    val isBodyValid = body.trim().length in 10..2000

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
                    text = when {
                        editingTip != null -> "Edit Hub Post"
                        postType == CarePostType.ADVICE -> "Post an App Tip"
                        else -> "Ask the Community"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CarePostType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = postType == type,
                        onClick = { postType = type },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CarePostType.entries.size,
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = if (type == CarePostType.QUESTION) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            activeContentColor = if (type == CarePostType.QUESTION) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        ),
                        modifier = Modifier.testTag("care_compose_type_${type.name.lowercase()}"),
                    ) {
                        Text(if (type == CarePostType.ADVICE) "Share Tip" else "Ask Question")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "App / Topic",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CareCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(cat.displayLabel) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
                Text(
                    text = category.shortTip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = {
                    Text(if (postType == CarePostType.ADVICE) "Headline" else "Your question")
                },
                placeholder = {
                    Text(
                        if (postType == CarePostType.ADVICE) {
                            "e.g., Fastest shortcuts inside Goat Browser"
                        } else {
                            "e.g., Best theme setup for Goat Keyboard?"
                        }
                    )
                },
                singleLine = true,
                supportingText = { Text("${title.length}/120 (min 3 characters)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("care_title_input"),
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it.take(2000) },
                label = {
                    Text(if (postType == CarePostType.ADVICE) "Details & steps" else "Context & feedback")
                },
                placeholder = {
                    Text(
                        if (postType == CarePostType.ADVICE) {
                            "Walk through your setup, favorite features, or quick trick..."
                        } else {
                            "Share which Goat app version you're using and what you'd like help with..."
                        }
                    )
                },
                minLines = 5,
                maxLines = 10,
                supportingText = { Text("${body.length}/2000 (min 10 characters)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("care_body_input"),
            )

            Button(
                onClick = { onSubmit(postType, category, title, body) },
                enabled = isTitleValid && isBodyValid && !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (postType == CarePostType.QUESTION) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (postType == CarePostType.QUESTION) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_care_button"),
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
                    Text(
                        when {
                            editingTip != null -> stringResource(R.string.action_save)
                            postType == CarePostType.ADVICE -> stringResource(R.string.action_post_tip)
                            else -> stringResource(R.string.action_ask_question)
                        }
                    )
                }
            }
        }
    }
}
