package com.jiom3u.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.theme.AccentCyan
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
import java.util.Locale

@Composable
fun JioOtpLoginDialog(
    onDismiss: () -> Unit,
    onSendOtp: suspend (String) -> Result<Unit>,
    onVerifyOtp: suspend (String, String) -> Result<Unit>
) {
    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        containerColor = BgCard,
        title = { Text("JioTV Go Login", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (step == 1) "Enter your 10-digit Jio mobile number to receive an OTP."
                    else "Enter the 6-digit OTP sent to +91${phone.filter { it.isDigit() }.takeLast(10)}.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("Jio Mobile Number") },
                    prefix = { Text("+91 ") },
                    enabled = step == 1 && !loading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                if (step == 2) {
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("OTP Code") },
                        enabled = !loading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = AccentLive, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !loading && (if (step == 1) phone.length == 10 else otp.length >= 4),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                onClick = {
                    scope.launch {
                        loading = true
                        errorMsg = null
                        if (step == 1) {
                            onSendOtp(phone)
                                .onSuccess { step = 2 }
                                .onFailure { errorMsg = it.message }
                        } else {
                            onVerifyOtp(phone, otp)
                                .onSuccess { onDismiss() }
                                .onFailure { errorMsg = it.message }
                        }
                        loading = false
                    }
                }
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = BgCard)
                } else {
                    Text(if (step == 1) "Send OTP" else "Verify & Login")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !loading, onClick = {
                if (step == 2) step = 1 else onDismiss()
            }) {
                Text(if (step == 2) "Back" else "Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun AddM3uUrlDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, epgUrl: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("Add M3U / M3U8 Playlist", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    placeholder = { Text("e.g., My IPTV") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("M3U / M3U8 URL") },
                    placeholder = { Text("https://example.com/playlist.m3u") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = epgUrl,
                    onValueChange = { epgUrl = it },
                    label = { Text("EPG URL (optional)") },
                    placeholder = { Text("Auto-detected from x-tvg-url") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = url.trim().startsWith("http", ignoreCase = true),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                onClick = {
                    onAdd(name.ifBlank { "M3U Playlist" }, url.trim(), epgUrl.trim())
                    onDismiss()
                }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun AddXtreamDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, host: String, user: String, pass: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("Add Xtream Codes", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Server URL / Host") },
                    placeholder = { Text("http://provider.com:8080") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = host.isNotBlank() && user.isNotBlank() && pass.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                onClick = {
                    onAdd(name.ifBlank { "Xtream IPTV" }, host.trim(), user.trim(), pass.trim())
                    onDismiss()
                }
            ) { Text("Connect") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun ChannelEditDialog(
    channel: Channel,
    hasPinSet: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPinToTop: () -> Unit,
    onRequestSetPin: () -> Unit,
    onSave: (name: String, group: String, hidden: Boolean, isProtected: Boolean) -> Unit,
    onOpenCatchup: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(channel.name) }
    var group by remember { mutableStateOf(channel.group) }
    var hidden by remember { mutableStateOf(channel.isHidden) }
    var isProtected by remember { mutableStateOf(channel.isProtected) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("Channel Settings", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Channel Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it },
                    label = { Text("Group / Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Protect with PIN", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        if (!hasPinSet) {
                            Text("Set a 4-digit PIN first", fontSize = 10.5.sp, color = TextMuted)
                        }
                    }
                    Switch(
                        checked = isProtected,
                        onCheckedChange = { enable ->
                            if (enable && !hasPinSet) {
                                onRequestSetPin()
                            } else {
                                isProtected = enable
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide channel", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(checked = hidden, onCheckedChange = { hidden = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onToggleFavorite(); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text(if (channel.isFavorite) "Unfav" else "Favorite", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onPinToTop(); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Move Top", fontSize = 12.sp)
                    }
                }
                if (onOpenCatchup != null && channel.isCatchupAvailable) {
                    OutlinedButton(onClick = { onDismiss(); onOpenCatchup() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Open Catch-up Schedule")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                onClick = {
                    onSave(
                        name.ifBlank { channel.originalName },
                        group.ifBlank { channel.originalGroup },
                        hidden,
                        isProtected
                    )
                    onDismiss()
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun EnterChannelPinDialog(
    channelName: String,
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("Protected Channel", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter 4-digit PIN to watch $channelName.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        wrong = false
                        pin = it.filter { c -> c.isDigit() }.take(4)
                    },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (wrong) {
                    Text("Incorrect PIN. Try again.", color = AccentLive, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = pin.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                onClick = {
                    if (onVerify(pin)) {
                        onUnlocked()
                        onDismiss()
                    } else {
                        wrong = true
                        pin = ""
                    }
                }
            ) { Text("Unlock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun ServerLogsDialog(logs: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("JioTV Go Server Logs", style = MaterialTheme.typography.titleMedium) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BgElevated)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (logs.isEmpty()) {
                    item { Text("No server logs yet.", color = TextMuted, fontSize = 12.sp) }
                } else {
                    items(logs.reversed()) { line ->
                        Text(
                            line,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            color = TextSecondary,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AccentCyan) }
        }
    )
}

@Composable
fun SetPinDialog(onDismiss: () -> Unit, onSavePin: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = pin.length == 4 && pin == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("Set 4-Digit App PIN", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("New PIN (4 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (confirm.length == 4 && pin != confirm) {
                    Text("PINs do not match", color = AccentLive, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                onClick = { onSavePin(pin); onDismiss() }
            ) { Text("Enable Lock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun CatchupScheduleDialog(
    channel: Channel,
    programs: List<EpgProgram>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onPlayCatchup: (EpgProgram) -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val now = System.currentTimeMillis()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("${channel.name} • Schedule", style = MaterialTheme.typography.titleMedium) },
        text = {
            when {
                loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator(color = AccentCyan) }
                programs.isEmpty() -> Text("No schedule data available for this channel.", color = TextSecondary)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(programs) { p ->
                        val isPast = p.endMs <= now
                        val isLive = p.isLiveAt(now)
                        val playable = isPast && (channel.isCatchupAvailable || channel.isJioChannel)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isLive) AccentCyan.copy(alpha = 0.14f) else BgElevated)
                                .border(1.dp, if (isLive) AccentCyan.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(10.dp))
                                .clickable(enabled = playable) { onPlayCatchup(p); onDismiss() }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "${timeFmt.format(Date(p.startMs))} – ${timeFmt.format(Date(p.endMs))}" +
                                        when {
                                            isLive -> " • LIVE"
                                            playable -> " • Catch-up"
                                            else -> ""
                                        },
                                    color = if (isLive) AccentLive else if (playable) AccentCyan else TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            if (playable) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Default.PlayArrow, contentDescription = "Watch catchup", tint = AccentCyan)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AccentCyan) }
        }
    )
}
