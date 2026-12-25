package com.waveanime.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.waveanime.R

/**
 * Official Material Symbols Rounded icon resources (Material 3 / MD3 Expressive).
 */
object WaveIcons {
    @DrawableRes val Home = R.drawable.ms_home
    @DrawableRes val HomeFilled = R.drawable.ms_home_filled
    @DrawableRes val Bookmarks = R.drawable.ms_bookmarks
    @DrawableRes val BookmarksFilled = R.drawable.ms_bookmarks_filled
    @DrawableRes val Subscriptions = R.drawable.ms_subscriptions
    @DrawableRes val SubscriptionsFilled = R.drawable.ms_subscriptions_filled
    @DrawableRes val AccountCircle = R.drawable.ms_account_circle
    @DrawableRes val AccountCircleFilled = R.drawable.ms_account_circle_filled

    @DrawableRes val Star = R.drawable.ms_star
    @DrawableRes val StarFilled = R.drawable.ms_star_filled
    @DrawableRes val StarHalf = R.drawable.ms_star_half

    @DrawableRes val PlayArrow = R.drawable.ms_play_arrow
    @DrawableRes val Pause = R.drawable.ms_pause
    @DrawableRes val Replay = R.drawable.ms_replay
    @DrawableRes val Replay10 = R.drawable.ms_replay_10
    @DrawableRes val Forward10 = R.drawable.ms_forward_10
    @DrawableRes val SkipNext = R.drawable.ms_skip_next
    @DrawableRes val FastForward = R.drawable.ms_fast_forward
    @DrawableRes val Subtitles = R.drawable.ms_subtitles
    @DrawableRes val Tune = R.drawable.ms_tune
    @DrawableRes val Movie = R.drawable.ms_movie
    @DrawableRes val RecordVoiceOver = R.drawable.ms_record_voice_over

    @DrawableRes val ArrowBack = R.drawable.ms_arrow_back
    @DrawableRes val Close = R.drawable.ms_close
    @DrawableRes val Search = R.drawable.ms_search
    @DrawableRes val MoreVert = R.drawable.ms_more_vert
    @DrawableRes val ChevronRight = R.drawable.ms_chevron_right
    @DrawableRes val KeyboardArrowDown = R.drawable.ms_keyboard_arrow_down
    @DrawableRes val FilterList = R.drawable.ms_filter_list
    @DrawableRes val Check = R.drawable.ms_check
    @DrawableRes val CheckCircle = R.drawable.ms_check_circle
    @DrawableRes val Info = R.drawable.ms_info
    @DrawableRes val Share = R.drawable.ms_share
    @DrawableRes val ContentCopy = R.drawable.ms_content_copy
    @DrawableRes val Refresh = R.drawable.ms_refresh
    @DrawableRes val Delete = R.drawable.ms_delete
    @DrawableRes val Error = R.drawable.ms_error
    @DrawableRes val WifiOff = R.drawable.ms_wifi_off
    @DrawableRes val LocalFireDepartment = R.drawable.ms_local_fire_department
    @DrawableRes val History = R.drawable.ms_history

    @DrawableRes val Forum = R.drawable.ms_forum
    @DrawableRes val QrCode2 = R.drawable.ms_qr_code_2
    @DrawableRes val QrCodeScanner = R.drawable.ms_qr_code_scanner
    @DrawableRes val Keyboard = R.drawable.ms_keyboard
    @DrawableRes val FlashOn = R.drawable.ms_flash_on
    @DrawableRes val FlashOff = R.drawable.ms_flash_off
    @DrawableRes val Devices = R.drawable.ms_devices
    @DrawableRes val PhoneAndroid = R.drawable.ms_phone_android
    @DrawableRes val Code = R.drawable.ms_code
    @DrawableRes val OpenInNew = R.drawable.ms_open_in_new
    @DrawableRes val Logout = R.drawable.ms_logout
}

@Composable
fun WaveIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        painter = painterResource(id = icon),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint
    )
}
