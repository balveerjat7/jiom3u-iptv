package com.jiom3u.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun CategoryChannelSwitcherDrawer(
    channels: List<Channel>,
    currentChannel: Channel,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    timeFmt: SimpleDateFormat,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    nextPlayingLookup: (Channel) -> EpgProgram?,
    onPrefetchEpg: (Channel) -> Unit,
    onDismiss: () -> Unit,
    onSelectChannel: (Channel) -> Unit
) {
    var drawerSearch by remember { mutableStateOf("") }
    val languages = remember(channels) {
        val langs = channels.map { it.language }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + langs
    }
    val effectiveLanguage = if (languages.any { it.equals(selectedLanguage, ignoreCase = true) }) selectedLanguage else "All"
    val langFilteredChannels = remember(channels, effectiveLanguage, drawerSearch) {
        val q = drawerSearch.trim()
        channels.filter { ch ->
            (effectiveLanguage == "All" || ch.language.equals(effectiveLanguage, ignoreCase = true)) &&
                (q.isBlank() || ch.name.contains(q, ignoreCase = true) || ch.group.contains(q, ignoreCase = true))
        }
    }
    val categories = remember(langFilteredChannels) {
        val groups = langFilteredChannels.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
        val hasFavs = langFilteredChannels.any { it.isFavorite }
        buildList {
            add("All")
            if (hasFavs) add("Favorites")
            addAll(groups)
        }
    }
    val initialPage = remember(categories, currentChannel.group) {
        val idx = categories.indexOf(currentChannel.group)
        if (idx >= 0) idx else 0
    }
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, (categories.size - 1).coerceAtLeast(0))) {
        categories.size
    }
    val chipListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showLangMenu by remember { mutableStateOf(false) }

    LaunchedEffect(effectiveLanguage) {
        val target = categories.indexOf(currentChannel.group).takeIf { it >= 0 } ?: 0
        pagerState.scrollToPage(target.coerceIn(0, (categories.size - 1).coerceAtLeast(0)))
    }

    LaunchedEffect(pagerState.currentPage, categories.size) {
        val safePage = pagerState.currentPage.coerceIn(0, (categories.size - 1).coerceAtLeast(0))
        chipListState.animateScrollToItem(safePage)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(312.dp)
                .background(BgCard.copy(alpha = 0.97f))
                .border(1.dp, BorderSubtle)
                .clickable(enabled = false) {}
                .padding(top = 8.dp, bottom = 6.dp)
        ) {
            // Compact single-row header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Channels",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (languages.size > 1) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentIndigo.copy(alpha = 0.18f))
                                .border(1.dp, AccentIndigo.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable { showLangMenu = true }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (effectiveLanguage == "All") "All Lang" else effectiveLanguage,
                                color = AccentIndigo,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        DropdownMenu(
                            expanded = showLangMenu,
                            onDismissRequest = { showLangMenu = false },
                            modifier = Modifier.background(BgCard)
                        ) {
                            languages.forEach { lang ->
                                val chosen = lang.equals(effectiveLanguage, ignoreCase = true)
                                DropdownMenuItem(
                                    text = { Text(if (lang == "All") "All Languages" else lang, color = if (chosen) AccentCyan else TextPrimary) },
                                    trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                    onClick = { showLangMenu = false; onSelectLanguage(lang) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary, modifier = Modifier.size(17.dp))
                }
            }

            Spacer(Modifier.height(5.dp))

            // Compact 34dp search box (saves ~22dp height in landscape)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(BgElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(9.dp))
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (drawerSearch.isEmpty()) {
                        Text("Search channel...", color = TextMuted, fontSize = 11.sp)
                    }
                    BasicTextField(
                        value = drawerSearch,
                        onValueChange = { drawerSearch = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 11.5.sp),
                        cursorBrush = SolidColor(AccentCyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (drawerSearch.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = TextMuted,
                        modifier = Modifier.size(15.dp).clickable { drawerSearch = "" }
                    )
                }
            }

            // Compact category chip strip
            LazyRow(
                state = chipListState,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(categories.size) { index ->
                    val cat = categories[index]
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) AccentCyan.copy(alpha = 0.22f) else BgElevated.copy(alpha = 0.7f))
                            .border(
                                width = 1.dp,
                                color = if (selected) AccentCyan else BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { scope.launch { pagerState.animateScrollToPage(index) } }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            cat,
                            color = if (selected) AccentCyan else TextPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.65f))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val catName = categories.getOrElse(page) { "All" }
                val pageChannels = remember(langFilteredChannels, catName) {
                    when (catName) {
                        "All" -> langFilteredChannels
                        "Favorites" -> langFilteredChannels.filter { it.isFavorite }
                        else -> langFilteredChannels.filter { it.group == catName }
                    }
                }
                if (pageChannels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No channels in $catName", color = TextMuted, fontSize = 11.5.sp)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pageChannels, key = { "${catName}_${it.id}" }) { ch ->
                            val selected = ch.id == currentChannel.id
                            val nowProg = nowPlayingLookup(ch)
                            val _unusedNext = nextPlayingLookup // kept for API compatibility
                            LaunchedEffect(ch.id, nowProg == null) {
                                if (nowProg == null && ch.isJioChannel) {
                                    onPrefetchEpg(ch)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) AccentCyan.copy(alpha = 0.18f) else BgElevated.copy(alpha = 0.62f))
                                    .border(
                                        width = if (selected) 1.3.dp else 0.7.dp,
                                        color = if (selected) AccentCyan else BorderSubtle.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable { onSelectChannel(ch) }
                                    .padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(BgDeep)
                                        .border(
                                            width = if (selected) 1.2.dp else 0.6.dp,
                                            color = if (selected) AccentCyan else BorderSubtle.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(7.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (ch.logoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = ch.logoUrl,
                                            contentDescription = ch.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(1.dp)
                                        )
                                    } else {
                                        Text(
                                            ch.name.take(2).uppercase(),
                                            color = AccentCyan,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            ch.name,
                                            color = if (selected) AccentCyan else TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(AccentGreen)
                                                    .padding(horizontal = 3.dp, vertical = 0.5.dp)
                                            ) {
                                                Text("PLAY", color = BgDeep, fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        if (ch.isProtected) {
                                            Icon(Icons.Default.Lock, contentDescription = "Protected", tint = AccentIndigo, modifier = Modifier.size(11.dp))
                                        }
                                        if (ch.isFavorite) {
                                            Icon(Icons.Default.Favorite, contentDescription = null, tint = AccentLive, modifier = Modifier.size(11.dp))
                                        }
                                    }
                                    if (nowProg != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(AccentLive)
                                                    .padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                                            ) {
                                                Text("NOW", color = Color.White, fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(
                                                nowProg.title,
                                                color = TextPrimary.copy(alpha = 0.9f),
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                timeFmt.format(Date(nowProg.endMs)),
                                                color = AccentCyan,
                                                fontSize = 8.5.sp,
                                                maxLines = 1
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { nowProg.progressAt(System.currentTimeMillis()) },
                                            modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)),
                                            color = AccentCyan,
                                            trackColor = BgCard
                                        )
                                    } else {
                                        Text(
                                            ch.group,
                                            color = TextMuted,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
