package dev.cue.offlinepythonide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cue.offlinepythonide.ui.IdeUiState

@Composable
fun SettingsScreen(
    state: IdeUiState,
    onDarkTheme: (Boolean) -> Unit,
    onDynamicColors: (Boolean) -> Unit,
    onFontSize: (Int) -> Unit,
    onTimeout: (Int) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
        SettingCard(icon = { androidx.compose.material3.Icon(Icons.Outlined.DarkMode, null) }, title = "Dark theme", subtitle = "Use a low-glare editor palette") {
            Switch(checked = state.darkTheme, onCheckedChange = onDarkTheme)
        }
        SettingCard(icon = { androidx.compose.material3.Icon(Icons.Outlined.Palette, null) }, title = "Dynamic colors", subtitle = "Use colors from your Android wallpaper") {
            Switch(checked = state.dynamicColors, onCheckedChange = onDynamicColors)
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(17.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Outlined.FontDownload, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("Editor font size", fontWeight = FontWeight.SemiBold)
                        Text("${state.fontSize} sp · monospace", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Slider(value = state.fontSize.toFloat(), onValueChange = { onFontSize(it.toInt()) }, valueRange = 11f..28f, steps = 16)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(17.dp)) {
            Column(Modifier.fillMaxWidth().padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Outlined.Timer, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("Execution timeout", fontWeight = FontWeight.SemiBold)
                        Text("${state.timeoutSeconds} seconds · cooperative line checks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Slider(value = state.timeoutSeconds.toFloat(), onValueChange = { onTimeout(it.toInt()) }, valueRange = 1f..120f, steps = 118)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Offline Python IDE · Python 3.11 · Android API 26+\nProjects and imported packages are stored in app-private space.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
    }
}

@Composable
private fun SettingCard(icon: @Composable () -> Unit, title: String, subtitle: String, trailing: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(17.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing()
        }
    }
}
