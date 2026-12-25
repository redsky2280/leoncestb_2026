package com.example.leoncestb

import androidx.compose.material3.Text
import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

/** Items that hold saved progress: resume positions, kept downloads and an unfinished download. */
private val progressNames = setOf("magnet_keep", "magnet")

/** Playlist files are managed only from the Accounts page, so the storage window leaves them out. */
private fun isPlaylistData(file: File): Boolean =
    file.name == "playlists" || file.name.startsWith("live_")

/** One file or folder the app keeps, with its size and where it lives. */
data class StorageItem(val file: File, val place: String, val bytes: Long) {
    val isProgress: Boolean get() = file.name in progressNames
}

/** Every top-level item in the app's cache and data folders (playlists excluded), largest first. */
fun scanStorage(context: Context): List<StorageItem> =
    listOf(context.cacheDir to "Cache", context.filesDir to "Data")
        .flatMap { (folder, place) ->
            (folder.listFiles() ?: emptyArray())
                .filterNot { place == "Data" && isPlaylistData(it) }
                .map { entry ->
                    StorageItem(entry, place, entry.walkTopDown().filter { it.isFile }.sumOf { it.length() })
                }
        }
        .sortedByDescending { it.bytes }

/** Removes everything in the app's cache folder. Saved progress and playlists are in the data folder, so they stay. */
fun clearAppCache(context: Context) {
    context.cacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
}

private fun sizeText(bytes: Long): String =
    if (bytes >= 1048576L) "%.1f MB".format(bytes / 1048576.0) else "%.0f KB".format(bytes / 1024.0)

/** A deletion waiting for the user's final confirmation. */
private sealed class Pending {
    data class Delete(val items: List<StorageItem>) : Pending()
    data class Cache(val items: List<StorageItem>) : Pending()
    object Data : Pending()
}

@Composable
fun StorageDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(scanStorage(context)) }
    var selected by remember { mutableStateOf(setOf<File>()) }
    var pending by remember { mutableStateOf<Pending?>(null) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .width(700.dp)
                .heightIn(max = 580.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B1220))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("STORAGE", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)

            when (val current = pending) {
                null -> {
                    Text(
                        "Select the files to delete. Playlists are removed from the Accounts page only.",
                        color = Color(0xFFC7D2E0),
                        fontSize = 11.sp
                    )
                    Text(
                        "Total: ${sizeText(items.sumOf { it.bytes })} in ${items.size} items",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(items, key = { it.file.absolutePath }) { item ->
                            val chosen = item.file in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF111A2B))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.file.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(
                                        "${item.place}  ·  ${sizeText(item.bytes)}" + if (item.isProgress) "  ·  saved progress" else "",
                                        color = Color(0xFF8C9BB2),
                                        fontSize = 10.sp
                                    )
                                }
                                TvOutlinedButton(onClick = {
                                    selected = if (chosen) selected - item.file else selected + item.file
                                }) {
                                    Text(color = androidx.compose.ui.graphics.Color.White, text = if (chosen) "Selected" else "Select", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvButton(
                            onClick = {
                                val picked = items.filter { it.file in selected }
                                if (picked.any { it.isProgress }) {
                                    pending = Pending.Delete(picked)
                                } else {
                                    picked.forEach { runCatching { it.file.deleteRecursively() } }
                                    selected = emptySet()
                                    items = scanStorage(context)
                                }
                            },
                            enabled = selected.isNotEmpty()
                        ) {
                            Text("Delete selected", fontSize = 12.sp)
                        }
                        TvOutlinedButton(onClick = {
                            pending = Pending.Cache(items.filter { it.place == "Cache" })
                        }) {
                            Text(color = androidx.compose.ui.graphics.Color.White, text = "Clear app cache...", fontSize = 12.sp)
                        }
                        TvOutlinedButton(onClick = onClose) {
                            Text(color = androidx.compose.ui.graphics.Color.White, text = "Close", fontSize = 12.sp)
                        }
                    }
                    TvOutlinedButton(onClick = { pending = Pending.Data }) {
                        Text(color = androidx.compose.ui.graphics.Color.White, text = "Clear app data...", fontSize = 12.sp)
                    }
                }

                is Pending.Delete -> {
                    Text("Delete saved progress?", color = Color(0xFFFBBF24), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "These saved progress items will be deleted. Resume positions and kept downloads in them will be lost:",
                        color = Color(0xFFC7D2E0),
                        fontSize = 11.sp
                    )
                    current.items.forEach { item ->
                        Text("${item.file.name}  ·  ${item.place}  ·  ${sizeText(item.bytes)}", color = Color.White, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvButton(onClick = {
                            current.items.forEach { runCatching { it.file.deleteRecursively() } }
                            selected = emptySet()
                            items = scanStorage(context)
                            pending = null
                        }) {
                            Text("Confirm delete", fontSize = 12.sp)
                        }
                        TvOutlinedButton(onClick = { pending = null }) {
                            Text(color = androidx.compose.ui.graphics.Color.White, text = "Cancel", fontSize = 12.sp)
                        }
                    }
                }

                is Pending.Cache -> {
                    Text("Clear app cache?", color = Color(0xFFFBBF24), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Everything in the cache will be deleted: ${current.items.size} items, ${sizeText(current.items.sumOf { it.bytes })}. " +
                            "This includes an unfinished download in progress. Playlists, favourites, resume positions and kept downloads stay.",
                        color = Color(0xFFC7D2E0),
                        fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvButton(onClick = {
                            clearAppCache(context)
                            selected = emptySet()
                            items = scanStorage(context)
                            pending = null
                        }) {
                            Text("Confirm cache clear", fontSize = 12.sp)
                        }
                        TvOutlinedButton(onClick = { pending = null }) {
                            Text(color = androidx.compose.ui.graphics.Color.White, text = "Cancel", fontSize = 12.sp)
                        }
                    }
                }

                Pending.Data -> {
                    Text("Clear all app data?", color = Color(0xFFFBBF24), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("This removes everything the app has saved, and the app will close:", color = Color(0xFFC7D2E0), fontSize = 11.sp)
                    listOf(
                        "Saved progress: resume positions, Continue watching, kept downloads",
                        "Favourite channels, movies and series",
                        "Playlists and accounts",
                        "Settings, posters and channel lists"
                    ).forEach { line ->
                        Text("•  $line", color = Color.White, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        TvButton(onClick = {
                            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).clearApplicationUserData()
                        }) {
                            Text(color = androidx.compose.ui.graphics.Color.White, text = "Confirm clear data", fontSize = 12.sp)
                        }
                        TvOutlinedButton(onClick = { pending = null }) {
                            Text(color = androidx.compose.ui.graphics.Color.White, text = "Cancel", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
