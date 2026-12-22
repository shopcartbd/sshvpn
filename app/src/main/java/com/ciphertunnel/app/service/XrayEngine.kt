package com.ciphertunnel.app.service

import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray

/**
 * Runs the Xray core (libv2ray.aar) on the VPN interface's file descriptor.
 * Lifecycle callbacks are forwarded to [onStatus] so they appear in the app logs.
 */
class XrayEngine(private val onStatus: (String) -> Unit) {

    private var controller: CoreController? = null

    fun start(configJson: String) {
        stop()
        val handler = object : CoreCallbackHandler {
            override fun startup(): Long {
                onStatus("Xray core started.")
                return 0
            }

            override fun shutdown(): Long {
                onStatus("Xray core stopped.")
                return 0
            }

            override fun onEmitStatus(code: Long, message: String?): Long {
                if (!message.isNullOrBlank()) onStatus(message)
                return 0
            }
        }
        val core = Libv2ray.newCoreController(handler)
        controller = core
        // No TUN inbound: the app forwards traffic into the SOCKS inbound, so no fd is passed.
        core.startLoop(configJson, 0)
    }

    fun stop() {
        val core = controller ?: return
        controller = null
        runCatching { core.stopLoop() }
    }
}
