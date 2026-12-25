package com.waveanime.ui.screens.home

import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.HeroItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.util.rememberIsTv
import com.waveanime.ui.util.tvClickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val AUTO_SCROLL_DURATION_MS = 10_000L

@Composable
fun HeroCarousel(
    heroes: List<HeroItem>,
    onHeroClick: (HeroItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (heroes.isEmpty()) return

    val isTv = rememberIsTv()
    val config = LocalConfiguration.current
    val useLandscapeArtwork = isTv || config.screenWidthDp >= 600
    val heroHeight = if (isTv) 340.dp else if (useLandscapeArtwork) 380.dp else 440.dp
    val cardShape = if (isTv) {
        MaterialTheme.shapes.extraLarge
    } else {
        RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { heroes.size }
    )
    val coroutineScope = rememberCoroutineScope()
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val isScrollInProgress = pagerState.isScrollInProgress
    var isHeroFocused by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    LaunchedEffect(pagerState.currentPage, isScrollInProgress, isDragged, isHeroFocused) {
        if (!isScrollInProgress && !isDragged && !isHeroFocused && heroes.size > 1) {
            try {
                progress.snapTo(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = AUTO_SCROLL_DURATION_MS.toInt(),
                        easing = LinearEasing
                    )
                )
                val nextPage = (pagerState.currentPage + 1) % heroes.size
                pagerState.animateScrollToPage(
                    page = nextPage,
                    animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
                )
            } catch (_: CancellationException) {
            }
        } else {
            progress.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isTv) Modifier.padding(horizontal = 16.dp, vertical = 8.dp) else Modifier)
            .height(heroHeight)
            .onFocusChanged { isHeroFocused = it.hasFocus }
            .onPreviewKeyEvent { keyEvent ->
                if (isTv && heroes.size > 1 && keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            val next = (pagerState.currentPage + 1) % heroes.size
                            coroutineScope.launch { pagerState.animateScrollToPage(next) }
                            true
                        }

                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (pagerState.currentPage > 0) {
                                val prev = pagerState.currentPage - 1
                                coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                                true
                            } else {
                                false
                            }
                        }

                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            pageSpacing = if (isTv) 16.dp else 0.dp,
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
        ) { page ->
            val hero = heroes[page]
            val imageUrl = if (useLandscapeArtwork) {
                MediaUrl.cover(hero.id, isLarge = true)
            } else {
                MediaUrl.poster(hero.id, isLarge = true)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .tvClickable(
                        shape = cardShape,
                        focusedScale = 1.01f,
                        onClick = { onHeroClick(hero) }
                    )
            ) {
                WaveAsyncImage(
                    url = imageUrl,
                    contentDescription = hero.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top scrim for floating bar readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                )

                // Bottom scrim melting into Material You surface
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight * 0.72f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                )

                // Hero metadata & MD3E pill CTA
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (isTv) 0.65f else 1f)
                        .align(Alignment.BottomStart)
                        .padding(start = 20.dp, end = 20.dp, bottom = 38.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = MediaUrl.formatLabel(hero.format).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        hero.score?.takeIf { it > 0.0 }?.let { score ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = "Popularité",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${score.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        hero.genres.take(2).forEach { genre ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = genre.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = hero.title,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    hero.synopsis?.takeIf { it.isNotBlank() }?.let { synopsis ->
                        Text(
                            text = synopsis,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Expressive MD3E pill CTA
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Voir l'anime",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

        // Expressive progress pills
        if (heroes.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(heroes.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(if (isDragged || isHeroFocused) 1f else progress.value)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                        )
                    }
                }
            }
        }
    }
}
