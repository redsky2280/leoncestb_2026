package com.example.leoncestb

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private val AcBackground get() = AppTheme.background
private val AcCard = Color(0xFF151F30)
private val AcWhite = Color(0xFFF5F8FF)
private val AcMuted = Color(0xFF8C9BB2)
private val AcAccent get() = AppTheme.accent
private val AcEmerald get() = AppTheme.focus
private val AcRed = Color(0xFFFF6B6B)

private const val HTTP_PREFIX = "http://"
private const val MAC_PREFIX = "00:1A:79:"

@Composable
fun PortalScreen(
    onAddPortal: () -> Unit = {},
    onPortalSelected: (PortalAccount) -> Unit = {}
) {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }

    var portals by remember { mutableStateOf(storage.getPortals()) }
    var accountType by remember { mutableStateOf(AccountType.STALKER) }
    var detail by remember { mutableStateOf<PortalAccount?>(null) }
    var receiving by remember { mutableStateOf(false) }
    var showHealth by remember { mutableStateOf(false) }

    fun useAccount(account: PortalAccount) {
        portals.forEach { p -> storage.savePortal(p.copy(isActive = p.id == account.id)) }
        portals = storage.getPortals()
        portals.firstOrNull { it.id == account.id }?.let { onPortalSelected(it) }
    }

    fun saveAccount(account: PortalAccount) {
        // The first account saved becomes the active one.
        val makeActive = storage.getPortals().none { it.isActive }
        storage.savePortal(if (makeActive) account.copy(isActive = true) else account)
        portals = storage.getPortals()
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // Two columns: the form on the left, saved accounts on the right.
        HalfScale(modifier = Modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(AcBackground)
        ) {

            Column(
                modifier = Modifier
                    .weight(0.6f)
                    .fillMaxHeight()
            ) {
                Text("MY PORTALS", fontSize = 32.sp, color = AcWhite, fontWeight = FontWeight.Bold)

                Spacer(modifier = Modifier.height(8.dp))

                AccountTypeBar(
                    selected = accountType,
                    onSelect = { accountType = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    when (accountType) {
                        AccountType.XTREAM -> XtreamForm(onSaved = { saveAccount(it) })
                        AccountType.M3U -> M3uForm(onSaved = { saveAccount(it) })
                        else -> StalkerForm(onSaved = { saveAccount(it) })
                    }
                }
            }

            Spacer(modifier = Modifier.width(0.dp))

            Column(
                modifier = Modifier
                    .weight(0.4f)
                    .fillMaxHeight()
            ) {
                Text(
                    "SAVED ACCOUNTS (${portals.size})",
                    color = AcAccent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                TvOutlinedButton(onClick = { receiving = true }) {
                    Text("Receive from device", fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TvButton(onClick = { showHealth = true }) {
                    Text("Portal health & expiry", fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (portals.isEmpty()) {
                    Text(
                        "No accounts saved yet. Add one on the left.",
                        color = AcMuted,
                        fontSize = 11.sp
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        portals.reversed().forEach { portal ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AccountCard(portal = portal, onClick = { detail = portal })
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TvOutlinedButton(onClick = { AccountMenu.editFor = portal }) {
                                        Text("Edit", fontSize = 12.sp)
                                    }
                                    TvButton(onClick = { useAccount(portal) }) {
                                        Text("Use this portal", fontSize = 12.sp)
                                    }
                                    TvOutlinedButton(onClick = { AccountMenu.deleteFor = portal }) {
                                        Text("Delete", fontSize = 12.sp)
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TvOutlinedButton(onClick = { AccountMenu.sendFor = portal }) {
                                        Text("Send to Device", fontSize = 12.sp)
                                    }
                                    TvOutlinedButton(onClick = { AccountMenu.moveFor = portal }) {
                                        Text("Move", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Edit, delete, and receive overlays on the Accounts page.
        BackHandler(enabled = AccountMenu.editFor != null || AccountMenu.deleteFor != null || AccountMenu.sendFor != null || AccountMenu.moveFor != null) {
            AccountMenu.closeInnermost()
        }
        AccountMenu.editFor?.let { EditAccountCard(it, storage) }
        AccountMenu.deleteFor?.let { ConfirmDelete(it, storage) }
        AccountMenu.moveFor?.let { MoveAccountCard(it, storage) }
        AccountMenu.sendFor?.let { account ->
            Dialog(
                onDismissRequest = { AccountMenu.closeInnermost() },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                SendToDeviceScreen(account)
            }
        }
        if (receiving) {
            ReceiveFromDeviceCard(
                storage = storage,
                onAdded = { portals = storage.getPortals() },
                onClose = { receiving = false }
            )
        }
        if (showHealth) {
            BackHandler { showHealth = false }
            Box(modifier = Modifier.fillMaxSize()) {
                PortalMonitorScreen(onBack = {
                    showHealth = false
                    portals = storage.getPortals()
                })
            }
        }
        LaunchedEffect(AccountMenu.version) {
            portals = storage.getPortals()
        }

        // Account overlay: covers the Accounts area, leaving the left menu visible.
        detail?.let { open ->
            BackHandler { detail = null }

            AccountDetail(
                portal = portals.firstOrNull { it.id == open.id } ?: open,
                isSelected = portals.firstOrNull { it.isActive }?.id == open.id,
                onBack = { detail = null },
                onUse = {
                    portals.forEach { p ->
                        storage.savePortal(p.copy(isActive = p.id == open.id))
                    }
                    portals = storage.getPortals()
                    portals.firstOrNull { it.id == open.id }?.let { onPortalSelected(it) }
                    detail = null
                },
                onDelete = {
                    if (storage.deletePortal(open.id)) {
                        portals = storage.getPortals()
                    }
                    detail = null
                }
            )
        }
    }
}

@Composable
private fun AccountCard(portal: PortalAccount, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AcCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AcEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(8.dp)
    ) {
        Text(
            portal.name,
            color = AcWhite,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            AccountType.label(portal.type),
            color = AcEmerald,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (portal.isActive) "ACTIVE" else "TAP TO OPEN",
            color = if (portal.isActive) AcAccent else AcMuted,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Rounded bar to choose the account type. */
@Composable
private fun AccountTypeBar(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(AcCard)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TypeSegment(
            label = "Stalker Portal",
            selected = selected == AccountType.STALKER,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(AccountType.STALKER) }
        )
        TypeSegment(
            label = "Xtream Codes",
            selected = selected == AccountType.XTREAM,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(AccountType.XTREAM) }
        )
        TypeSegment(
            label = "M3U Playlist",
            selected = selected == AccountType.M3U,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(AccountType.M3U) }
        )
    }
}

@Composable
private fun TypeSegment(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(percent = 50)

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Color(0x2210B981) else Color.Transparent, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AcEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AcEmerald
        )
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    hint: String = "",
    password: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        placeholder = { if (hint.isNotEmpty()) Text(hint, fontSize = 11.sp) },
        textStyle = TextStyle(fontSize = 12.sp, color = AcWhite),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = AcWhite,
            unfocusedTextColor = AcWhite,
            cursorColor = AcAccent,
            focusedLabelColor = AcAccent,
            unfocusedLabelColor = AcMuted,
            focusedPlaceholderColor = AcMuted,
            unfocusedPlaceholderColor = AcMuted
        ),
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun FormMessage(text: String) {
    if (text.isNotEmpty()) {
        Text(text, color = AcRed, fontSize = 11.sp)
    }
}

@Composable
private fun StalkerForm(onSaved: (PortalAccount) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf(HTTP_PREFIX) }
    var mac by remember { mutableStateOf(MAC_PREFIX) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

        FormField("Name", name, onChange = { name = it })
        FormField("Portal URL", url, hint = "http://example.com/c/", onChange = { url = it })
        FormField("MAC address", mac, hint = "00:1A:79:XX:XX:XX", onChange = { mac = it })

        FormMessage(message)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvButton(
                onClick = {
                    when {
                        name.isBlank() -> message = "Enter a name"
                        !PortalValidator.validateUrl(url) -> message = "Enter a valid portal URL"
                        !PortalValidator.validateMac(mac) -> message = "Enter a valid MAC address"
                        else -> {
                            val account = PortalAccount(
                                name = name.trim(),
                                portalUrl = PortalValidator.normalizeUrl(url),
                                macAddress = mac.trim().uppercase(),
                                type = AccountType.STALKER
                            )
                            busy = true
                            message = ""
                            scope.launch {
                                val problem = AccountConnect.check(account)
                                busy = false
                                if (problem == null) {
                                    onSaved(account.copy(expiresAt = AccountConnect.expiry(account)))
                                    name = ""; url = HTTP_PREFIX; mac = MAC_PREFIX
                                } else {
                                    message = problem
                                }
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (busy) "Connecting..." else "Save & Connect", fontSize = 12.sp)
            }
            TvOutlinedButton(
                onClick = { name = ""; url = HTTP_PREFIX; mac = MAC_PREFIX; message = "" },
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun XtreamForm(onSaved: (PortalAccount) -> Unit) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var server by remember { mutableStateOf(HTTP_PREFIX) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

        FormField("Name", name, onChange = { name = it })
        FormField("Username", username, onChange = { username = it })
        FormField("Password", password, password = true, onChange = { password = it })
        FormField("Server address", server, hint = "http://example.com:8080", onChange = { server = it })

        FormMessage(message)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvButton(
                onClick = {
                    when {
                        name.isBlank() -> message = "Enter a name"
                        username.isBlank() -> message = "Enter the username"
                        password.isBlank() -> message = "Enter the password"
                        !PortalValidator.validateHttpUrl(server) -> message = "Enter a valid server address"
                        else -> {
                            val account = PortalAccount(
                                name = name.trim(),
                                portalUrl = PortalValidator.normalizeUrl(server),
                                macAddress = "",
                                type = AccountType.XTREAM,
                                username = username.trim(),
                                password = password
                            )
                            busy = true
                            message = ""
                            scope.launch {
                                val problem = AccountConnect.check(account)
                                busy = false
                                if (problem == null) {
                                    onSaved(account.copy(expiresAt = AccountConnect.expiry(account)))
                                    name = ""; username = ""; password = ""; server = HTTP_PREFIX
                                } else {
                                    message = problem
                                }
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (busy) "Connecting..." else "Save & Connect", fontSize = 12.sp)
            }
            TvOutlinedButton(
                onClick = { name = ""; username = ""; password = ""; server = HTTP_PREFIX; message = "" },
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun M3uForm(onSaved: (PortalAccount) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var attachedFile by remember { mutableStateOf("") }
    var attachedName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Copies the chosen file into the app's own storage, so it stays available.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                val dir = File(context.filesDir, "playlists").apply { mkdirs() }
                val target = File(dir, "pending-${UUID.randomUUID()}.m3u")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { input.copyTo(it) }
                } ?: throw Exception("No data")
                attachedFile = target.absolutePath
                attachedName = uri.lastPathSegment?.substringAfterLast('/') ?: "playlist.m3u"
                message = ""
            } catch (e: Exception) {
                message = "Could not read the file"
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

        FormField("Name", name, onChange = { name = it })
        FormField("Playlist link", link, hint = "http://example.com/list.m3u", onChange = { link = it })

        if (attachedName.isNotEmpty()) {
            Text("Attached: $attachedName", color = AcAccent, fontSize = 11.sp)
        }

        FormMessage(message)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvButton(
                onClick = {
                    when {
                        name.isBlank() -> message = "Enter a name"
                        link.isBlank() && attachedFile.isEmpty() ->
                            message = "Enter a playlist link or attach a file"
                        else -> {
                            val account = PortalAccount(
                                name = name.trim(),
                                portalUrl = "",
                                macAddress = "",
                                type = AccountType.M3U,
                                playlistUrl = link.trim(),
                                playlistFile = attachedFile
                            )
                            busy = true
                            message = ""
                            scope.launch {
                                val problem = AccountConnect.check(account)
                                busy = false
                                if (problem == null) {
                                    onSaved(account.copy(expiresAt = AccountConnect.expiry(account)))
                                    name = ""; link = ""; attachedFile = ""; attachedName = ""
                                } else {
                                    message = problem
                                }
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (busy) "Connecting..." else "Save & Connect", fontSize = 12.sp)
            }
            TvOutlinedButton(
                onClick = {
                    name = ""; link = ""; attachedFile = ""; attachedName = ""; message = ""
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel", fontSize = 12.sp)
            }
        }

        TvOutlinedButton(
            onClick = {
                try {
                    picker.launch("*/*")
                } catch (e: ActivityNotFoundException) {
                    message = "This device has no file browser. Paste the playlist link instead."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Attach File", fontSize = 12.sp)
        }
    }
}

@Composable
private fun AccountDetail(
    portal: PortalAccount,
    isSelected: Boolean,
    onBack: () -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AcBackground)
            .padding(16.dp)
    ) {

        // "<" returns to the account list.
        TvOutlinedButton(onClick = onBack) {
            Text("<", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(modifier = Modifier.fillMaxWidth(0.7f)) {

            Text(
                portal.name,
                color = AcWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            DetailLine("Type", AccountType.label(portal.type))
            when (portal.type) {
                AccountType.XTREAM -> {
                    DetailLine("Server", portal.portalUrl)
                    DetailLine("Username", portal.username)
                    DetailLine("Password", "••••••")
                }
                AccountType.M3U -> {
                    DetailLine(
                        "Playlist",
                        if (portal.playlistFile.isNotBlank()) "Attached file"
                        else portal.playlistUrl
                    )
                }
                else -> {
                    DetailLine("Portal URL", portal.portalUrl)
                    DetailLine("MAC address", portal.macAddress)
                }
            }
            DetailLine("Status", if (isSelected) "Active portal" else "Not active")

            Spacer(modifier = Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton(onClick = onUse, modifier = Modifier.weight(1f)) {
                    Text(if (isSelected) "Selected" else "Use this portal", fontSize = 12.sp)
                }
                TvOutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AcRed)
                ) {
                    Text("Delete", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            label,
            color = AcMuted,
            fontSize = 11.sp,
            modifier = Modifier.width(96.dp)
        )
        Text(value.ifBlank { "-" }, color = AcWhite, fontSize = 12.sp)
    }
}

/**
 * Lays its content out at twice the size and shows it at half size, so everything inside
 * (text, cards, fields) is half the size it would be.
 */
@Composable
private fun HalfScale(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.5f
                    scaleY = 0.5f
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            ) {
                content()
            }
        }
    ) { measurables, constraints ->
        val child = measurables.first().measure(
            Constraints(
                maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth * 2 else Constraints.Infinity,
                maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight * 2 else Constraints.Infinity
            )
        )
        layout(child.width / 2, child.height / 2) {
            child.place(0, 0)
        }
    }
}
