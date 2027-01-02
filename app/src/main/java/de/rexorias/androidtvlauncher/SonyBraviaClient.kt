package de.rexorias.androidtvlauncher

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SonyRemoteInfo(
    val modelName: String?,
    val model: String?,
    val supportedKeys: Set<String>,
    val sleepTimerCode: String?,
    val powerOffCode: String?,
    val actionMenuCode: String?
)

class SonyBraviaClient(
    private val address: String,
    private val preSharedKey: String
) {
    fun getRemoteControllerInfo(): SonyRemoteInfo {
        val systemInfo = postJson(
            "/sony/system",
            JSONObject()
                .put("method", "getSystemInformation")
                .put("params", JSONArray())
                .put("id", 2)
                .put("version", "1.0")
        )
        val systemData = systemInfo.optJSONArray("result")
            ?.optJSONObject(0)
            ?: JSONObject()
        val response = postJson(
            "/sony/system",
            JSONObject()
                .put("method", "getRemoteControllerInfo")
                .put("params", JSONArray())
                .put("id", 1)
                .put("version", "1.0")
        )
        val supported = linkedSetOf<String>()
        var sleepCode: String? = null
        var powerOffCode: String? = null
        var actionMenuCode: String? = null
        fun inspect(value: Any?) {
            when (value) {
                is JSONObject -> {
                    val name = value.optString("name").ifBlank {
                        value.optString("key").ifBlank { value.optString("value") }
                    }
                    val code = value.optString("value").ifBlank {
                        value.optString("irccCode").ifBlank { value.optString("code") }
                    }
                    if (name.isNotBlank()) {
                        supported += name
                        if (name.equals("SleepTimer", ignoreCase = true) ||
                            name.equals("Sleep Timer", ignoreCase = true)
                        ) {
                            sleepCode = code.takeIf { it.isNotBlank() }
                        }
                        if (name.equals("PowerOff", ignoreCase = true) ||
                            name.equals("Power Off", ignoreCase = true) ||
                            name.equals("Sleep", ignoreCase = true)
                        ) {
                            powerOffCode = code.takeIf { it.isNotBlank() }
                        }
                        if (name.equals("ActionMenu", ignoreCase = true) ||
                            name.equals("QuickSettings", ignoreCase = true) ||
                            name.equals("Quick Settings", ignoreCase = true)
                        ) {
                            actionMenuCode = code.takeIf { it.isNotBlank() }
                        }
                    }
                    val keys = value.keys()
                    while (keys.hasNext()) inspect(value.opt(keys.next()))
                }
                is JSONArray -> for (index in 0 until value.length()) inspect(value.opt(index))
            }
        }
        inspect(response.opt("result"))
        return SonyRemoteInfo(
            modelName = systemData.optString("name").takeIf { it.isNotBlank() },
            model = systemData.optString("model").takeIf { it.isNotBlank() },
            supportedKeys = supported,
            sleepTimerCode = sleepCode,
            powerOffCode = powerOffCode,
            actionMenuCode = actionMenuCode
        )
    }

    fun sendIrcc(code: String) {
        require(code.isNotBlank())
        val connection = openConnection("/sony/IRCC")
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "text/xml; charset=UTF-8")
            connection.setRequestProperty("SOAPACTION", "\"urn:schemas-sony-com:service:IRCC:1#X_SendIRCC\"")
            connection.setRequestProperty("X-Auth-PSK", preSharedKey)
            val body = """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:X_SendIRCC xmlns:u="urn:schemas-sony-com:service:IRCC:1"><IRCCCode>$code</IRCCCode></u:X_SendIRCC></s:Body></s:Envelope>"""
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException("Sony IRCC antwortet mit HTTP $status")
            connection.inputStream.use { input -> while (input.read() != -1) { /* drain response */ } }
        } finally {
            connection.disconnect()
        }
    }

    private fun postJson(path: String, body: JSONObject): JSONObject {
        val connection = openConnection(path)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("X-Auth-PSK", preSharedKey)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("Sony IP Control antwortet mit HTTP $status")
            val json = JSONObject(response)
            if (json.has("error")) throw IllegalStateException("Sony meldet einen API-Fehler: ${json.opt("error")}")
            return json
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(path: String): HttpURLConnection {
        val host = address.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        require(host.isNotBlank() && !host.contains('/'))
        return (URL("http://$host$path").openConnection() as HttpURLConnection).apply {
            connectTimeout = 3500
            readTimeout = 4500
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json, text/xml")
        }
    }
}
