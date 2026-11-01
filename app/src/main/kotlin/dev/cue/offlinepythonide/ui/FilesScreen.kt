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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.unit.sp
import dev.cue.offlinepythonide.domain.IdeFile
import java.text.DateFormat
import java.util.Date

@Composable
fun FilesScreen(
    state: IdeUiState,
    onCreateProject: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onCreateFile: (String, Boolean) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onImport: () -> Unit,
) {
    var createDialog by rememberSaveable { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<IdeFile?>(null) }
    var deleteTarget by remember { mutableStateOf<IdeFile?>(null) }
    var projectMenu by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Projects", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Local files stay on this device", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(Icons.Outlined.Workspaces, contentDescription = null, tint = colors.primary, modifier = Modifier.size(30.dp))
        }
        Card(colors = CardDefaults.cardColors(containerColor = colors.primaryContainer.copy(alpha = 0.56f)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 13.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CURRENT PROJECT", style = MaterialTheme.typography.labelSmall, color = colors.onPrimaryContainer.copy(alpha = 0.76f), fontWeight = FontWeight.SemiBold)
                    Text(state.projectName.ifBlank { "Loading…" }, style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
                    Text("${state.files.count { !it.isDirectory }} files", style = MaterialTheme.typography.labelSmall, color = colors.onPrimaryContainer.copy(alpha = 0.75f))
                }
                TextButton(onClick = { projectMenu = true }) { Text("Switch") }
                androidx.compose.material3.DropdownMenu(expanded = projectMenu, onDismissRequest = { projectMenu = false }) {
                    state.projects.forEach { project ->
                        DropdownMenuItem(text = { Text(project.name) }, onClick = { projectMenu = false; onOpenProject(project.name) })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FilledTonalButton(onClick = { createDialog = "project" }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("New project")
            }
            OutlinedButton(onClick = { createDialog = "file" }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Description, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("New file")
            }
            IconButton(onClick = onImport) { Icon(Icons.Outlined.UploadFile, contentDescription = "Import a file") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("PROJECT EXPLORER", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { createDialog = "folder" }, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Create folder", modifier = Modifier.size(18.dp)) }
        }
        if (state.files.isEmpty()) {
            Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No files yet", style = MaterialTheme.typography.titleMedium)
                    Text("Add a Python file or import one from storage.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(state.files, key = { it.path }) { file ->
                    ProjectFileRow(
                        file = file,
                        onOpen = { if (!file.isDirectory) onOpenFile(file.path) },
                        onRename = { renameTarget = file },
                        onDelete = { deleteTarget = file },
                    )
                }
            }
        }
    }

    if (createDialog != null) {
        CreateItemDialog(type = createDialog!!, onDismiss = { createDialog = null }, onCreate = { name ->
            when (createDialog) {
                "project" -> onCreateProject(name)
                "folder" -> onCreateFile(name, true)
                else -> onCreateFile(name, false)
            }
            createDialog = null
        })
    }
    renameTarget?.let { file ->
        RenameDialog(file.name, onDismiss = { renameTarget = null }, onRename = { newName -> onRename(file.path, newName); renameTarget = null })
    }
    deleteTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${if (file.isDirectory) "folder" else "file"}?") },
            text = { Text("${file.path} will be removed from this project.") },
            confirmButton = { TextButton(onClick = { onDelete(file.path); deleteTarget = null }) { Text("Delete", color = colors.error) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ProjectFileRow(file: IdeFile, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onOpen,
        enabled = !file.isDirectory,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp + (file.path.count { it == '/' } * 13).dp, end = 6.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (file.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description, null, tint = if (file.isDirectory) colors.tertiary else colors.primary, modifier = Modifier.size(21.dp))
            Column(Modifier.weight(1f).padding(start = 9.dp)) {
                Text(file.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (file.isDirectory) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                Text(if (file.isDirectory) "Folder" else "${formatBytes(file.sizeBytes)} · ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(file.modifiedAt))}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = { menu = true }, modifier = Modifier.size(35.dp)) { Icon(Icons.Outlined.MoreVert, contentDescription = "More actions", modifier = Modifier.size(18.dp)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun CreateItemDialog(type: String, onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable(type) { mutableStateOf("") }
    val title = when (type) { "project" -> "New project"; "folder" -> "New folder"; else -> "New file" }
    val hint = when (type) { "project" -> "Letters, numbers, _ and -"; "folder" -> "Folder name"; else -> "For example: helper.py" }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(hint) }, singleLine = true) },
        confirmButton = { Button(onClick = { onCreate(name.trim()) }, enabled = name.isNotBlank()) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by rememberSaveable(current) { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = { OutlinedTextField(name, { name = it }, label = { Text("New name") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onRename(name.trim()) }, enabled = name.isNotBlank() && name != current) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}
