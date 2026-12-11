package com.medsdata.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

internal fun act(scope: CoroutineScope, snackbar: SnackbarHostState, done: () -> Unit = {}, task: suspend () -> Unit) {
    scope.launch {
        try { task(); done(); snackbar.showSnackbar("操作成功") }
        catch (e: Exception) { snackbar.showSnackbar(e.message ?: "操作失败") }
    }
}

@Composable
internal fun <T> Load(refresh: Any, fetch: suspend () -> T, content: @Composable (T) -> Unit) {
    var value by remember { mutableStateOf<T?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    LaunchedEffect(refresh) {
        busy = true; error = ""
        try { value = fetch() } catch (e: Exception) { error = e.message ?: "连接失败" }
        busy = false
    }
    if (busy && value == null) Box(Modifier.fillMaxWidth().padding(32.dp)) { CircularProgressIndicator() }
    if (error.isNotBlank()) Text("加载失败：$error", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.error)
    val current = value
    if (!busy && error.isBlank() && current != null) content(current)
}

@Composable
internal fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
internal fun Section(title: String, subtitle: String = "", content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
internal fun DateField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, onChange, label = { Text(label) }, placeholder = { Text("yyyy-MM-dd") }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun TextFieldRow(value: String, onChange: (String) -> Unit, label: String, numeric: Boolean = false) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (numeric) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Text))
}

@Composable
internal fun Choice(value: String, options: List<Pair<String, String>>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text(options.find { it.first == value }?.second ?: "请选择") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { onChange(key); expanded = false }) }
        }
    }
}

internal fun validDate(value: String): String = LocalDate.parse(value).toString()
