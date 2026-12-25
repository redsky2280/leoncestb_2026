package com.example.leoncestb

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Watch It keeps the existing magnet player and adds the embedded Browser entry point. */
@Composable
fun WatchItScreen(
    onPlay: (PlaybackRequest) -> Unit,
    onNavigate: (String) -> Unit
) {

    if (WatchItBrowser.open) {
        BackHandler { WatchItBrowser.open = false }
        WatchItBrowserScreen(
            onPlay = onPlay,
            onExit = { WatchItBrowser.open = false },
            onHome = { WatchItBrowser.open = false; onNavigate("Home") },
            onCatchUp = { WatchItBrowser.open = false; onNavigate("EPG") }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(AppTheme.background),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = { onNavigate("Home") }) { Text("‹ Back") }
            Button(onClick = { WatchItBrowser.open = true }) {
                Text("⚡ Browser", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { onNavigate("Watch It") }) {
                Text("Watch It", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(2.dp))
        MagnetScreen(onPlay = onPlay)
    }
}
