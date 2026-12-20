package com.ciphertunnel.app.ui

import android.content.SharedPreferences
import com.ciphertunnel.app.data.CredentialVault
import com.ciphertunnel.app.data.V2RayLink
import com.ciphertunnel.app.data.XrayConfig

/** What the V2Ray form shows. Secrets are stored encrypted; everything else is plain. */
data class V2Form(
    val protocol: V2RayLink.Protocol = V2RayLink.Protocol.VLESS,
    val transport: String = "ws",
    val host: String = "",
    val port: String = "443",
    val secret: String = "",
    val username: String = "",
    val method: String = "aes-256-gcm",
    val sni: String = "",
    val path: String = "/",
    val hostHeader: String = "",
    val tls: Boolean = true,
    val insecure: Boolean = false,
    val fragment: Boolean = false
)

data class V2Build(val link: V2RayLink?, val error: String?)

/** Turns the form into a validated outbound. [V2Build.error] is shown to the user. */
fun V2Form.toLink(): V2Build {
    var address = host.trim()
    var portNumber = port.trim().toIntOrNull() ?: -1

    // Accept "host:port" typed into the host field.
    val colon = address.lastIndexOf(':')
    if (!address.startsWith('[') && colon > 0 && address.indexOf(':') == colon) {
        val tail = address.substring(colon + 1).toIntOrNull()
        if (tail != null) {
            address = address.substring(0, colon)
            portNumber = tail
        }
    }

    if (address.isBlank()) return V2Build(null, "Enter the server host.")
    if (portNumber !in 1..65535) return V2Build(null, "Port must be between 1 and 65535.")

    val isShadowsocks = protocol == V2RayLink.Protocol.SHADOWSOCKS
    val isSocks = protocol == V2RayLink.Protocol.SOCKS
    // Shadowsocks, SOCKS and HTTP proxies always run over plain TCP here; only HTTP may use TLS.
    val useTls = !isShadowsocks && !isSocks && (tls || protocol == V2RayLink.Protocol.TROJAN)
    val link = V2RayLink(
        protocol = protocol,
        secret = secret.trim(),
        address = address,
        port = portNumber,
        security = if (useTls) "tls" else "none",
        sni = if (useTls) sni.trim() else "",
        transport = if (isShadowsocks || isSocks || protocol == V2RayLink.Protocol.HTTP) "tcp" else transport,
        path = path.trim(),
        hostHeader = hostHeader.trim(),
        name = "",
        cipher = when (protocol) {
            V2RayLink.Protocol.SHADOWSOCKS -> method.trim().ifBlank { "aes-256-gcm" }
            else -> "auto"
        },
        user = username.trim(),
        allowInsecure = useTls && insecure,
        fragment = useTls && fragment
    )
    val error = XrayConfig.build(link).error
    return V2Build(if (error == null) link else null, error)
}

fun V2RayLink.toForm(): V2Form = V2Form(
    protocol = protocol,
    transport = transport,
    host = address,
    port = port.toString(),
    secret = secret,
    username = user,
    method = if (protocol == V2RayLink.Protocol.SHADOWSOCKS && cipher.isNotBlank()) cipher else "aes-256-gcm",
    sni = sni,
    path = path.ifBlank { "/" },
    hostHeader = hostHeader,
    tls = security == "tls" || protocol == V2RayLink.Protocol.TROJAN,
    insecure = allowInsecure,
    fragment = fragment
)

fun loadV2Form(prefs: SharedPreferences): V2Form {
    if (!prefs.contains("v2_host")) {
        // Older builds stored one share link. Read it once so nothing is lost.
        val legacy = try {
            CredentialVault.decrypt(prefs.getString("v2ray_link", null))
        } catch (_: Exception) {
            ""
        }
        return V2RayLink.parse(legacy.trim())?.toForm() ?: V2Form()
    }
    return try {
        V2Form(
            protocol = runCatching {
                V2RayLink.Protocol.valueOf(prefs.getString("v2_protocol", "VLESS") ?: "VLESS")
            }.getOrDefault(V2RayLink.Protocol.VLESS),
            transport = prefs.getString("v2_transport", "ws") ?: "ws",
            host = prefs.getString("v2_host", "") ?: "",
            port = prefs.getString("v2_port", "443") ?: "443",
            secret = CredentialVault.decrypt(prefs.getString("v2_secret", null)),
            username = CredentialVault.decrypt(prefs.getString("v2_user", null)),
            method = prefs.getString("v2_method", "aes-256-gcm") ?: "aes-256-gcm",
            sni = prefs.getString("v2_sni", "") ?: "",
            path = prefs.getString("v2_path", "/") ?: "/",
            hostHeader = prefs.getString("v2_host_header", "") ?: "",
            tls = prefs.getBoolean("v2_tls", true),
            insecure = prefs.getBoolean("v2_insecure", false),
            fragment = prefs.getBoolean("v2_fragment", false)
        )
    } catch (_: Exception) {
        V2Form()
    }
}

fun SharedPreferences.Editor.putV2Form(form: V2Form): SharedPreferences.Editor = this
    .putString("v2_protocol", form.protocol.name)
    .putString("v2_transport", form.transport)
    .putString("v2_host", form.host)
    .putString("v2_port", form.port)
    .putString("v2_secret", CredentialVault.encrypt(form.secret))
    .putString("v2_user", CredentialVault.encrypt(form.username))
    .putString("v2_method", form.method)
    .putString("v2_sni", form.sni)
    .putString("v2_path", form.path)
    .putString("v2_host_header", form.hostHeader)
    .putBoolean("v2_tls", form.tls)
    .putBoolean("v2_insecure", form.insecure)
    .putBoolean("v2_fragment", form.fragment)
