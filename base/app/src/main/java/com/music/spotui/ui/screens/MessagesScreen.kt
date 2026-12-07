package com.music.spotui.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.myspoti.engine.R
import com.bumptech.glide.integration.compose.CrossFade
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.music.spotui.data.local.InboxMessage
import com.music.spotui.data.local.MessageStore
import com.music.spotui.data.local.MessageTarget
import com.music.spotui.ui.components.wideClickable
import com.music.spotui.ui.navigation.Routes
import com.music.spotui.ui.navigation.albumRoute
import com.music.spotui.ui.navigation.episodeRoute
import com.music.spotui.ui.navigation.showRoute
import com.music.spotui.ui.theme.AppAccent
import com.music.spotui.ui.theme.AppBackground
import com.music.spotui.ui.theme.AppMuted
import com.music.spotui.ui.theme.AppText
import com.music.spotui.ui.theme.tone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where the message opens: the album, show or episode it is about, or one of the app's pages. */
internal fun InboxMessage.route(): String = when (target) {
    MessageTarget.ALBUM -> albumRoute(detail, id = targetId)
    MessageTarget.SHOW -> showRoute(targetId, detail)
    MessageTarget.EPISODE -> episodeRoute(targetId, detail)
    MessageTarget.NEW_RELEASES -> Routes.NewReleases.route
    MessageTarget.WHATS_NEW -> Routes.WhatsNew.route
    MessageTarget.YEAR_DECK -> Routes.YearDeck.route
    MessageTarget.EXTENSION -> "${Routes.Extension.route}/${Uri.encode(targetId)}"
}

/** The day a message arrived, for the inbox's day groups. */
internal fun messageDay(atMs: Long): LocalDate =
    Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault()).toLocalDate()

/** Today, yesterday, or the date (the year only when it is not this one), as both looks show it. */
@Composable
internal fun messageDayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> stringResource(R.string.recents_today)
        today.minusDays(1) -> stringResource(R.string.recents_yesterday)
        else -> day.format(if (day.year == today.year) com.music.spotui.ui.components.Dates.dayMonth else com.music.spotui.ui.components.Dates.dayMonthYear)
    }
}

/** The time of day a message arrived, over its card. */
internal fun messageTime(atMs: Long): String =
    Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault()).format(com.music.spotui.ui.components.Dates.hourMinute)

/**
 * "Messages", behind the bell on Home, as Spotify's own: a feed of cards, newest first, grouped by
 * the day they arrived. A card says what happened over the artwork of the thing it is about and
 * what it is under it; a tap opens it and marks it read, a swipe to the left deletes it. Unread
 * cards sit on the raised surface and carry the accent dot. Nothing leaves the phone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(navController: NavController) {
    val context = LocalContext.current
    // The store reads itself off the main thread; the feed redraws as it lands.
    LaunchedEffect(Unit) { MessageStore.init(context) }
    // Sorted (and each message's day worked out, which builds a date per message) when the inbox
    // changes, not at every recomposition of this screen: a card read redraws no sort.
    val messages by remember { derivedStateOf { MessageStore.all() } }
    val days by remember(messages) { derivedStateOf { messages.groupBy { messageDay(it.atMs) } } }
    val unread = messages.count { !it.read }

    Column(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.accessibility_navigate_back),
                tint = AppText,
                modifier = Modifier.wideClickable(horizontal = 8.dp, vertical = 10.dp) { navController.popBackStack() }
                    .size(40.dp).padding(8.dp),
            )
            Text(
                stringResource(R.string.messages_title),
                fontWeight = FontWeight.Bold, color = AppText, fontSize = 24.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp).weight(1f),
            )
            // Mark all read only while something is unread: a button that does nothing is noise.
            if (unread > 0) {
                IconButton(onClick = { MessageStore.markAllRead() }) {
                    Icon(Icons.Filled.DoneAll, contentDescription = stringResource(R.string.messages_mark_all_read), tint = AppText, modifier = Modifier.size(22.dp))
                }
            }
            IconButton(onClick = { navController.navigate(Routes.WhatsNew.route) }) {
                Icon(Icons.Outlined.NewReleases, contentDescription = stringResource(R.string.whats_new_title), tint = AppText, modifier = Modifier.size(22.dp))
            }
        }

        if (messages.isEmpty()) {
            MessagesEmptyState(onWhatsNew = { navController.navigate(Routes.WhatsNew.route) })
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = com.music.spotui.ui.components.bottomBarsSpace())) {
                days.forEach { (day, list) ->
                    item(key = "day:$day") {
                        Text(
                            messageDayLabel(day), color = AppMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
                        )
                    }
                    items(list, key = { "msg:${it.id}" }) { message ->
                        MessageSwipeCard(message) {
                            MessageStore.markRead(message.id)
                            navController.navigate(message.route())
                        }
                    }
                }
            }
        }
    }
}

/** A card that deletes its message when swiped to the left, over the red it is heading for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageSwipeCard(message: InboxMessage, onClick: () -> Unit) {
    val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
        if (value == SwipeToDismissBoxValue.EndToStart) {
            MessageStore.remove(message.id)
            true
        } else {
            false
        }
    })
    SwipeToDismissBox(
        state = dismiss,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp)).background(tone(0xFF7A1F1F)).padding(end = 24.dp),
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.messages_delete), tint = AppText, modifier = Modifier.size(22.dp))
            }
        },
    ) {
        MessageCard(message, onClick)
    }
}

/** What happened over the artwork, what it is under it: the message as Spotify's Messages has it. */
@Composable
private fun MessageCard(message: InboxMessage, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            // Unread cards sit on the raised surface; a read one steps back, its text with it.
            .clip(RoundedCornerShape(12.dp))
            .background(if (message.read) tone(0xFF141414) else tone(0xFF282828))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                message.headline,
                color = if (message.read) AppMuted else AppText,
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!message.read) Box(Modifier.padding(start = 10.dp).size(8.dp).clip(CircleShape).background(AppAccent))
        }
        MessageArt(message, Modifier.padding(top = 12.dp))
        if (message.detail.isNotBlank()) {
            Text(
                message.detail,
                color = if (message.read) AppMuted else AppText,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        Text(messageTime(message.atMs), color = AppMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** The artwork of the thing the message is about; a message without one (an update) gets a plate and a glyph. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun MessageArt(message: InboxMessage, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    if (message.cover.isBlank()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.fillMaxWidth().aspectRatio(1.9f).clip(shape).background(tone(0xFF3A3A3A)),
        ) {
            Icon(
                if (message.kind == com.music.spotui.data.local.MessageKind.APP_UPDATE) Icons.Rounded.AutoAwesome else Icons.Outlined.NotificationsNone,
                contentDescription = null,
                tint = AppText.copy(alpha = 0.85f),
                modifier = Modifier.size(44.dp),
            )
        }
    } else {
        GlideImage(
            transition = CrossFade,
            model = message.cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(tone(0xFF282828)),
        )
    }
}

/** What the inbox says before the first message, and the way to the feed it draws from. */
@Composable
private fun MessagesEmptyState(onWhatsNew: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 56.dp),
    ) {
        Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = AppMuted, modifier = Modifier.size(44.dp))
        Text(
            stringResource(R.string.messages_empty_title), color = AppText, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            stringResource(R.string.messages_empty_body), color = AppMuted, fontSize = 14.sp, lineHeight = 20.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(top = 20.dp).clip(CircleShape).background(AppText).clickable(onClick = onWhatsNew)
                .padding(horizontal = 18.dp, vertical = 9.dp),
        ) {
            Text(stringResource(R.string.messages_empty_whats_new), color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
