package com.ciphertunnel.app.data

import android.content.Intent

/**
 * Credentials exist only in memory and in the explicit, non-exported service Intent while
 * connecting. This type is never serialized to preferences or Android saved state.
 */
data class ConnectionConfig(
    val dnsAddress: String,
    val tunnelDomain: String,
    val publicKey: String,
    val sshHost: String,
    val sshPort: Int,
    val username: String,
    val password: String,
    val sshHostKeyFingerprint: String,
    val speedMode: Int = 1,
    val engine: Int = ENGINE_DNSTT,
    val v2rayLink: String = ""
) {
    fun validationError(): String? {
        if (engine == ENGINE_V2RAY) {
            if (v2rayLink.isBlank()) return "Paste a vless:// or trojan:// link for the V2Ray engine."
            val errors = mutableListOf<String>()
            val link = V2RayLink.parse(v2rayLink.trim(), errors)
                ?: return errors.joinToString(" ").ifBlank { "The V2Ray link could not be read." }
            return XrayConfig.build(link).error
        }
        val resolvers = DnsList.parse(dnsAddress)
        resolvers.error?.let { return it }

        val domain = tunnelDomain.trim().trimEnd('.')
        if (!isValidDomain(domain)) {
            return "Enter the delegated DNSTT tunnel domain, for example tunnel.example.com."
        }

        if (normalizePublicKey(publicKey) == null) {
            return "The DNSTT public key must be 64 hex characters, or base64 of 32 bytes. " +
                "It has ${publicKey.trim().length} characters."
        }

        val host = sshHost.trim().removeSurrounding("[", "]")
        if (host.isBlank() || host.any(Char::isWhitespace) || host.contains('/')) {
            return "Enter a valid SSH host name or IP address."
        }
        if (sshPort !in 1..65535) return "Enter a valid SSH port from 1 to 65535."
        if (username.isBlank()) return "Enter the SSH username."
        if (password.isEmpty()) return "Enter the SSH password."
        if (speedMode !in 0..2) return "Choose a valid connection speed mode."
        // An empty fingerprint enables automatic SSH host-key verification/pinning.
        // A supplied SHA256 fingerprint remains supported for stricter validation.
        if (sshHostKeyFingerprint.isNotBlank() && !isValidSha256Fingerprint(sshHostKeyFingerprint)) {
            return "Enter a valid SHA256 host-key fingerprint or leave it empty."
        }
        return null
    }

    fun writeTo(intent: Intent): Intent = intent.apply {
        putExtra(EXTRA_DNS_ADDRESS, dnsAddress.trim())
        putExtra(EXTRA_TUNNEL_DOMAIN, tunnelDomain.trim().trimEnd('.'))
        putExtra(EXTRA_PUBLIC_KEY, publicKey.trim().lowercase())
        putExtra(EXTRA_SSH_HOST, sshHost.trim().removeSurrounding("[", "]"))
        putExtra(EXTRA_SSH_PORT, sshPort)
        putExtra(EXTRA_USERNAME, username.trim())
        putExtra(EXTRA_PASSWORD, password)
        putExtra(EXTRA_SSH_FINGERPRINT, normalizeFingerprint(sshHostKeyFingerprint))
        putExtra(EXTRA_SPEED_MODE, speedMode)
        putExtra(EXTRA_ENGINE, engine)
        putExtra(EXTRA_V2RAY_LINK, v2rayLink.trim())
    }

    override fun toString(): String =
        "ConnectionConfig(dnsAddress=$dnsAddress, tunnelDomain=$tunnelDomain, " +
            "publicKey=<redacted>, sshHost=$sshHost, sshPort=$sshPort, " +
            "username=<redacted>, password=<redacted>, sshHostKeyFingerprint=<redacted>, " +
            "engine=$engine, v2rayLink=<redacted>)"

    companion object {
        const val EXTRA_DNS_ADDRESS = "com.ciphertunnel.extra.DNS_ADDRESS"
        const val EXTRA_TUNNEL_DOMAIN = "com.ciphertunnel.extra.TUNNEL_DOMAIN"
        const val EXTRA_PUBLIC_KEY = "com.ciphertunnel.extra.PUBLIC_KEY"
        const val EXTRA_SSH_HOST = "com.ciphertunnel.extra.SSH_HOST"
        const val EXTRA_SSH_PORT = "com.ciphertunnel.extra.SSH_PORT"
        const val EXTRA_USERNAME = "com.ciphertunnel.extra.USERNAME"
        const val EXTRA_PASSWORD = "com.ciphertunnel.extra.PASSWORD"
        const val EXTRA_SSH_FINGERPRINT = "com.ciphertunnel.extra.SSH_FINGERPRINT"
        const val EXTRA_SPEED_MODE = "com.ciphertunnel.extra.SPEED_MODE"
        const val EXTRA_ENGINE = "com.ciphertunnel.extra.ENGINE"
        const val EXTRA_V2RAY_LINK = "com.ciphertunnel.extra.V2RAY_LINK"
        const val ENGINE_DNSTT = 0
        const val ENGINE_V2RAY = 1

        fun from(intent: Intent): ConnectionConfig? {
            val dnsAddress = intent.getStringExtra(EXTRA_DNS_ADDRESS) ?: return null
            val tunnelDomain = intent.getStringExtra(EXTRA_TUNNEL_DOMAIN) ?: return null
            val publicKey = intent.getStringExtra(EXTRA_PUBLIC_KEY) ?: return null
            val sshHost = intent.getStringExtra(EXTRA_SSH_HOST) ?: return null
            val username = intent.getStringExtra(EXTRA_USERNAME) ?: return null
            val password = intent.getStringExtra(EXTRA_PASSWORD) ?: return null
            val fingerprint = intent.getStringExtra(EXTRA_SSH_FINGERPRINT) ?: return null
            val sshPort = intent.getIntExtra(EXTRA_SSH_PORT, -1)

            return ConnectionConfig(
                dnsAddress = dnsAddress,
                tunnelDomain = tunnelDomain,
                publicKey = publicKey,
                sshHost = sshHost,
                sshPort = sshPort,
                username = username,
                password = password,
                sshHostKeyFingerprint = fingerprint,
                speedMode = intent.getIntExtra(EXTRA_SPEED_MODE, 1),
                engine = intent.getIntExtra(EXTRA_ENGINE, ENGINE_DNSTT),
                v2rayLink = intent.getStringExtra(EXTRA_V2RAY_LINK) ?: ""
            )
        }

        fun isValidSha256Fingerprint(raw: String): Boolean {
            val value = normalizeFingerprint(raw)
            return value.matches(Regex("^SHA256:[A-Za-z0-9+/]{43}$"))
        }

        private fun normalizeFingerprint(raw: String): String =
            raw.trim().replace("=", "")

        /** Returns the key as 64 lowercase hex characters, or null. Accepts hex or base64 (standard or URL-safe). */
        fun normalizePublicKey(raw: String): String? {
            val text = raw.trim()
            if (text.matches(Regex("^[0-9a-fA-F]{64}$"))) return text.lowercase()
            return try {
                val base = text.replace('-', '+').replace('_', '/')
                val padded = base + "=".repeat((4 - base.length % 4) % 4)
                val bytes = java.util.Base64.getDecoder().decode(padded)
                if (bytes.size == 32) bytes.joinToString("") { "%02x".format(it) } else null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun isValidDomain(value: String): Boolean {
            if (value.length !in 1..253) return false
            val labels = value.split('.')
            if (labels.size < 2) return false
            val labelPattern = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
            return labels.all { it.length in 1..63 && labelPattern.matches(it) }
        }
    }
}

