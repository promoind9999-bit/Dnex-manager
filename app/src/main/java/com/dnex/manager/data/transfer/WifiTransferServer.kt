package com.dnex.manager.data.transfer

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class TransferServerState(
    val isRunning: Boolean = false,
    val url: String = "",
    val ipAddress: String = "",
    val port: Int = 8080,
    val pin: String = "",
    val transferCount: Int = 0,
    val error: String? = null
)

/**
 * Pure-Kotlin lightweight HTTP/1.1 wireless file transfer server with an embedded
 * responsive dark/gold web UI, directory browsing, uploads, downloads, mkdir, delete,
 * and optional 4-digit PIN protection.
 */
object WifiTransferServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var rootDir: File = File("/")

    private val _state = MutableStateFlow(TransferServerState())
    val state: StateFlow<TransferServerState> = _state.asStateFlow()

    fun start(root: File, port: Int = 8080, pin: String = "") {
        stop()
        rootDir = root
        val ip = findLocalIpAddress() ?: "127.0.0.1"
        val cleanPin = pin.trim().take(4)

        try {
            val socket = ServerSocket(port)
            serverSocket = socket
            val actualPort = socket.localPort
            _state.value = TransferServerState(
                isRunning = true,
                ipAddress = ip,
                port = actualPort,
                url = "http://$ip:$actualPort",
                pin = cleanPin,
                transferCount = 0,
                error = null
            )

            acceptJob = scope.launch {
                while (!socket.isClosed) {
                    try {
                        val client = socket.accept()
                        launch { handleClient(client, cleanPin) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            _state.value = TransferServerState(
                isRunning = false,
                error = e.message ?: "Unable to start transfer server on port $port"
            )
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        _state.update { it.copy(isRunning = false) }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun findLocalIpAddress(): String? {
        return try {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.filter { it.isUp && !it.isLoopback }
                ?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
        } catch (_: Exception) {
            null
        }
    }

    private fun handleClient(socket: Socket, requiredPin: String) {
        socket.use { s ->
            s.soTimeout = 30_000
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())

            val requestLine = readLineAscii(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val fullTarget = parts[1]

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLineAscii(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] =
                        line.substring(colon + 1).trim()
                }
            }

            val qIdx = fullTarget.indexOf('?')
            val path = if (qIdx >= 0) fullTarget.substring(0, qIdx) else fullTarget
            val query = parseQuery(if (qIdx >= 0) fullTarget.substring(qIdx + 1) else "")

            if (path == "/" || path == "/index.html") {
                val html = buildWebUiHtml(requiresPin = requiredPin.isNotEmpty()).toByteArray(StandardCharsets.UTF_8)
                sendResponse(output, "200 OK", "text/html; charset=utf-8", html)
                return
            }

            if (requiredPin.isNotEmpty()) {
                val providedPin = headers["x-dnex-pin"] ?: query["pin"] ?: ""
                if (providedPin != requiredPin) {
                    sendJson(output, "401 Unauthorized", JSONObject().put("error", "Invalid PIN").toString())
                    return
                }
            }

            when {
                method == "GET" && path == "/api/files" -> {
                    val rel = query["path"].orEmpty()
                    val dir = resolveSafeFile(rel)
                    if (dir == null || !dir.exists() || !dir.isDirectory) {
                        sendJson(output, "404 Not Found", JSONObject().put("error", "Folder not found").toString())
                        return
                    }
                    val list = dir.listFiles().orEmpty()
                        .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
                    val items = JSONArray()
                    list.forEach { f ->
                        val childRel = f.toRelativeString(rootDir).replace('\\', '/')
                        items.put(
                            JSONObject().apply {
                                put("name", f.name)
                                put("path", childRel)
                                put("isDir", f.isDirectory)
                                put("size", if (f.isDirectory) 0L else f.length())
                                put("modified", f.lastModified())
                            }
                        )
                    }
                    val payload = JSONObject()
                        .put("current", dir.toRelativeString(rootDir).replace('\\', '/').let { if (it == ".") "" else it })
                        .put("items", items)
                    sendJson(output, "200 OK", payload.toString())
                }

                method == "GET" && path == "/api/download" -> {
                    val target = resolveSafeFile(query["path"].orEmpty())
                    if (target == null || !target.exists() || !target.isFile) {
                        sendJson(output, "404 Not Found", JSONObject().put("error", "File not found").toString())
                        return
                    }
                    val header = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: application/octet-stream\r\n")
                        append("Content-Disposition: attachment; filename=\"${target.name.replace("\"", "")}\"\r\n")
                        append("Content-Length: ${target.length()}\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    output.write(header.toByteArray(StandardCharsets.US_ASCII))
                    FileInputStream(target).use { it.copyTo(output, 16 * 1024) }
                    output.flush()
                    _state.update { it.copy(transferCount = it.transferCount + 1) }
                }

                method == "POST" && path == "/api/upload" -> {
                    val relDir = query["path"].orEmpty()
                    val fileName = query["name"].orEmpty().substringAfterLast('/').substringAfterLast('\\')
                    val destDir = resolveSafeFile(relDir)
                    if (destDir == null || !destDir.isDirectory || fileName.isBlank()) {
                        sendJson(output, "400 Bad Request", JSONObject().put("error", "Invalid upload target").toString())
                        return
                    }
                    val contentLen = headers["content-length"]?.toLongOrNull() ?: 0L
                    val outFile = File(destDir, fileName)
                    FileOutputStream(outFile).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        var remaining = contentLen
                        while (remaining > 0L) {
                            val toRead = minOf(remaining, buffer.size.toLong()).toInt()
                            val read = input.read(buffer, 0, toRead)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            remaining -= read
                        }
                    }
                    _state.update { it.copy(transferCount = it.transferCount + 1) }
                    sendJson(output, "200 OK", JSONObject().put("ok", true).put("name", fileName).toString())
                }

                method == "POST" && path == "/api/mkdir" -> {
                    val relDir = query["path"].orEmpty()
                    val name = query["name"].orEmpty().trim()
                    val parent = resolveSafeFile(relDir)
                    if (parent == null || name.isBlank() || name.contains('/') || name.contains("..")) {
                        sendJson(output, "400 Bad Request", JSONObject().put("error", "Invalid folder name").toString())
                        return
                    }
                    val ok = File(parent, name).mkdirs()
                    sendJson(output, "200 OK", JSONObject().put("ok", ok).toString())
                }

                method == "POST" && path == "/api/delete" -> {
                    val target = resolveSafeFile(query["path"].orEmpty())
                    if (target == null || !target.exists() || target.canonicalPath == rootDir.canonicalPath) {
                        sendJson(output, "400 Bad Request", JSONObject().put("error", "Cannot delete").toString())
                        return
                    }
                    val ok = target.deleteRecursively()
                    sendJson(output, "200 OK", JSONObject().put("ok", ok).toString())
                }

                else -> {
                    sendJson(output, "404 Not Found", JSONObject().put("error", "Not found").toString())
                }
            }
        }
    }

    private fun resolveSafeFile(relative: String): File? {
        return try {
            val clean = relative.trim().trimStart('/').replace('\\', '/')
            val canonicalRoot = rootDir.canonicalFile
            val candidate = if (clean.isEmpty()) canonicalRoot else File(canonicalRoot, clean).canonicalFile
            val prefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separator
            if (candidate.path == canonicalRoot.path || candidate.path.startsWith(prefix)) candidate else null
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQuery(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun readLineAscii(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toString("US-ASCII")
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val end = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, end, StandardCharsets.US_ASCII)
            }
            out.write(b)
            prev = b
        }
    }

    private fun sendJson(output: OutputStream, status: String, body: String) {
        sendResponse(output, status, "application/json; charset=utf-8", body.toByteArray(StandardCharsets.UTF_8))
    }

    private fun sendResponse(output: OutputStream, status: String, contentType: String, body: ByteArray) {
        val header = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(StandardCharsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private fun buildWebUiHtml(requiresPin: Boolean): String = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>DNEX Manager · Wireless Transfer</title>
<style>
  :root{--bg:#0b0d12;--card:#121620;--line:#272e40;--gold:#d4af37;--txt:#f5f3ed;--mut:#9aa3b2}
  *{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--txt);font-family:system-ui,-apple-system,sans-serif;padding:20px}
  .wrap{max-width:860px;margin:0 auto}.top{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:18px}
  h1{margin:0;font-size:22px}.badge{background:#241e0e;color:var(--gold);padding:4px 10px;border-radius:99px;font-size:11px;font-weight:700;border:1px solid #d4af3744}
  .bar{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px}.btn{background:var(--card);border:1px solid var(--line);color:var(--txt);padding:9px 14px;border-radius:10px;cursor:pointer;font-weight:600}
  .btn.pri{background:var(--gold);color:#0b0d12;border-color:var(--gold)}.card{background:var(--card);border:1px solid var(--line);border-radius:14px;overflow:hidden}
  .row{display:flex;align-items:center;justify-content:space-between;padding:12px 14px;border-bottom:1px solid var(--line);gap:10px}
  .row:last-child{border-bottom:0}.name{font-weight:500;word-break:break-all;cursor:pointer}.meta{color:var(--mut);font-size:12px}
  input[type=file]{display:none}#crumb{color:var(--mut);font-size:13px;margin-bottom:10px}
  .pinbox{margin:40px auto;max-width:340px;background:var(--card);border:1px solid var(--line);padding:24px;border-radius:16px;text-align:center}
  input.txt{width:100%;padding:11px;border-radius:10px;border:1px solid var(--line);background:#0b0d12;color:var(--txt);margin:10px 0}
</style>
</head>
<body>
<div class="wrap">
  <div class="top">
    <div><h1>DNEX Manager <span class="badge">WI-FI TRANSFER</span></h1></div>
    <div class="bar">
      <button class="btn" onclick="goUp()">↑ Up</button>
      <button class="btn" onclick="mkFolder()">+ Folder</button>
      <label class="btn pri">↑ Upload File<input type="file" id="up" onchange="uploadFile(this.files[0])"></label>
    </div>
  </div>
  <div id="pinGate" style="display:${if (requiresPin) "block" else "none"}" class="pinbox">
    <h3>Enter 4-digit PIN</h3>
    <input id="pinIn" class="txt" type="password" placeholder="PIN" maxlength="4">
    <button class="btn pri" style="width:100%" onclick="savePin()">Unlock</button>
  </div>
  <div id="browser" style="display:${if (requiresPin) "none" else "block"}">
    <div id="crumb">/</div>
    <div class="card" id="list"></div>
  </div>
</div>
<script>
let cwd="", pin="";
function hdr(){return pin?{"X-DNEX-PIN":pin}:{}}
function fmt(b){if(!b)return"—";const u=["B","KB","MB","GB"];let i=0;while(b>=1024&&i<3){b/=1024;i++}return b.toFixed(i?1:0)+" "+u[i]}
function savePin(){pin=document.getElementById("pinIn").value;load("")}
async function load(p){
  const r=await fetch("/api/files?path="+encodeURIComponent(p),{headers:hdr()});
  if(r.status===401){document.getElementById("pinGate").style.display="block";document.getElementById("browser").style.display="none";return}
  const d=await r.json();cwd=d.current||"";
  document.getElementById("pinGate").style.display="none";document.getElementById("browser").style.display="block";
  document.getElementById("crumb").textContent="/"+cwd;
  const el=document.getElementById("list");el.innerHTML="";
  if(!d.items.length){el.innerHTML='<div class="row meta">Empty folder</div>';return}
  d.items.forEach(it=>{
    const row=document.createElement("div");row.className="row";
    const safe=it.path.replace(/'/g,"\\'");
    const action=it.isDir?`<button class="btn" onclick="load('§{safe}')">Open</button>`:`<a class="btn" href="/api/download?path=§{encodeURIComponent(it.path)}&pin=§{encodeURIComponent(pin)}">Download</a>`;
    row.innerHTML=`<div><div class="name">§{it.isDir?"📁 ":"📄 "}§{it.name}</div><div class="meta">§{it.isDir?"Folder":fmt(it.size)}</div></div>
    <div style="display:flex;gap:6px">§{action}<button class="btn" onclick="delItem('§{safe}')">Delete</button></div>`;
    if(it.isDir)row.querySelector(".name").onclick=()=>load(it.path);
    el.appendChild(row);
  });
}
function goUp(){if(!cwd)return;const p=cwd.split("/").slice(0,-1).join("/");load(p)}
async function mkFolder(){const n=prompt("New folder name:");if(!n)return;await fetch("/api/mkdir?path="+encodeURIComponent(cwd)+"&name="+encodeURIComponent(n),{method:"POST",headers:hdr()});load(cwd)}
async function delItem(p){if(!confirm("Delete "+p+"?"))return;await fetch("/api/delete?path="+encodeURIComponent(p),{method:"POST",headers:hdr()});load(cwd)}
async function uploadFile(f){if(!f)return;await fetch("/api/upload?path="+encodeURIComponent(cwd)+"&name="+encodeURIComponent(f.name),{method:"POST",headers:hdr(),body:f});document.getElementById("up").value="";load(cwd)}
${if (requiresPin) "" else "load('');"}
</script>
</body>
</html>
""".trimIndent().replace("§", "$")
}
