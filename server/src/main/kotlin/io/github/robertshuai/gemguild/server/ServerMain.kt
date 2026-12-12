package io.github.robertshuai.gemguild.server

import io.github.robertshuai.gemguild.lan.GameServer
import io.ktor.server.http.content.staticResources
import io.ktor.server.routing.routing

fun main(args: Array<String>) {
    var port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    var host = System.getenv("HOST") ?: "0.0.0.0"

    args.forEachIndexed { index, arg ->
        when {
            arg == "--port" && index + 1 < args.size -> port = args[index + 1].toIntOrNull() ?: port
            arg.startsWith("--port=") -> port = arg.substringAfter("=").toIntOrNull() ?: port
            arg == "--host" && index + 1 < args.size -> host = args[index + 1]
            arg.startsWith("--host=") -> host = arg.substringAfter("=")
        }
    }

    val server = GameServer(
        host = host,
        port = port,
        multiRoom = true,
        webContentInstaller = {
            routing {
                staticResources("/", "web", index = "index.html")
            }
        }
    )
    server.start()
    println("GemGuild Ubuntu Server listening on http://$host:$port (WebSocket: ws://$host:$port/ws)")
    Runtime.getRuntime().addShutdownHook(Thread {
        server.stop()
    })
    Thread.currentThread().join()
}
