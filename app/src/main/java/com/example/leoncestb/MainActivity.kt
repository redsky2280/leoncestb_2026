
package com.example.leoncestb

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.leoncestb.ui.theme.LeonceSTBTheme

private val Background get() = AppTheme.background
private val Panel get() = AppTheme.panel
private val PanelLight = Color(0xFF19253A)
private val Accent get() = AppTheme.accent
private val Muted = Color(0xFF8C9BB2)
private val White = Color(0xFFF5F8FF)

/** Hides or shows the status and navigation bars. Does not change the screen orientation. */
private fun setSystemBarsHidden(context: Context, hide: Boolean) {
    var ctx: Context? = context
    while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
    val activity = ctx as? Activity ?: return
    val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    if (hide) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        ErrorLog.init(applicationContext)
        MagnetRoute.capture(intent)

        setContent {
            LeonceSTBTheme {
                LicenseGate {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LeonceHomeScreen()
                        MagnetClosePrompt()
                        OpeningScreen()
                    }
                }
            }
        }
    }
}

@Composable
fun LeonceHomeScreen() {
    val appContext = LocalContext.current
    var selectedPage by remember {
        mutableStateOf(if (MagnetRoute.pendingMagnet != null) "Magnet" else AppSettings(appContext).startPage)
    }
    var nowPlaying by remember { mutableStateOf<PlaybackRequest?>(null) }

    // Full-screen player takes over the whole screen while a stream plays.
    val choiceContext = LocalContext.current
    LaunchedEffect(Unit) {
        AppTheme.load(choiceContext)
        LiveTvProStyle.load(choiceContext)
        VodProStyle.load(choiceContext)
        // Portal health monitoring: in-app loop plus a background job that respects Android limits.
        PortalHealthMonitor.load(choiceContext)
        PortalHealthMonitor.scheduleBackground(choiceContext)
    }
    val playing = nowPlaying
    PlaylistNav.playerOpen = playing != null
    if (playing != null) {
        VolumeKeysControl {
            PlayerScreen(
                request = playing,
                onClose = {
                    magnetPlayerClosed(appContext, playing, usedBuiltInPlayer = true)
                    PlaylistNav.playerOpen = false
                    PlaylistNav.closedAt = System.currentTimeMillis()
                    // A live channel changed inside the player keeps playing in the preview, and the cursor stays where it was.
                    if (playing.entries.any { it.record?.id == SharedPlayer.currentKey && it.record?.kind == "live" }) {
                        LiveTvCache.playingId = SharedPlayer.currentKey
                    }
                    // Where the video stopped, so a page in the Watch It browser can continue from there.
                    BrowserResume.positionMs = runCatching { SharedPlayer.get(appContext).currentPosition }.getOrDefault(-1L)
                    WebResume.onPlayerClosed(appContext, runCatching { SharedPlayer.get(appContext).currentPosition }.getOrDefault(0L), runCatching { SharedPlayer.get(appContext).duration }.getOrDefault(0L))
                    nowPlaying = null
                }
            )
        }
        return
    }

    // Live TV, Playlist and EPG take the whole screen. The "<" button (or the Back key) returns to Home.
    val fullScreenPages = setOf("Live TV", "Playlist", "EPG", "Sports")
    if (selectedPage in fullScreenPages) {
        // Remembers the page before the current one, so Exit on Catch-Up or Sports Centre returns there.
        var shownPage by remember { mutableStateOf(selectedPage) }
        LaunchedEffect(selectedPage) {
            if (selectedPage != shownPage) {
                PageOrigin.from = shownPage
                shownPage = selectedPage
            }
        }
        val goHome = {
            EpgRoute.playlistId = null
            selectedPage = "Home"
        }
        // Live TV, Catch-Up and Sports handle their own Back.
        BackHandler(enabled = selectedPage != "EPG" && selectedPage != "Sports" && selectedPage != "Live TV") { goHome() }

        // Full-screen pages hide the status and navigation bars, so content uses the whole screen.
        val barsContext = LocalContext.current
        DisposableEffect(selectedPage) {
            setSystemBarsHidden(barsContext, true)
            onDispose { setSystemBarsHidden(barsContext, false) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppTheme.background)
        ) {
            PageContent(
                selectedPage,
                onPlay = { req -> nowPlaying = req },
                onNavigate = { selectedPage = it }
            )
        }
        return
    }

    val pages = listOf(
        "Home", "Live TV", "Watch It", "Magnet", "Playlist", "EPG", "Sports", "Accounts", "Settings"
    )

    // Back on the main menu asks before the app closes.
    var showExit by remember { mutableStateOf(false) }
    BackHandler(enabled = selectedPage == "Home" && !showExit) { showExit = true }
    if (showExit) {
        ExitConfirmDialog(onCancel = { showExit = false })
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        val isWideScreen = maxWidth >= 700.dp

        // The menu takes 10% of the width (at least 64 dp so its icons fit).
        // On phone-width screens it is narrower (48 dp, icons only). The page takes the rest.
        // An expanded menu floats over the page, and it collapses again after a page is picked.
        val menuWidth = if (maxWidth < 600.dp) 48.dp else maxOf(64.dp, maxWidth * 0.10f)
        // The Magnet files screen covers the whole display: no side menu, header or margins.
        val magnetFull = (selectedPage == "Magnet" && MagnetFullscreen.active) ||
            (selectedPage == "Watch It" && BrowserFullscreen.active)

        Box(modifier = Modifier.fillMaxSize()) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = if (magnetFull) 0.dp else menuWidth)
                    .padding(horizontal = if (magnetFull) 0.dp else if (isWideScreen) 30.dp else 12.dp)
            ) {
                if (!magnetFull) Header()

                Box(modifier = Modifier.weight(1f)) {
                    PageContent(
                        selectedPage,
                        onPlay = { req -> nowPlaying = req },
                        onNavigate = { selectedPage = it }
                    )
                }
            }

            if (!magnetFull) Sidebar(
                pages = pages,
                selectedPage = selectedPage,
                onSelect = {
                    EpgRoute.playlistId = null
                    PlaylistNav.accountId = null
                    PlaylistNav.screen = "main"
                    selectedPage = it
                    // Watch It opens straight into the browser. The magnet engine stays in the Magnet panel.
                    if (it == "Watch It") WatchItBrowser.open = true
                },
                collapsedWidth = menuWidth
            )
        }
    }
}

@Composable
fun Brand() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(43.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Accent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "L",
                color = Background,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Column {
            Text(
                "LEONCE STB+",
                color = White,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "PREMIUM IPTV PLAYER",
                color = Muted,
                fontSize = 9.sp,
                letterSpacing = 1.3.sp
            )
        }
    }
}

@Composable
fun Header() {
    val headerContext = LocalContext.current
    val activeName = PortalStorage(headerContext).getPortals().firstOrNull { it.isActive }?.name

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 17.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Brand()

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (activeName != null) "●  CONNECTED · $activeName" else "●  NOT CONNECTED",
                color = if (activeName != null) AppTheme.focus else Color(0xFFFFB45E),
                maxLines = 1,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Clock()
        }
    }
}

/** Small time and date at the top right. Refreshes every 15 seconds. */
@Composable
private fun Clock() {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }
    val timeText = remember(now) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(now))
    }
    val dateText = remember(now) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(now))
    }
    Text(
        "$timeText  ·  $dateText",
        color = Color(0xFFF5F8FF),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

/** Emerald ring shown on the item the remote cursor is on. */
private val EmeraldFocus get() = AppTheme.focus

@Composable
fun Sidebar(
    pages: List<String>,
    selectedPage: String,
    onSelect: (String) -> Unit,
    collapsedWidth: Dp = 76.dp
) {
    var hasFocus by remember { mutableStateOf(false) }
    var pinnedOpen by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val expanded = hasFocus || pinnedOpen

    // Collapsed: icons only. Expanded: icons plus labels, animated.
    val width by animateDpAsState(
        targetValue = if (expanded) 225.dp else collapsedWidth,
        animationSpec = tween(durationMillis = 280),
        label = "sidebarWidth"
    )

    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(Panel)
            .padding(horizontal = ((collapsedWidth - 52.dp) / 2f).coerceAtLeast(4.dp), vertical = 20.dp)
            .onFocusChanged { hasFocus = it.hasFocus }
    ) {

        NavigationToggle(
            expanded = expanded,
            onClick = { pinnedOpen = !pinnedOpen }
        )

        Spacer(modifier = Modifier.height(18.dp))

        AnimatedVisibility(visible = expanded) {
            Column {
                Brand()
                Spacer(modifier = Modifier.height(30.dp))
                Text(
                    "MAIN MENU",
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            pages.forEach { page ->
                NavigationItem(
                    page = page,
                    selected = selectedPage == page,
                    expanded = expanded,
                    onClick = {
                        pinnedOpen = false
                        // Moving focus out of the menu lets it collapse, so the chosen page is visible.
                        focusManager.clearFocus()
                        onSelect(page)
                    }
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Text(
                "LEONCE STB+  •  VERSION 1.0",
                color = Muted,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun NavigationToggle(expanded: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)

    Box(
        modifier = Modifier
            .size(40.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .clip(shape)
            .background(if (focused) PanelLight else Color.Transparent, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) EmeraldFocus else Color.Transparent,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (expanded) "\u25C0" else "\u2630",
            color = Muted,
            fontSize = 18.sp
        )
    }
}

@Composable
fun NavigationItem(
    page: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    // The EPG page is shown in the menu as Catch-Up. The page id stays "EPG" for routing.
    fun menuLabel(p: String): String = if (p == "EPG") "Catch-Up" else p

    val symbol = when (page) {
        "Home" -> "\u2302"
        "Live TV" -> "\u25B6"
        "Watch It" -> "\u25A4"
        "Playlist" -> "\u2261"
        "EPG" -> "\u25A6"
        "Sports" -> "\u26BD"
        "Magnet" -> "\u25C8"
        "Accounts" -> "\u25CE"
        else -> "\u2699"
    }

    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)

    val relocation = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) {
        if (focused) relocation.bringIntoView()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .bringIntoViewRequester(relocation)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .clip(shape)
            .background(if (selected || focused) PanelLight else Color.Transparent, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) EmeraldFocus else Color.Transparent,
                shape = shape
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                symbol,
                color = if (selected) Accent else Muted,
                fontSize = 18.sp
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(13.dp))
                Text(
                    menuLabel(page),
                    color = if (selected) White else Muted,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun BottomNavigation(
    pages: List<String>,
    selectedPage: String,
    onSelect: (String) -> Unit
) {
    val mobilePages = pages.filter {
        it in listOf("Home", "Live TV", "Accounts", "Settings")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Panel)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        mobilePages.forEach { page ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(page) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    when (page) {
                        "Home" -> "⌂"
                        "Live TV" -> "▶"
                        "Accounts" -> "◎"
                        else -> "⚙"
                    },
                    color = if (selectedPage == page) Accent else Muted,
                    fontSize = 19.sp
                )

                Text(
                    page,
                    color = if (selectedPage == page) White else Muted,
                    fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
fun PageContent(
    page: String,
    onPlay: (PlaybackRequest) -> Unit,
    onNavigate: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (page == "EPG" || page == "Sports" || page == "Live TV" || page == "Movies" || page == "Series") Modifier else Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
    ) {
        // Accounts has no title. Live TV uses a smaller title, so the content starts higher.
        // The Magnet and EPG pages have no title or welcome line: their content starts right under the app header.
        if (page != "Accounts" && page != "Playlist" && page != "Live TV" && page != "Magnet" && page != "EPG" && page != "Sports" && page != "Watch It") {
            Text(
                page,
                color = White,
                fontSize = if (page == "Live TV" || page == "Playlist") 14.sp else 27.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(if (page == "Live TV" || page == "Playlist") 2.dp else 6.dp))

            Text(
                "Welcome to your entertainment experience.",
                color = Muted,
                fontSize = if (page == "Live TV" || page == "Playlist") 7.sp else 13.sp
            )

            Spacer(modifier = Modifier.height(if (page == "Live TV" || page == "Playlist") 8.dp else 22.dp))
        }

        when (page) {
            "Home" -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (SeriesOpen.target != null) {
                    BackHandler { SeriesOpen.target = null }
                    VodPanel(series = true, onPlay = onPlay, startWith = SeriesOpen.target)
                } else {
                    HomeContent(onNavigate)
                    HomePreviews(
                        onPlay = onPlay,
                        onNavigate = onNavigate,
                        onOpenSeries = { SeriesOpen.target = it }
                    )
                }
            }
            "Accounts" -> AccountsPage()
            "Settings" -> SettingsPage()
            "Playlist" -> PlaylistScreen(
                onPlay = onPlay,
                onOpenEpg = {
                    PageOrigin.from = "Playlist"
                    onNavigate("EPG")
                },
                onBackHome = { onNavigate("Home") }
            )
            "EPG" -> EpgPanel(
                onPlay = onPlay,
                onHome = { onNavigate("Home") },
                onExit = {
                    EpgRoute.playlistId = null
                    onNavigate(PageOrigin.from)
                }
            )
            "Sports" -> SportsCentreScreen(onPlay = onPlay, onExit = { onNavigate(PageOrigin.from) })
            "Live TV" -> LiveTvScreen(onPlay = onPlay, showSearch = true, onBack = { onNavigate("Home") })
            "Watch It" -> WatchItScreen(onPlay = onPlay, onNavigate = onNavigate)
            "Movies" -> VodPanel(series = false, onPlay = onPlay)
            "Series" -> VodPanel(series = true, onPlay = onPlay)
            "Magnet" -> MagnetScreen(onPlay = onPlay)
        }
    }
}

@Composable
fun HomeContent(onNavigate: (String) -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            PortalNoticeBar()
            SavedAccountsRow(onNavigate = onNavigate)
        }
        AccountOverlays()
    }
}

@Composable
fun CategoryCard(
    title: String,
    symbol: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Panel)
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            symbol,
            color = Accent,
            fontSize = 25.sp
        )

        Spacer(modifier = Modifier.height(15.dp))

        Text(
            title,
            color = White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun EmptyPage(title: String, description: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .padding(24.dp)
    ) {
        Column {
            Text(
                title,
                color = White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                description,
                color = Muted,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun AccountsPage() {
    PortalScreen()
}

/** Lets the "+" card open Accounts straight on the Add Portal form. */
private object AccountsRoute {
    var openAddNext = false
}

/** One slot in the accounts row: a saved portal, or the add card at the far left. */
private sealed class AccountSlot {
    data class Portal(val account: PortalAccount) : AccountSlot()
    object Add : AccountSlot()
}

/** Saved portal accounts, lined up to the right. The + card sits at the far left. */
@Composable
fun SavedAccountsRow(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }
    var portals by remember(AccountMenu.version) { mutableStateOf(storage.getPortals()) }

    // Each saved account is checked once in a while; the score shows on its card.
    val healthContext = LocalContext.current
    val monitorScope = rememberCoroutineScope()
    LaunchedEffect(portals.map { it.id }.joinToString()) {
        PortalHealth.load(healthContext)
        PortalHealthMonitor.load(healthContext)
        PortalHealthMonitor.start(healthContext, monitorScope)
        portals.forEach { account ->
            if (PortalHealth.isStale(healthContext, account.id)) {
                PortalHealth.save(healthContext, account.id, PortalHealth.measure(account))
            }
        }
    }

    // Accounts saved before their end date was known get it now, in the background.
    LaunchedEffect(portals.map { it.id + it.expiresAt }.joinToString()) {
        portals.filter { it.expiresAt == 0L && (it.type != AccountType.M3U || it.playlistUrl.contains("username=", ignoreCase = true)) }.forEach { account ->
            val exp = AccountConnect.expiry(account)
            if (exp != 0L) {
                storage.savePortal(account.copy(expiresAt = exp))
                portals = storage.getPortals()
            }
        }
    }

    // Newest portal sits next to the add card; new portals appear to the right of it.
    val slots: List<AccountSlot> = portals.reversed().map { AccountSlot.Portal(it) } + AccountSlot.Add

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {

        Text(
            "SAVED PORTAL ACCOUNTS",
            color = Accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        val cardsState = rememberLazyListState()
        LaunchedEffect(slots.size) {
            val index = slots.indexOfFirst { it is AccountSlot.Portal && it.account.id == AccountMenu.restoreId }
            if (index >= 0) cardsState.scrollToItem(index)
        }

        LazyRow(
            state = cardsState,
            modifier = Modifier.fillMaxWidth(),
            reverseLayout = true,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                slots,
                key = { slot ->
                    when (slot) {
                        is AccountSlot.Portal -> slot.account.id
                        is AccountSlot.Add -> "add-account"
                    }
                }
            ) { slot ->
                when (slot) {
                    is AccountSlot.Add -> AddAccountCard(
                        onClick = {
                            AccountsRoute.openAddNext = true
                            onNavigate("Accounts")
                        }
                    )

                    is AccountSlot.Portal -> SavedAccountCard(
                        portal = slot.account,
                        onLongPress = {
                            AccountMenu.lastOpened = slot.account.id
                            AccountMenu.menuFor = slot.account
                        },
                        onClick = {
                            AccountMenu.restoreId = slot.account.id
                            portals.forEach { p ->
                                storage.savePortal(p.copy(isActive = p.id == slot.account.id))
                            }
                            portals = storage.getPortals()
                            when (slot.account.type) {
                                AccountType.M3U -> onNavigate("Live TV")
                                else -> {
                                    PlaylistNav.accountId = slot.account.id
                                    PlaylistNav.screen = "profile"
                                    onNavigate("Playlist")
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddAccountCard(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val compact = LocalConfiguration.current.screenWidthDp < 600

    Column(
        modifier = Modifier
            .width(if (compact) 120.dp else 150.dp)
            .height(if (compact) 120.dp else 150.dp)
            .onFocusChanged { focused = it.hasFocus }
            .clip(shape)
            .background(PanelLight)
            .border(
                width = if (focused) 3.dp else 2.dp,
                color = if (focused) EmeraldFocus else Accent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "+",
            color = Accent,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Add portal",
            color = White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SavedAccountCard(portal: PortalAccount, onClick: () -> Unit, onLongPress: () -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val requester = AccountMenu.requesterFor(portal.id)

    // Coming back from a portal: give this card focus once it is on screen.
    LaunchedEffect(portal.id) {
        if (AccountMenu.restoreId != portal.id) return@LaunchedEffect
        repeat(40) {
            if (runCatching { requester.requestFocus() }.isSuccess) {
                AccountMenu.restoreId = null
                return@LaunchedEffect
            }
            delay(50)
        }
    }
    val shape = RoundedCornerShape(16.dp)
    val host = portal.portalUrl.substringAfter("://").substringBefore("/")
    val compact = LocalConfiguration.current.screenWidthDp < 600

    Column(
        modifier = Modifier
            .width(if (compact) 178.dp else 210.dp)
            .heightIn(min = if (compact) 100.dp else 120.dp)
            .focusRequester(requester)
            .onFocusChanged { focused = it.hasFocus }
            .clip(shape)
            .background(PanelLight)
            .border(
                width = if (focused) 3.dp else 2.dp,
                color = when {
                    focused -> EmeraldFocus
                    portal.isActive -> Accent
                    else -> Color(0xFF293B55)
                },
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(if (compact) 11.dp else 14.dp)
    ) {
        Text(
            portal.name,
            color = White,
            fontSize = if (compact) 13.sp else 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            host,
            color = Muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            if (portal.isActive) "ACTIVE" else "TAP TO USE",
            color = if (portal.isActive) Accent else Muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        PortalHealthLabel(portal.id)
        PortalStatusLabel(portal.id)
        Text(
            subscriptionCaption(portal),
            color = Muted,
            fontSize = 9.sp,
            maxLines = 2
        )
    }
}

/** "Sub active until: <date>". M3U playlists have no end date. */
private fun subscriptionCaption(portal: PortalAccount): String {
    if (portal.expiresAt == -1L) return "Expires: never (unlimited)"
    if (portal.expiresAt <= 0L) {
        return if (portal.type == AccountType.M3U) "Expires: not provided by the playlist link"
        else "Expires: not provided by the portal"
    }
    // Stalker portals show the full expiry date with the month name and year. Other accounts use the short date.
    val pattern = if (portal.type == AccountType.STALKER) "d MMMM yyyy" else "MMM d, yyyy"
    val date = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(portal.expiresAt * 1000))
    return "Expires: $date"
}

/** Asked when Back is pressed on the main menu. Exit closes the app; Cancel, or Back again, stays. */
@Composable
private fun ExitConfirmDialog(onCancel: () -> Unit) {
    val context = LocalContext.current
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { cancelFocus.requestFocus() } }

    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(AppTheme.panel, RoundedCornerShape(20.dp))
                .border(2.dp, AppTheme.accent, RoundedCornerShape(20.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "EXIT LEONCESTB+",
                color = AppTheme.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text("Close the app?", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Anything playing will stop.", color = Muted, fontSize = 12.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(onClick = { (context as? android.app.Activity)?.finishAffinity() }) {
                    Text("Exit", fontSize = 13.sp)
                }
                TvOutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.focusRequester(cancelFocus)
                ) {
                    Text("Cancel", fontSize = 13.sp)
                }
            }
        }
    }
}

/** The page Catch-Up was opened from, so its Exit returns there (the Playlist page keeps its place). */
object PageOrigin {
    var from: String = "Home"
}
