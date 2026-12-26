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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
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
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(340.dp)
                .background(BgCard.copy(alpha = 0.97f))
                .border(1.dp, BorderSubtle)
                .clickable(enabled = false) {}
                .padding(top = 12.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Switch Channel", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Swipe left/right for categories", color = TextMuted, fontSize = 10.5.sp)
                }
                if (languages.size > 1) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(AccentIndigo.copy(alpha = 0.2f))
                                .border(1.dp, AccentIndigo.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clickable { showLangMenu = true }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (effectiveLanguage == "All") "All Lang" else effectiveLanguage,
                                color = AccentIndigo,
                                fontSize = 11.sp,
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
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = drawerSearch,
                onValueChange = { drawerSearch = it },
                placeholder = { Text("Search channel...", fontSize = 11.5.sp) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (drawerSearch.isNotEmpty()) {
                        IconButton(onClick = { drawerSearch = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextMuted, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BgElevated,
                    unfocusedContainerColor = BgElevated,
                    focusedBorderColor = AccentCyan,
                    unfocusedBorderColor = BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            )

            LazyRow(
                state = chipListState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(categories.size) { index ->
                    val cat = categories[index]
                    val selected = pagerState.currentPage == index
                    FilterChip(
                        selected = selected,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        label = { Text(cat, fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan.copy(alpha = 0.24f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }

            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.7f))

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
                        Text("No channels in $catName", color = TextMuted, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pageChannels, key = { "${catName}_${it.id}" }) { ch ->
                            val selected = ch.id == currentChannel.id
                            val nowProg = nowPlayingLookup(ch)
                            val nextProg = nextPlayingLookup(ch)
                            LaunchedEffect(ch.id, nowProg == null) {
                                if (nowProg == null && ch.isJioChannel) {
                                    onPrefetchEpg(ch)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) AccentCyan.copy(alpha = 0.16f) else BgElevated.copy(alpha = 0.65f))
                                    .border(
                                        1.dp,
                                        if (selected) AccentCyan.copy(alpha = 0.55f) else BorderSubtle.copy(alpha = 0.6f),
                                        RoundedCornerShape(11.dp)
                                    )
                                    .clickable { onSelectChannel(ch) }
                                    .padding(horizontal = 9.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = ch.logoUrl,
                                        contentDescription = ch.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .padding(2.dp)
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            ch.name,
                                            color = if (selected) AccentCyan else TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(ch.group, color = TextMuted, fontSize = 10.sp, maxLines = 1)
                                    }
                                    if (ch.isProtected) {
                                        Icon(Icons.Default.Lock, contentDescription = "Protected", tint = AccentIndigo, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    if (ch.isFavorite) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = AccentLive, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                if (nowProg != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(AccentLive)
                                                .padding(horizontal = 3.dp, vertical = 1.dp)
                                        ) {
                                            Text("NOW", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            nowProg.title,
                                            color = TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${timeFmt.format(Date(nowProg.startMs))}–${timeFmt.format(Date(nowProg.endMs))}",
                                            color = AccentCyan,
                                            fontSize = 9.sp
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    LinearProgressIndicator(
                                        progress = { nowProg.progressAt(System.currentTimeMillis()) },
                                        modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                        color = AccentCyan,
                                        trackColor = BgCard
                                    )
                                    if (nextProg != null) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            "Next • ${timeFmt.format(Date(nextProg.startMs))}: ${nextProg.title}",
                                            color = TextSecondary,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Text(
                                        if (ch.isJioChannel) "Loading guide..." else "No guide data",
                                        color = TextMuted.copy(alpha = 0.75f),
                                        fontSize = 10.sp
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
