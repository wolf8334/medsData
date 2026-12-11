package com.medsdata.android

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL
import java.net.URLEncoder

internal fun JSONObject.str(key: String) = optString(key).takeUnless { it == "null" } ?: ""
internal fun JSONObject.num(key: String) = optDouble(key, 0.0)
internal fun JSONObject.long(key: String) = optLong(key, 0L)
internal fun JSONObject.obj(key: String) = optJSONObject(key) ?: JSONObject()
internal fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
internal fun JSONObject.array(key: String) = optJSONArray(key)?.objects().orEmpty()
internal fun query(value: String) = URLEncoder.encode(value, "UTF-8")
internal fun serverUrl(value: String): URL = try {
    URL(value.trim()).also {
        require(it.protocol == "http" || it.protocol == "https") { "地址须以 http:// 或 https:// 开头" }
        require(it.host.isNotBlank()) { "请填写服务器地址" }
    }
} catch (_: MalformedURLException) {
    throw IllegalArgumentException("地址须以 http:// 或 https:// 开头")
}

internal class Api(context: Context) {
    private val prefs = context.getSharedPreferences("server", Context.MODE_PRIVATE)
    val hasSavedBaseUrl: Boolean get() = prefs.contains("base_url")
    var baseUrl: String
        get() = prefs.getString("base_url", BuildConfig.API_BASE_URL) ?: BuildConfig.API_BASE_URL
        set(value) { prefs.edit().putString("base_url", value.trim().trimEnd('/') + "/").apply() }
    var gateEntry: String
        get() = prefs.getString("gate_entry", BuildConfig.GATE_ENTRY) ?: BuildConfig.GATE_ENTRY
        set(value) { prefs.edit().putString("gate_entry", value.trim().trim('/')).apply() }

    init { CookieHandler.setDefault(CookieManager(null, CookiePolicy.ACCEPT_ALL)) }

    suspend fun openGate() = withContext(Dispatchers.IO) {
        if (gateEntry.isBlank()) throw IllegalArgumentException("请先填写门禁入口路径")
        raw("GET", gateEntry, null, expectJson = false)
    }

    suspend fun get(path: String): Any? = request("GET", path)
    suspend fun post(path: String, body: JSONObject = JSONObject()): Any? = request("POST", path, body)
    suspend fun put(path: String, body: JSONObject): Any? = request("PUT", path, body)
    suspend fun delete(path: String): Any? = request("DELETE", path)

    private suspend fun request(method: String, path: String, body: JSONObject? = null): Any? = withContext(Dispatchers.IO) {
        val bodyText = try { raw(method, path.removePrefix("/"), body, true) }
        catch (e: IllegalStateException) {
            if (!e.message.orEmpty().startsWith("接口返回 404") || gateEntry.isBlank()) throw e
            raw("GET", gateEntry, null, false)
            raw(method, path.removePrefix("/"), body, true)
        }
        val result = JSONObject(bodyText)
        if (result.optInt("code", -1) != 0) throw IllegalStateException(result.str("message").ifBlank { "请求失败" })
        result.opt("data").takeUnless { it == JSONObject.NULL }
    }

    private fun raw(method: String, path: String, body: JSONObject?, expectJson: Boolean): String {
        val root = baseUrl
        serverUrl(root)
        val connection = URL(root + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = !expectJson
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            if (code == 404 && !expectJson) throw IllegalStateException("门禁入口不存在，请检查路径")
            val text = (if (code >= 400) connection.errorStream else connection.inputStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code == 404 && text.isBlank()) throw IllegalStateException("接口返回 404；若后端启用门禁，请在设置中打开入口")
            if (code !in 200..299) throw IllegalStateException("服务器返回 HTTP $code：${text.take(120)}")
            return text
        } finally { connection.disconnect() }
    }
}
