package com.galaxyn.browser

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.zip.ZipInputStream

internal data class ZipContentScript(
    val matches: List<String>,
    val jsFiles: List<String>,
    val cssFiles: List<String>
)

internal data class ZipExtensionItem(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val baseDirPath: String,
    val popupPath: String,
    val contentScripts: List<ZipContentScript>
)

internal object GalaxynZipStore {
    private const val PREF = "galaxyn_zip_exts"

    fun loadAll(context: Context): List<ZipExtensionItem> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("items", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<ZipExtensionItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val csArr = o.optJSONArray("cs") ?: JSONArray()
            val csList = mutableListOf<ZipContentScript>()
            for (j in 0 until csArr.length()) {
                val c = csArr.optJSONObject(j) ?: continue
                csList.add(
                    ZipContentScript(
                        matches = jsonToList(c.optJSONArray("matches")),
                        jsFiles = jsonToList(c.optJSONArray("js")),
                        cssFiles = jsonToList(c.optJSONArray("css"))
                    )
                )
            }
            list.add(
                ZipExtensionItem(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    version = o.optString("version"),
                    description = o.optString("desc"),
                    baseDirPath = o.optString("dir"),
                    popupPath = o.optString("popup"),
                    contentScripts = csList
                )
            )
        }
        return list
    }

    private fun saveAll(context: Context, items: List<ZipExtensionItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            val csArr = JSONArray()
            item.contentScripts.forEach { cs ->
                csArr.put(
                    JSONObject()
                        .put("matches", JSONArray(cs.matches))
                        .put("js", JSONArray(cs.jsFiles))
                        .put("css", JSONArray(cs.cssFiles))
                )
            }
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("name", item.name)
                    .put("version", item.version)
                    .put("desc", item.description)
                    .put("dir", item.baseDirPath)
                    .put("popup", item.popupPath)
                    .put("cs", csArr)
            )
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("items", arr.toString()).apply()
    }

    fun installZip(context: Context, uri: Uri): ZipExtensionItem? {
        val id = "zip_${System.currentTimeMillis()}"
        val destDir = File(context.filesDir, "zip_ext/$id").apply { mkdirs() }
        val destCanon = destDir.canonicalPath + File.separator

        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(destDir, entry.name)
                    if (outFile.canonicalPath.startsWith(destCanon)) {
                        if (entry.isDirectory) outFile.mkdirs()
                        else {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().use { zis.copyTo(it) }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: return null

        val manifestFile = File(destDir, "manifest.json").takeIf { it.exists() }
            ?: destDir.walkTopDown().firstOrNull { it.name == "manifest.json" }
            ?: return null
        val baseDir = manifestFile.parentFile ?: destDir
        val json = JSONObject(manifestFile.readText())

        val popupRaw = json.optJSONObject("action")?.optString("default_popup")
            ?.ifBlank { null }
            ?: json.optJSONObject("browser_action")?.optString("default_popup")
            ?: ""
        val popupPath = popupRaw.trimStart('/')

        val csArr = json.optJSONArray("content_scripts") ?: JSONArray()
        val scripts = mutableListOf<ZipContentScript>()
        for (i in 0 until csArr.length()) {
            val c = csArr.optJSONObject(i) ?: continue
            scripts.add(
                ZipContentScript(
                    matches = jsonToList(c.optJSONArray("matches")),
                    jsFiles = jsonToList(c.optJSONArray("js")),
                    cssFiles = jsonToList(c.optJSONArray("css"))
                )
            )
        }

        val item = ZipExtensionItem(
            id = id,
            name = json.optString("name", "Extensión ZIP").ifBlank { "Extensión ZIP" },
            version = json.optString("version", "1.0"),
            description = json.optString("description", "Extensión local .zip"),
            baseDirPath = baseDir.absolutePath,
            popupPath = popupPath,
            contentScripts = scripts
        )
        val updated = loadAll(context).toMutableList().apply { add(0, item) }
        saveAll(context, updated)
        return item
    }

    fun removeZip(context: Context, id: String): List<ZipExtensionItem> {
        val current = loadAll(context)
        current.firstOrNull { it.id == id }?.let { File(it.baseDirPath).deleteRecursively() }
        val filtered = current.filterNot { it.id == id }
        saveAll(context, filtered)
        return filtered
    }

    fun collectScriptsForUrl(context: Context, url: String): Pair<List<String>, List<String>> {
        val cssOut = mutableListOf<String>()
        val jsOut = mutableListOf<String>()
        loadAll(context).forEach { ext ->
            val base = File(ext.baseDirPath)
            ext.contentScripts.forEach { cs ->
                if (cs.matches.any { patternMatches(it, url) }) {
                    cs.cssFiles.forEach { rel ->
                        val f = File(base, rel.trimStart('/'))
                        if (f.exists()) cssOut.add(f.readText())
                    }
                    cs.jsFiles.forEach { rel ->
                        val f = File(base, rel.trimStart('/'))
                        if (f.exists()) jsOut.add(f.readText())
                    }
                }
            }
        }
        return Pair(cssOut, jsOut)
    }

    private fun patternMatches(pattern: String, url: String): Boolean {
        if (pattern == "<all_urls>") return url.startsWith("http")
        val regexStr = "^" + Regex.escape(pattern).replace("\\*", ".*") + "$"
        return try { Regex(regexStr).containsMatchIn(url) } catch (_: Exception) { false }
    }

    private fun jsonToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }
}

internal object ZipPopupServer {
    private var serverSocket: ServerSocket? = null

    fun startForExtension(ext: ZipExtensionItem, activeUrl: String, activeTitle: String): String {
        stop()
        val socket = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        val port = socket.localPort
        val baseDir = File(ext.baseDirPath)
        val baseCanon = baseDir.canonicalPath + File.separator

        Thread {
            while (!socket.isClosed) {
                try {
                    val client = socket.accept()
                    Thread {
                        client.use { s ->
                            val reader = s.getInputStream().bufferedReader()
                            val reqLine = reader.readLine() ?: return@Thread
                            val rawPath = reqLine.split(" ").getOrNull(1)?.substringBefore("?")?.trimStart('/') ?: ext.popupPath
                            val cleanPath = URLDecoder.decode(rawPath, "UTF-8").ifBlank { ext.popupPath }
                            val target = File(baseDir, cleanPath)
                            val out = s.getOutputStream()
                            if (!target.exists() || !target.isFile || !target.canonicalPath.startsWith(baseCanon)) {
                                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray())
                                return@Thread
                            }
                            val mime = guessMime(target.name)
                            val bodyBytes = if (mime.startsWith("text/html")) {
                                injectShim(target.readText(), ext, activeUrl, activeTitle).toByteArray(Charsets.UTF_8)
                            } else {
                                target.readBytes()
                            }
                            val header = "HTTP/1.1 200 OK\r\nContent-Type: $mime\r\nContent-Length: ${bodyBytes.size}\r\nConnection: close\r\n\r\n"
                            out.write(header.toByteArray(Charsets.US_ASCII))
                            out.write(bodyBytes)
                            out.flush()
                        }
                    }.start()
                } catch (_: Exception) {
                    break
                }
            }
        }.apply { isDaemon = true; start() }

        return "http://127.0.0.1:$port/${ext.popupPath}"
    }

    fun stop() {
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
    }

    private fun injectShim(html: String, ext: ZipExtensionItem, activeUrl: String, activeTitle: String): String {
        val safeUrl = JSONObject.quote(activeUrl)
        val safeTitle = JSONObject.quote(activeTitle)
        val safeName = JSONObject.quote(ext.name)
        val shim = """
            <script>
            (function(){
              var tabs=[{id:1,active:true,url:$safeUrl,title:$safeTitle}];
              var storageApi={
                get:function(k,cb){
                  var res={};
                  var keys=Array.isArray(k)?k:(typeof k==='string'?[k]:Object.keys(k||{}));
                  keys.forEach(function(key){try{var v=localStorage.getItem('gz_'+key);if(v!==null)res[key]=JSON.parse(v);}catch(e){}});
                  if(cb)cb(res);return Promise.resolve(res);
                },
                set:function(obj,cb){
                  Object.keys(obj||{}).forEach(function(k){try{localStorage.setItem('gz_'+k,JSON.stringify(obj[k]));}catch(e){}});
                  if(cb)cb();return Promise.resolve();
                }
              };
              var api={
                tabs:{query:function(q,cb){if(cb)cb(tabs);return Promise.resolve(tabs);}},
                storage:{local:storageApi,sync:storageApi},
                runtime:{getManifest:function(){return {name:$safeName,version:"${ext.version}"};},id:"${ext.id}"}
              };
              window.chrome=window.chrome||api;
              window.browser=window.browser||api;
            })();
            </script>
        """.trimIndent()
        return if (html.contains("<head>", ignoreCase = true)) {
            html.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>$shim")
        } else {
            shim + html
        }
    }

    private fun guessMime(name: String): String = when {
        name.endsWith(".html", true) || name.endsWith(".htm", true) -> "text/html; charset=utf-8"
        name.endsWith(".js", true) -> "application/javascript; charset=utf-8"
        name.endsWith(".css", true) -> "text/css; charset=utf-8"
        name.endsWith(".json", true) -> "application/json; charset=utf-8"
        name.endsWith(".png", true) -> "image/png"
        name.endsWith(".svg", true) -> "image/svg+xml"
        name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) -> "image/jpeg"
        else -> "application/octet-stream"
    }
}
// FIN_GALAXYN_ZIP
