package com.ciphertunnel.app.data

import org.json.JSONException
import org.json.JSONObject

data class ProfileBackup(
    val profileName: String,
    val dnsAddress: String,
    val tunnelDomain: String,
    val publicKey: String,
    val sshHost: String,
    val sshPort: String,
    val sshFingerprint: String,
    val username: String,
    val speedMode: Int
) {
    fun toJson(): String = JSONObject()
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("profileName", profileName)
        .put("dnsAddress", dnsAddress)
        .put("tunnelDomain", tunnelDomain)
        .put("publicKey", publicKey)
        .put("sshHost", sshHost)
        .put("sshPort", sshPort)
        .put("sshFingerprint", sshFingerprint)
        .put("username", username)
        .put("speedMode", speedMode)
        .put("passwordIncluded", false)
        .toString(2)

    companion object {
        private const val FORMAT = "cipher-tunnel-profile"
        private const val VERSION = 1
        private const val MAX_FIELD_LENGTH = 4096

        fun fromJson(json: String): ProfileBackup {
            require(json.length <= 128 * 1024) { "Profile file is too large." }
            val root = try {
                JSONObject(json)
            } catch (_: JSONException) {
                throw IllegalArgumentException("Profile file is not valid JSON.")
            }
            require(root.optString("format") == FORMAT) { "This file is not a Cipher Shield profile." }
            require(root.optInt("version", -1) == VERSION) { "This profile version is not supported." }

            fun field(name: String): String {
                val value = root.optString(name, "")
                require(value.length <= MAX_FIELD_LENGTH) { "Profile field '$name' is too long." }
                return value
            }

            val speedMode = root.optInt("speedMode", 1)
            require(speedMode in 0..2) { "Profile contains an invalid speed mode." }

            return ProfileBackup(
                profileName = field("profileName").ifBlank { "Imported profile" },
                dnsAddress = field("dnsAddress"),
                tunnelDomain = field("tunnelDomain"),
                publicKey = field("publicKey"),
                sshHost = field("sshHost"),
                sshPort = field("sshPort").ifBlank { "22" },
                sshFingerprint = field("sshFingerprint"),
                username = field("username"),
                speedMode = speedMode
            )
        }

        fun fromFileContent(content: String): ProfileBackup {
            val text = content.trim()
            return if (text.startsWith("{")) {
                fromJson(text)
            } else {
                fromText(text)
            }
        }

        private fun fromText(text: String): ProfileBackup {
            require(text.length <= 128 * 1024) { "Profile file is too large." }
            val values = mutableMapOf<String, String>()
            text.lineSequence()
                .map(String::trim)
                .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith(";") }
                .forEach { line ->
                    val separator = line.indexOf('=')
                    require(separator > 0) { "Text profile lines must use key=value format." }
                    val key = line.substring(0, separator).trim().lowercase()
                    val value = line.substring(separator + 1).trim().removeSurrounding("\"")
                    require(value.length <= MAX_FIELD_LENGTH) { "Profile field '$key' is too long." }
                    values[key] = value
                }

            fun value(vararg keys: String): String {
                keys.forEach { key -> values[key]?.let { return it } }
                return ""
            }

            val speedMode = value("speedmode", "speed_mode").toIntOrNull() ?: 1
            require(speedMode in 0..2) { "Profile contains an invalid speed mode." }
            val backup = ProfileBackup(
                profileName = value("profilename", "profile_name", "name").ifBlank { "Imported profile" },
                dnsAddress = value("dnsaddress", "dns_address", "dns"),
                tunnelDomain = value("tunneldomain", "tunnel_domain", "domain"),
                publicKey = value("publickey", "public_key", "key"),
                sshHost = value("sshhost", "ssh_host", "host"),
                sshPort = value("sshport", "ssh_port", "port").ifBlank { "22" },
                sshFingerprint = value("sshfingerprint", "ssh_fingerprint", "fingerprint"),
                username = value("username", "user"),
                speedMode = speedMode
            )
            require(
                backup.dnsAddress.isNotBlank() ||
                    backup.tunnelDomain.isNotBlank() ||
                    backup.sshHost.isNotBlank()
            ) { "Text file contains no recognized profile fields." }
            return backup
        }
    }
}
