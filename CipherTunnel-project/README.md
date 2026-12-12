# Cipher Tunnel

Cipher Tunnel is a native Android (Kotlin + Jetpack Compose) client for **DNSTT + SSH**, with a `VpnService` route, an in-app resolver/configuration flow, DNS latency detection, a generated app logo, and a foreground connection notification.

> **Scope and limits:** This is a client project; it does not provision a server or create DNS/NS records. A compatible DNSTT endpoint and SSH-forwarding target are required. The current packet backend routes **IPv4 TCP** through SSH and forwards DNS queries over TCP through SSH. Other UDP (including QUIC), ICMP, IPv6, IP fragments, and non-DNS UDP are blocked rather than allowed to escape the VPN. This is not a general-purpose UDP/IPv6 VPN. Tunnel speed and reliability depend on the server, resolver, and network.

## What the client starts

1. The bundled Go mobile DNSTT library (`app/libs/dnstt.aar`) sends the DNSTT tunnel traffic to the numeric DNS resolver entered in the app and opens a local raw TCP stream on `127.0.0.1:7001`.
2. JSch opens an SSH session over that stream. The SSH server key is checked against the supplied SHA256 fingerprint **before** the password is sent.
3. An authenticated, loopback-only SOCKS5 listener is created on `127.0.0.1:7000`. Its per-session credentials are generated in memory and are not exposed in the UI.
4. Android's VPN interface sends IPv4 TCP through that SSH SOCKS5 listener. DNS requests are carried to the selected resolver as DNS-over-TCP over SSH.

The VPN route is established before the DNSTT sockets start, and the Cipher Tunnel app is excluded from its own VPN to avoid a routing loop. The app only reports **Connected** after the DNSTT and pinned SSH handshakes succeed.

## Values to enter

- **DNS resolver IP:port** — numeric resolver endpoint, e.g. `8.8.8.8:53`. The Detect button measures real DNS response time at five public resolvers; it does not guarantee that a resolver can reach a particular DNSTT zone.
- **Tunnel domain / delegated NS zone** — the DNSTT query domain from the server administrator, e.g. `tunnel.example.com`. The DNS delegation/NS record must already point to a compatible DNSTT server. The client cannot configure that record.
- **DNSTT public key** — exactly 64 hexadecimal characters. Do not enter the DNSTT private key.
- **SSH host and port** — the identity and port for the SSH service that the DNSTT server-side TCP forward is configured to reach. The DNSTT server's forwarding target must match; entering another host here does not change the server's DNSTT forwarding rule.
- **SSH username and password** — used for this connection only.
- **SSH host-key fingerprint** — the SSH server's OpenSSH-style `SHA256:...` fingerprint, supplied by the server administrator. A mismatch fails closed; there is no “skip verification” option.

## Build

Requirements: JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. The project includes the Gradle wrapper.

```bash
./gradlew --no-daemon :app:assembleDebug
./gradlew --no-daemon :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The GitHub Actions workflow runs the same build and unit-test tasks and uploads the debug APK as a workflow artifact.

> **Verification status:** The main Kotlin sources compiled successfully in the development sandbox. Final APK assembly, unit-test execution, and a live DNSTT/SSH tunnel test have not been verified. Treat this as an unverified prototype, not a production-ready client. A compatible live server and an Android device or emulator are required to validate end-to-end networking and Android VPN/foreground-service behavior.

## Privacy and security notes

- SSH host-key pinning uses SHA-256 and is enforced before SSH authentication.
- The SSH password is kept in Compose memory and passed only to the non-exported VPN service while connecting. It is not written to preferences, source files, or logs; Android backup is disabled.
- The temporary local SOCKS5 port is bound to loopback and protected by a random per-session username/password.
- The resolver address should be numeric to avoid a DNS bootstrap lookup outside the tunnel.
- This project has not been live-tested against a server. Build success does not prove that a specific resolver, delegated domain, server forward, or SSH account is compatible.

## Project contents

- `app/src/main/java/com/ciphertunnel/app/ui/` — Compose UI and theme.
- `app/src/main/java/com/ciphertunnel/app/data/` — input validation and DNS probe.
- `app/src/main/java/com/ciphertunnel/app/service/` — DNSTT/SSH orchestration, VPN service, SOCKS5 and packet codecs.
- `app/libs/dnstt.aar` — prebuilt Go-based mobile DNSTT client, including native libraries for Android ABIs.
- `.github/workflows/build.yml` — reproducible Android build and unit-test workflow.

## Future advertising integration

No ad SDK or ad account is included. The UI keeps the lower information area separate from the connection control so an optional, consent-aware banner/native placement can be added later without covering the VPN controls.

## Third-party notices

The bundled DNSTT mobile library and its source are distributed under CC0 1.0. SSH uses the `com.github.mwiede:jsch` library; its BSD/ISC notices are listed in `THIRD_PARTY_NOTICES.md`. AndroidX, Jetpack Compose, Kotlin, Gradle, and their transitive dependencies retain their respective upstream licenses.
