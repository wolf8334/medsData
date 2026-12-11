package com.medsdata.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

@Composable
internal fun PlansScreen(api: Api, snackbar: SnackbarHostState) {
    var personId by remember { mutableLongStateOf(0L) }
    var refresh by remember { mutableIntStateOf(0) }
    var edit by remember { mutableStateOf<Plan?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Plan?>(null) }
    val scope = rememberCoroutineScope()
    Page {
        Load("plan-people:$refresh", { (api.get("api/persons") as JSONArray).objects().map(Person::from) }) { people ->
            val available = people.filter { it.status == "ENABLED" }.ifEmpty { people }
            if (available.isEmpty()) Section("暂无用药人", "请先到资料管理新增用药人") {}
            else {
                val selected = if (available.any { it.id == personId }) personId else available.first().id
                Section("用药方案", "按用药人查看当前、待生效和历史版本") {
                    Choice(selected.toString(), available.map { it.id.toString() to it.name }) { personId = it.toLong() }
                    Button(onClick = { personId = selected; edit = null; showEditor = true }) { Text("新建方案") }
                }
                Load("plans:$selected:$refresh", { (api.get("api/plans?personId=$selected") as JSONArray).objects().map(Plan::from) }) { plans ->
                    if (plans.isEmpty()) Section("尚无方案", "新增方案后才能记录服药") {}
                    plans.forEach { plan ->
                        Section("方案 v${plan.version} · ${mapOf("CURRENT" to "当前", "PENDING" to "待生效", "HISTORY" to "历史")[plan.status] ?: plan.status}",
                            "${plan.from} 生效${if (plan.to.isNotBlank()) " · ${plan.to} 结束" else ""}") {
                            if (plan.remark.isNotBlank()) Text(plan.remark)
                            listOf("EARLY", "EVENING").forEach { period ->
                                val items = plan.items.filter { it.period == period }
                                if (items.isNotEmpty()) {
                                    Text(if (period == "EARLY") "早晨" else "晚上", color = MaterialTheme.colorScheme.primary)
                                    items.forEach { Text("${it.drugName}  ${pretty(it.dose)} ${it.doseUnit}${if (it.remark.isBlank()) "" else " · ${it.remark}"}") }
                                }
                            }
                            Row {
                                if (plan.status != "HISTORY") TextButton(onClick = { personId = selected; edit = plan; showEditor = true }) {
                                    Text(if (plan.status == "PENDING") "编辑" else "创建新版本")
                                }
                                TextButton(onClick = { deleting = plan }) { Text("删除") }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showEditor) {
        val chosen = personId
        PlanEditor(chosen, edit, api, snackbar, { showEditor = false }) { refresh++ }
    }
    deleting?.let { plan -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text("删除方案 v${plan.version}？") },
        text = { Text("已有服药记录的方案不能删除，后端会校验并保护历史数据。") },
        confirmButton = { TextButton(onClick = {
            deleting = null; act(scope, snackbar, { refresh++ }) { api.delete("api/plans/${plan.id}") }
        }) { Text("删除") } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }) }
}

private data class DraftDose(val drugId: Long = 0, val period: String = "EARLY", val dose: String = "",
                             val unit: String = "片", val order: String = "0", val remark: String = "")

@Composable
private fun PlanEditor(personId: Long, source: Plan?, api: Api, snackbar: SnackbarHostState, close: () -> Unit, done: () -> Unit) {
    var from by remember(source) { mutableStateOf(if (source?.status == "PENDING") source.from else maxOf(LocalDate.now(), source?.from?.let { LocalDate.parse(it).plusDays(1) } ?: LocalDate.now()).toString()) }
    var remark by remember(source) { mutableStateOf(source?.remark.orEmpty()) }
    val rows = remember(source) { mutableStateListOf<DraftDose>().apply {
        addAll(source?.items?.map { DraftDose(it.drugId, it.period, pretty(it.dose), it.doseUnit, it.sortNo.toString(), it.remark) }
            ?.ifEmpty { listOf(DraftDose()) } ?: listOf(DraftDose()))
    } }
    val scope = rememberCoroutineScope()
    var drugs by remember { mutableStateOf<List<Drug>>(emptyList()) }
    var loadError by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try { drugs = (api.get("api/drugs?status=ENABLED") as JSONArray).objects().map(Drug::from) }
        catch (e: Exception) { loadError = e.message ?: "药品加载失败" }
    }
    AlertDialog(onDismissRequest = close, title = { Text(when (source?.status) { "CURRENT" -> "创建新版本"; "PENDING" -> "编辑待生效方案"; else -> "新建方案" }) }, text = {
        Column(Modifier.heightIn(max = 550.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loadError.isNotBlank()) Text(loadError, color = MaterialTheme.colorScheme.error)
            DateField(from, { from = it }, "生效日期 *")
            TextFieldRow(remark, { remark = it }, "方案备注")
            Text("用药明细", style = MaterialTheme.typography.titleSmall)
            rows.forEachIndexed { index, row ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("明细 ${index + 1}")
                            TextButton(onClick = { rows.removeAt(index) }) { Text("移除") }
                        }
                        Choice(row.drugId.toString(), listOf("0" to "选择药品") + drugs.map { it.id.toString() to it.name }) { id ->
                            val drug = drugs.find { it.id.toString() == id }
                            rows[index] = row.copy(drugId = id.toLong(), unit = drug?.stockUnit ?: row.unit)
                        }
                        Choice(row.period, listOf("EARLY" to "早晨", "EVENING" to "晚上")) { rows[index] = row.copy(period = it) }
                        TextFieldRow(row.dose, { rows[index] = row.copy(dose = it) }, "剂量 *", true)
                        TextFieldRow(row.unit, { rows[index] = row.copy(unit = it) }, "服药单位 *")
                        TextFieldRow(row.order, { rows[index] = row.copy(order = it) }, "排序", true)
                        TextFieldRow(row.remark, { rows[index] = row.copy(remark = it) }, "明细备注")
                    }
                }
            }
            OutlinedButton(onClick = { rows.add(DraftDose()) }) { Text("添加明细") }
            Text("新版本保存后，原方案由后端按生效日期维护历史区间。", style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(onClick = {
        act(scope, snackbar, { done(); close() }) {
            val date = validDate(from)
            require(rows.isNotEmpty()) { "至少添加一条明细" }
            val items = JSONArray()
            rows.forEach { row ->
                require(row.drugId > 0 && row.unit.isNotBlank()) { "请填写药品和服药单位" }
                val dose = row.dose.toDoubleOrNull()
                require(dose != null && dose > 0) { "剂量须大于 0" }
                items.put(JSONObject().put("drugId", row.drugId).put("period", row.period).put("dose", dose)
                    .put("doseUnit", row.unit.trim()).put("sortNo", row.order.toIntOrNull() ?: 0).put("remark", row.remark))
            }
            val body = JSONObject().put("effectiveFrom", date).put("remark", remark.trim()).put("items", items)
            when (source?.status) {
                "CURRENT" -> api.post("api/plans/${source.id}/new-version", body)
                "PENDING" -> api.put("api/plans/${source.id}", body.put("personId", personId))
                else -> api.post("api/plans", body.put("personId", personId))
            }
        }
    }) { Text("保存") } }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
}
