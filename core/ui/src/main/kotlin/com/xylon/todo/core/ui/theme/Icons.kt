package com.xylon.todo.core.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Curated icon set. Screens reference icons only through this object so stroke style
 * (outlined for navigation/metadata, rounded for actions) stays consistent.
 */
object TodoIcons {
    val Add: ImageVector = Icons.Rounded.Add
    val Check: ImageVector = Icons.Rounded.Check
    val CheckCircle: ImageVector = Icons.Outlined.CheckCircle
    val Unchecked: ImageVector = Icons.Outlined.RadioButtonUnchecked
    val Delete: ImageVector = Icons.Outlined.Delete
    val Edit: ImageVector = Icons.Outlined.Edit
    val Calendar: ImageVector = Icons.Outlined.CalendarMonth
    val Reminder: ImageVector = Icons.Outlined.NotificationsNone
    val Schedule: ImageVector = Icons.Outlined.Schedule
    val Flag: ImageVector = Icons.Outlined.Flag
    val Category: ImageVector = Icons.Outlined.Category
    val Dashboard: ImageVector = Icons.Outlined.Dashboard
    val Settings: ImageVector = Icons.Outlined.Settings
    val Search: ImageVector = Icons.Outlined.Search
    val Filter: ImageVector = Icons.Outlined.FilterList
    val More: ImageVector = Icons.Outlined.MoreVert
    val Back: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    val Close: ImageVector = Icons.Outlined.Close
    val Refresh: ImageVector = Icons.Outlined.Refresh
    val Trend: ImageVector = Icons.AutoMirrored.Outlined.TrendingUp
    val Offline: ImageVector = Icons.Outlined.WifiOff
    val Error: ImageVector = Icons.Outlined.ErrorOutline
    val Warning: ImageVector = Icons.Outlined.WarningAmber
    val Inbox: ImageVector = Icons.Outlined.Inbox
    val Sync: ImageVector = Icons.Outlined.CloudSync
    val Synced: ImageVector = Icons.Outlined.CloudDone
    val SyncError: ImageVector = Icons.Outlined.CloudOff
    val Mail: ImageVector = Icons.Outlined.MailOutline
    val Lock: ImageVector = Icons.Outlined.Lock
    val Person: ImageVector = Icons.Outlined.PersonOutline
    val ShowPassword: ImageVector = Icons.Outlined.Visibility
    val HidePassword: ImageVector = Icons.Outlined.VisibilityOff
    val SignOut: ImageVector = Icons.AutoMirrored.Outlined.Logout
}
