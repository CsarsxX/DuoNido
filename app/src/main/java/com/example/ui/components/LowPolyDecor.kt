package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CoupleEvent
import com.example.data.model.PetType
import com.example.ui.theme.LocalDuoColors
import com.example.ui.theme.PixelFontFamily
import kotlin.math.max

@Composable
fun LowPolyBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val duoColors = LocalDuoColors.current
    val bgColor = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                val w = size.width
                val h = size.height
                val p1 = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.65f, 0f)
                    lineTo(w * 0.25f, h * 0.24f)
                    close()
                }
                val p2 = Path().apply {
                    moveTo(w * 0.65f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.30f)
                    lineTo(w * 0.25f, h * 0.24f)
                    close()
                }
                val p3 = Path().apply {
                    moveTo(0f, h * 0.72f)
                    lineTo(w * 0.55f, h)
                    lineTo(0f, h)
                    close()
                }
                val p4 = Path().apply {
                    moveTo(w, h * 0.62f)
                    lineTo(w, h)
                    lineTo(w * 0.42f, h)
                    close()
                }
                drawPath(p1, duoColors.facetTintA)
                drawPath(p2, duoColors.facetTintB)
                drawPath(p3, duoColors.facetTintC)
                drawPath(p4, duoColors.facetTintB)
            }
    ) {
        content()
    }
}

@Composable
fun LowPolyCard(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val outlineColor = MaterialTheme.colorScheme.outline
    val shape = CutCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 18.dp)

    val cardContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val cornerPath = Path().apply {
                        moveTo(size.width - 68f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, 68f)
                        close()
                    }
                    drawPath(cornerPath, accentColor.copy(alpha = 0.16f))
                }
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = surfaceColor,
            tonalElevation = 2.dp,
            border = BorderStroke(1.2.dp, outlineColor),
            content = cardContent
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = surfaceColor,
            tonalElevation = 2.dp,
            border = BorderStroke(1.2.dp, outlineColor),
            content = cardContent
        )
    }
}

@Composable
fun PixelBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .border(1.5.dp, contentColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontFamily = PixelFontFamily,
            fontSize = 9.sp,
            lineHeight = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PixelPetCanvas(
    petType: PetType,
    happiness: Int,
    energy: Int,
    isBurstingHearts: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 156.dp
) {
    val transition = rememberInfiniteTransition(label = "pet_idle")
    val bounce by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pet_bounce"
    )
    val heartPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heart_pulse"
    )

    val grid = when (petType) {
        PetType.FOX -> listOf(
            "..OO....OO..",
            ".OYYO..OYYO.",
            ".OYYOOOOYYO.",
            ".OOOOOOOOOO.",
            "OOOWOOOOOWOO",
            "OOBWOOOOOWBO",
            "OOOOOOWOOOOO",
            ".OOWWWWWWO..",
            "..OOOOOOOO..",
            "..OYYOOYYO..",
            "..OO....OO..",
            "............"
        )
        PetType.CAT -> listOf(
            ".OO......OO.",
            ".OPO....OPO.",
            ".OOOOOOOOOO.",
            "OOOOOOOOOOOO",
            "OOBOOOOOOBOO",
            "OOOOOPOOOOOO",
            "OOOWWWWWWWOO",
            ".OOOOOOOOOO.",
            "..OOOWWOOO..",
            "..OOOOOOOO..",
            "..OO....OO..",
            "............"
        )
        PetType.AXOLOTL -> listOf(
            "PP........PP",
            "PPP.PPPP.PPP",
            ".PPPPPPPPPP.",
            "PPBPPPPPPBPP",
            "PPPPPPPPPPPP",
            ".PPPRRRRPPO.",
            "..PPPPPPPP..",
            "..PWWWWWWP..",
            "..PPPPPPPP..",
            "..PP....PP..",
            "............",
            "............"
        )
        PetType.DRAGON -> listOf(
            "..YY....YY..",
            "..GG.GG.GG..",
            ".GGGGGGGGGG.",
            "GGBGGGGGGGBG",
            "GGGGGGGGGGGG",
            ".GGYYYYYYGG.",
            "..GGGGGGGG..",
            ".YGGYYYYGGY.",
            "..GGGGGGGG..",
            "..GG....GG..",
            "............",
            "............"
        )
    }

    val palette = when (petType) {
        PetType.FOX -> mapOf(
            'O' to Color(0xFFFF6B35),
            'Y' to Color(0xFFFFB703),
            'W' to Color(0xFFFFF8F2),
            'B' to Color(0xFF1F1B24)
        )
        PetType.CAT -> mapOf(
            'O' to Color(0xFF7B61FF),
            'P' to Color(0xFFFF8FA3),
            'W' to Color(0xFFF8F7FF),
            'B' to Color(0xFF191724)
        )
        PetType.AXOLOTL -> mapOf(
            'P' to Color(0xFFFF758F),
            'R' to Color(0xFFFF4D6D),
            'W' to Color(0xFFFFE5EC),
            'O' to Color(0xFFFF8FA3),
            'B' to Color(0xFF1F1B24)
        )
        PetType.DRAGON -> mapOf(
            'G' to Color(0xFF2EC4B6),
            'Y' to Color(0xFFFFD166),
            'B' to Color(0xFF102A2E)
        )
    }

    val sleepy = energy < 25
    val heartColor = if (happiness >= 60) Color(0xFFFF4D6D) else Color(0xFFFFB703)

    Canvas(modifier = modifier.size(sizeDp)) {
        val cols = 12
        val pixel = minOf(size.width, size.height) / (cols + 2)
        val offsetX = (size.width - cols * pixel) / 2f
        val offsetY = (size.height - cols * pixel) / 2f + bounce

        // Shadow oval
        drawOval(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset(offsetX + pixel * 2f, offsetY + pixel * 10.6f - bounce),
            size = Size(pixel * 8f, pixel * 1.1f)
        )

        for (r in grid.indices) {
            val row = grid[r]
            for (c in row.indices) {
                val ch = row[c]
                if (ch == '.') continue
                val color = palette[ch] ?: continue
                // Close eyes when sleepy
                val finalColor = if (sleepy && ch == 'B') color.copy(alpha = 0.25f) else color
                drawRect(
                    color = finalColor,
                    topLeft = Offset(offsetX + c * pixel, offsetY + r * pixel),
                    size = Size(pixel + 0.5f, pixel + 0.5f)
                )
            }
        }

        // Pixel heart above head when happy or tapped
        if (happiness >= 55 || isBurstingHearts) {
            val hSize = pixel * 0.45f
            val hx = offsetX + pixel * 9.8f
            val hy = offsetY - pixel * (0.4f + heartPulse * 0.6f)
            val heartPts = listOf(
                1 to 0, 3 to 0,
                0 to 1, 1 to 1, 2 to 1, 3 to 1, 4 to 1,
                1 to 2, 2 to 2, 3 to 2,
                2 to 3
            )
            heartPts.forEach { (px, py) ->
                drawRect(
                    color = heartColor,
                    topLeft = Offset(hx + px * hSize, hy + py * hSize),
                    size = Size(hSize + 0.4f, hSize + 0.4f)
                )
            }
        }
    }
}

@Composable
fun CountdownBanner(
    event: CoupleEvent,
    nowMillis: Long,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val diff = max(0L, event.eventDateMillis - nowMillis)
    val totalMinutes = diff / 60_000L
    val days = totalMinutes / (60 * 24)
    val hours = (totalMinutes % (60 * 24)) / 60
    val minutes = totalMinutes % 60
    val isTodayOrPassed = diff == 0L

    LowPolyCard(
        modifier = modifier,
        accentColor = MaterialTheme.colorScheme.tertiary,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                PixelBadge(
                    text = "CUENTA REGRESIVA",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.eventDateKey,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (isTodayOrPassed) {
                    PixelBadge(
                        text = "¡ES HOY! 🎉",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = "${days}d ${hours}h",
                        fontFamily = PixelFontFamily,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${minutes} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
