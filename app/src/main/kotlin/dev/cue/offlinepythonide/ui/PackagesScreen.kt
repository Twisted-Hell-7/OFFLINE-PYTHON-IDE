package dev.cue.offlinepythonide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cue.offlinepythonide.domain.InstalledPackage

@Composable
fun PackagesScreen(
    packages: List<InstalledPackage>,
    busy: String?,
    onInstall: () -> Unit,
    onInstallFromPyPI: (String) -> Unit,
    onUninstall: (InstalledPackage) -> Unit,
) {
    var uninstallTarget by remember { mutableStateOf<InstalledPackage?>(null) }
    var requirement by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Python packages", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Download once, then use offline", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = colors.primary, modifier = Modifier.size(29.dp))
        }
        Card(colors = CardDefaults.cardColors(containerColor = colors.tertiaryContainer.copy(alpha = 0.48f)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Install from PyPI", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = requirement,
                    onValueChange = { requirement = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("e.g. requests or requests==2.32.4") },
                    label = { Text("Package") },
                    singleLine = true,
                    enabled = busy == null,
                )
                Button(onClick = { onInstallFromPyPI(requirement.trim()) }, enabled = requirement.isNotBlank() && busy == null) {
                    Text("Install online")
                }
                Text("Connects only when you tap install. Dependencies are included; pure-Python wheels only. Installed files stay on-device for offline runs.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.45f))
                Text("Or install an archive without internet", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("Choose a pure-Python .whl tagged py*-none-any or a .zip source archive. Native wheels and source builds are not supported.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                OutlinedButton(onClick = onInstall, enabled = busy == null) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Install from device")
                }
                if (busy != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text(busy, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 19.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("INSTALLED", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f)); Text("${packages.size}", style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
        if (packages.isEmpty()) {
            Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("No added packages yet", style = MaterialTheme.typography.titleMedium)
                    Text("Pure-Python packages can be imported from local archives.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(packages, key = { it.location }) { pkg ->
                    Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow), shape = RoundedCornerShape(15.dp)) {
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 7.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = colors.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(38.dp)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text(pkg.name.take(1).uppercase(), color = colors.onSecondaryContainer, fontWeight = FontWeight.Bold) }
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(pkg.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("v${pkg.version} · ${if (pkg.location.endsWith(".dist-info")) "PyPI" else "Local archive"}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                            IconButton(onClick = { uninstallTarget = pkg }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Uninstall ${pkg.name}", tint = colors.error) }
                        }
                    }
                }
            }
        }
    }
    uninstallTarget?.let { pkg ->
        AlertDialog(
            onDismissRequest = { uninstallTarget = null },
            title = { Text("Remove ${pkg.name}?") },
            text = { Text("This deletes the installed package files from the app's private storage.") },
            confirmButton = { TextButton(onClick = { onUninstall(pkg); uninstallTarget = null }) { Text("Remove", color = colors.error) } },
            dismissButton = { TextButton(onClick = { uninstallTarget = null }) { Text("Cancel") } },
        )
    }
}
