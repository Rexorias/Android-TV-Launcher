package de.rexorias.androidtvlauncher

import android.content.Context
import android.graphics.BitmapFactory
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.Executors

class PhoneImportServer(context: Context, private val onPhotoReceived: (File) -> Unit) {
    private val app = context.applicationContext
    private val workers = Executors.newCachedThreadPool()
    private val random = SecureRandom()
    @Volatile private var server: ServerSocket? = null
    @Volatile private var token: String? = null
    @Volatile private var active = false
    @Volatile private var accepted = false

    data class Session(val url: String)

    @Synchronized fun start(): Session {
        stop()
        val socket = ServerSocket(0, 8, java.net.InetAddress.getByName("0.0.0.0"))
        server = socket
        val secret = buildString { repeat(32) { append("0123456789abcdef"[random.nextInt(16)]) } }
        token = secret; active = true; accepted = false
        workers.execute {
            while (active) try { val client = socket.accept(); workers.execute { handle(client, secret) } }
            catch (_: Exception) { if (active) stop() }
        }
        val ip = localIpv4() ?: run { stop(); throw IllegalStateException("Keine lokale WLAN-IP gefunden.") }
        return Session("http://$ip:${socket.localPort}/?t=$secret")
    }

    @Synchronized fun stop() { active = false; token = null; try { server?.close() } catch (_: Exception) {}; server = null }

    private fun handle(client: Socket, secret: String) {
        client.use { s ->
            s.soTimeout = 15000
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())
            val head = StringBuilder()
            var tail = ""
            while (!tail.endsWith("\r\n\r\n") && head.length < 16384) { val n = input.read(); if (n < 0) return; head.append(n.toChar()); tail = (tail + n.toChar()).takeLast(4) }
            if (!tail.endsWith("\r\n\r\n")) { respond(output, 400, "Bad Request", "Ungültige Anfrage"); return }
            val lines = head.toString().split("\r\n")
            val request = lines.firstOrNull().orEmpty().split(" ")
            val method = request.getOrNull(0).orEmpty(); val path = request.getOrNull(1).orEmpty()
            val headers = lines.drop(1).mapNotNull { val i = it.indexOf(":"); if (i > 0) it.substring(0,i).trim().lowercase() to it.substring(i+1).trim() else null }.toMap()
            if (!active || token != secret || !path.contains("t=$secret")) { respond(output, 410, "Gone", "Import-Sitzung abgelaufen"); return }
            if (method == "GET" && path.substringBefore("?") == "/") { respond(output, 200, "OK", page(), "text/html; charset=utf-8"); return }
            if (method != "POST" || path.substringBefore("?") != "/upload") { respond(output, 405, "Method Not Allowed", "Nicht unterstützt"); return }
            if (accepted) { respond(output, 410, "Gone", "Foto bereits übertragen"); return }
            val length = headers["content-length"]?.toLongOrNull()
            if (length == null || length !in 1..(25L * 1024L * 1024L)) { respond(output, 413, "Payload Too Large", "Bild zu groß oder ungültig"); return }
            val bytes = ByteArray(length.toInt()); var offset = 0
            while (offset < bytes.size) { val count = input.read(bytes, offset, bytes.size-offset); if (count < 0) { respond(output, 400, "Bad Request", "Upload unvollständig"); return }; offset += count }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth < 2 || bounds.outHeight < 2 || bounds.outWidth.toLong()*bounds.outHeight > 40000000L) { respond(output, 415, "Unsupported Media Type", "Ungültiges Bild"); return }
            val extension = when (bounds.outMimeType?.lowercase()) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/jpeg" -> "jpg"
                "image/heic" -> "heic"
                "image/heif" -> "heif"
                else -> { respond(output, 415, "Unsupported Media Type", "Unterstützt werden JPEG, PNG, WebP und HEIC/HEIF"); return }
            }
            val file = File(app.filesDir, "personal-wallpaper-${System.currentTimeMillis()}.$extension")
            try { file.outputStream().use { it.write(bytes) } } catch (_: Exception) { respond(output, 500, "Internal Server Error", "Speichern fehlgeschlagen"); return }
            accepted = true
            respond(output, 200, "OK", "Foto wurde übertragen. Du kannst diese Seite schließen.")
            onPhotoReceived(file); stop()
        }
    }

    private fun page() = """<!doctype html><html lang="de"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>TV-Fotoimport</title><style>body{font:16px system-ui;background:#10151d;color:#f4f7fa;padding:20px}p{color:#b7c4d0}button,input{font:inherit}button{padding:12px 16px;border:0;border-radius:10px;margin:12px 4px}input{max-width:100%}.note{font-size:14px;color:#aebdca}</style><h2>Foto für den Fernseher</h2><p>Wähle ein Foto aus. Die Originaldatei wird unverändert übertragen, ohne vorherigen Zuschnitt oder JPEG-Neukomprimierung.</p><input id="f" type="file" accept="image/jpeg,image/png,image/webp,image/heic,image/heif"><p class="note">Unterstützt: JPEG, PNG, WebP und HEIC/HEIF (iPhone). Maximal 20 MB.</p><button id="send" disabled>Originalfoto übertragen</button><p id="msg">Noch kein Foto ausgewählt.</p><script>
const q=new URLSearchParams(location.search),t=q.get("t"),f=document.getElementById("f"),send=document.getElementById("send");let selected=null;
f.onchange=()=>{selected=f.files&&f.files[0];send.disabled=!selected;if(selected){if(selected.size>20*1024*1024){selected=null;send.disabled=true;document.getElementById("msg").textContent="Die Datei ist größer als 20 MB.";return}if(!["image/jpeg","image/png","image/webp","image/heic","image/heif"].includes(selected.type)){selected=null;send.disabled=true;document.getElementById("msg").textContent="Bitte JPEG, PNG, WebP oder HEIC/HEIF auswählen.";return}document.getElementById("msg").textContent=selected.name+" · "+Math.round(selected.size/1024/1024*10)/10+" MB · Original bleibt unverändert."}else{document.getElementById("msg").textContent="Noch kein Foto ausgewählt."}};
send.onclick=async()=>{if(!selected)return;send.disabled=true;document.getElementById("msg").textContent="Originaldatei wird übertragen …";try{let r=await fetch("/upload?t="+encodeURIComponent(t),{method:"POST",headers:{"Content-Type":selected.type},body:selected});document.getElementById("msg").textContent=await r.text()}catch(e){document.getElementById("msg").textContent="Übertragung fehlgeschlagen.";send.disabled=false}};</script></html>"""

    private fun respond(out: BufferedOutputStream, code: Int, reason: String, body: String, type: String = "text/plain; charset=utf-8") {
        val bytes = body.toByteArray(Charsets.UTF_8)
        out.write("HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n".toByteArray(Charsets.US_ASCII)); out.write(bytes); out.flush()
    }
    private fun localIpv4(): String? = try { Collections.list(NetworkInterface.getNetworkInterfaces()).asSequence().filter { it.isUp && !it.isLoopback }.flatMap { Collections.list(it.inetAddresses).asSequence() }.filterIsInstance<Inet4Address>().firstOrNull { !it.isLoopbackAddress && !it.hostAddress.orEmpty().startsWith("169.254.") }?.hostAddress } catch (_: Exception) { null }
}