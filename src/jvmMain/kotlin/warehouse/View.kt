package warehouse

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress

private const val PORT = 8000

// Browsers refuse a module or a WebAssembly file that does not come with its exact type.
private val CONTENT_TYPES = mapOf(
    "html" to "text/html; charset=utf-8",
    "css" to "text/css",
    "js" to "text/javascript",
    "mjs" to "text/javascript",
    "wasm" to "application/wasm",
)

/** Serves the page, on this computer only, until the program is stopped. The folder is given by the Gradle task. */
fun main(args: Array<String>) {
    val folder = File(args.single()).canonicalFile
    val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), PORT), 0)
    server.createContext("/") { exchange ->
        val file = File(folder, exchange.requestURI.path.ifEndsWithSlash("index.html")).canonicalFile
        val type = CONTENT_TYPES[file.extension]
        exchange.use {
            if (type != null && file.startsWith(folder) && file.isFile) {
                exchange.responseHeaders["Content-Type"] = type
                exchange.responseHeaders["Cache-Control"] = "no-cache"
                exchange.sendResponseHeaders(200, file.length())
                file.inputStream().use { it.copyTo(exchange.responseBody) }
            } else {
                exchange.sendResponseHeaders(404, -1)
            }
        }
    }
    server.start()
    println("Open http://localhost:$PORT (Ctrl+C to stop)")
}

private fun String.ifEndsWithSlash(name: String) = if (endsWith("/")) this + name else this
