package com.example.leoncestb

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.activity.compose.BackHandler
import android.os.Build
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val START_PAGES = listOf("Home", "Live TV", "Movies", "Series")

/** App preferences, saved on the device. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)

    var startPage: String
        get() = prefs.getString("start_page", "Home") ?: "Home"
        set(value) { prefs.edit().putString("start_page", value).apply() }

    var autoHideControls: Boolean
        get() = prefs.getBoolean("auto_hide_controls", true)
        set(value) { prefs.edit().putBoolean("auto_hide_controls", value).apply() }

    var autoPlayNext: Boolean
        get() = prefs.getBoolean("auto_play_next", true)
        set(value) { prefs.edit().putBoolean("auto_play_next", value).apply() }

    var bufferLevel: String
        get() = prefs.getString("buffer_level", "medium") ?: "medium"
        set(value) { prefs.edit().putString("buffer_level", value).apply() }

    var hardwareDecoding: Boolean
        get() = prefs.getBoolean("hw_decoding", true)
        set(value) { prefs.edit().putBoolean("hw_decoding", value).apply() }

    var liveTvStyle: String
        get() = prefs.getString("live_tv_pro_style", LiveTvProStyle.AURUM) ?: LiveTvProStyle.AURUM
        set(value) { prefs.edit().putString("live_tv_pro_style", value).apply() }
}

@Composable
private fun SettingsContent(onAbout: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }

    var startPage by remember { mutableStateOf(settings.startPage) }
    var autoHide by remember { mutableStateOf(settings.autoHideControls) }
    var autoNext by remember { mutableStateOf(settings.autoPlayNext) }
    var bufferLevel by remember { mutableStateOf(settings.bufferLevel) }
    var hardware by remember { mutableStateOf(settings.hardwareDecoding) }
    var appTheme by remember { mutableStateOf(AppTheme.name) }
    var liveTvStyle by remember { mutableStateOf(LiveTvProStyle.current) }
    var vodStyle by remember { mutableStateOf(VodProStyle.current) }
    var showStorage by remember { mutableStateOf(false) }
    var licenseVersion by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubscriptionCard(licenseVersion)

        PaymentSection(onPaid = { licenseVersion++ })

        LiveTvProSettingCard(
            selectedStyle = liveTvStyle,
            onSelect = { chosen ->
                liveTvStyle = chosen
                LiveTvProStyle.set(context, chosen)
            }
        )

        VodProSettingCard(
            selectedStyle = vodStyle,
            onSelect = { chosen ->
                vodStyle = chosen
                VodProStyle.set(context, chosen)
            }
        )

        SettingCard(
            title = "Start page",
            description = "The page that opens when you launch the app."
        ) {
            TvOutlinedButton(onClick = {
                val index = START_PAGES.indexOf(startPage).coerceAtLeast(0)
                val next = START_PAGES[(index + 1) % START_PAGES.size]
                startPage = next
                settings.startPage = next
            }) {
                Text(startPage)
            }
        }

        SettingCard(
            title = "Hide player controls automatically",
            description = "Controls fade after 4 seconds while playing. Tap the video to show them."
        ) {
            Switch(
                checked = autoHide,
                onCheckedChange = {
                    autoHide = it
                    settings.autoHideControls = it
                }
            )
        }

        SettingCard(
            title = "Play next item automatically",
            description = "When an episode or channel ends, start the next one in the playlist."
        ) {
            Switch(
                checked = autoNext,
                onCheckedChange = {
                    autoNext = it
                    settings.autoPlayNext = it
                }
            )
        }

        SettingCard(
            title = "Buffer size",
            description = bufferCaption(bufferLevel)
        ) {
            TvOutlinedButton(onClick = {
                val next = when (bufferLevel) {
                    "low" -> "medium"
                    "medium" -> "high"
                    else -> "low"
                }
                bufferLevel = next
                settings.bufferLevel = next
                SharedPlayer.reset()
                SharedPlayer.get(context)
            }) {
                Text(bufferLabel(bufferLevel))
            }
        }

        SettingCard(
            title = "Enable hardware decoding",
            description = "Try Hardware Decoder or Hardware Acceleration in your IPTV player's settings."
        ) {
            Switch(
                checked = hardware,
                onCheckedChange = {
                    hardware = it
                    settings.hardwareDecoding = it
                    SharedPlayer.reset()
                    SharedPlayer.get(context)
                }
            )
        }

        SettingCard(
            title = "Appearance",
            description = AppTheme.caption(appTheme)
        ) {
            TvOutlinedButton(onClick = {
                val next = AppTheme.next(appTheme)
                appTheme = next
                AppTheme.set(context, next)
            }) {
                Text(AppTheme.label(appTheme))
            }
        }

        SettingCard(
            title = "Storage",
            description = "Search the app's files, see their sizes, and choose what to delete."
        ) {
            TvOutlinedButton(onClick = { showStorage = true }) {
                Text(color = androidx.compose.ui.graphics.Color.White, text = "Search storage", fontSize = 12.sp)
            }
        }
        if (showStorage) {
            StorageDialog(onClose = { showStorage = false })
        }

        SettingCard(
            title = "About",
            description = "Version, device, and app information"
        ) {
            TvButton(onClick = onAbout) {
                Text(color = androidx.compose.ui.graphics.Color.White, text = "About", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LiveTvProSettingCard(
    selectedStyle: String,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppTheme.panel, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Live TV Pro Interface",
                    color = Color(0xFFF5F8FF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    LiveTvProStyle.caption(selectedStyle),
                    color = Color(0xFF8C9BB2),
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(LiveTvProStyle.paletteFor(selectedStyle).accent.copy(alpha = 0.16f))
                    .border(
                        1.dp,
                        LiveTvProStyle.paletteFor(selectedStyle).accent,
                        RoundedCornerShape(50.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    "ACTIVE: ${LiveTvProStyle.label(selectedStyle).uppercase()}",
                    color = LiveTvProStyle.paletteFor(selectedStyle).accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProOptionTile(
                title = "Aurum Cine-Glass",
                subtitle = "Obsidian & Champagne Gold · Cinema Split-Stage + Instant 0ms Fullscreen OSD",
                palette = LiveTvProStyle.aurumPalette,
                selected = selectedStyle == LiveTvProStyle.AURUM,
                onClick = { onSelect(LiveTvProStyle.AURUM) },
                modifier = Modifier.weight(1f)
            )
            ProOptionTile(
                title = "Velvet Nocturne",
                subtitle = "Deep Aubergine & Rose-Bronze · Full-Bleed Ambient Overlay & Dual-Drawer OSD",
                palette = LiveTvProStyle.nocturnePalette,
                selected = selectedStyle == LiveTvProStyle.NOCTURNE,
                onClick = { onSelect(LiveTvProStyle.NOCTURNE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VodProSettingCard(
    selectedStyle: String,
    onSelect: (String) -> Unit
) {
    val activePalette = VodProStyle.paletteFor(selectedStyle)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppTheme.panel, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Movies & Series Pro Interface",
                    color = Color(0xFFF5F8FF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    VodProStyle.caption(selectedStyle),
                    color = Color(0xFF8C9BB2),
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(activePalette.accent.copy(alpha = 0.16f))
                    .border(1.dp, activePalette.accent, RoundedCornerShape(50.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    "ACTIVE: ${VodProStyle.shortLabel(selectedStyle).uppercase()}",
                    color = activePalette.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VodProStyle.allStyles.forEach { style ->
                val p = VodProStyle.paletteFor(style)
                ProOptionTile(
                    title = VodProStyle.shortLabel(style),
                    subtitle = VodProStyle.caption(style),
                    palette = LiveTvPalette(
                        background = p.background,
                        glass = p.surface,
                        frostedGlass = p.surfaceElevated,
                        selectedSurface = p.selectedSurface,
                        borderHairline = p.borderHairline,
                        accent = p.accent,
                        focusRing = p.focusRing,
                        textPrimary = p.textPrimary,
                        textMuted = p.textMuted,
                        liveBadge = p.accent,
                        trackBg = p.progressTrack,
                        replayBg = p.badgeBg,
                        replayText = p.badgeText,
                        onAccentText = p.onAccentText
                    ),
                    selected = selectedStyle == style,
                    onClick = { onSelect(style) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProOptionTile(
    title: String,
    subtitle: String,
    palette: LiveTvPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) palette.selectedSurface else palette.background, shape)
            .border(
                width = if (focused) 3.dp else if (selected) 1.5.dp else 1.dp,
                color = when {
                    focused -> palette.focusRing
                    selected -> palette.accent
                    else -> Color(0x28FFFFFF)
                },
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Luxury dual swatch preview (Background + Accent ring)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.glass, CircleShape)
                .border(2.dp, palette.accent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(palette.focusRing, CircleShape)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    title,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Text(
                        "SELECTED",
                        color = palette.accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Access end date and device ID. The device ID is what the admin needs to renew. */
@Composable
private fun SubscriptionCard(refreshKey: Int) {
    val context = LocalContext.current
    val access = remember(refreshKey) { LicenseManager.accessText(context) }
    val deviceId = remember { LicenseManager.deviceId(context) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.panel, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text(
            "Subscription",
            color = Color(0xFFF5F8FF),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(access, color = Color(0xFFF5F8FF), fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            "Your device ID (send this to the admin when you renew):",
            color = Color(0xFF8C9BB2),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(2.dp))
        SelectionContainer {
            Text(deviceId, color = AppTheme.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingCard(
    title: String,
    description: String,
    control: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.panel, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Color(0xFFF5F8FF),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                color = Color(0xFF8C9BB2),
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(12.dp))
        control()
    }
}

@Composable
fun SettingsPage() {
    var aboutOpen by remember { mutableStateOf(false) }
    var premiumOpen by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {

        Column(modifier = Modifier.fillMaxSize()) {
            // Header row: Premium/Free badge at the top right.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                PremiumBadge(onClick = { premiumOpen = true })
            }
            Box(modifier = Modifier.weight(1f)) {
                SettingsContent(onAbout = { aboutOpen = true })
            }
        }

        if (aboutOpen) {
            BackHandler { aboutOpen = false }
            AboutPanel(onBack = { aboutOpen = false })
        }

        if (premiumOpen) {
            BackHandler { premiumOpen = false }
            PremiumPanel(onBack = { premiumOpen = false })
        }
    }
}

/** App information: version, device, saved accounts, and notes on data and content. */
@Composable
private fun AboutPanel(onBack: () -> Unit) {
    val context = LocalContext.current
    val portals = remember { PortalStorage(context).getPortals() }
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }
    val isTv = remember {
        context.packageManager.hasSystemFeature("android.software.leanback")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        TvOutlinedButton(onClick = onBack) {
            Text(color = androidx.compose.ui.graphics.Color.White, text = "<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text("LEONCE STB+", color = Color(0xFFF5F8FF), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Premium IPTV player", color = Color(0xFF8C9BB2), fontSize = 11.sp)

        Spacer(modifier = Modifier.height(12.dp))

        AboutRow("Version", versionName)
        AboutRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        AboutRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
        AboutRow("Device type", if (isTv) "Android TV" else "Phone or tablet")
        AboutRow("Package", context.packageName)
        AboutRow(
            "Saved accounts",
            "${portals.size}  ·  Active: ${portals.firstOrNull { it.isActive }?.name ?: "none"}"
        )

        Spacer(modifier = Modifier.height(12.dp))

        AboutHeading("What this app does")
        Text(
            "Plays live TV, movies, and series from Stalker or Ministra portals, Xtream Codes accounts, " +
                "and M3U playlists that you add yourself.",
            color = Color(0xFF8C9BB2),
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        AboutHeading("Your data")
        Text(
            "Accounts, favourites, and watch history are stored only on this device. " +
                "Xtream passwords are encrypted with the device's keystore.",
            color = Color(0xFF8C9BB2),
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        AboutHeading("Content")
        Text(
            "LEONCE STB+ does not provide channels, movies, or series. Use only content you are licensed to access.",
            color = Color(0xFF8C9BB2),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun AboutHeading(text: String) {
    Text(text, color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            label,
            color = Color(0xFF8C9BB2),
            fontSize = 10.sp,
            modifier = Modifier.width(120.dp)
        )
        Text(value, color = Color(0xFFF5F8FF), fontSize = 11.sp)
    }
}

private fun bufferLabel(level: String): String = when (level) {
    "low" -> "Low"
    "high" -> "High"
    else -> "Medium"
}

/** What each buffer level does, so the user can choose. */
private fun bufferCaption(level: String): String = when (level) {
    "low" -> "Low: starts fastest and uses the least memory. Can stutter on a weak connection."
    "high" -> "High: starts slowest and uses the most memory, but stays smooth on an unstable connection."
    else -> "Medium: a balanced start and steady playback for most connections."
}
