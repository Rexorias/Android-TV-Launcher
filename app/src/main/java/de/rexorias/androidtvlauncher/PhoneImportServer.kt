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

    data class Session(val url: String, val pin: String)

    @Synchronized fun start(): Session {
        stop()
        val socket = ServerSocket(0, 8, java.net.InetAddress.getByName("0.0.0.0"))
        server = socket
        val secret = buildString { repeat(32) { append("0123456789abcdef"[random.nextInt(16)]) } }
        val pin = "%06d".format(random.nextInt(1_000_000))
        token = secret; active = true; accepted = false
        workers.execute {
            while (active) try { val client = socket.accept(); workers.execute { handle(client, secret, pin) } }
            catch (_: Exception) { if (active) stop() }
        }
        val ip = localIpv4() ?: run { stop(); throw IllegalStateException("Keine lokale WLAN-IP gefunden.") }
        return Session("http://$ip:${socket.localPort}/?t=$secret", pin)
    }

    @Synchronized fun stop() { active = false; token = null; try { server?.close() } catch (_: Exception) {}; server = null }

    private fun handle(client: Socket, secret: String, pin: String) {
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
            if (headers["x-pairing-pin"] != pin) { respond(output, 403, "Forbidden", "PIN falsch"); return }
            val length = headers["content-length"]?.toLongOrNull()
            if (length == null || length !in 1..12_000_000) { respond(output, 413, "Payload Too Large", "Bild zu groß oder ungültig"); return }
            val bytes = ByteArray(length.toInt()); var offset = 0
            while (offset < bytes.size) { val count = input.read(bytes, offset, bytes.size-offset); if (count < 0) { respond(output, 400, "Bad Request", "Upload unvollständig"); return }; offset += count }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth < 2 || bounds.outHeight < 2 || bounds.outWidth.toLong()*bounds.outHeight > 40000000L) { respond(output, 415, "Unsupported Media Type", "Ungültiges Bild"); return }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: run { respond(output, 415, "Unsupported Media Type", "Bild nicht lesbar"); return }
            val file = File(app.filesDir, "personal-wallpaper-${System.currentTimeMillis()}.jpg")
            try { file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) } } catch (_: Exception) { bitmap.recycle(); respond(output, 500, "Internal Server Error", "Speichern fehlgeschlagen"); return }
            bitmap.recycle(); accepted = true
            respond(output, 200, "OK", "Foto wurde übertragen. Du kannst diese Seite schließen.")
            onPhotoReceived(file); stop()
        }
    }

    private fun page() = """<!doctype html><html lang="de"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"><title>TV-Fotoimport</title><style>body{font:16px system-ui;background:#10151d;color:#f4f7fa;padding:20px}p{color:#b7c4d0}button{padding:12px 16px;border:0;border-radius:10px;margin:8px 4px}canvas{width:100%;aspect-ratio:16/9;background:#263747;border-radius:12px;touch-action:none}input{font:inherit;max-width:100%}</style><h2>Foto für den Fernseher</h2><p>Foto auswählen, Ausschnitt mit einem Finger verschieben und mit zwei Fingern zoomen.</p><input id="f" type="file" accept="image/*"><canvas id="c" width="1280" height="720"></canvas><p><button id="less">−</button><button id="more">+</button><button id="reset">Zurücksetzen</button></p><p>PIN vom Fernseher: <input id="pin" inputmode="numeric" maxlength="6"></p><button id="send" disabled>Übernehmen</button><p id="msg">Noch kein Foto ausgewählt.</p><script>
const q=new URLSearchParams(location.search),t=q.get("t"),c=document.getElementById("c"),x=c.getContext("2d"),f=document.getElementById("f"),send=document.getElementById("send");let im=null,z=1,b=1,dx=0,dy=0,pts={},last=null,dist=0,z0=1;
function draw(){x.fillStyle="#17212b";x.fillRect(0,0,1280,720);if(im){let s=b*z,w=im.width*s,h=im.height*s;x.drawImage(im,(1280-w)/2+dx,(720-h)/2+dy,w,h)}}
function reset(){if(!im)return;b=Math.max(1280/im.width,720/im.height);z=1;dx=dy=0;draw()}
f.onchange=()=>{let file=f.files[0];if(!file)return;if(file.size>20000000){alert("Bitte ein Foto unter 20 MB wählen.");return}let u=URL.createObjectURL(file);im=new Image();im.onload=()=>{reset();send.disabled=false;document.getElementById("msg").textContent="Vorschau bereit.";URL.revokeObjectURL(u)};im.src=u};
function pos(e){let r=c.getBoundingClientRect();return{x:(e.clientX-r.left)*1280/r.width,y:(e.clientY-r.top)*720/r.height}}
c.onpointerdown=e=>{c.setPointerCapture(e.pointerId);pts[e.pointerId]=pos(e);last=pos(e);let a=Object.values(pts);if(a.length===2){dist=Math.hypot(a[0].x-a[1].x,a[0].y-a[1].y);z0=z}};
c.onpointermove=e=>{if(!pts[e.pointerId])return;let p=pos(e),a=Object.values(pts);if(a.length===1&&last){dx+=p.x-last.x;dy+=p.y-last.y}else if(a.length===2){pts[e.pointerId]=p;a=Object.values(pts);let d=Math.hypot(a[0].x-a[1].x,a[0].y-a[1].y);if(dist)z=Math.max(1,Math.min(5,z0*d/dist))}pts[e.pointerId]=p;last=p;draw()};
c.onpointerup=c.onpointercancel=e=>{delete pts[e.pointerId];last=Object.values(pts)[0]||null;dist=0};
document.getElementById("more").onclick=()=>{z=Math.min(5,z*1.15);draw()};document.getElementById("less").onclick=()=>{z=Math.max(1,z/1.15);draw()};document.getElementById("reset").onclick=reset;
send.onclick=()=>{let pin=document.getElementById("pin").value.trim();if(!/^\\d{6}$/.test(pin)){alert("Bitte sechsstellige PIN eingeben.");return}send.disabled=true;document.getElementById("msg").textContent="Übertragung läuft …";c.toBlob(async blob=>{try{let r=await fetch("/upload?t="+encodeURIComponent(t),{method:"POST",headers:{"Content-Type":"image/jpeg","X-Pairing-Pin":pin},body:blob});document.getElementById("msg").textContent=await r.text()}catch(e){document.getElementById("msg").textContent="Übertragung fehlgeschlagen.";send.disabled=false}},"image/jpeg",.9)};</script></html>"""

    private fun respond(out: BufferedOutputStream, code: Int, reason: String, body: String, type: String = "text/plain; charset=utf-8") {
        val bytes = body.toByteArray(Charsets.UTF_8)
        out.write("HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n".toByteArray(Charsets.US_ASCII)); out.write(bytes); out.flush()
    }
    private fun localIpv4(): String? = try { Collections.list(NetworkInterface.getNetworkInterfaces()).asSequence().filter { it.isUp && !it.isLoopback }.flatMap { Collections.list(it.inetAddresses).asSequence() }.filterIsInstance<Inet4Address>().firstOrNull { !it.isLoopbackAddress && !it.hostAddress.orEmpty().startsWith("169.254.") }?.hostAddress } catch (_: Exception) { null }
}