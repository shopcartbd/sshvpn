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
    val speedMode: Int = 1
) {
    fun validationError(): String? {
        val dnsEndpoint = DnsEndpoint.parse(dnsAddress)
        if (dnsEndpoint == null || !dnsEndpoint.isNumericIp()) {
            return "Enter a numeric DNS resolver IP and port, for example 8.8.8.8:53."
        }

        val domain = tunnelDomain.trim().trimEnd('.')
        if (!isValidDomain(domain)) {
            return "Enter the delegated DNSTT tunnel domain, for example tunnel.example.com."
        }

        if (!publicKey.trim().matches(Regex("^[0-9a-fA-F]{64}$"))) {
            return "The DNSTT public key must contain exactly 64 hexadecimal characters."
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
    }

    override fun toString(): String =
        "ConnectionConfig(dnsAddress=$dnsAddress, tunnelDomain=$tunnelDomain, " +
            "publicKey=<redacted>, sshHost=$sshHost, sshPort=$sshPort, " +
            "username=<redacted>, password=<redacted>, sshHostKeyFingerprint=<redacted>)"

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
                speedMode = intent.getIntExtra(EXTRA_SPEED_MODE, 1)
            )
        }

        fun isValidSha256Fingerprint(raw: String): Boolean {
            val value = normalizeFingerprint(raw)
            return value.matches(Regex("^SHA256:[A-Za-z0-9+/]{43}$"))
        }

        private fun normalizeFingerprint(raw: String): String =
            raw.trim().replace("=", "")

        private fun isValidDomain(value: String): Boolean {
            if (value.length !in 1..253) return false
            val labels = value.split('.')
            if (labels.size < 2) return false
            val labelPattern = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
            return labels.all { it.length in 1..63 && labelPattern.matches(it) }
        }
    }
}

data class DnsEndpoint(val host: String, val port: Int) {
    override fun toString(): String = if (host.contains(':')) "[$host]:$port" else "$host:$port"

    fun isNumericIp(): Boolean {
        if (host.contains(':')) return host.matches(Regex("^[0-9A-Fa-f:.]+$"))
        val parts = host.split('.')
        return parts.size == 4 && parts.all { part ->
            part.isNotEmpty() && part.all(Char::isDigit) && (part.toIntOrNull() ?: 256) in 0..255
        }
    }

    companion object {
        fun parse(raw: String): DnsEndpoint? {
            val value = raw.trim()
            if (value.startsWith('[')) {
                val close = value.indexOf(']')
                if (close <= 1 || close + 1 >= value.length || value[close + 1] != ':') return null
                val host = value.substring(1, close)
                val port = value.substring(close + 2).toIntOrNull() ?: return null
                return if (port in 1..65535) DnsEndpoint(host, port) else null
            }

            val separator = value.lastIndexOf(':')
            if (separator <= 0 || separator == value.lastIndex) return null
            val host = value.substring(0, separator).trim()
            val port = value.substring(separator + 1).toIntOrNull() ?: return null
            if (host.isBlank() || host.any(Char::isWhitespace) || port !in 1..65535) return null
            // Unbracketed IPv6 is ambiguous in host:port notation; require [address]:port.
            if (host.contains(':')) return null
            return DnsEndpoint(host, port)
        }
    }
}
