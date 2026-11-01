package dev.cue.offlinepythonide.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cue.offlinepythonide.domain.EditorEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun EditorScreen(
    state: IdeUiState,
    onCodeChanged: (String) -> Unit,
    onSave: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onToggleConsole: () -> Unit,
    onConsoleVisible: (Boolean) -> Unit,
    onOpenFile: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onResetInterpreter: () -> Unit,
    onRunInputChanged: (String) -> Unit,
    onGoToFiles: () -> Unit,
) {
    var searchDialog by rememberSaveable { mutableStateOf(false) }
    var gotoDialog by rememberSaveable { mutableStateOf(false) }
    var editorValue by remember(state.currentFile) { mutableStateOf(TextFieldValue(state.code, TextRange(state.code.length))) }
    var wrap by rememberSaveable { mutableStateOf(true) }
    val focusRequester = remember { FocusRequester() }
    val horizontalScroll = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val lineStarts = remember(editorValue.text) { EditorEngine.lineStartOffsets(editorValue.text) }
    LaunchedEffect(state.currentFile, state.code) {
        if (editorValue.text != state.code) editorValue = TextFieldValue(state.code, TextRange(state.code.length))
    }
    var transformation by remember { mutableStateOf(VisualTransformation.None) }
    LaunchedEffect(editorValue.text, colors.primary, colors.tertiary, colors.error) {
        delay(if (editorValue.text.length > 50_000) 140L else 55L)
        val source = editorValue.text
        val keyword = colors.primary
        val string = colors.tertiary
        val comment = colors.error
        transformation = withContext(Dispatchers.Default) {
            pythonSyntaxTransformation(source, keyword, string, comment)
        }
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("Py", color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            }
            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                Text(state.projectName.ifBlank { "Offline Python" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(state.currentFile, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = onSave) { Icon(Icons.Outlined.Save, contentDescription = "Save file") }
            IconButton(onClick = onToggleConsole) { Icon(Icons.Outlined.Terminal, contentDescription = "Toggle console") }
        }

        if (state.openTabs.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.openTabs.forEach { path ->
                    val selected = path == state.currentFile
                    Surface(
                        onClick = { onSelectTab(path) },
                        color = if (selected) colors.secondaryContainer else colors.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
                    ) {
                        Row(Modifier.padding(start = 11.dp, end = 4.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(path.substringAfterLast('/'), style = MaterialTheme.typography.labelMedium, color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant)
                            IconButton(onClick = { onCloseTab(path) }, modifier = Modifier.size(24.dp)) { Icon(Icons.Outlined.Close, contentDescription = "Close tab", modifier = Modifier.size(15.dp)) }
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.isRunning) {
                Button(onClick = onStop, colors = ButtonDefaults.buttonColors(containerColor = colors.error)) {
                    Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text("Stop")
                }
            } else {
                Button(onClick = onRun) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(4.dp)); Text("Run")
                }
            }
            IconButton(onClick = { searchDialog = true }) {
                Icon(Icons.Outlined.FindReplace, contentDescription = "Find and replace", modifier = Modifier.size(19.dp))
            }
            OutlinedButton(onClick = { gotoDialog = true }, contentPadding = ButtonDefaults.TextButtonContentPadding) { Text("Line") }
            Spacer(Modifier.weight(1f))
            Text(if (wrap) "Wrap" else "No wrap", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            androidx.compose.material3.Switch(checked = wrap, onCheckedChange = { wrap = it }, modifier = Modifier.height(30.dp))
        }

        Surface(
            modifier = Modifier.weight(if (state.consoleVisible) 0.56f else 1f).fillMaxWidth().padding(horizontal = 10.dp),
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceContainerLow,
            tonalElevation = 1.dp,
        ) {
            Row(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 10.dp)) {
                LazyColumn(
                    modifier = Modifier.width(44.dp).fillMaxHeight().padding(end = 7.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    items(count = lineStarts.size, key = { it }) { line ->
                        Text("${line + 1}", color = colors.onSurfaceVariant.copy(alpha = 0.58f), fontFamily = FontFamily.Monospace, fontSize = state.fontSize.sp, lineHeight = (state.fontSize + 7).sp)
                    }
                }
                BasicTextField(
                    value = editorValue,
                    onValueChange = { newValue ->
                        val old = editorValue
                        val adjusted = if (old.selection.collapsed && newValue.selection.collapsed && newValue.text.length > old.text.length) {
                            val prefix = old.text.commonPrefixWith(newValue.text)
                            val suffixLength = old.text.substring(prefix.length).commonSuffixWith(newValue.text.substring(prefix.length)).length
                            val inserted = newValue.text.substring(prefix.length, newValue.text.length - suffixLength)
                            if (inserted == "\n" || (inserted.length == 1 && inserted[0] in "([{\"'")) {
                                val edit = EditorEngine.insertWithSmartPairing(old.text, old.selection.start, inserted)
                                TextFieldValue(edit.text, TextRange(edit.cursor))
                            } else newValue
                        } else newValue
                        editorValue = adjusted
                        onCodeChanged(adjusted.text)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight().then(if (wrap) Modifier else Modifier.horizontalScroll(horizontalScroll)).focusRequester(focusRequester).padding(start = 5.dp, end = 10.dp),
                    textStyle = TextStyle(color = colors.onSurface, fontFamily = FontFamily.Monospace, fontSize = state.fontSize.sp, lineHeight = (state.fontSize + 7).sp),
                    cursorBrush = SolidColor(colors.primary),
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Default),
                    minLines = 1,
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxSize()) {
                            if (editorValue.text.isEmpty()) Text("# Write Python here…", color = colors.onSurfaceVariant.copy(alpha = 0.55f), fontFamily = FontFamily.Monospace, fontSize = state.fontSize.sp)
                            inner()
                        }
                    },
                )
            }
        }

        val cursor = editorValue.selection.start.coerceIn(0, editorValue.text.length)
        val lineIndex = EditorEngine.lineIndexForOffset(lineStarts, cursor)
        val line = lineIndex + 1
        val column = cursor - lineStarts[lineIndex] + 1
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Code, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
            Text(" Python 3.11  ·  Ln $line, Col $column", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("${editorValue.text.length} chars", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }

        AnimatedVisibility(visible = state.consoleVisible) {
            ConsolePane(
                state = state,
                onInputChanged = onRunInputChanged,
                onRestart = onResetInterpreter,
                onHide = { onConsoleVisible(false) },
                onCopy = { clipboard.setText(AnnotatedString(state.output + state.stderr)) },
                modifier = Modifier.fillMaxWidth().weight(0.44f),
            )
        }
    }

    if (searchDialog) {
        SearchReplaceDialog(
            code = editorValue.text,
            onDismiss = { searchDialog = false },
            onReplace = { query, replacement, matchCase ->
                val updated = EditorEngine.replaceAll(editorValue.text, query, replacement, matchCase)
                editorValue = TextFieldValue(updated, TextRange(updated.length))
                onCodeChanged(updated)
            },
        )
    }
    if (gotoDialog) {
        GoToLineDialog(
            lineCount = lineStarts.size,
            onDismiss = { gotoDialog = false },
            onGo = { target ->
                val offset = EditorEngine.offsetForLine(lineStarts, target)
                editorValue = editorValue.copy(selection = TextRange(offset))
                gotoDialog = false
                focusRequester.requestFocus()
            },
        )
    }
}

@Composable
private fun ConsolePane(
    state: IdeUiState,
    onInputChanged: (String) -> Unit,
    onRestart: () -> Unit,
    onHide: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Card(modifier.padding(horizontal = 10.dp, vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Terminal, contentDescription = null, tint = colors.primary, modifier = Modifier.size(17.dp))
                Text("  Console", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (state.isRunning) { Spacer(Modifier.width(9.dp)); CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp) }
                Spacer(Modifier.weight(1f))
                if (state.runtimeMs > 0) Text("${state.runtimeMs} ms", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy console", modifier = Modifier.size(17.dp)) }
                IconButton(onClick = onRestart, modifier = Modifier.size(34.dp)) { Icon(Icons.Outlined.RestartAlt, contentDescription = "Restart interpreter", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onHide, modifier = Modifier.size(34.dp)) { Icon(Icons.Outlined.Close, contentDescription = "Hide console", modifier = Modifier.size(17.dp)) }
            }
            Divider(color = colors.outlineVariant.copy(alpha = 0.45f))
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                if (state.output.isBlank() && state.stderr.isBlank()) {
                    Text("Ready. Run a script to see output here.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                if (state.output.isNotEmpty()) Text(state.output, color = colors.onSurface, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
                if (state.stderr.isNotEmpty()) Text(state.stderr, color = colors.error, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
            }
            OutlinedTextField(
                value = state.inputDraft,
                onValueChange = onInputChanged,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp, max = 90.dp),
                placeholder = { Text("stdin for next run · one answer per line", style = MaterialTheme.typography.labelSmall) },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                singleLine = false,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun SearchReplaceDialog(code: String, onDismiss: () -> Unit, onReplace: (String, String, Boolean) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var replacement by rememberSaveable { mutableStateOf("") }
    var matchCase by rememberSaveable { mutableStateOf(true) }
    val hits = remember(code, query, matchCase) { EditorEngine.searchOffsets(code, query, matchCase).size }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find and replace") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Find") }, singleLine = true)
                OutlinedTextField(replacement, { replacement = it }, label = { Text("Replace with") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(matchCase, { matchCase = it })
                    Text("Match case", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.weight(1f)); Text("$hits match${if (hits == 1) "" else "es"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onReplace(query, replacement, matchCase); onDismiss() }, enabled = query.isNotEmpty() && hits > 0) { Text("Replace all") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun GoToLineDialog(lineCount: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var value by rememberSaveable { mutableStateOf("1") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to line") },
        text = { OutlinedTextField(value, { value = it.filter(Char::isDigit) }, label = { Text("Line 1–$lineCount") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onGo((value.toIntOrNull() ?: 1).coerceIn(1, lineCount)) }) { Text("Go") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun pythonSyntaxTransformation(source: String, keyword: androidx.compose.ui.graphics.Color, string: androidx.compose.ui.graphics.Color, comment: androidx.compose.ui.graphics.Color): VisualTransformation {
    val tokens = EditorEngine.highlightTokens(source)
    val annotated = buildAnnotatedString {
        append(source)
        tokens.forEach { token ->
            val color = when (token.kind) {
                EditorEngine.TokenKind.KEYWORD -> keyword
                EditorEngine.TokenKind.BUILTIN -> keyword.copy(alpha = 0.82f)
                EditorEngine.TokenKind.STRING -> string
                EditorEngine.TokenKind.COMMENT -> comment
                EditorEngine.TokenKind.NUMBER -> androidx.compose.ui.graphics.Color(0xFFB7791F)
                EditorEngine.TokenKind.DECORATOR -> androidx.compose.ui.graphics.Color(0xFF9B72CF)
            }
            addStyle(SpanStyle(color = color, fontWeight = if (token.kind == EditorEngine.TokenKind.KEYWORD) FontWeight.Medium else FontWeight.Normal), token.start, token.end)
        }
    }
    return VisualTransformation { TransformedText(annotated, OffsetMapping.Identity) }
}
