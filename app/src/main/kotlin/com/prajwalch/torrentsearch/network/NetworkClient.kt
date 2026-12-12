package com.prajwalch.torrentsearch.network
import java.net.URI
import java.net.HttpURLConnection
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
/** Liquid Cast transport adapter for the upstream provider API. No challenge bypass. */
class NetworkClient(private val hosts: Set<String>, private val fixture: ((String, String?) -> String)? = null) {
    suspend fun getText(url: String, headers: Map<String,String> = emptyMap()): String = request(url, null, headers)
    suspend fun getJson(url: String, headers: Map<String,String> = emptyMap()): JsonElement? = Json.parseToJsonElement(getText(url, headers))
    suspend fun postJson(url: String, payload: JsonElement): JsonElement? = Json.parseToJsonElement(request(url, payload.toString(), emptyMap()))
    private fun checked(url: String): URI {
        val u = URI(url)
        require(u.scheme == "https" && u.host?.lowercase() in hosts && u.userInfo == null && u.port in listOf(-1,443) && u.fragment == null) { "Unexpected provider URL" }
        return u
    }
    private suspend fun request(url: String, payload: String?, headers: Map<String,String>): String = withContext(Dispatchers.IO) {
        var uri = checked(url)
        fixture?.let { return@withContext it(url,payload) }
        repeat(4) {
            val c = uri.toURL().openConnection() as HttpURLConnection
            try {
                c.instanceFollowRedirects = false
                c.connectTimeout = 10000
                c.readTimeout = 15000
                c.setRequestProperty("User-Agent","LiquidCast/4.7 TorrentSearch")
                c.setRequestProperty("Accept","application/json,text/html,*/*")
                headers.forEach { (k,v) -> c.setRequestProperty(k,v) }
                if(payload != null) {
                    c.requestMethod = "POST"
                    c.doOutput = true
                    c.setRequestProperty("Content-Type","application/json; charset=utf-8")
                    c.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                }
                val code = c.responseCode
                if(code in 300..399 && payload == null) {
                    uri = checked(uri.resolve(c.getHeaderField("Location") ?: throw IOException("Missing redirect")).toString())
                } else {
                    if(code !in 200..299 || c.getHeaderField("cf-mitigated") == "challenge") throw IOException("Provider HTTP $code")
                    val data = c.inputStream.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while(true) {
                            val n = input.read(buffer)
                            if(n < 0) break
                            if(out.size()+n > 4_000_000) throw IOException("Provider response too large")
                            out.write(buffer,0,n)
                        }
                        out.toByteArray()
                    }
                    return@withContext data.toString(Charsets.UTF_8)
                }
            } finally { c.disconnect() }
        }
        throw IOException("Too many redirects")
    }
}
