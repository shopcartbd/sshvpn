package com.ciphertunnel.app.ui

import com.ciphertunnel.app.data.ProfileBackup
import com.ciphertunnel.app.data.V2RayLink
import org.json.JSONObject

/** What a locked file carries: the profile, the SSH password, and the V2Ray form. */
data class LockedPayload(val profile: ProfileBackup, val sshPassword: String, val v2: V2Form?)

enum class LockedDialog { EXPORT, IMPORT }

fun buildLockedPayload(profile: ProfileBackup, sshPassword: String, v2: V2Form): String {
    val v2Json = JSONObject()
        .put("protocol", v2.protocol.name)
        .put("transport", v2.transport)
        .put("host", v2.host)
        .put("port", v2.port)
        .put("secret", v2.secret)
        .put("username", v2.username)
        .put("method", v2.method)
        .put("sni", v2.sni)
        .put("path", v2.path)
        .put("host_header", v2.hostHeader)
        .put("tls", v2.tls)
        .put("insecure", v2.insecure)
        .put("fragment", v2.fragment)
    return JSONObject()
        .put("profile", profile.toJson())
        .put("ssh_password", sshPassword)
        .put("v2", v2Json)
        .toString()
}

fun parseLockedPayload(json: String): LockedPayload {
    val root = JSONObject(json)
    val profile = ProfileBackup.fromFileContent(root.getString("profile"))
    val v2 = root.optJSONObject("v2")?.let { o ->
        V2Form(
            protocol = runCatching {
                V2RayLink.Protocol.valueOf(o.optString("protocol", "VLESS"))
            }.getOrDefault(V2RayLink.Protocol.VLESS),
            transport = o.optString("transport", "ws"),
            host = o.optString("host"),
            port = o.optString("port", "443"),
            secret = o.optString("secret"),
            username = o.optString("username"),
            method = o.optString("method", "aes-256-gcm"),
            sni = o.optString("sni"),
            path = o.optString("path", "/"),
            hostHeader = o.optString("host_header"),
            tls = o.optBoolean("tls", true),
            insecure = o.optBoolean("insecure"),
            fragment = o.optBoolean("fragment")
        )
    }
    return LockedPayload(profile, root.optString("ssh_password"), v2)
}
