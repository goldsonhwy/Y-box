package moe.matsuri.nb4a.proxy.otter

import android.util.Base64
import org.json.JSONObject
import java.net.URLDecoder

/**
 * Parse a `otter://<base64url(invitation.json)>#<name>` node link.
 *
 * The link payload is a base64url encoded JSON invitation:
 * `{ server, server_name, token, certificate, enable_quic }`.
 * We keep the raw link and only decode the display fields; the bundled
 * `otter-client` binary re-parses the very same link at runtime.
 */
fun parseOtter(link: String): OtterBean {
    val trimmed = link.trim()
    if (!trimmed.startsWith("otter://")) {
        error("Invalid otter link: $trimmed")
    }
    val body = trimmed.removePrefix("otter://")
    val payload = body.substringBefore("#").trim()
    val fragment = body.substringAfter("#", "").trim()
    if (payload.isEmpty()) error("Invalid otter link: empty payload")

    val json = decodeInvitation(payload)
    val obj = JSONObject(json)
    val server = obj.optString("server", "").trim()
    if (server.isBlank()) error("Invalid otter link: missing server")

    return OtterBean().apply {
        this.link = trimmed
        serverAddress = parseHost(server)
        serverPort = parsePort(server)
        serverName = obj.optString("server_name", "")
        disableQuic = !obj.optBoolean("enable_quic", true)
        if (fragment.isNotBlank()) {
            name = runCatching {
                URLDecoder.decode(fragment.replace("+", "%2B"), "UTF-8")
            }.getOrDefault(fragment)
        }
        initializeDefaultValues()
    }
}

fun OtterBean.toUri(): String = link

private fun decodeInvitation(payload: String): String {
    val normalized = payload.replace('-', '+').replace('_', '/')
    val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
    return String(Base64.decode(padded, Base64.NO_WRAP), Charsets.UTF_8)
}

private fun parseHost(server: String): String {
    return if (server.startsWith("[")) {
        server.substringAfter("[").substringBefore("]")
    } else {
        server.substringBeforeLast(':', server)
    }
}

private fun parsePort(server: String): Int {
    if (!server.contains(':')) return 443
    return server.substringAfterLast(':').toIntOrNull() ?: 443
}
