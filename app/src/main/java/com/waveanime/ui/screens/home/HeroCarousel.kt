package com.waveanime.ui.screens.home

import android.content.Intent
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.CarouselItemScope
import androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.waveanime.data.model.HeroItem
import com.waveanime.data.util.MediaUrl
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.rememberIsTv
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val AUTO_SCROLL_DURATION_MS = 10_000L

private fun CarouselItemScope.calculateOverlayAlpha(): Float {
    val drawInfo = carouselItemDrawInfo
    val expansionFraction = if (drawInfo.maxSize > drawInfo.minSize) {
        ((drawInfo.size - drawInfo.minSize) / (drawInfo.maxSize - drawInfo.minSize)).coerceIn(0f, 1f)
    } else {
        1f
    }
    return ((expansionFraction - 0.55f) / 0.45f).coerceIn(0f, 1f)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
        isTv -> 310.dp
        useLandscapeArtwork -> 400.dp
        else -> (config.screenHeightDp * 0.56f).dp.coerceIn(430.dp, 520.dp)
    }
    val maxHeroItemWidth = if (useLandscapeArtwork) {
        (config.screenWidthDp * 0.78f).dp
    } else {
        Dp.Unspecified
    }
    val cardShape = MaterialTheme.shapes.extraLarge // 28dp MD3 Expressive mask shape

    val carouselState = rememberCarouselState { heroes.size }
    val coroutineScope = rememberCoroutineScope()
    var isHeroFocused by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    // Long-lived auto-scroll loop NOT keyed on currentItem so animateScrollToItem always settles
    // cleanly on exact carousel keylines (never cancelled halfway when currentItem flips at 50%).
    val shouldPauseAutoScroll = isTv && isHeroFocused
    LaunchedEffect(heroes.size, shouldPauseAutoScroll) {
        if (shouldPauseAutoScroll || heroes.size <= 1) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        while (isActive) {
            // Wait until any user swipe or prior animation finishes settling cleanly
            snapshotFlow { carouselState.isScrollInProgress }.first { !it }

            val startItem = carouselState.currentItem
            progress.snapTo(0f)

            var interruptedByUser = false
            coroutineScope {
                val animJob = launch {
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = AUTO_SCROLL_DURATION_MS.toInt(),
                            easing = LinearEasing
                        )
                    )
                }
                val userWatcher = launch {
                    snapshotFlow { carouselState.currentItem to carouselState.isScrollInProgress }
                        .first { (item, scrolling) -> item != startItem || scrolling }
                    interruptedByUser = true
                    animJob.cancel()
                }
                animJob.join()
                userWatcher.cancel()
            }

            if (!interruptedByUser && !carouselState.isScrollInProgress) {
                val nextIndex = (carouselState.currentItem + 1) % heroes.size
                try {
                    carouselState.animateScrollToItem(item = nextIndex)
                } catch (e: CancellationException) {
                    if (!isActive) throw e
                }
            }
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

    val heroFocusRequesters = remember(heroes.size) { List(heroes.size) { FocusRequester() } }

    // Keep TV D-Pad focus aligned on the active hero card after Left/Right scroll finishes
    LaunchedEffect(isTv, isHeroFocused, carouselState.currentItem) {
        if (isTv && isHeroFocused) {
            snapshotFlow { carouselState.isScrollInProgress }.first { !it }
            heroFocusRequesters.getOrNull(carouselState.currentItem)?.let { requester ->
                runCatching { requester.requestFocus() }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isHeroFocused = it.hasFocus }
            .onPreviewKeyEvent { keyEvent ->
                if (isTv && heroes.size > 1 && keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            val next = (carouselState.currentItem + 1) % heroes.size
                            coroutineScope.launch {
                                carouselState.animateScrollToItem(next)
                                heroFocusRequesters.getOrNull(next)?.let { runCatching { it.requestFocus() } }
                            }
                            true
                        }

                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (carouselState.currentItem > 0) {
                                val prev = carouselState.currentItem - 1
                                coroutineScope.launch {
                                    carouselState.animateScrollToItem(prev)
                                    heroFocusRequesters.getOrNull(prev)?.let { runCatching { it.requestFocus() } }
                                }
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
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalCenteredHeroCarousel(
            state = carouselState,
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight),
            preferredItemWidth = maxHeroItemWidth,
            itemSpacing = 10.dp,
            flingBehavior = CarouselDefaults.singleAdvanceFlingBehavior(state = carouselState),
            contentPadding = PaddingValues(horizontal = 16.dp)
        ) { index ->
            val hero = heroes[index]
            val imageUrl = if (useLandscapeArtwork) {
                MediaUrl.cover(hero.id, isLarge = true)
            } else {
                MediaUrl.poster(hero.id, isLarge = true)
            }

            var isCardFocused by remember { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .maskClip(cardShape)
                    .then(
                        if (isTv) {
                            Modifier
                                .focusRequester(heroFocusRequesters[index])
                                .focusProperties {
                                    canFocus = isCardFocused || carouselState.currentItem == index
                                }
                                .onFocusChanged { isCardFocused = it.isFocused }
                                .clickable {
                                    if (carouselState.currentItem == index) {
                                        onHeroClick(hero)
                                    } else {
                                        coroutineScope.launch { carouselState.animateScrollToItem(index) }
                                    }
                                }
                                .then(
                                    if (isCardFocused) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.primary, cardShape)
                                    } else {
                                        Modifier
                                    }
                                )
                        } else {
                            Modifier.clickable {
                                if (carouselState.currentItem == index) {
                                    onHeroClick(hero)
                                } else {
                                    coroutineScope.launch { carouselState.animateScrollToItem(index) }
                                }
                            }
                        }
                    )
            ) {
                WaveAsyncImage(
                    url = imageUrl,
                    contentDescription = hero.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Cinema left scrim on TV / landscape
                if (useLandscapeArtwork) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = calculateOverlayAlpha() }
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.80f),
                                    0.45f to Color.Black.copy(alpha = 0.35f),
                                    0.78f to Color.Transparent
                                )
                            )
                    )
                }

                // Clean bottom dark scrim leaving upper ~52% bright & unobstructed
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = calculateOverlayAlpha() }
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.48f to Color.Transparent,
                                0.76f to Color.Black.copy(alpha = 0.68f),
                                1.0f to Color.Black.copy(alpha = 0.92f)
                            )
                        )
                )

                val isCentered = !useLandscapeArtwork
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (useLandscapeArtwork) 0.60f else 1f)
                        .align(if (isCentered) Alignment.BottomCenter else Alignment.BottomStart)
                        .graphicsLayer { alpha = calculateOverlayAlpha() }
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Subtle MD3E metadata badges (format + popularity)
                    val score = hero.score?.takeIf { it > 0.0 }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = MediaUrl.formatLabel(hero.format),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (score != null) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    WaveIcon(
                                        icon = WaveIcons.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${score.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = hero.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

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
                                WaveIcon(
                                    icon = WaveIcons.PlayArrow,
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
                                    .height(46.dp)
                            ) {
                                WaveIcon(
                                    icon = WaveIcons.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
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
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.size(46.dp)
                            ) {
                                WaveIcon(
                                    icon = WaveIcons.Share,
                                    contentDescription = "Partager l'anime"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Borderless MD3E animated page progress pills with uniform background color & smooth spring morph
        if (heroes.size > 1) {
            val pillTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(heroes.size) { index ->
                    val isSelected = carouselState.currentItem == index
                    val pillWidth by animateDpAsState(
                        targetValue = if (isSelected) 44.dp else 10.dp,
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        label = "heroPillWidth_$index"
                    )
                    val fillAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "heroPillFillAlpha_$index"
                    )

                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(pillWidth)
                            .clip(CircleShape)
                            .background(pillTrackColor)
                            .then(
                                if (!isTv) {
                                    Modifier.clickable {
                                        if (!isSelected) {
                                            coroutineScope.launch { carouselState.animateScrollToItem(index) }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        if (fillAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(if (shouldPauseAutoScroll) 1f else progress.value)
                                    .graphicsLayer { alpha = fillAlpha }
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}
