package com.jiom3u.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.data.FreeIptvCatalogClient
import com.jiom3u.app.model.FreeTvSource
import com.jiom3u.app.model.OnlineIptvList
import com.jiom3u.app.ui.screens.MiniBadge
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.OnAccent
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun OnlineFreeTvBrowserDialog(
    existingPlaylistIds: Set<String>,
    onDismiss: () -> Unit,
    onFetchCatalog: suspend (FreeTvSource, Boolean) -> Result<List<OnlineIptvList>>,
    onFetchLanguages: suspend (Boolean) -> Result<List<OnlineIptvList>>,
    onAddOnlineList: suspend (OnlineIptvList) -> Result<Int>
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var selectedSource by remember { mutableStateOf(FreeTvSource.FREE_CODECS) }
    var filterKind by remember { mutableStateOf("all") } // "all", "country", "category", "language"
    var catalog by remember { mutableStateOf<List<OnlineIptvList>>(emptyList()) }
    var languagesList by remember { mutableStateOf<List<OnlineIptvList>>(emptyList()) }
    var isLoadingCatalog by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var busyItemId by remember { mutableStateOf<String?>(null) }
    var localAddedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun loadActive(force: Boolean = false) {
        scope.launch {
            isLoadingCatalog = true
            catalogError = null
            if (filterKind == "language") {
                onFetchLanguages(force)
                    .onSuccess { languagesList = it }
                    .onFailure { catalogError = it.message ?: "Failed to fetch live languages" }
            } else {
                onFetchCatalog(selectedSource, force)
                    .onSuccess { list ->
                        catalog = list
                        val inlineLangs = list.filter { it.kind == "language" }
                        if (inlineLangs.isNotEmpty()) languagesList = inlineLangs
                    }
                    .onFailure { catalogError = it.message ?: "Failed to fetch live catalog" }
            }
            isLoadingCatalog = false
        }
    }

    LaunchedEffect(selectedSource, filterKind) {
        loadActive(force = false)
    }

    val activeItems = remember(catalog, languagesList, search, filterKind) {
        val base = if (filterKind == "language") {
            languagesList
        } else {
            catalog.filter { item -> filterKind == "all" || item.kind == filterKind }
        }
        val q = search.trim()
        if (q.isBlank()) base
        else base.filter { item ->
            item.name.contains(q, ignoreCase = true) ||
                item.code.contains(q, ignoreCase = true) ||
                item.defaultLanguage.contains(q, ignoreCase = true)
        }
    }

    val activePageUrl = when {
        filterKind == "language" || selectedSource == FreeTvSource.IPTV_ORG -> FreeIptvCatalogClient.IPTV_ORG_PAGE
        selectedSource == FreeTvSource.FREE_TV -> FreeIptvCatalogClient.FREE_TV_PAGE
        else -> FreeIptvCatalogClient.FREE_CODECS_FINDER_PAGE
    }
    val activeSourceCaption = when {
        filterKind == "language" -> "Source: iptv-org live languages ↗"
        selectedSource == FreeTvSource.IPTV_ORG -> "Source: github.com/iptv-org/iptv ↗"
        selectedSource == FreeTvSource.FREE_TV -> "Source: github.com/Free-TV/IPTV ↗"
        else -> "Source: free-codecs.com/app/iptv-finder/ ↗"
    }

    AlertDialog(
        onDismissRequest = { if (busyItemId == null) onDismiss() },
        containerColor = BgCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Public, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Free TV Finder (Live)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        activeSourceCaption,
                        color = AccentCyan,
                        fontSize = 10.5.sp,
                        modifier = Modifier.clickable {
                            runCatching { uriHandler.openUri(activePageUrl) }
                        }
                    )
                }
                IconButton(
                    enabled = !isLoadingCatalog && busyItemId == null,
                    onClick = { loadActive(force = true) }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload catalog", tint = AccentCyan, modifier = Modifier.size(19.dp))
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Source Switcher: Free-Codecs | iptv-org | Free-TV
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgElevated)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    FreeTvSource.entries.forEach { src ->
                        val active = selectedSource == src
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) AccentCyan else BgElevated)
                                .clickable(enabled = busyItemId == null) {
                                    selectedSource = src
                                }
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                src.label,
                                color = if (active) OnAccent else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(
                            if (filterKind == "language") "Search Hindi, Tamil, English..." else "Search country, category, language...",
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgElevated,
                        unfocusedContainerColor = BgElevated,
                        focusedBorderColor = AccentCyan,
                        unfocusedBorderColor = BorderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "all" to "All",
                        "country" to "Countries",
                        "category" to "Categories",
                        "language" to "Languages"
                    ).forEach { (k, label) ->
                        FilterChip(
                            selected = filterKind == k,
                            onClick = { filterKind = k },
                            label = { Text(label, fontSize = 11.5.sp) }
                        )
                    }
                }

                when {
                    isLoadingCatalog -> {
                        Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(color = AccentGreen, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                Text(
                                    if (filterKind == "language") "Fetching live languages from iptv-org..."
                                    else "Fetching live playlists from ${selectedSource.label}...",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    catalogError != null -> {
                        Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Could not load catalog", color = AccentLive, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(catalogError!!, color = TextMuted, fontSize = 11.sp)
                                OutlinedButton(onClick = { loadActive(force = true) }) { Text("Retry") }
                            }
                        }
                    }
                    activeItems.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                            Text("No matching live playlists found.", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                    else -> {
                        Text(
                            when {
                                filterKind == "language" -> "${activeItems.size} live language playlists (via iptv-org)"
                                selectedSource == FreeTvSource.FREE_CODECS -> "${activeItems.size} live playlists • verified working counts"
                                selectedSource == FreeTvSource.FREE_TV -> "${activeItems.size} curated country playlists from Free-TV"
                                else -> "${activeItems.size} live playlists from iptv-org"
                            },
                            color = TextMuted,
                            fontSize = 10.5.sp
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 290.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(activeItems, key = { it.id }) { item ->
                                val isAdded = item.id in existingPlaylistIds || item.id in localAddedIds
                                val isBusy = busyItemId == item.id
                                val badgeColor = when (item.kind) {
                                    "country" -> AccentCyan
                                    "language" -> AccentAmber
                                    else -> AccentIndigo
                                }
                                val badgeLabel = when (item.kind) {
                                    "country" -> item.code.uppercase()
                                    "language" -> item.code.uppercase()
                                    else -> "CAT"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(BgElevated)
                                        .border(
                                            1.dp,
                                            if (isAdded) AccentGreen.copy(alpha = 0.5f) else BorderSubtle,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                item.name,
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            MiniBadge(badgeLabel, badgeColor)
                                        }
                                        val countText = when {
                                            item.kind == "language" && item.workingCount > 0 ->
                                                "~${item.workingCount} channels • iptv-org"
                                            item.id.startsWith("ftv_") && item.workingCount > 0 ->
                                                "~${item.workingCount} channels • Free-TV"
                                            item.workingCount > 0 && item.totalCount > item.workingCount ->
                                                "${item.workingCount} working / ${item.totalCount} total"
                                            item.workingCount > 0 -> "${item.workingCount} working channels"
                                            else -> item.sourceLabel
                                        }
                                        Text(countText, color = TextMuted, fontSize = 10.5.sp)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = AccentGreen
                                        )
                                    } else if (isAdded) {
                                        OutlinedButton(
                                            enabled = busyItemId == null,
                                            onClick = {
                                                scope.launch {
                                                    busyItemId = item.id
                                                    onAddOnlineList(item)
                                                    busyItemId = null
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("Sync", fontSize = 10.5.sp, color = AccentGreen)
                                        }
                                    } else {
                                        Button(
                                            enabled = busyItemId == null,
                                            onClick = {
                                                scope.launch {
                                                    busyItemId = item.id
                                                    onAddOnlineList(item).onSuccess {
                                                        localAddedIds = localAddedIds + item.id
                                                    }
                                                    busyItemId = null
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text("Add", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OnAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = busyItemId == null, onClick = onDismiss) {
                Text("Done", color = AccentCyan, fontWeight = FontWeight.Bold)
            }
        }
    )
}
