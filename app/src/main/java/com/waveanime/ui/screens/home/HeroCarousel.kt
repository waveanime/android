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
import androidx.compose.material.icons.outlined.Info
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
        useLandscapeArtwork -> 430.dp
        else -> (config.screenHeightDp * 0.62f).dp.coerceIn(480.dp, 560.dp)
    }
    val cardShape = MaterialTheme.shapes.extraLarge // 28dp MD3E framed card

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { heroes.size }
    )
    val coroutineScope = rememberCoroutineScope()
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    var isHeroFocused by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    // Auto-scroll every 10s (keyed without isScrollInProgress so animateScrollToPage never self-cancels)
    val shouldPauseAutoScroll = isDragged || (isTv && isHeroFocused)
    LaunchedEffect(pagerState.currentPage, shouldPauseAutoScroll, heroes.size) {
        if (!shouldPauseAutoScroll && heroes.size > 1) {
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
            .padding(horizontal = 16.dp)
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
            pageSpacing = 12.dp,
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
                // Full-bleed poster/cover with subtle parallax on swipe
                WaveAsyncImage(
                    url = imageUrl,
                    contentDescription = hero.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.07f
                            scaleY = 1.07f
                            translationX = pageOffset * 52f
                        }
                )

                // Cinema left scrim on TV/landscape
                if (useLandscapeArtwork) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.8f),
                                    0.45f to Color.Black.copy(alpha = 0.35f),
                                    0.78f to Color.Transparent
                                )
                            )
                    )
                }

                // Clean bottom dark scrim leaving upper ~55% completely bright & crisp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.50f to Color.Transparent,
                                0.78f to Color.Black.copy(alpha = 0.68f),
                                1.0f to Color.Black.copy(alpha = 0.90f)
                            )
                        )
                )

                // Clean Web-inspired layout inside MD3E card: Title + borderless pills + 2 bottom actions
                val isCentered = !useLandscapeArtwork
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (useLandscapeArtwork) 0.58f else 1f)
                        .align(if (isCentered) Alignment.BottomCenter else Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = hero.title,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Larger borderless progress pills right below the title (like the web card)
                    if (heroes.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(heroes.size) { index ->
                                val isSelected = pagerState.currentPage == index
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .width(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.28f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(if (shouldPauseAutoScroll) 1f else progress.value)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .width(12.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.34f))
                                            .clickable {
                                                coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                            }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom action bar: full-width "Plus d'infos" pill + rounded square Share button
                    if (isTv) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Plus d'infos",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onHeroClick(hero) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Plus d'infos",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { shareHero(hero) },
                                shape = RoundedCornerShape(16.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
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
    }
}
