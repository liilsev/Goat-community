package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ImageEncoder
import com.example.data.MediaRef
import com.example.data.SecureFiles

/** The shape of one item, so it can be shown whole without cropping. */
@Composable
fun mediaRatio(item: String): Float = remember(item) {
    val size = if (SecureFiles.isRef(item)) {
        MediaRef.parse(item).let { it.width to it.height }
    } else {
        ImageEncoder.decodeBase64(item)?.let { bytes ->
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            bounds.outWidth to bounds.outHeight
        } ?: (0 to 0)
    }
    if (size.first > 0 && size.second > 0) {
        size.first.toFloat() / size.second
    } else if (SecureFiles.isVideo(item)) {
        16f / 9f
    } else {
        4f / 3f
    }
}

/** A post's photos and videos, each shown in full; swipe when there are several. */
@Composable
fun PostMedia(value: String, cacheKey: String, contentDescription: String?, modifier: Modifier = Modifier) {
    val items = remember(value) { MediaRef.items(value) }
    if (items.isEmpty()) return
    val first = mediaRatio(items[0])
    val pager = rememberPagerState { items.size }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Several items share one frame; each is fitted inside it.
        val ratio = if (items.size == 1) first else first.coerceIn(0.75f, 1.6f)
        Box(
            modifier = Modifier
                .heightIn(max = 560.dp)
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(18.dp)),
        ) {
            HorizontalPager(state = pager) { page ->
                Base64PhotoImage(
                    base64 = items[page],
                    cacheKey = "$cacheKey/$page",
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (items.size > 1) {
                Text(
                    text = "${pager.currentPage + 1}/${items.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
