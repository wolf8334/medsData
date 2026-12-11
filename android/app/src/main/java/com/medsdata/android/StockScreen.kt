package com.medsdata.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun StockScreen(api: Api, snackbar: SnackbarHostState) {
    var refresh by remember { mutableIntStateOf(0) }
    var operation by remember { mutableStateOf<Pair<Stock, String>?>(null) }
    var filter by remember { mutableLongStateOf(0L) }
    Page {
        Load("coverage:$refresh", { Coverage.from(api.get("api/stocks/coverage") as JSONObject) }) { coverage ->
            Section("按当前用法还能吃几天", "按今日生效方案的每日用量估算完整天数；不预测方案变更") {
                if (coverage.persons.isEmpty()) Text("暂无启用的用药人")
                coverage.persons.forEach { person ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(person.name, style = MaterialTheme.typography.titleMedium)
                            Text(person.days?.let { "$it 天" } ?: "无法估算",
                                style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            if (person.reason.isNotBlank()) Text(person.reason, style = MaterialTheme.typography.bodySmall)
                            person.drugs.forEach { drug ->
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(drug.name)
                                    Text(drug.days?.let { "$it 天" } ?: "无法估算")
                                }
                                Text(drug.reason.ifBlank { "现有 ${pretty(drug.quantity)} ${drug.unit} · 每天 ${pretty(drug.dailyDose)} ${drug.unit}" },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        Load("stock:$refresh", { (api.get("api/stocks") as JSONArray).objects().map(Stock::from) }) { stocks ->
            val low = stocks.count { it.low }
            Section("库存概览", "${stocks.size} 种药品 · $low 种低库存") {
                if (stocks.isEmpty()) Text("暂无药品，请先到资料管理添加。")
                stocks.forEach { s ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall)
                        if (s.low) Text("库存偏低", color = MaterialTheme.colorScheme.error)
                    }
                    Text(stockText(s), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("最低库存 ${s.min?.let(::pretty) ?: "未设置"} ${s.unit} · ${if (s.status == "ENABLED") "启用" else "停用"}",
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { operation = s to "PURCHASE" }) { Text("入库") }
                        TextButton(onClick = { operation = s to "OUT" }) { Text("减少") }
                        TextButton(onClick = { operation = s to "ADJUST" }) { Text("盘点") }
                    }
                }
            }
            Section("库存流水", "最近 100 条；可按药品筛选") {
                Choice(filter.toString(), listOf("0" to "全部") + stocks.map { it.drugId.toString() to it.name }) { filter = it.toLong() }
                Load("logs:$filter:$refresh", {
                    val path = "api/stocks/logs" + if (filter == 0L) "" else "?drugId=$filter"
                    (api.get(path) as JSONArray).objects()
                }) { logs ->
                    if (logs.isEmpty()) Text("暂无库存流水")
                    logs.forEach { j ->
                        HorizontalDivider()
                        val stock = stocks.find { it.drugId == j.long("drugId") }
                        Text("${stock?.name ?: "药品 #${j.long("drugId")}"} · ${mapOf("PURCHASE" to "入库", "OUT" to "减少", "ADJUST" to "盘点", "USE" to "服药扣减", "REVERT" to "撤销回补")[j.str("changeType")] ?: j.str("changeType")}")
                        Text("${j.str("createdAt").replace('T', ' ').take(16)}   ${if (j.num("changeQty") > 0) "+" else ""}${pretty(j.num("changeQty"))} ${stock?.unit.orEmpty()}")
                        Text("${pretty(j.num("beforeQty"))} → ${pretty(j.num("afterQty"))} ${stock?.unit.orEmpty()} ${j.str("remark")}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        TextButton(onClick = { refresh++ }) { Text("刷新库存") }
    }
    operation?.let { (stock, type) -> StockDialog(stock, type, api, snackbar, { operation = null }) { refresh++ } }
}

@Composable
private fun StockDialog(stock: Stock, type: String, api: Api, snackbar: SnackbarHostState, close: () -> Unit, done: () -> Unit) {
    val hasPack = stock.packSize > 0 && stock.packUnit.isNotBlank()
    val adjust = type == "ADJUST"
    val label = mapOf("PURCHASE" to "入库", "OUT" to "减少", "ADJUST" to "盘点")[type] ?: type
    var qty by remember(stock, type) { mutableStateOf(if (adjust) pretty(stock.quantity) else "") }
    var packs by remember(stock, type) { mutableStateOf(if (adjust && hasPack && stock.quantity >= 0) (stock.quantity / stock.packSize).toLong().toString() else "0") }
    var loose by remember(stock, type) { mutableStateOf(if (adjust && hasPack && stock.quantity >= 0) pretty(stock.quantity % stock.packSize) else "0") }
    var remark by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text("$label · ${stock.name}") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("当前库存 ${stockText(stock)}")
            if (hasPack) {
                TextFieldRow(packs, { packs = it }, if (adjust) "调整后整${stock.packUnit}数" else "${label}${stock.packUnit}数", true)
                TextFieldRow(loose, { loose = it }, if (adjust) "调整后零散${stock.unit}数" else "${label}零散${stock.unit}数", true)
                Text("1 ${stock.packUnit} = ${pretty(stock.packSize)} ${stock.unit}", style = MaterialTheme.typography.bodySmall)
            } else TextFieldRow(qty, { qty = it }, if (adjust) "调整后库存（${stock.unit}）" else "$label 数量（${stock.unit}）", true)
            TextFieldRow(remark, { remark = it }, "备注")
        }
    }, confirmButton = { TextButton(onClick = {
        act(scope, snackbar, { done(); close() }) {
            val amount = if (hasPack) {
                val p = packs.toLongOrNull() ?: throw IllegalArgumentException("整包装数量须为整数")
                val l = loose.toDoubleOrNull() ?: throw IllegalArgumentException("零散数量不正确")
                require(p >= 0 && l >= 0) { "数量不能为负" }
                p * stock.packSize + l
            } else qty.toDoubleOrNull() ?: throw IllegalArgumentException("请输入正确数量")
            require(amount >= 0 && (adjust || amount > 0)) { "数量须大于 0" }
            api.post("api/stocks/change", JSONObject().put("drugId", stock.drugId).put("quantity", amount)
                .put("changeType", type).put("remark", remark))
        }
    }) { Text("保存") } }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
}
