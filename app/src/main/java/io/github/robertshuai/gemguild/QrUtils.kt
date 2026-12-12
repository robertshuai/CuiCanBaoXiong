package io.github.robertshuai.gemguild

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

data class ParsedJoinPayload(
    val wsUrl: String,
    val roomId: String,
    val joinCode: String
)

object QrUtils {
    fun buildJoinUri(ip: String, port: Int, roomId: String, joinCode: String): String {
        val ws = "ws://$ip:$port/ws"
        return Uri.Builder()
            .scheme("gemguild")
            .authority("join")
            .appendQueryParameter("ws", ws)
            .appendQueryParameter("room", roomId)
            .appendQueryParameter("code", joinCode)
            .build()
            .toString()
    }

    fun parseJoinPayload(raw: String): ParsedJoinPayload? {
        val trimmed = raw.trim()
        return runCatching {
            val uri = Uri.parse(trimmed)
            when (uri.scheme?.lowercase()) {
                "gemguild" -> {
                    val ws = uri.getQueryParameter("ws") ?: return null
                    val room = uri.getQueryParameter("room") ?: ""
                    val code = uri.getQueryParameter("code") ?: ""
                    ParsedJoinPayload(wsUrl = ws, roomId = room, joinCode = code)
                }
                "http", "https" -> {
                    val host = uri.host ?: return null
                    val port = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
                    val wsScheme = if (uri.scheme == "https") "wss" else "ws"
                    val ws = "$wsScheme://$host:$port/ws"
                    val room = uri.getQueryParameter("room") ?: ""
                    val code = uri.getQueryParameter("code") ?: ""
                    ParsedJoinPayload(wsUrl = ws, roomId = room, joinCode = code)
                }
                "ws", "wss" -> {
                    ParsedJoinPayload(wsUrl = trimmed, roomId = "", joinCode = "")
                }
                else -> null
            }
        }.getOrNull()
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): ImageBitmap? {
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
            bmp.asImageBitmap()
        }.getOrNull()
    }
}
