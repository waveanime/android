package com.waveanime.ui.navigation

import androidx.annotation.DrawableRes
import com.waveanime.ui.theme.WaveIcons

enum class NavItem(
    val title: String,
    @DrawableRes val selectedIcon: Int,
    @DrawableRes val unselectedIcon: Int
) {
    HOME("Accueil", WaveIcons.HomeFilled, WaveIcons.Home),
    WAVELISTS("Wavelists", WaveIcons.BookmarksFilled, WaveIcons.Bookmarks),
    CATALOG("Catalogue", WaveIcons.SubscriptionsFilled, WaveIcons.Subscriptions),
    PROFILE("Toi", WaveIcons.AccountCircleFilled, WaveIcons.AccountCircle)
}
