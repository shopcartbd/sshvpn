package com.ciphertunnel.app.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ciphertunnel.app.data.ConnectionConfig
import com.ciphertunnel.app.data.CredentialVault
import com.ciphertunnel.app.data.DnsDiagnostics
import com.ciphertunnel.app.data.DnsList
import com.ciphertunnel.app.data.DnsProbe
import com.ciphertunnel.app.data.V2RayLink
import com.ciphertunnel.app.data.XrayConfig
import com.ciphertunnel.app.data.ProfileBackup
import com.ciphertunnel.app.service.ConnectionLogEntry
import com.ciphertunnel.app.service.ConnectionLogLevel
import com.ciphertunnel.app.service.ConnectionLogStore
import com.ciphertunnel.app.service.TunnelPhase
import com.ciphertunnel.app.service.TunnelUiState
import com.ciphertunnel.app.ui.theme.CipherBackground
import com.ciphertunnel.app.ui.theme.CipherBorder
import com.ciphertunnel.app.ui.theme.CipherDanger
import com.ciphertunnel.app.ui.theme.CipherMint
import com.ciphertunnel.app.ui.theme.CipherMuted
import com.ciphertunnel.app.ui.theme.CipherSuccess
import com.ciphertunnel.app.ui.theme.CipherSurface
import com.ciphertunnel.app.ui.theme.CipherSurfaceRaised
import com.ciphertunnel.app.ui.theme.CipherText
import com.ciphertunnel.app.ui.theme.CipherViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Shield),
    SERVER("Server", Icons.Filled.Dns),
    LOGS("Logs", Icons.Filled.Terminal),
    SETTINGS("Settings", Icons.Filled.Settings)
}

@Composable
fun CipherTunnelScreen(
    tunnelState: TunnelUiState,
    onConnect: (ConnectionConfig) -> Unit,
    onDisconnect: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("cipher_tunnel_profiles", Context.MODE_PRIVATE) }
    val connectionLogs by ConnectionLogStore.entries.collectAsState()

    var currentDestination by rememberSaveable { mutableIntStateOf(AppDestination.HOME.ordinal) }
    var profileName by rememberSaveable { mutableStateOf(prefs.getString("profile_name", "My SlowDNS") ?: "My SlowDNS") }
    var dnsAddress by rememberSaveable { mutableStateOf(prefs.getString("dns", "8.8.8.8:53") ?: "8.8.8.8:53") }
    var tunnelDomain by rememberSaveable { mutableStateOf(prefs.getString("domain", "") ?: "") }
    var publicKey by rememberSaveable { mutableStateOf(prefs.getString("public_key", "") ?: "") }
    var sshHost by rememberSaveable { mutableStateOf(prefs.getString("ssh_host", "") ?: "") }
    var sshPort by rememberSaveable { mutableStateOf(prefs.getString("ssh_port", "22") ?: "22") }
    var sshFingerprint by rememberSaveable { mutableStateOf(prefs.getString("fingerprint", "") ?: "") }
    var username by rememberSaveable { mutableStateOf(prefs.getString("username", "") ?: "") }
    val initialPassword = remember {
        try {
            CredentialVault.decrypt(prefs.getString("password", null)) to null
        } catch (_: Exception) {
            "" to "Saved password couldn't be unlocked. Enter it again and save the profile."
        }
    }
    var password by remember { mutableStateOf(initialPassword.first) }
    var profileMessage by rememberSaveable { mutableStateOf(initialPassword.second.orEmpty()) }
    var passwordVisible by remember { mutableStateOf(false) }
    var probingDns by remember { mutableStateOf(false) }
    var probeMessage by rememberSaveable { mutableStateOf("Detect finds the fastest reachable resolver on this network.") }
    var speedMode by rememberSaveable { mutableIntStateOf(prefs.getInt("speed_mode", 1).coerceIn(0, 2)) }
    // SlowDNS is locked in this build; V2Ray is the only selectable engine.
    var engine by rememberSaveable { mutableIntStateOf(ConnectionConfig.ENGINE_V2RAY) }
    var v2rayLink by rememberSaveable {
        mutableStateOf(CredentialVault.decrypt(prefs.getString("v2ray_link", null)))
    }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var diagnosing by remember { mutableStateOf(false) }
    var diagnosticLines by remember { mutableStateOf<List<String>>(emptyList()) }
    val coroutineScope = rememberCoroutineScope()

    val config = ConnectionConfig(
        dnsAddress = dnsAddress,
        tunnelDomain = tunnelDomain,
        publicKey = publicKey,
        sshHost = sshHost,
        sshPort = sshPort.toIntOrNull() ?: -1,
        username = username,
        password = password,
        sshHostKeyFingerprint = sshFingerprint,
        speedMode = speedMode,
        engine = engine,
        v2rayLink = v2rayLink
    )
    val validationError = config.validationError()
    val isConnected = tunnelState.phase == TunnelPhase.CONNECTED
    val isConnecting = tunnelState.phase == TunnelPhase.CONNECTING
    val isError = tunnelState.phase == TunnelPhase.ERROR

    LaunchedEffect(isConnected) {
        elapsedSeconds = if (isConnected) elapsedSeconds else 0L
        while (isConnected) {
            delay(1_000)
            elapsedSeconds += 1
        }
    }

    fun saveProfile(): Boolean {
        return try {
            val saved = prefs.edit()
                .putString("profile_name", profileName)
                .putString("dns", dnsAddress)
                .putString("domain", tunnelDomain)
                .putString("public_key", publicKey)
                .putString("ssh_host", sshHost)
                .putString("ssh_port", sshPort)
                .putString("fingerprint", sshFingerprint)
                .putString("username", username)
                .putString("password", CredentialVault.encrypt(password))
                .putInt("speed_mode", speedMode)
                .putInt("engine", engine)
                .putString("v2ray_link", CredentialVault.encrypt(v2rayLink))
                .commit()
            profileMessage = if (saved) {
                "Saved securely on this device."
            } else {
                "Couldn't save the profile. Check device storage and try again."
            }
            saved
        } catch (e: Exception) {
            profileMessage = "Couldn't securely save the profile: ${e.message ?: "storage error"}"
            false
        }
    }

    var pendingProfileExport by remember { mutableStateOf<String?>(null) }
    val exportProfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingProfileExport
        pendingProfileExport = null
        if (uri != null && content != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(content)
                } ?: throw IllegalStateException("Could not open the selected file.")
                profileMessage = "Profile exported. The SSH password is not included."
            } catch (e: Exception) {
                profileMessage = "Couldn't export profile: ${e.message ?: "file access failed"}"
            }
        }
    }
    val importProfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val content = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 128 * 1024) { "Profile file is too large." }
                        content.write(buffer, 0, count)
                    }
                    content.toByteArray()
                } ?: throw IllegalStateException("Could not read the selected file.")
                val backup = ProfileBackup.fromFileContent(String(bytes, Charsets.UTF_8))
                profileName = backup.profileName
                dnsAddress = backup.dnsAddress
                tunnelDomain = backup.tunnelDomain
                publicKey = backup.publicKey
                sshHost = backup.sshHost
                sshPort = backup.sshPort
                sshFingerprint = backup.sshFingerprint
                username = backup.username
                speedMode = backup.speedMode
                password = ""
                saveProfile()
                profileMessage = "Profile imported. Enter the SSH password; passwords are not stored in backups."
            } catch (e: Exception) {
                profileMessage = "Couldn't import profile: ${e.message ?: "invalid profile file"}"
            }
        }
    }

    LaunchedEffect(profileName, dnsAddress, tunnelDomain, publicKey, sshHost, sshPort, sshFingerprint, username, password, speedMode, engine, v2rayLink) {
        delay(700)
        saveProfile()
    }

    val destination = AppDestination.entries[currentDestination]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1A2E), CipherBackground)))
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppHeader(
                title = when (destination) {
                    AppDestination.HOME -> "Cipher Tunnel"
                    AppDestination.SERVER -> "Server"
                    AppDestination.LOGS -> "Connection logs"
                    AppDestination.SETTINGS -> "Settings"
                },
                subtitle = when (destination) {
                    AppDestination.HOME -> profileName
                    AppDestination.SERVER -> "SSH over DNSTT profile"
                    AppDestination.LOGS -> "Live diagnostics, kept while the app is open"
                    AppDestination.SETTINGS -> "Profiles, backup and privacy"
                },
                phase = tunnelState.phase
            )

            if (profileMessage.isNotBlank()) {
                InlineNotice(
                    text = profileMessage,
                    color = if (profileMessage.startsWith("Couldn't")) CipherDanger else CipherSuccess
                )
            }

            when (destination) {
                AppDestination.HOME -> HomeScreen(
                    profileName = profileName,
                    tunnelState = tunnelState,
                    elapsedSeconds = elapsedSeconds,
                    speedMode = speedMode,
                    engine = engine,
                    onSpeedModeChange = { speedMode = it },
                    canStart = validationError == null,
                    isConnecting = isConnecting,
                    isConnected = isConnected,
                    isError = isError,
                    validationError = validationError,
                    onViewLogs = { currentDestination = AppDestination.LOGS.ordinal },
                    onPrimaryAction = {
                        if (isConnected || isConnecting) onDisconnect() else onConnect(config)
                    }
                )

                AppDestination.SERVER -> ServerScreen(
                    engine = engine,
                    onEngineChange = { engine = it },
                    v2rayLink = v2rayLink,
                    onV2rayLinkChange = { v2rayLink = it },
                    dnsAddress = dnsAddress,
                    onDnsChange = { dnsAddress = it },
                    tunnelDomain = tunnelDomain,
                    onTunnelDomainChange = { tunnelDomain = it },
                    publicKey = publicKey,
                    onPublicKeyChange = { publicKey = it },
                    sshHost = sshHost,
                    onSshHostChange = { sshHost = it },
                    sshPort = sshPort,
                    onSshPortChange = { sshPort = it },
                    username = username,
                    onUsernameChange = { username = it },
                    password = password,
                    onPasswordChange = { password = it },
                    passwordVisible = passwordVisible,
                    onPasswordVisibleChange = { passwordVisible = it },
                    probingDns = probingDns,
                    probeMessage = probeMessage,
                    onDetectDns = {
                        coroutineScope.launch {
                            probingDns = true
                            probeMessage = "Testing resolvers on this network…"
                            try {
                                val result = DnsProbe.detectBest(context) { event ->
                                    val level = if (
                                        event.contains("RCODE", ignoreCase = true) ||
                                        event.contains("Timeout", ignoreCase = true) ||
                                        event.contains("failed", ignoreCase = true)
                                    ) ConnectionLogLevel.WARNING else ConnectionLogLevel.INFO
                                    ConnectionLogStore.record(level, event)
                                }
                                probeMessage = result.message
                                ConnectionLogStore.record(
                                    if (result.endpoint == null) ConnectionLogLevel.WARNING else ConnectionLogLevel.SUCCESS,
                                    result.message
                                )
                                result.endpoint?.let { bestEndpoint ->
                                    dnsAddress = bestEndpoint
                                    saveProfile()
                                }
                            } catch (e: Exception) {
                                probeMessage = "DNS check failed: ${e.message ?: "Check network settings and try again."}"
                                ConnectionLogStore.record(ConnectionLogLevel.ERROR, probeMessage)
                            } finally {
                                probingDns = false
                            }
                        }
                    },
                    diagnosing = diagnosing,
                    diagnosticLines = diagnosticLines,
                    onRunDiagnostics = {
                        coroutineScope.launch {
                            diagnosing = true
                            val lines = withContext(Dispatchers.IO) {
                                runTunnelDiagnostics(dnsAddress, tunnelDomain, publicKey)
                            }
                            diagnosticLines = lines
                            diagnosing = false
                            lines.forEach { ConnectionLogStore.record(ConnectionLogLevel.INFO, "Diagnostics: $it") }
                        }
                    },
                    onSave = { saveProfile() }
                )

                AppDestination.LOGS -> LogsScreen(
                    entries = connectionLogs,
                    onClear = { ConnectionLogStore.clear() }
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    profileName = profileName,
                    onProfileNameChange = { profileName = it },
                    onSave = { saveProfile() },
                    validationError = validationError,
                    phaseLabel = tunnelState.phase.name.lowercase().replaceFirstChar { it.uppercase() },
                    onImport = { importProfileLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onExport = {
                        val backup = ProfileBackup(
                            profileName = profileName,
                            dnsAddress = dnsAddress,
                            tunnelDomain = tunnelDomain,
                            publicKey = publicKey,
                            sshHost = sshHost,
                            sshPort = sshPort,
                            sshFingerprint = sshFingerprint,
                            username = username,
                            speedMode = speedMode
                        )
                        pendingProfileExport = backup.toJson()
                        val safeName = profileName.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").ifBlank { "profile" }
                        exportProfileLauncher.launch("$safeName.rv")
                    },
                    onReset = {
                        prefs.edit().clear().apply()
                        dnsAddress = "8.8.8.8:53"
                        tunnelDomain = ""
                        publicKey = ""
                        sshHost = ""
                        sshPort = "22"
                        sshFingerprint = ""
                        username = ""
                        password = ""
                        profileName = "My SlowDNS"
                        speedMode = 1
                        engine = ConnectionConfig.ENGINE_DNSTT
                        v2rayLink = ""
                        profileMessage = "Configuration reset."
                    }
                )
            }
        }

        BottomBar(
            selected = destination,
            onSelected = { currentDestination = it.ordinal }
        )
    }
}

@Composable
private fun AppHeader(title: String, subtitle: String, phase: TunnelPhase) {
    val status = statusFor(phase)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = CipherText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = CipherMuted, fontSize = 12.sp, maxLines = 1)
        }
        Pill(text = status.label, color = status.color)
    }
}

private data class StatusView(val label: String, val color: Color)

private fun statusFor(phase: TunnelPhase): StatusView = when (phase) {
    TunnelPhase.CONNECTED -> StatusView("Connected", CipherSuccess)
    TunnelPhase.CONNECTING -> StatusView("Connecting", CipherViolet)
    TunnelPhase.ERROR -> StatusView("Attention", CipherDanger)
    TunnelPhase.DISCONNECTED -> StatusView("Offline", CipherMuted)
}

@Composable
private fun HomeScreen(
    profileName: String,
    tunnelState: TunnelUiState,
    elapsedSeconds: Long,
    speedMode: Int,
    engine: Int,
    onSpeedModeChange: (Int) -> Unit,
    canStart: Boolean,
    isConnecting: Boolean,
    isConnected: Boolean,
    isError: Boolean,
    validationError: String?,
    onViewLogs: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    val status = statusFor(tunnelState.phase)

    GlassCard {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(6.dp))
            ConnectButton(
                color = status.color,
                isConnected = isConnected,
                isConnecting = isConnecting,
                enabled = isConnected || isConnecting || canStart,
                onClick = onPrimaryAction
            )
            Spacer(Modifier.height(18.dp))
            Text(
                if (isConnected) formatDuration(elapsedSeconds) else status.label,
                color = CipherText,
                fontSize = if (isConnected) 30.sp else 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tunnelState.message,
                color = CipherMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            if (!canStart && !isConnecting && !isConnected) {
                Spacer(Modifier.height(10.dp))
                Text(
                    validationError ?: "Complete the server profile to connect.",
                    color = CipherDanger,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (isError) {
        InlineNotice(text = tunnelState.message, color = CipherDanger)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        TrafficCard(
            title = "Upload",
            speed = "${formatBytes(tunnelState.txBytesPerSecond)}/s",
            total = "${formatBytes(tunnelState.txBytes)} total",
            icon = Icons.Filled.Bolt,
            modifier = Modifier.weight(1f)
        )
        TrafficCard(
            title = "Download",
            speed = "${formatBytes(tunnelState.rxBytesPerSecond)}/s",
            total = "${formatBytes(tunnelState.rxBytes)} total",
            icon = Icons.Filled.Speed,
            modifier = Modifier.weight(1f)
        )
    }

    if (engine == ConnectionConfig.ENGINE_DNSTT) GlassCard {
        SectionLabel("Speed mode")
        Spacer(Modifier.height(10.dp))
        val modes = listOf("Slow" to "1 flow", "Medium" to "4 flows", "Turbo" to "8 flows")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, mode ->
                val active = speedMode == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) CipherMint.copy(alpha = 0.14f) else CipherSurfaceRaised)
                        .border(1.dp, if (active) CipherMint.copy(alpha = 0.6f) else CipherBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = !isConnected && !isConnecting) { onSpeedModeChange(index) }
                        .padding(vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(mode.first, color = if (active) CipherMint else CipherText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(mode.second, color = CipherMuted, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Controls parallel connection setup only. It cannot raise the carrier's or server's bandwidth.",
            color = CipherMuted,
            fontSize = 11.sp
        )
    }

    OutlinedButton(
        onClick = onViewLogs,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CipherBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
    ) {
        Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("View connection logs")
    }
}

@Composable
private fun ConnectButton(
    color: Color,
    isConnected: Boolean,
    isConnecting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val animated by animateColorAsState(color, label = "connectColor")
    val label = when {
        isConnecting -> "Cancel"
        isConnected -> "Disconnect"
        else -> "Connect"
    }
    Box(
        modifier = Modifier
            .size(212.dp)
            .clip(CircleShape)
            .background(animated.copy(alpha = 0.07f))
            .border(1.dp, animated.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(178.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(animated.copy(alpha = 0.24f), CipherSurface)
                    )
                )
                .border(2.dp, animated.copy(alpha = 0.7f), CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        color = animated,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        if (isConnected) Icons.Filled.Lock else Icons.Filled.Shield,
                        contentDescription = null,
                        tint = animated,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    label.uppercase(),
                    color = if (enabled) CipherText else CipherMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}

@Composable
private fun TrafficCard(
    title: String,
    speed: String,
    total: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = CipherMint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, color = CipherMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text(speed, color = CipherText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(total, color = CipherMuted, fontSize = 11.sp)
    }
}

@Composable
private fun ServerScreen(
    engine: Int,
    onEngineChange: (Int) -> Unit,
    v2rayLink: String,
    onV2rayLinkChange: (String) -> Unit,
    dnsAddress: String,
    onDnsChange: (String) -> Unit,
    tunnelDomain: String,
    onTunnelDomainChange: (String) -> Unit,
    publicKey: String,
    onPublicKeyChange: (String) -> Unit,
    sshHost: String,
    onSshHostChange: (String) -> Unit,
    sshPort: String,
    onSshPortChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onPasswordVisibleChange: (Boolean) -> Unit,
    probingDns: Boolean,
    probeMessage: String,
    onDetectDns: () -> Unit,
    diagnosing: Boolean,
    diagnosticLines: List<String>,
    onRunDiagnostics: () -> Unit,
    onSave: () -> Unit
) {
    GlassCard {
        SectionLabel("Engine")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            EngineTile(
                title = "SlowDNS",
                detail = "Locked for now",
                selected = false,
                enabled = false,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
            EngineTile(
                title = "V2Ray",
                detail = "VLESS / Trojan",
                selected = engine == ConnectionConfig.ENGINE_V2RAY,
                enabled = true,
                onClick = { onEngineChange(ConnectionConfig.ENGINE_V2RAY) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (engine == ConnectionConfig.ENGINE_V2RAY) {
        GlassCard {
            SectionTitle("V2Ray link", "Paste a vless://, trojan:// or vmess:// link (TCP or WebSocket, TLS or none)")
            Spacer(Modifier.height(12.dp))
            AppInput(v2rayLink, onV2rayLinkChange, "vless://, trojan:// or vmess:// link", "vless://uuid@host:443?security=tls&type=ws&path=%2Fws")
            val linkError = if (v2rayLink.isBlank()) {
                null
            } else {
                val errors = mutableListOf<String>()
                val link = V2RayLink.parse(v2rayLink.trim(), errors)
                if (link == null) errors.joinToString(" ").ifBlank { "The link could not be read." }
                else XrayConfig.build(link).error
            }
            linkError?.let { error ->
                Spacer(Modifier.height(6.dp))
                Text(error, color = CipherDanger, fontSize = 11.sp)
            }
        }
    }

    GlassCard {
        SectionTitle("DNS resolvers", "Comma separated IPv4 list, for example 8.8.8.8:53, 1.1.1.1:53")
        Spacer(Modifier.height(12.dp))
        AppInput(dnsAddress, onDnsChange, "DNS resolvers", "8.8.8.8:53", KeyboardType.Ascii)
        DnsList.parse(dnsAddress).error?.let { error ->
            Spacer(Modifier.height(6.dp))
            Text(error, color = CipherDanger, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(probeMessage, color = CipherMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onDetectDns,
                enabled = !probingDns,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherMint)
            ) {
                if (probingDns) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = CipherMint, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Bolt, null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Detect")
            }
        }
    }

    GlassCard {
        SectionTitle("DNSTT", "Delegated tunnel zone and the server's public key")
        Spacer(Modifier.height(12.dp))
        AppInput(tunnelDomain, onTunnelDomainChange, "Tunnel domain", "tunnel.example.com", KeyboardType.Ascii)
        Spacer(Modifier.height(10.dp))
        AppInput(publicKey, onPublicKeyChange, "Public key (64 hex)", "64 hexadecimal characters", KeyboardType.Ascii)
    }

    GlassCard {
        SectionTitle("Connection check", "Tests each resolver and the tunnel zone before you connect")
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onRunDiagnostics,
            enabled = !diagnosing,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherMint)
        ) {
            if (diagnosing) {
                CircularProgressIndicator(Modifier.size(16.dp), color = CipherMint, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Checking…")
            } else {
                Icon(Icons.Filled.Info, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Run connection check")
            }
        }
        if (diagnosticLines.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            diagnosticLines.forEach { line ->
                Text(
                    line,
                    color = when {
                        line.startsWith("✓") -> CipherSuccess
                        line.startsWith("✗") || line.contains("✗") -> CipherDanger
                        else -> CipherMuted
                    },
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }

    GlassCard {
        SectionTitle("SSH account", "The host key is pinned on first connect; a changed key is rejected")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppInput(sshHost, onSshHostChange, "SSH host", "server.example.com", KeyboardType.Uri, Modifier.weight(1f))
            AppInput(sshPort, onSshPortChange, "Port", "22", KeyboardType.Number, Modifier.width(92.dp))
        }
        Spacer(Modifier.height(10.dp))
        AppInput(username, onUsernameChange, "Username", "SSH username", KeyboardType.Text)
        Spacer(Modifier.height(10.dp))
        AppInput(
            password,
            onPasswordChange,
            "Password",
            "SSH password",
            KeyboardType.Password,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { onPasswordVisibleChange(!passwordVisible) }) {
                    Icon(
                        if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = CipherMuted
                    )
                }
            }
        )
    }

    Button(
        onClick = onSave,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CipherMint, contentColor = CipherBackground)
    ) {
        Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Save server profile", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EngineTile(
    title: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .background(if (selected) CipherMint.copy(alpha = 0.12f) else CipherSurfaceRaised)
            .border(1.dp, if (selected) CipherMint.copy(alpha = 0.6f) else CipherBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            color = if (enabled) CipherText else CipherMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Text(detail, color = if (selected) CipherMint else CipherMuted, fontSize = 10.sp)
    }
}

@Composable
private fun LogsScreen(
    entries: List<ConnectionLogEntry>,
    onClear: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${entries.size} events",
                color = CipherMuted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onClear,
                enabled = entries.isNotEmpty(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Clear")
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Passwords and payload contents are never logged.",
            color = CipherMuted,
            fontSize = 11.sp
        )
    }

    if (entries.isEmpty()) {
        GlassCard {
            Text(
                "No events yet. Press Connect on the Home screen; progress and errors appear here.",
                color = CipherMuted,
                fontSize = 13.sp
            )
        }
    } else {
        entries.takeLast(150).asReversed().forEach { entry ->
            LogEntryRow(entry, timeFormatter)
        }
    }
}

@Composable
private fun LogEntryRow(entry: ConnectionLogEntry, timeFormatter: SimpleDateFormat) {
    val color = when (entry.level) {
        ConnectionLogLevel.INFO -> CipherMuted
        ConnectionLogLevel.SUCCESS -> CipherSuccess
        ConnectionLogLevel.WARNING -> CipherViolet
        ConnectionLogLevel.ERROR -> CipherDanger
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(timeFormatter.format(Date(entry.timestampMillis)), color = CipherMuted, fontSize = 10.sp)
            Spacer(Modifier.height(3.dp))
            Text(entry.level.name, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(entry.message, color = CipherText, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingsScreen(
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    onSave: () -> Unit,
    validationError: String?,
    phaseLabel: String,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onReset: () -> Unit
) {
    GlassCard {
        SectionTitle("Profile", "The name shown on the Home screen")
        Spacer(Modifier.height(12.dp))
        AppInput(profileName, onProfileNameChange, "Profile name", "My SlowDNS")
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherMint)
        ) {
            Text("Save profile", fontWeight = FontWeight.SemiBold)
        }
    }

    GlassCard {
        SectionTitle("Backup", "Import or export a .rv profile. Passwords are never included.")
        Spacer(Modifier.height(10.dp))
        InfoLine("Tunnel status", phaseLabel)
        InfoLine("Validation", validationError ?: "Ready to connect")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onImport,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                Icon(Icons.Filled.Folder, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                Icon(Icons.Filled.Key, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export")
            }
        }
    }

    GlassCard {
        SectionTitle("About", "Cipher Tunnel")
        Spacer(Modifier.height(8.dp))
        InfoLine("Version", "1.3.0")
        InfoLine("Transport", "DNSTT + SSH")
        InfoLine("IPv6 / UDP", "Blocked")
        InfoLine("Developer", "Omar Faruk")
        Spacer(Modifier.height(8.dp))
        Text(
            "The app needs a working Wi-Fi or mobile data connection. It cannot create data access on its own.",
            color = CipherMuted,
            fontSize = 11.sp
        )
    }

    Button(
        onClick = onReset,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CipherDanger.copy(alpha = 0.14f),
            contentColor = CipherDanger
        )
    ) {
        Text("Reset saved configuration", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BottomBar(selected: AppDestination, onSelected: (AppDestination) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .background(CipherSurface)
            .border(1.dp, CipherBorder)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        AppDestination.entries.forEach { destination ->
            val active = selected == destination
            val color by animateColorAsState(if (active) CipherMint else CipherMuted, label = "navColor")
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) CipherMint.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable { onSelected(destination) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(destination.icon, destination.label, tint = color, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(3.dp))
                Text(
                    destination.label,
                    color = color,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(22.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = CipherMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp
    )
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = CipherMuted, fontSize = 11.sp)
    }
}

@Composable
private fun InlineNotice(text: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Info, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = CipherText, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = CipherMuted, fontSize = 12.sp)
        Text(value, color = CipherText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AppInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = CipherMuted, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(14.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = CipherText, fontSize = 14.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = CipherText,
            unfocusedTextColor = CipherText,
            focusedBorderColor = CipherMint,
            unfocusedBorderColor = CipherBorder,
            focusedLabelColor = CipherMint,
            unfocusedLabelColor = CipherMuted,
            cursorColor = CipherMint
        )
    )
}

/**
 * Runs the checks that Kotlin can do on its own: key format, each resolver, and the tunnel zone.
 * Blocking network calls; call from a background dispatcher.
 */
private fun runTunnelDiagnostics(dnsInput: String, zoneInput: String, keyInput: String): List<String> {
    val lines = mutableListOf<String>()
    val key = keyInput.trim()
    lines += if (Regex("^[0-9a-fA-F]{64}$").matches(key)) {
        "✓ Public key format is valid (64 hex characters)."
    } else {
        "✗ Public key must be exactly 64 hex characters."
    }

    val zone = zoneInput.trim().trimEnd('.')
    if (zone.isBlank() || !zone.contains('.')) {
        lines += "✗ Tunnel domain must be a zone such as t.example.com."
        return lines
    }
    lines += "• Tunnel zone: $zone"

    val resolvers = DnsList.parse(dnsInput)
    resolvers.error?.let {
        lines += "✗ $it"
        return lines
    }

    for (endpoint in resolvers.endpoints) {
        val plain = DnsDiagnostics.check(endpoint, "example.com")
        lines += if (plain.answered) {
            "✓ $endpoint answers normal DNS (${plain.latencyMillis} ms)."
        } else {
            "✗ $endpoint does not answer normal DNS. ${plain.message}"
        }
        if (plain.answered) {
            val zoneCheck = DnsDiagnostics.check(endpoint, DnsDiagnostics.probeName(zone))
            lines += if (zoneCheck.answered && zoneCheck.rcode == 0) {
                "✓ Zone query through $endpoint got a DNS answer."
            } else {
                "✗ Zone query through $endpoint: ${zoneCheck.message}"
            }
        }
    }
    lines += "• The Noise handshake and SSH run inside the tunnel. Check the Logs after Connect."
    return lines
}

private fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, secs)
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (value >= 100) "%.0f %s".format(value, units[unit])
    else if (value >= 10) "%.1f %s".format(value, units[unit])
    else "%.2f %s".format(value, units[unit])
}
