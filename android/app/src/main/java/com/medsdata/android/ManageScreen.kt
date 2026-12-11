package com.medsdata.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun ManageScreen(api: Api, snackbar: SnackbarHostState) {
    var tab by remember { mutableIntStateOf(0) }
    Page {
        Choice(tab.toString(), listOf("0" to "用药人", "1" to "药品")) { tab = it.toInt() }
        if (tab == 0) PersonManagement(api, snackbar) else DrugManagement(api, snackbar)
    }
}

@Composable
private fun PersonManagement(api: Api, snackbar: SnackbarHostState) {
    var refresh by remember { mutableIntStateOf(0) }
    var edit by remember { mutableStateOf<Person?>(null) }
    var showForm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Section("用药人", "停用后不再出现在每日服药视图") {
        Button(onClick = { edit = null; showForm = true }) { Text("新增用药人") }
        Load("people:$refresh", { (api.get("api/persons") as JSONArray).objects().map(Person::from) }) { persons ->
            if (persons.isEmpty()) Text("尚无用药人")
            persons.forEach { p ->
                HorizontalDivider()
                Text("${p.name}  ·  ${if (p.status == "ENABLED") "启用" else "停用"}", style = MaterialTheme.typography.titleSmall)
                if (p.remark.isNotBlank()) Text(p.remark)
                Row {
                    TextButton(onClick = { edit = p; showForm = true }) { Text("编辑") }
                    TextButton(onClick = { act(scope, snackbar, { refresh++ }) {
                        api.put("api/persons/${p.id}/status?status=${if (p.status == "ENABLED") "DISABLED" else "ENABLED"}", JSONObject())
                    } }) { Text(if (p.status == "ENABLED") "停用" else "启用") }
                }
            }
        }
    }
    if (showForm) PersonDialog(edit, api, snackbar, { showForm = false }) { refresh++ }
}

@Composable
private fun PersonDialog(person: Person?, api: Api, snackbar: SnackbarHostState, close: () -> Unit, done: () -> Unit) {
    var name by remember(person) { mutableStateOf(person?.name.orEmpty()) }
    var status by remember(person) { mutableStateOf(person?.status ?: "ENABLED") }
    var remark by remember(person) { mutableStateOf(person?.remark.orEmpty()) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text(if (person == null) "新增用药人" else "编辑用药人") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextFieldRow(name, { name = it }, "姓名 *")
            Choice(status, listOf("ENABLED" to "启用", "DISABLED" to "停用")) { status = it }
            TextFieldRow(remark, { remark = it }, "备注")
        }
    }, confirmButton = { TextButton(onClick = {
        act(scope, snackbar, { done(); close() }) {
            require(name.isNotBlank()) { "请填写姓名" }
            val body = JSONObject().put("name", name.trim()).put("status", status).put("remark", remark.trim())
            if (person == null) api.post("api/persons", body) else api.put("api/persons/${person.id}", body)
        }
    }) { Text("保存") } }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
}

@Composable
private fun DrugManagement(api: Api, snackbar: SnackbarHostState) {
    var refresh by remember { mutableIntStateOf(0) }
    var edit by remember { mutableStateOf<Drug?>(null) }
    var showForm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Section("药品资料", "库存数量请到「库存」页面调整") {
        Button(onClick = { edit = null; showForm = true }) { Text("新增药品") }
        Load("drugs:$refresh", { (api.get("api/drugs") as JSONArray).objects().map(Drug::from) }) { drugs ->
            if (drugs.isEmpty()) Text("尚无药品")
            drugs.forEach { d ->
                HorizontalDivider()
                Text("${d.name}  ${d.specification}", style = MaterialTheme.typography.titleSmall)
                Text("最小单位 ${d.stockUnit} · ${if (d.status == "ENABLED") "启用" else "停用"}")
                if (d.packUnit.isNotBlank()) Text("1 ${d.packUnit} = ${pretty(d.packSize)} ${d.stockUnit}")
                if (d.remark.isNotBlank()) Text(d.remark)
                Row {
                    TextButton(onClick = { edit = d; showForm = true }) { Text("编辑") }
                    TextButton(onClick = { act(scope, snackbar, { refresh++ }) {
                        api.put("api/drugs/${d.id}/status?status=${if (d.status == "ENABLED") "DISABLED" else "ENABLED"}", JSONObject())
                    } }) { Text(if (d.status == "ENABLED") "停用" else "启用") }
                }
            }
        }
    }
    if (showForm) DrugDialog(edit, api, snackbar, { showForm = false }) { refresh++ }
}

@Composable
private fun DrugDialog(drug: Drug?, api: Api, snackbar: SnackbarHostState, close: () -> Unit, done: () -> Unit) {
    var name by remember(drug) { mutableStateOf(drug?.name.orEmpty()) }
    var spec by remember(drug) { mutableStateOf(drug?.specification.orEmpty()) }
    var unit by remember(drug) { mutableStateOf(drug?.stockUnit ?: "粒") }
    var packUnit by remember(drug) { mutableStateOf(drug?.packUnit.orEmpty()) }
    var packSize by remember(drug) { mutableStateOf(drug?.packSize?.takeIf { it > 0 }?.let(::pretty).orEmpty()) }
    var min by remember(drug) { mutableStateOf(drug?.minStock?.let(::pretty).orEmpty()) }
    var status by remember(drug) { mutableStateOf(drug?.status ?: "ENABLED") }
    var remark by remember(drug) { mutableStateOf(drug?.remark.orEmpty()) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text(if (drug == null) "新增药品" else "编辑药品") }, text = {
        Column(Modifier.heightIn(max = 520.dp)) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f, fill = false).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextFieldRow(name, { name = it }, "药品名称 *")
                TextFieldRow(spec, { spec = it }, "规格")
                TextFieldRow(unit, { unit = it }, "库存最小单位 *")
                TextFieldRow(packUnit, { packUnit = it }, "包装单位")
                TextFieldRow(packSize, { packSize = it }, "每包装数量", true)
                TextFieldRow(min, { min = it }, "最低库存（最小单位）", true)
                Choice(status, listOf("ENABLED" to "启用", "DISABLED" to "停用")) { status = it }
                TextFieldRow(remark, { remark = it }, "备注")
            }
        }
    }, confirmButton = { TextButton(onClick = {
        act(scope, snackbar, { done(); close() }) {
            require(name.isNotBlank() && unit.isNotBlank()) { "请填写药品名称和最小单位" }
            val size = packSize.takeIf { it.isNotBlank() }?.toDoubleOrNull()
            require(packSize.isBlank() || (size != null && size > 0 && packUnit.isNotBlank())) { "包装数量须大于 0，且同时填写包装单位" }
            val minimum = min.takeIf { it.isNotBlank() }?.toDoubleOrNull()
            require(min.isBlank() || (minimum != null && minimum >= 0)) { "最低库存不能为负" }
            val body = JSONObject().put("name", name.trim()).put("specification", spec.trim()).put("stockUnit", unit.trim())
                .put("packUnit", if (packUnit.isBlank()) JSONObject.NULL else packUnit.trim()).put("packSize", size ?: JSONObject.NULL)
                .put("minStock", minimum ?: JSONObject.NULL).put("status", status).put("remark", remark.trim())
            if (drug == null) api.post("api/drugs", body) else api.put("api/drugs/${drug.id}", body)
        }
    }) { Text("保存") } }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
}
