package com.stride.fitness.core.designsystem.icon

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.stride.fitness.core.designsystem.R

/**
 * Icons are Material Symbols (Apache 2.0) bundled as vector drawables, which avoids the
 * multi-megabyte material-icons-extended artifact.
 */
object StrideIcons {
    @DrawableRes val Home = R.drawable.ic_stride_home
    @DrawableRes val Track = R.drawable.ic_stride_play_circle
    @DrawableRes val History = R.drawable.ic_stride_history
    @DrawableRes val Progress = R.drawable.ic_stride_monitoring
    @DrawableRes val Profile = R.drawable.ic_stride_person
    @DrawableRes val Settings = R.drawable.ic_stride_settings
    @DrawableRes val Back = R.drawable.ic_stride_arrow_back
    @DrawableRes val ChevronRight = R.drawable.ic_stride_chevron_right
    @DrawableRes val Trophy = R.drawable.ic_stride_emoji_events
    @DrawableRes val Timer = R.drawable.ic_stride_timer
    @DrawableRes val Calories = R.drawable.ic_stride_local_fire_department
    @DrawableRes val Distance = R.drawable.ic_stride_straighten
    @DrawableRes val Lock = R.drawable.ic_stride_lock
    @DrawableRes val CloudUpload = R.drawable.ic_stride_cloud_upload
    @DrawableRes val Filter = R.drawable.ic_stride_filter_list
    @DrawableRes val Running = R.drawable.ic_stride_directions_run
    @DrawableRes val Walking = R.drawable.ic_stride_directions_walk
    @DrawableRes val Cycling = R.drawable.ic_stride_directions_bike
    @DrawableRes val Hiking = R.drawable.ic_stride_hiking
    @DrawableRes val Pause = R.drawable.ic_stride_pause
    @DrawableRes val Play = R.drawable.ic_stride_play
    @DrawableRes val Stop = R.drawable.ic_stride_stop
    @DrawableRes val Gps = R.drawable.ic_stride_gps
    @DrawableRes val GpsOff = R.drawable.ic_stride_gps_off
}

@Composable
fun StrideIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(painter = painterResource(icon), contentDescription = contentDescription, modifier = modifier, tint = tint)
}
