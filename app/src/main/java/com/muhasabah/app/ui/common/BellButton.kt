package com.muhasabah.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muhasabah.app.data.site.UnreadNotifications
import kotlinx.coroutines.delay

/** Header bell with the unread count on top (refreshed when the screen shows and every minute while it stays open). */
@Composable
fun BellButton(onClick: () -> Unit) {
    val unread by UnreadNotifications.count.collectAsState()
    KeepUnreadFresh()
    CountButton(if (unread > 0) Icons.Rounded.Notifications else Icons.Rounded.NotificationsNone, "নোটিফিকেশন", unread, onClick)
}

/** Header message icon with the number of unread private messages (kept fresh by [BellButton] next to it). */
@Composable
fun MessagesButton(onClick: () -> Unit) {
    val unread by UnreadNotifications.messages.collectAsState()
    CountButton(Icons.AutoMirrored.Rounded.Chat, "বার্তা", unread, onClick)
}

@Composable
private fun KeepUnreadFresh() {
    val http = app().http
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                UnreadNotifications.refresh(http)
                delay(60_000)
            }
        }
    }
}

@Composable
private fun CountButton(icon: ImageVector, name: String, unread: Int, onClick: () -> Unit) {
    val label = if (unread > 0) "$name, ${bnCount(unread)}টি অপঠিত" else name
    Box {
        AppCard(Modifier.size(44.dp), onClick = onClick, shape = CircleShape, padding = 0.dp, elevation = 4.dp) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center).size(22.dp),
            )
        }
        if (unread > 0) {
            Text(
                if (unread > 99) "৯৯+" else bnCount(unread),
                color = MaterialTheme.colorScheme.onError,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp)
                    .defaultMinSize(minWidth = 20.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error).padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

private fun bnCount(n: Int) = n.toString().map { "০১২৩৪৫৬৭৮৯"[it - '0'] }.joinToString("")
