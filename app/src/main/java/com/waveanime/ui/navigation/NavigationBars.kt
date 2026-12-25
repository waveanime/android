package com.waveanime.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.waveanime.R
import com.waveanime.ui.components.WaveAsyncImage
import com.waveanime.ui.theme.WaveIcon
import com.waveanime.ui.theme.WaveIcons
import com.waveanime.ui.util.tvClickable
import com.waveanime.ui.util.tvFocusOutline
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TvTopNavigationBar(
    selectedTab: NavItem,
    userAvatarUrl: String?,
    onSelectTab: (NavItem) -> Unit,
    onSearchClick: () -> Unit
) {
    val tabFocusRequesters = remember { NavItem.entries.associateWith { FocusRequester() } }
    val activeTabRequester = tabFocusRequesters.getValue(selectedTab)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusRestorer(activeTabRequester)
            .focusGroup()
            .padding(horizontal = 32.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand logo on the left
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "WaveAnime",
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = "WaveAnime",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Centered MD3 Expressive floating pill bar for D-Pad navigation
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                CircleShape
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NavItem.entries.forEach { item ->
                    val isSelected = selectedTab == item
                    val tabRequester = tabFocusRequesters.getValue(item)
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "tvTopTabBg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "tvTopTabFg"
                    )

                    Surface(
                        color = bgColor,
                        shape = CircleShape,
                        modifier = Modifier
                            .focusRequester(tabRequester)
                            .tvClickable(
                                shape = CircleShape,
                                focusedScale = 1.06f,
                                onClick = { onSelectTab(item) }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (item == NavItem.PROFILE && userAvatarUrl != null) {
                                NavbarUserAvatar(
                                    avatarUrl = userAvatarUrl,
                                    isSelected = isSelected,
                                    size = 22.dp
                                )
                            } else {
                                WaveIcon(
                                    icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.title,
                                    tint = fgColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = fgColor
                            )
                        }
                    }
                }
            }
        }

        // Detached Search pill on the right
        FilledTonalButton(
            onClick = onSearchClick,
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            modifier = Modifier.tvFocusOutline(shape = CircleShape, focusedScale = 1.06f)
        ) {
            WaveIcon(
                icon = WaveIcons.Search,
                contentDescription = "Rechercher",
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Rechercher",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveFloatingBottomNavigation(
    selectedTab: NavItem,
    userAvatarUrl: String?,
    hazeState: HazeState,
    onSelectTab: (NavItem) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val pillBaseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val pillHazeStyle = HazeStyle(
        backgroundColor = pillBaseColor,
        blurRadius = 22.dp,
        noiseFactor = 0.04f,
        tints = listOf(
            HazeTint(pillBaseColor.copy(alpha = if (isDark) 0.56f else 0.68f))
        )
    )
    val fabBaseColor = MaterialTheme.colorScheme.primaryContainer
    val fabHazeStyle = HazeStyle(
        backgroundColor = fabBaseColor,
        blurRadius = 22.dp,
        noiseFactor = 0.03f,
        tints = listOf(
            HazeTint(fabBaseColor.copy(alpha = if (isDark) 0.72f else 0.80f))
        )
    )
    val glassBorderBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
        } else {
            listOf(Color.White.copy(alpha = 0.72f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Frosted glass floating pill with fixed width so switching tabs never shifts the detached FAB
        Box(
            modifier = Modifier
                .height(58.dp)
                .clip(CircleShape)
                .hazeEffect(state = hazeState, style = pillHazeStyle)
                .border(1.dp, glassBorderBrush, CircleShape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.width(256.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavItem.entries.forEach { item ->
                    val isSelected = selectedTab == item
                    val itemWeight by animateFloatAsState(
                        targetValue = if (isSelected) 2.2f else 1f,
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        label = "floatingNavWeight"
                    )
                    val labelAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "floatingNavLabelAlpha"
                    )
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "floatingNavBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "floatingNavContent"
                    )
                    val interactionSource = remember(item) { MutableInteractionSource() }

                    Surface(
                        color = containerColor,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(itemWeight)
                            .height(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(),
                                onClick = { onSelectTab(item) }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (item == NavItem.PROFILE && userAvatarUrl != null) {
                                NavbarUserAvatar(
                                    avatarUrl = userAvatarUrl,
                                    isSelected = isSelected,
                                    size = 22.dp
                                )
                            } else {
                                WaveIcon(
                                    icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.title,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            if (labelAlpha > 0.05f) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.graphicsLayer { alpha = labelAlpha }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Detached frosted glass Search FAB
        val fabInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .hazeEffect(state = hazeState, style = fabHazeStyle)
                .border(1.dp, glassBorderBrush, CircleShape)
                .clickable(
                    interactionSource = fabInteraction,
                    indication = ripple(),
                    onClick = onSearchClick
                ),
            contentAlignment = Alignment.Center
        ) {
            WaveIcon(
                icon = WaveIcons.Search,
                contentDescription = "Rechercher",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun NavbarUserAvatar(
    avatarUrl: String,
    isSelected: Boolean,
    size: Dp
) {
    WaveAsyncImage(
        url = avatarUrl,
        contentDescription = "Profil",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                } else {
                    Modifier
                }
            )
    )
}
