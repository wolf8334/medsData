package com.medsdata.android

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
internal fun TodayScreen(api: Api, snackbar: SnackbarHostState) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    var refresh by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Period?>(null) }
    var confirm by remember { mutableStateOf<Period?>(null) }
    val scope = rememberCoroutineScope()
    Page {
        Section("每日服药", "${date}  ·  按人和时段记录，库存由后端自动扣减") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { date = date.minusDays(1) }) { Text("前一天") }
                OutlinedButton(onClick = { date = LocalDate.now() }) { Text("今天") }
                OutlinedButton(onClick = { date = date.plusDays(1) }) { Text("后一天") }
            }
        }
        Load("$date:$refresh", { Day.from(api.get("api/home?date=$date") as JSONObject) }) { day ->
            if (day.persons.isEmpty()) Section("暂无启用的用药人", "请先在资料管理中添加用药人") {}
            day.persons.forEach { person ->
                Section(person.personName, if (person.planId == 0L) "当前日期无生效方案" else "方案 v${person.version}") {
                    person.periods.forEach { period ->
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (period.period == "EARLY") "早晨" else "晚上", style = MaterialTheme.typography.titleSmall)
                            Text(if (period.taken) "已服用 ${period.takenAt.substringAfter('T').take(5)}" else if (period.items.isEmpty()) "无用药" else "待记录",
                                color = if (period.taken) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        period.items.forEach { dose ->
                            Text("${dose.drugName}  ${pretty(dose.dose)} ${dose.doseUnit}" + if (dose.remark.isBlank()) "" else " · ${dose.remark}",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        if (period.taken) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editing = period }) { Text("改时间") }
                            TextButton(onClick = { confirm = period }) { Text("撤销") }
                        } else if (period.items.isNotEmpty()) {
                            Button(onClick = {
                                act(scope, snackbar, { refresh++ }) {
                                    api.post("api/take-records", JSONObject().put("personId", person.personId)
                                        .put("takeDate", day.date).put("period", period.period))
                                }
                            }) { Text("记录${period.label}服药") }
                        }
                    }
                }
            }
        }
        TextButton(onClick = { refresh++ }) { Text("刷新数据") }
    }
    editing?.let { p -> RecordTimeDialog(p.recordId, p.takenAt, api, snackbar, { editing = null }) { refresh++ } }
    confirm?.let { p ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("撤销服药记录？") },
            text = { Text("撤销后，后端会按原方案回补库存。") },
            confirmButton = { TextButton(onClick = {
                confirm = null
                act(scope, snackbar, { refresh++ }) { api.post("api/take-records/${p.recordId}/cancel") }
            }) { Text("确认撤销") } }, dismissButton = { TextButton(onClick = { confirm = null }) { Text("返回") } })
    }
}

@Composable
internal fun RecordTimeDialog(id: Long, initial: String, api: Api, snackbar: SnackbarHostState, close: () -> Unit, done: () -> Unit) {
    var selectedAt by remember(id) { mutableStateOf(LocalDateTime.parse(initial)) }
    var remark by remember(id) { mutableStateOf("") }
    val context = LocalContext.current
    val pickerTheme = if (androidx.compose.foundation.isSystemInDarkTheme()) android.R.style.Theme_Material_Dialog_Alert
        else android.R.style.Theme_Material_Light_Dialog_Alert
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text("修改服药记录") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("实际服药时间", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val date = selectedAt.toLocalDate()
                    DatePickerDialog(context, pickerTheme, { _, year, month, day ->
                        selectedAt = LocalDate.of(year, month + 1, day).atTime(selectedAt.toLocalTime())
                    }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                }) { Text(selectedAt.toLocalDate().toString()) }
                OutlinedButton(onClick = {
                    TimePickerDialog(context, pickerTheme, { _, hour, minute ->
                        selectedAt = selectedAt.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                    }, selectedAt.hour, selectedAt.minute, true).show()
                }) { Text(selectedAt.format(DateTimeFormatter.ofPattern("HH:mm:ss"))) }
            }
            TextFieldRow(remark, { remark = it }, "备注（留空则不改变）")
        }
    }, confirmButton = { TextButton(onClick = {
        act(scope, snackbar, { done(); close() }) {
            val wireTime = RecordPresentation.wireTime(selectedAt)
            api.put("api/take-records/$id", JSONObject().put("takenAt", wireTime).put("remark", if (remark.isBlank()) JSONObject.NULL else remark))
        }
    }) { Text("保存") } }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
}

@Composable
internal fun HistoryScreen(api: Api, snackbar: SnackbarHostState) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    var refresh by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Record?>(null) }
    var deleting by remember { mutableStateOf<Record?>(null) }
    val scope = rememberCoroutineScope()
    val month = YearMonth.from(date)
    Page {
        Section("${month.year} 年 ${month.monthValue} 月", "选择日期查看记录和完成情况") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { date = date.minusMonths(1) }) { Text("上月") }
                OutlinedButton(onClick = { date = LocalDate.now() }) { Text("今天") }
                OutlinedButton(onClick = { date = date.plusMonths(1) }) { Text("下月") }
            }
            Load("calendar:$month:$refresh", { (api.get("api/calendar?year=${month.year}&month=${month.monthValue}") as JSONArray).objects() }) { days ->
                val cells = List<JSONObject?>(month.atDay(1).dayOfWeek.value - 1) { null } + days
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        (week + List<JSONObject?>(7 - week.size) { null }).forEach { j ->
                            if (j == null) Spacer(Modifier.weight(1f)) else {
                                val d = LocalDate.parse(j.str("date"))
                                Surface(onClick = { date = d }, modifier = Modifier.weight(1f).padding(2.dp),
                                    shape = MaterialTheme.shapes.small,
                                    color = if (d == date) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                                    Box(Modifier.height(38.dp), contentAlignment = Alignment.Center) {
                                        Text("${d.dayOfMonth}${if (j.optBoolean("completed")) "✓" else if (j.optInt("taken") > 0) "·" else ""}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Section("${date} 的记录") {
            Load("records:$date:$refresh", { RecordPresentation.newestFirst((api.get("api/take-records?date=$date") as JSONArray).objects().map(Record::from)) }) { records ->
                if (records.isEmpty()) Text("当天没有记录")
                Load("persons:$refresh", { (api.get("api/persons") as JSONArray).objects().map(Person::from) }) { people ->
                    records.forEach { r ->
                        HorizontalDivider()
                        Text("${people.find { it.id == r.personId }?.name ?: "#${r.personId}"} · ${if (r.period == "EARLY") "早" else "晚"} · ${if (r.status == "TAKEN") "已服用" else "已撤销"}")
                        Text("${RecordPresentation.displayTime(r.takenAt)}  ·  方案 #${r.planId}", style = MaterialTheme.typography.bodySmall)
                        if (r.remark.isNotBlank()) Text(r.remark)
                        Row {
                            TextButton(onClick = { editing = r }) { Text("编辑") }
                            if (r.status == "TAKEN") TextButton(onClick = {
                                act(scope, snackbar, { refresh++ }) { api.post("api/take-records/${r.id}/cancel") }
                            }) { Text("撤销") }
                            TextButton(onClick = { deleting = r }) { Text("删除") }
                        }
                    }
                }
            }
        }
    }
    editing?.let { r -> RecordTimeDialog(r.id, r.takenAt, api, snackbar, { editing = null }) { refresh++ } }
    deleting?.let { r -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text("删除这条记录？") },
        text = { Text("已服用记录删除后，后端会回补对应库存。此操作不可恢复。") },
        confirmButton = { TextButton(onClick = {
            deleting = null; act(scope, snackbar, { refresh++ }) { api.delete("api/take-records/${r.id}") }
        }) { Text("删除") } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }) }
}
