package com.jiom3u.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.jiom3u.app.model.OnlineIptvList
import com.jiom3u.app.ui.screens.MiniBadge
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
    onFetchCatalog: suspend () -> Result<List<OnlineIptvList>>,
    onAddOnlineList: suspend (OnlineIptvList) -> Result<Int>
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var catalog by remember { mutableStateOf<List<OnlineIptvList>>(emptyList()) }
    var isLoadingCatalog by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var filterKind by remember { mutableStateOf("all") } // "all", "country", "category"
    var busyItemId by remember { mutableStateOf<String?>(null) }
    var localAddedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun loadCatalog() {
        scope.launch {
            isLoadingCatalog = true
            catalogError = null
            onFetchCatalog()
                .onSuccess { catalog = it }
                .onFailure { catalogError = it.message ?: "Failed to fetch live catalog" }
            isLoadingCatalog = false
        }
    }

    LaunchedEffect(Unit) {
        loadCatalog()
    }

    val filtered = remember(catalog, search, filterKind) {
        val q = search.trim()
        catalog.filter { item ->
            val kindOk = filterKind == "all" || item.kind == filterKind
            val searchOk = q.isBlank() ||
                item.name.contains(q, ignoreCase = true) ||
                item.code.contains(q, ignoreCase = true)
            kindOk && searchOk
        }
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
                        "Source: free-codecs.com/app/iptv-finder/ ↗",
                        color = AccentCyan,
                        fontSize = 10.5.sp,
                        modifier = Modifier.clickable {
                            runCatching { uriHandler.openUri(FreeIptvCatalogClient.FREE_CODECS_FINDER_PAGE) }
                        }
                    )
                }
                IconButton(
                    enabled = !isLoadingCatalog && busyItemId == null,
                    onClick = { loadCatalog() }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload catalog", tint = AccentCyan, modifier = Modifier.size(19.dp))
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search country or category...", fontSize = 12.5.sp) },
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

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to "All", "country" to "Countries", "category" to "Categories").forEach { (k, label) ->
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
                                Text("Fetching live playlists from internet...", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                    catalogError != null -> {
                        Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Could not load catalog", color = AccentLive, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(catalogError!!, color = TextMuted, fontSize = 11.sp)
                                OutlinedButton(onClick = { loadCatalog() }) { Text("Retry") }
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                            Text("No matching live playlists found.", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                    else -> {
                        Text(
                            "${filtered.size} live playlists • verified working counts",
                            color = TextMuted,
                            fontSize = 10.5.sp
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val isAdded = item.id in existingPlaylistIds || item.id in localAddedIds
                                val isBusy = busyItemId == item.id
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
                                            MiniBadge(
                                                if (item.kind == "country") item.code.uppercase() else "CAT",
                                                if (item.kind == "country") AccentCyan else AccentIndigo
                                            )
                                        }
                                        val countText = when {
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
