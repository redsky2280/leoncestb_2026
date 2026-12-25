package com.example.leoncestb

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Which saved account the long-press menu, Edit, Send to Device, or Delete is open for. */
object AccountMenu {
    var menuFor by mutableStateOf<PortalAccount?>(null)
    var editFor by mutableStateOf<PortalAccount?>(null)
    var sendFor by mutableStateOf<PortalAccount?>(null)
    var deleteFor by mutableStateOf<PortalAccount?>(null)
    var moveFor by mutableStateOf<PortalAccount?>(null)
    var version by mutableIntStateOf(0)

    // The card that was held last. Closing the menu sends focus back to it.
    var lastOpened: String? = null

    // The saved account opened last. Its card gets focus again when the user comes back to Home.
    var restoreId: String? = null
    private val cardFocus = mutableMapOf<String, FocusRequester>()

    fun requesterFor(id: String): FocusRequester = cardFocus.getOrPut(id) { FocusRequester() }

    fun returnFocus() {
        lastOpened?.let { id -> cardFocus[id]?.let { r -> runCatching { r.requestFocus() } } }
    }

    val anyOpen: Boolean
        get() = menuFor != null || editFor != null || sendFor != null || deleteFor != null || moveFor != null

    /** Back closes the innermost open dialogue, then returns focus to the held card. */
    fun closeInnermost() {
        when {
            deleteFor != null -> deleteFor = null
            moveFor != null -> moveFor = null
            editFor != null -> editFor = null
            sendFor != null -> sendFor = null
            menuFor != null -> menuFor = null
        }
        if (!anyOpen) returnFocus()
    }
}

private val AmWhite = Color(0xFFF5F8FF)
private val AmMuted = Color(0xFF8C9BB2)
private val AmScrim = Color(0xCC000000)

/** The overlays for a saved account. Drawn over the Home page. */
@Composable
fun AccountOverlays() {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }
    // The same account menu on every device: Android TV, tablets and phones get the same options.
    val tv = true

    BackHandler(enabled = AccountMenu.anyOpen) { AccountMenu.closeInnermost() }

    AccountMenu.menuFor?.let { account -> ActionMenu(account, tv, storage) }
    AccountMenu.editFor?.let { account -> EditAccountCard(account, storage) }
    AccountMenu.deleteFor?.let { account -> ConfirmDelete(account, storage) }
    AccountMenu.sendFor?.let { account -> SendToDeviceScreen(account) }
}

@Composable
private fun ActionMenu(account: PortalAccount, tv: Boolean, storage: PortalStorage) {
    val firstButton = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstButton.requestFocus() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmScrim)
            .clickable { AccountMenu.menuFor = null },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(AppTheme.panel)
                .padding(20.dp)
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(account.name, color = AmWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)

            if (tv) {
                TvButton(onClick = {
                    storage.getPortals().forEach { p -> storage.savePortal(p.copy(isActive = p.id == account.id)) }
                    AccountMenu.version++
                    AccountMenu.menuFor = null
                    AccountMenu.returnFocus()
                }, modifier = Modifier.fillMaxWidth().focusRequester(firstButton)) {
                    Text("Selected", fontSize = 13.sp)
                }
                TvOutlinedButton(onClick = {
                    AccountMenu.editFor = account
                    AccountMenu.menuFor = null
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Edit", fontSize = 13.sp)
                }
            } else {
                TvOutlinedButton(onClick = {
                    AccountMenu.editFor = account
                    AccountMenu.menuFor = null
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Edit", fontSize = 13.sp)
                }
                TvOutlinedButton(onClick = {
                    AccountMenu.sendFor = account
                    AccountMenu.menuFor = null
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Send to Device", fontSize = 13.sp)
                }
            }

            TvOutlinedButton(onClick = {
                AccountMenu.deleteFor = account
                AccountMenu.menuFor = null
            }, modifier = Modifier.fillMaxWidth()) {
                Text("Delete", fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditAccountCard(account: PortalAccount, storage: PortalStorage) {
    var name by remember(account.id) { mutableStateOf(account.name) }
    var url by remember(account.id) {
        mutableStateOf(if (account.type == AccountType.M3U) account.playlistUrl else account.portalUrl)
    }
    // Xtream shows the username; Stalker and the others show the MAC address, so the saved value is kept.
    var user by remember(account.id) {
        mutableStateOf(if (account.type == AccountType.XTREAM) account.username else account.macAddress)
    }
    var pass by remember(account.id) { mutableStateOf(account.password) }
    var problem by remember(account.id) { mutableStateOf("") }
    var busy by remember(account.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val nameFocus = remember { FocusRequester() }
    var typing by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val saveFocus = remember { FocusRequester() }
    // Back while typing hides the keyboard and moves to Save & Connect; the dialog stays open.
    BackHandler(enabled = typing) {
        keyboard?.hide()
        typing = false
        runCatching { saveFocus.requestFocus() }
    }
    // When the keyboard closes (the remote's Back key closes it without reaching the app), focus moves to the card.
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) {
        if (!imeVisible && typing) {
            typing = false
            runCatching { saveFocus.requestFocus() }
        }
    }
    LaunchedEffect(account.id) {
        repeat(20) {
            if (runCatching { nameFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    fun updated(): PortalAccount = when (account.type) {
        AccountType.M3U -> account.copy(name = name.trim(), playlistUrl = url.trim())
        AccountType.XTREAM -> account.copy(
            name = name.trim(), portalUrl = url.trim(), username = user.trim(), password = pass
        )
        // A cleared MAC field keeps the previous MAC address.
        else -> account.copy(name = name.trim(), portalUrl = url.trim(), macAddress = user.trim().ifBlank { account.macAddress })
    }

    val urlLabel = if (account.type == AccountType.M3U) "Playlist link" else "Portal URL"
    val userLabel = if (account.type == AccountType.XTREAM) "Username" else "MAC address"

    Dialog(
        onDismissRequest = { AccountMenu.closeInnermost() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(
        modifier = Modifier.fillMaxSize().background(AmScrim),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(AppTheme.panel)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit account", color = AmWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)

            AmField("Name", name, nameFocus, onFocusChange = { typing = it }) { name = it }
            AmField(urlLabel, url, onFocusChange = { typing = it }) { url = it }
            if (account.type != AccountType.M3U) {
                AmField(userLabel, user, onFocusChange = { typing = it }) { user = it }
            }
            if (account.type == AccountType.XTREAM) {
                AmField("Password", pass, onFocusChange = { typing = it }) { pass = it }
            }

            if (problem.isNotEmpty()) {
                Text(problem, color = Color(0xFFFF6B6B), fontSize = 12.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Save stores the changes. Connect checks the portal, saves, and makes this account active.
                TvButton(onClick = {
                    busy = true
                    problem = ""
                    scope.launch {
                        val candidate = updated()
                        val place = storage.positionOf(account.id)
                        storage.deletePortal(account.id)
                        storage.savePortal(candidate)
                        storage.moveAccount(candidate.id, place)
                        AccountMenu.version++
                        AccountMenu.editFor = null
                        AccountMenu.returnFocus()
                        busy = false
                    }
                }, modifier = Modifier.focusRequester(saveFocus)) {
                    Text(if (busy) "Saving..." else "Save", fontSize = 13.sp)
                }
                TvButton(onClick = {
                    busy = true
                    problem = ""
                    scope.launch {
                        val candidate = updated()
                        val error = AccountConnect.check(candidate)
                        if (error == null) {
                            val place = storage.positionOf(account.id)
                            storage.deletePortal(account.id)
                            storage.savePortal(candidate)
                            storage.moveAccount(candidate.id, place)
                            storage.getPortals().forEach { p -> storage.savePortal(p.copy(isActive = p.id == candidate.id)) }
                            AccountMenu.version++
                            AccountMenu.editFor = null
                            AccountMenu.returnFocus()
                        } else {
                            problem = error
                        }
                        busy = false
                    }
                }) {
                    Text(if (busy) "Connecting..." else "Connect", fontSize = 13.sp)
                }
                TvOutlinedButton(onClick = { AccountMenu.closeInnermost() }) {
                    Text("Cancel", fontSize = 13.sp)
                }
            }
        }
    }
    }
}

@Composable
private fun AmField(
    label: String,
    value: String,
    focus: FocusRequester? = null,
    onFocusChange: (Boolean) -> Unit = {},
    onChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 28.sp) },
        singleLine = true,
        // Next on the keyboard moves to the next field. The last field's Done closes the keyboard.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) },
            onDone = { focusManager.clearFocus() }
        ),
        textStyle = TextStyle(fontSize = 28.sp, color = AmWhite),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = AmWhite,
            unfocusedTextColor = AmWhite,
            cursorColor = AppTheme.accent,
            focusedLabelColor = AppTheme.accent,
            unfocusedLabelColor = AmMuted
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .onFocusChanged {
                onFocusChange(it.isFocused)
                // Leaving a field hides the keyboard, so it never covers the buttons.
                if (!it.isFocused) keyboard?.hide()
            }
    )
}

@Composable
fun ConfirmDelete(account: PortalAccount, storage: PortalStorage) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(account.id) {
        repeat(20) {
            if (runCatching { cancelFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
    Dialog(
        onDismissRequest = { AccountMenu.closeInnermost() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(
        modifier = Modifier.fillMaxSize().background(AmScrim),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(AppTheme.panel)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Delete \"${account.name}\"?", color = AmWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("This removes the saved account from this device.", color = AmMuted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(onClick = {
                    storage.deletePortal(account.id)
                    AccountMenu.version++
                    AccountMenu.deleteFor = null
                    AccountMenu.returnFocus()
                }) {
                    Text("Delete", fontSize = 13.sp)
                }
                TvOutlinedButton(
                    onClick = { AccountMenu.closeInnermost() },
                    modifier = Modifier.focusRequester(cancelFocus)
                ) {
                    Text("Cancel", fontSize = 13.sp)
                }
            }
        }
    }
    }
}

/** Send to Device: four steps. Search, choose the other device, enter its code, then send this playlist. */
@Composable
fun SendToDeviceScreen(account: PortalAccount) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val found = remember { mutableStateListOf<FoundDevice>() }
    var searching by remember { mutableStateOf(false) }
    var manualAddress by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<FoundDevice?>(null) }
    var code by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    var doneText by remember { mutableStateOf("") }

    val finder = remember {
        DeviceFinder(context) { device ->
            if (found.none { it.host == device.host && it.port == device.port }) found.add(device)
        }
    }
    DisposableEffect(Unit) {
        onDispose { finder.stop() }
    }

    // The first step has focus when the screen opens, so the remote works straight away.
    val firstStep = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { firstStep.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    fun startSearch() {
        found.clear()
        chosen = null
        problem = ""
        searching = true
        if (!finder.start()) {
            problem = finder.problem
            searching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvOutlinedButton(onClick = {
                finder.stop()
                AccountMenu.closeInnermost()
            }) {
                Text("<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Text("Send to Device", color = AmWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Text("Sending: ${account.name}", color = AmWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("Both devices must be on the same Wi-Fi.", color = AmMuted, fontSize = 13.sp)

        StepCard(number = 1, title = "Search for devices on this Wi-Fi") {
            TvButton(onClick = { startSearch() }, modifier = Modifier.focusRequester(firstStep)) {
                Text(if (searching) "Search again" else "Search for devices", fontSize = 13.sp)
            }
            if (searching && found.isEmpty()) {
                Text("Searching…", color = AmMuted, fontSize = 12.sp)
            }
            if (problem.isNotEmpty()) {
                Text(problem, color = Color(0xFFFF6B6B), fontSize = 12.sp)
            }
        }

        StepCard(number = 2, title = "Choose the other device") {
            // If the TV is not found, type the address it shows on its Receive screen.
            OutlinedTextField(
                value = manualAddress,
                onValueChange = { manualAddress = it },
                singleLine = true,
                textStyle = TextStyle(color = AmWhite, fontSize = 16.sp),
                label = { Text("TV address (IP:port)", fontSize = 12.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
            TvOutlinedButton(
                onClick = {
                    val host = manualAddress.substringBefore(":").trim()
                    val port = manualAddress.substringAfter(":", "").trim().toIntOrNull()
                    if (host.isNotEmpty() && port != null) {
                        val device = FoundDevice("TV $host", host, port)
                        if (found.none { it.host == device.host && it.port == device.port }) found.add(device)
                        chosen = device
                        problem = ""
                        searching = true
                    } else {
                        problem = "Type the address as IP:port, for example 192.168.1.20:43567."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use this address", fontSize = 13.sp)
            }
            when {
                !searching -> Text("Do step 1 first.", color = AmMuted, fontSize = 12.sp)
                found.isEmpty() -> Text(
                    "No devices yet. On the TV, open Accounts and press Receive from device, then search again, or type the address the TV shows.",
                    color = AmMuted,
                    fontSize = 12.sp
                )
                else -> found.forEach { device ->
                    val isChosen = chosen?.host == device.host && chosen?.port == device.port
                    TvOutlinedButton(
                        onClick = {
                            chosen = device
                            problem = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text((if (isChosen) "\u2713  " else "") + device.name, fontSize = 13.sp)
                    }
                }
            }
        }

        StepCard(number = 3, title = "Enter the 4-digit code shown on the other device") {
            OutlinedTextField(
                value = code,
                onValueChange = { typed -> if (typed.length <= 4 && typed.all { it.isDigit() }) code = typed },
                singleLine = true,
                textStyle = TextStyle(color = AmWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                label = { Text("Code", fontSize = 12.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(200.dp)
            )
            TvButton(
                onClick = {
                    val device = chosen
                    if (device != null) {
                        sending = true
                        problem = ""
                        scope.launch {
                            try {
                                val name = TransferSender.send(device, code, account, WatchStore(context).favouritesFor(account.id))
                                doneText = "\"${account.name}\" added successfully on $name"
                                finder.stop()
                            } catch (e: Exception) {
                                problem = e.message ?: "Could not send the playlist."
                            }
                            sending = false
                        }
                    }
                },
                enabled = chosen != null && code.length == 4 && !sending
            ) {
                Text(if (sending) "Sending…" else "Send playlist", fontSize = 13.sp)
            }
            if (chosen == null) {
                Text("Choose a device in step 2 first.", color = AmMuted, fontSize = 11.sp)
            }
            if (problem.isNotEmpty()) {
                Text(problem, color = Color(0xFFFF6B6B), fontSize = 12.sp)
            }
        }

        StepCard(number = 4, title = "Done") {
            if (doneText.isEmpty()) {
                Text("Nothing has been sent yet.", color = AmMuted, fontSize = 12.sp)
            } else {
                Text(doneText, color = AmWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                TvButton(onClick = {
                    finder.stop()
                    AccountMenu.sendFor = null
                }) {
                    Text("Close", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun StepCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.panel)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("STEP $number", color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(title, color = AmWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

/** Receive from device: shows a code. The sending device needs it to add a playlist here. */
@Composable
fun ReceiveFromDeviceCard(storage: PortalStorage, onAdded: (PortalAccount) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var addedName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val doneFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { doneFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    DisposableEffect(Unit) {
        val receiver = try {
            TransferReceiver(context) { account ->
                storage.savePortal(account)
                AccountMenu.version++   // Home and Accounts reload their cards with the new account.
                addedName = account.name
                onAdded(account)
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not start receiving on this device."
            null
        }
        if (receiver != null) {
            code = receiver.code
        address = receiver.address
            try {
                receiver.start()
            } catch (e: Exception) {
                error = "Could not start receiving (${e.message ?: "network error"})."
            }
        }
        onDispose { receiver?.stop() }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(AppTheme.panel)
                .padding(26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("RECEIVE FROM DEVICE", color = AppTheme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (error.isNotEmpty()) {
                Text(error, color = Color(0xFFFF6B6B), fontSize = 12.sp)
            }
            if (addedName.isEmpty()) {
                Text(
                    "On the other device, open LeonceSTB+ and go to Accounts, then Send to Device. Pick this device and enter the code below.",
                    color = AmMuted,
                    fontSize = 12.sp
                )
                Text(code, color = AmWhite, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text("Address: $address", color = AmWhite, fontSize = 13.sp)
                Text("Waiting for a playlist…", color = AmMuted, fontSize = 12.sp)
            } else {
                Text(
                    "\"$addedName\" is added successfully",
                    color = AmWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("It now appears in Saved Accounts.", color = AmMuted, fontSize = 12.sp)
            }
            TvOutlinedButton(onClick = onClose, modifier = Modifier.focusRequester(doneFocus)) {
                Text(if (addedName.isEmpty()) "Cancel" else "Done", fontSize = 13.sp)
            }
        }
    }
    }
}

/** Move a saved account on Home: one place left or right, or straight to a numbered place. */
@Composable
fun MoveAccountCard(account: PortalAccount, storage: PortalStorage) {
    val total = storage.getPortals().size
    var place by remember(account.id) { mutableIntStateOf(storage.positionOf(account.id)) }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(account.id) {
        repeat(20) {
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    fun moveTo(target: Int) {
        val to = target.coerceIn(0, total - 1)
        storage.moveAccount(account.id, to)
        place = to
        AccountMenu.version++
    }

    Dialog(
        onDismissRequest = { AccountMenu.closeInnermost() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(AppTheme.panel)
                .padding(26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("MOVE ON HOME", color = AppTheme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(account.name, color = AmWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("Place ${place + 1} of $total, counted from the left after the Add card.", color = AmMuted, fontSize = 12.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvOutlinedButton(
                    onClick = { moveTo(place - 1) },
                    enabled = place > 0,
                    modifier = Modifier.focusRequester(firstFocus)
                ) { Text("<  Left", fontSize = 13.sp) }
                TvOutlinedButton(
                    onClick = { moveTo(place + 1) },
                    enabled = place < total - 1
                ) { Text("Right  >", fontSize = 13.sp) }
            }

            Text("Or move to place:", color = AmMuted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0 until total).forEach { index ->
                    if (index == place) {
                        TvButton(onClick = {}, enabled = false) { Text("${index + 1}", fontSize = 13.sp) }
                    } else {
                        TvOutlinedButton(onClick = { moveTo(index) }) { Text("${index + 1}", fontSize = 13.sp) }
                    }
                }
            }

            TvButton(onClick = { AccountMenu.closeInnermost() }) {
                Text("Done", fontSize = 13.sp)
            }
        }
    }
}
