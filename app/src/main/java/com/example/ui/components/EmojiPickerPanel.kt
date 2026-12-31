package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassTokens

private data class EmojiCategory(
    val label: String,
    val emojis: List<String>,
)

private val EMOJI_CATEGORIES = listOf(
    EmojiCategory(
        label = "Smileys",
        emojis = listOf(
            "😀", "😄", "😁", "😂", "🤣", "😊", "😍", "🥰",
            "😘", "😎", "🤩", "🥳", "😏", "😌", "😴", "🤔",
            "🤗", "🤭", "😮", "🤯", "😢", "😭", "😅", "😇",
            "🤪", "😬", "🙏", "🤝", "✌️", "🤞", "🫶", "🫡",
        ),
    ),
    EmojiCategory(
        label = "Hype",
        emojis = listOf(
            "🔥", "👑", "🐐", "💯", "⭐", "🌟", "✨", "⚡",
            "🚀", "💎", "🏆", "🥇", "🎉", "🎊", "👏", "🙌",
            "👍", "👎", "💪", "❤️", "💙", "💜", "🤍", "🖤",
            "💖", "🧡", "💚", "💥", "🌈", "🎯", "📈", "🔊",
        ),
    ),
    EmojiCategory(
        label = "Apps",
        emojis = listOf(
            "📱", "📲", "💻", "🖥️", "📺", "⌨️", "🌐", "🧭",
            "📸", "🖼️", "🎥", "🎬", "🎧", "🎤", "🎵", "🎶",
            "💬", "🗨️", "📩", "🔔", "⚙️", "🧩", "🛠️", "🔒",
            "📦", "🎨", "🕹️", "🎮", "🔍", "📡", "🔋", "💾",
        ),
    ),
)

/**
 * Compact clear-glass emoji drawer inserted above chat or comment composers.
 */
@Composable
fun EmojiPickerPanel(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategoryIdx by remember { mutableIntStateOf(0) }
    val tokens = LocalGlassTokens.current
    val category = EMOJI_CATEGORIES[selectedCategoryIdx]

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EMOJI_CATEGORIES.forEachIndexed { idx, cat ->
                val selected = idx == selectedCategoryIdx
                val shape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            } else {
                                tokens.chipUnselectedTint
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                tokens.chipBorder
                            },
                            shape = shape,
                        )
                        .clickable { selectedCategoryIdx = idx }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("emoji_tab_${cat.label.lowercase()}"),
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 48.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .testTag("emoji_grid"),
        ) {
            items(category.emojis, key = { it }) { emoji ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onEmojiSelected(emoji) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = emoji,
                        fontSize = 24.sp,
                    )
                }
            }
        }
    }
}
