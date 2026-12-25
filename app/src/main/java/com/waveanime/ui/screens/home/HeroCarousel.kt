package com.waveanime.ui.screens.home

import android.content.Intent
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

    val context = LocalContext.current
    val isTv = rememberIsTv()
    val config = LocalConfiguration.current
    val useLandscapeArtwork = isTv || config.screenWidthDp >= 600
    val heroHeight = when {
        isTv -> 410.dp
        useLandscapeArtwork -> 450.dp
        else -> (config.screenHeightDp * 0.68f).dp.coerceIn(520.dp, 620.dp)
    }
    val cardShape = if (isTv) {
        MaterialTheme.shapes.extraLarge
    } else {
        RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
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

    fun shareHero(hero: HeroItem) {
        val url = MediaUrl.serieWebUrl(hero.id)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, hero.title)
            putExtra(Intent.EXTRA_TEXT, "${hero.title}\n$url")
        }
        context.startActivity(Intent.createChooser(intent, "Partager l'anime"))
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
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .coerceIn(-1f, 1f)

            val surfaceColor = MaterialTheme.colorScheme.surface

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isTv) {
                            Modifier.tvClickable(
                                shape = cardShape,
                                focusedScale = 1.01f,
                                onClick = { onHeroClick(hero) }
                            )
                        } else {
                            Modifier
                                .clip(cardShape)
                                .clickable { onHeroClick(hero) }
                        }
                    )
            ) {
                // Artwork with subtle cinema parallax on horizontal swipe
                WaveAsyncImage(
                    url = imageUrl,
                    contentDescription = hero.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.07f
                            scaleY = 1.07f
                            translationX = pageOffset * 56f
                        }
                )

                // Light top scrim for status bar & floating brand title
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent)
                            )
                        )
                )

                // Extra left-to-right scrim on TV/landscape for cinema readability
                if (useLandscapeArtwork) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to surfaceColor.copy(alpha = 0.88f),
                                    0.45f to surfaceColor.copy(alpha = 0.45f),
                                    0.78f to Color.Transparent
                                )
                            )
                    )
                }

                // Multi-stop bottom gradient: top ~44% stays completely bright and unobstructed
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.44f to Color.Transparent,
                                0.72f to surfaceColor.copy(alpha = 0.72f),
                                0.88f to surfaceColor.copy(alpha = 0.94f),
                                1.0f to surfaceColor
                            )
                        )
                )

                // Editorial metadata & MD3E action row
                val isCentered = !useLandscapeArtwork
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (useLandscapeArtwork) 0.62f else 1f)
                        .align(if (isCentered) Alignment.BottomCenter else Alignment.BottomStart)
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            bottom = 44.dp
                        ),
                    horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Metadata pills (Format, Popularity, Year, Genres)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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

                        hero.releaseYear?.let { year ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "$year",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        hero.genres.take(if (isCentered) 1 else 2).forEach { genre ->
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
                        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    hero.synopsis?.takeIf { it.isNotBlank() }?.let { synopsis ->
                        Text(
                            text = synopsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Action row: MD3E Pill CTA + Share button (mobile), visual CTA pill on TV (single focus stop)
                    if (isTv) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            tonalElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Voir l'anime",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onHeroClick(hero) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Voir l'anime",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { shareHero(hero) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Partager l'anime"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Frosted pill container for progress indicators
        if (heroes.size > 1) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(heroes.size) { index ->
                        val isSelected = pagerState.currentPage == index
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .height(5.dp)
                                    .width(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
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
                                    .height(5.dp)
                                    .width(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f))
                                    .clickable {
                                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
