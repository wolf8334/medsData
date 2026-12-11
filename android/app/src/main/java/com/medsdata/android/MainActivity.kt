package com.medsdata.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val api = Api(this)
        setContent { MedsApp(api) }
    }
}

@Composable
private fun MedsApp(api: Api) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF9ED4C1))
                 else lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF176B57),
                     surface = androidx.compose.ui.graphics.Color(0xFFF7FAF7),
                     background = androidx.compose.ui.graphics.Color(0xFFF7FAF7))
    var tab by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(BuildConfig.FLAVOR == "prod" && !api.hasSavedBaseUrl) }
    var connectionRevision by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
    val needsLocalPermission = BuildConfig.FLAVOR == "dev" && Build.VERSION.SDK_INT >= 37
    var localAccess by remember { mutableStateOf(!needsLocalPermission || context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        localAccess = granted
        if (granted) connectionRevision++
    }
    LaunchedEffect(needsLocalPermission) {
        if (needsLocalPermission && !localAccess) permissionRequest.launch(permission)
    }
    MaterialTheme(colorScheme = colors) {
        if (!localAccess) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                ElevatedCard {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("连接家庭网络", style = MaterialTheme.typography.headlineSmall)
                        Text("Android 17 需要允许“附近设备”或“本地网络”权限，才能连接电脑上的开发后端。")
                        Button(onClick = { permissionRequest.launch(permission) }) { Text("允许本地网络访问") }
                        Text("若系统不再弹出授权窗口，请到系统设置中的本应用权限页开启。", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            return@MaterialTheme
        }
        Scaffold(
            topBar = { Surface(color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(listOf("今日用药", "记录与日历", "药品库存", "用药方案", "资料管理")[tab], style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { settings = true }) { Text("配置") }
                }
            } },
            bottomBar = { NavigationBar {
                listOf("今日", "历史", "库存", "方案", "管理").forEachIndexed { index, title ->
                    NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = { Text(listOf("●", "◷", "▤", "≡", "⚙")[index]) }, label = { Text(title) })
                }
            } },
            snackbarHost = { SnackbarHost(snackbar) },
            containerColor = MaterialTheme.colorScheme.surface
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                key(connectionRevision) { if (BuildConfig.FLAVOR == "prod" && !api.hasSavedBaseUrl) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        ElevatedCard {
                            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("配置服务地址", style = MaterialTheme.typography.headlineSmall)
                                Text("首次使用请在右上角“配置”中填写正式服务的 HTTPS 地址。")
                                Button(onClick = { settings = true }) { Text("打开配置") }
                            }
                        }
                    }
                } else when (tab) {
                    0 -> TodayScreen(api, snackbar)
                    1 -> HistoryScreen(api, snackbar)
                    2 -> StockScreen(api, snackbar)
                    3 -> PlansScreen(api, snackbar)
                    else -> ManageScreen(api, snackbar)
                } }
            }
        }
        if (settings) ServerDialog(api, snackbar, { settings = false }) { connectionRevision++ }
    }
}

@Composable
internal fun ServerDialog(api: Api, snackbar: SnackbarHostState, close: () -> Unit, connected: () -> Unit) {
    var url by remember { mutableStateOf(api.baseUrl) }
    var entry by remember { mutableStateOf(api.gateEntry) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text("服务配置") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (BuildConfig.FLAVOR == "prod") "请填写正式服务的 HTTPS 地址。" else "手机和开发电脑需能相互访问。请填写电脑的局域网地址，端口为后端实际端口。", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(url, { url = it }, label = { Text("API 地址") }, singleLine = true)
            OutlinedTextField(entry, { entry = it }, label = { Text("门禁入口路径（如已启用）") }, singleLine = true)
            if (BuildConfig.FLAVOR == "dev") Text("当前为 dev 测试环境", style = MaterialTheme.typography.labelMedium)
        }
    }, confirmButton = {
        TextButton(onClick = {
            try {
                require(url.startsWith("https://") || (BuildConfig.FLAVOR == "dev" && url.startsWith("http://"))) { "地址格式不正确" }
                api.baseUrl = url
                api.gateEntry = entry
                scope.launch {
                    try { if (entry.isNotBlank()) api.openGate(); api.get("api/home"); connected(); snackbar.showSnackbar("服务连接成功") }
                    catch (e: Exception) { snackbar.showSnackbar(e.message ?: "连接失败") }
                }
                close()
            } catch (e: Exception) { scope.launch { snackbar.showSnackbar(e.message ?: "地址错误") } }
        }) { Text("保存并连接") }
    }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
}
