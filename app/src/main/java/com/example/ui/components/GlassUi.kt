package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens

@Stable
class GlassBackdropState(
    val layer: GraphicsLayer,
) {
    var rootOffsetInRoot by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdropState(): GlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdropState(layer) }
}

/**
 * Records the live rendered pixels of the backdrop/scrollable content into [state]
 * so sibling floating glass bars can apply real GPU-accelerated blur underneath them.
 */
fun Modifier.glassBackdropSource(state: GlassBackdropState): Modifier =
    this
        .onGloballyPositioned { coords ->
            state.rootOffsetInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            if (size.width > 0f && size.height > 0f) {
                state.layer.record {
                    this@drawWithContent.drawContent()
                }
                drawLayer(state.layer)
            } else {
                drawContent()
            }
        }

/**
 * Luminous ambient gradient mesh canvas rendered behind the entire app so clear
 * frosted glass cards, floating bars, and pills refract color and depth naturally.
 */
@Composable
fun GlassAmbientBackdrop(
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val useNativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        tokens.bgTop,
                        tokens.bgMid,
                        tokens.bgBottom,
                    ),
                    start = Offset.Zero,
                    end = Offset(1200f, 2400f),
                )
            ),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(if (useNativeBlur) Modifier.blur(64.dp) else Modifier),
        ) {
            val w = size.width
            val h = size.height
            val a = tokens.orbAlpha

            // Top-left luminous cobalt orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.orbPrimary.copy(alpha = a),
                        tokens.orbPrimary.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.14f, h * 0.12f),
                    radius = w * 0.85f,
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.14f, h * 0.12f),
            )

            // Top-right cyan glass refraction orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.orbSecondary.copy(alpha = a * 0.90f),
                        tokens.orbSecondary.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.92f, h * 0.22f),
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.92f, h * 0.22f),
            )

            // Mid-left violet prism orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.orbHighlight.copy(alpha = a * 0.72f),
                        tokens.orbHighlight.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.12f, h * 0.56f),
                    radius = w * 0.78f,
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.12f, h * 0.56f),
            )

            // Bottom-right warm coral sparkle orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.orbAccent.copy(alpha = a * 0.68f),
                        tokens.orbAccent.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.86f, h * 0.78f),
                    radius = w * 0.76f,
                ),
                radius = w * 0.76f,
                center = Offset(w * 0.86f, h * 0.78f),
            )

            // Bottom-left cool cyan lift
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.orbSecondary.copy(alpha = a * 0.55f),
                        tokens.orbSecondary.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.28f, h * 0.94f),
                    radius = w * 0.70f,
                ),
                radius = w * 0.70f,
                center = Offset(w * 0.28f, h * 0.94f),
            )
        }
    }
}

/**
 * Crisp clear glass surface modifier for cards, tiles, and containers sitting
 * over the ambient mesh backdrop.
 */
@Composable
fun Modifier.clearGlassCard(
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 1.dp,
    elevated: Boolean = false,
): Modifier {
    val tokens = LocalGlassTokens.current
    val topTint = if (elevated) tokens.elevatedBarTint else tokens.cardTopTint
    val bottomTint = if (elevated) tokens.elevatedBarBottomTint else tokens.cardBottomTint
    val shadowColor = if (tokens.isDark) Color.Black.copy(alpha = 0.42f) else Color(0x220F2859)

    return this
        .shadow(
            elevation = if (elevated) 14.dp else 8.dp,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor,
            clip = false,
        )
        .clip(shape)
        .background(
            brush = Brush.linearGradient(
                colors = listOf(topTint, bottomTint),
            ),
            shape = shape,
        )
        .drawBehind {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(tokens.innerGlowTop, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.36f,
                )
            )
        }
        .border(
            width = borderWidth,
            brush = Brush.linearGradient(
                colors = listOf(
                    tokens.specularBorderTop,
                    tokens.specularBorderMid,
                    tokens.specularBorderBottom,
                )
            ),
            shape = shape,
        )
}

/**
 * Floating clear blur glass panel that samples and blurs live underlying pixels
 * from [backdropState] on Android 12+ (API 31+), with crisp specular rim highlights.
 */
@Composable
fun ClearBlurGlassPanel(
    shape: Shape,
    modifier: Modifier = Modifier,
    backdropState: GlassBackdropState? = null,
    blurRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    topTintOverride: Color? = null,
    bottomTintOverride: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shadowElevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val density = LocalDensity.current
    val isPreview = LocalInspectionMode.current
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }

    val topTint = topTintOverride ?: tokens.elevatedBarTint
    val bottomTint = bottomTintOverride ?: tokens.elevatedBarBottomTint
    val shadowColor = if (tokens.isDark) Color.Black.copy(alpha = 0.50f) else Color(0x280F2859)

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                positionInRoot = coords.positionInRoot()
            }
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
                clip = false,
            )
            .clip(shape),
    ) {
        if (backdropState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isPreview) {
            val blurPx = with(density) { blurRadius.toPx() }
            val offsetX = positionInRoot.x - backdropState.rootOffsetInRoot.x
            val offsetY = positionInRoot.y - backdropState.rootOffsetInRoot.y
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        renderEffect = BlurEffect(
                            radiusX = blurPx,
                            radiusY = blurPx,
                            edgeTreatment = TileMode.Mirror,
                        )
                        clip = true
                    }
                    .drawBehind {
                        val layer = backdropState.layer
                        if (layer.size.width > 0 && layer.size.height > 0) {
                            translate(left = -offsetX, top = -offsetY) {
                                drawLayer(layer)
                            }
                        }
                    },
            )
        }

        // Translucent crystal frost tint + specular reflection sheen + crisp hairline rim
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(topTint, bottomTint),
                    )
                )
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(tokens.innerGlowTop, Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.45f,
                        )
                    )
                }
                .border(
                    width = borderWidth,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            tokens.specularBorderTop,
                            tokens.specularBorderMid,
                            tokens.specularBorderBottom,
                        )
                    ),
                    shape = shape,
                ),
        )

        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Translucent glass pill button for secondary/overlay actions (like image tags or CTAs).
 */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tint: Color? = null,
    borderColor: Color? = null,
    horizontalPadding: Dp = 12.dp,
    verticalPadding: Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(999.dp)
    val baseMod = modifier
        .clip(shape)
        .background(tint ?: tokens.pillTint)
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    borderColor ?: tokens.specularBorderTop,
                    borderColor?.copy(alpha = 0.4f) ?: tokens.specularBorderMid,
                )
            ),
            shape = shape,
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Row(
        modifier = baseMod.padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        content()
    }
}
