package com.ciphertunnel.app.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.ciphertunnel.app.data.DnsProbe
import com.ciphertunnel.app.data.ProfileBackup
import com.ciphertunnel.app.service.TunnelPhase
import com.ciphertunnel.app.service.TunnelUiState
import com.ciphertunnel.app.service.ConnectionLogEntry
import com.ciphertunnel.app.service.ConnectionLogLevel
import com.ciphertunnel.app.service.ConnectionLogStore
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
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    SERVER("Server", Icons.Filled.Dns),
    PAYLOAD("Payload", Icons.Filled.Terminal),
    CONFIGS("Configs", Icons.Filled.Folder),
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
    var probeMessage by rememberSaveable { mutableStateOf("Use the fastest public DNS response.") }
    var speedMode by rememberSaveable { mutableIntStateOf(prefs.getInt("speed_mode", 1).coerceIn(0, 2)) }
    var payload by rememberSaveable { mutableStateOf("GET / HTTP/1.1\\r\\nHost: [host]\\r\\nConnection: Keep-Alive\\r\\n\\r\\n") }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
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
        speedMode = speedMode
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
                .commit()
            profileMessage = if (saved) {
                "Configuration saved securely on this device."
            } else {
                "Couldn't save the configuration. Check device storage and try again."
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

    LaunchedEffect(profileName, dnsAddress, tunnelDomain, publicKey, sshHost, sshPort, sshFingerprint, username, password, speedMode) {
        delay(700)
        saveProfile()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF071422), CipherBackground)
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (profileMessage.isNotBlank()) {
                    Text(
                        profileMessage,
                        color = if (profileMessage.startsWith("Couldn't")) CipherDanger else CipherSuccess,
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    )
                }
                when (AppDestination.entries[currentDestination]) {
                    AppDestination.HOME -> HomeScreen(
                        profileName = profileName,
                        tunnelState = tunnelState,
                        elapsedSeconds = elapsedSeconds,
                        speedMode = speedMode,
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
                                probeMessage = "Checking resolver response times..."
                                try {
                                    val result = DnsProbe.detectBest(context, tunnelDomain) { event ->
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
                        onSave = { saveProfile() }
                    )

                    AppDestination.PAYLOAD -> PayloadScreen(
                        payload = payload,
                        onPayloadChange = { payload = it },
                        sshHost = sshHost,
                        dnsAddress = dnsAddress
                    )

                    AppDestination.CONFIGS -> ConfigScreen(
                        profileName = profileName,
                        onProfileNameChange = { profileName = it },
                        tunnelState = tunnelState,
                        onSave = { saveProfile() },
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
                        validationError = validationError
                    )

                    AppDestination.LOGS -> ConnectionLogsScreen(
                        entries = connectionLogs,
                        onClear = { ConnectionLogStore.clear() }
                    )

                    AppDestination.SETTINGS -> SettingsScreen(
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
                            profileMessage = "Configuration reset."
                        }
                    )
                }
            }

            BottomNavigation(
                selected = AppDestination.entries[currentDestination],
                onSelected = { currentDestination = it.ordinal }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    profileName: String,
    tunnelState: TunnelUiState,
    elapsedSeconds: Long,
    speedMode: Int,
    onSpeedModeChange: (Int) -> Unit,
    canStart: Boolean,
    isConnecting: Boolean,
    isConnected: Boolean,
    isError: Boolean,
    validationError: String?,
    onViewLogs: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    Header(profileName = profileName)

    ProfileCard(profileName = profileName, tunnelState = tunnelState)

    MainConnectionCard(
        tunnelState = tunnelState,
        elapsedSeconds = elapsedSeconds,
        canStart = canStart,
        isConnecting = isConnecting,
        isConnected = isConnected,
        validationError = validationError,
        onPrimaryAction = onPrimaryAction
    )

    if (isError) StatusMessage(tunnelState)

    OutlinedButton(
        onClick = onViewLogs,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("VIEW CONNECTION LOGS")
    }

    SpeedCard(selected = speedMode, onSelected = onSpeedModeChange)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TrafficCard(
            "Upload Speed",
            "${formatBytes(tunnelState.txBytesPerSecond)}/s",
            "${formatBytes(tunnelState.txBytes)} total",
            Modifier.weight(1f),
            Icons.Filled.Bolt
        )
        TrafficCard(
            "Download Speed",
            "${formatBytes(tunnelState.rxBytesPerSecond)}/s",
            "${formatBytes(tunnelState.rxBytes)} total",
            Modifier.weight(1f),
            Icons.Filled.Speed
        )
    }
}

@Composable
private fun Header(profileName: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "CUSTOM SERVER",
                color = CipherText,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "Encrypted Tunnel Console",
                color = CipherMuted,
                fontSize = 13.sp
            )
        }
        Icon(
            Icons.Filled.Settings,
            contentDescription = "Settings",
            tint = CipherMint,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(CipherMint.copy(alpha = 0.12f))
                .border(1.dp, CipherMint.copy(alpha = 0.28f), CircleShape)
                .padding(10.dp)
        )
    }
}

@Composable
private fun ProfileCard(profileName: String, tunnelState: TunnelUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(CipherMint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Dns, null, tint = CipherMint)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Active Profile", color = CipherMuted, fontSize = 11.sp)
            Spacer(Modifier.height(3.dp))
            Text(profileName, color = CipherText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        ProtocolBadge(if (tunnelState.phase == TunnelPhase.CONNECTED) "SlowDNS" else "dnstt")
    }
}

@Composable
private fun MainConnectionCard(
    tunnelState: TunnelUiState,
    elapsedSeconds: Long,
    canStart: Boolean,
    isConnecting: Boolean,
    isConnected: Boolean,
    validationError: String?,
    onPrimaryAction: () -> Unit
) {
    val connectedColor by animateColorAsState(
        if (isConnected) CipherSuccess else CipherMint,
        label = "connectionColor"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF13243B), Color(0xFF101A2C), Color(0xFF11172A))
                )
            )
            .border(1.dp, Color(0xFF315D73), RoundedCornerShape(26.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StatusChip(
                text = when (tunnelState.phase) {
                    TunnelPhase.CONNECTED -> "CONNECTED"
                    TunnelPhase.CONNECTING -> "CONNECTING"
                    TunnelPhase.ERROR -> "ATTENTION"
                    TunnelPhase.DISCONNECTED -> "DISCONNECTED"
                },
                color = when (tunnelState.phase) {
                    TunnelPhase.CONNECTED -> CipherSuccess
                    TunnelPhase.CONNECTING -> CipherMint
                    TunnelPhase.ERROR -> CipherDanger
                    TunnelPhase.DISCONNECTED -> CipherMuted
                }
            )
            StatusChip("AUTO", CipherMint)
        }

        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .size(190.dp)
                .clip(CircleShape)
                .background(connectedColor.copy(alpha = 0.055f))
                .border(2.dp, connectedColor.copy(alpha = 0.78f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(174.dp)
                    .clip(CircleShape)
                    .border(7.dp, connectedColor.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = onPrimaryAction,
                    enabled = isConnected || isConnecting || canStart,
                    modifier = Modifier.size(132.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConnected || isConnecting) CipherDanger.copy(alpha = 0.15f) else connectedColor.copy(alpha = 0.11f),
                        contentColor = if (isConnected || isConnecting) CipherDanger else connectedColor,
                        disabledContainerColor = CipherSurfaceRaised,
                        disabledContentColor = CipherMuted
                    )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        if (isConnecting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.height(4.dp))
                            Text("CANCEL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text(if (isConnected) "DISCONNECT" else "CONNECT", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(formatDuration(elapsedSeconds), color = CipherText, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
        Text("Duration", color = CipherMuted, fontSize = 11.sp)

        if (!canStart && !isConnecting && !isConnected) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = validationError ?: "Complete the server profile to connect.",
                color = CipherDanger,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SpeedCard(selected: Int, onSelected: (Int) -> Unit) {
    val modes = listOf("Slow" to "1 flow", "Medium" to "4 flows", "Turbo" to "8 flows")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Speed Mode", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            ProtocolBadge(modes[selected].second)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEachIndexed { index, mode ->
                val active = selected == index
                val activeColor by animateColorAsState(if (active) CipherMint else CipherMuted, label = "speedColor")
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) CipherMint.copy(alpha = 0.12f) else CipherSurfaceRaised)
                        .border(1.dp, if (active) CipherMint else CipherBorder, RoundedCornerShape(18.dp))
                        .clickable { onSelected(index) }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(mode.first, color = activeColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(mode.second, color = CipherMuted, fontSize = 10.sp)
                }
            }
            Text(
                "This sets concurrent TCP connection setup only; it cannot increase carrier/server bandwidth.",
                color = CipherMuted,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 9.dp)
            )
        }
    }
}

@Composable
private fun TrafficCard(title: String, speed: String, total: String, modifier: Modifier, icon: ImageVector) {
    Column(
        modifier = modifier
            .height(120.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(CipherMint.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = CipherMint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(title, color = CipherMuted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text(speed, color = CipherText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(total, color = CipherMuted, fontSize = 10.sp)
    }
}

@Composable
private fun ServerScreen(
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
    onSave: () -> Unit
) {
    ScreenTitle("Server", "SlowDNS and SSH profile")
    Panel {
        SectionHeading(Icons.Filled.Dns, "DNS resolver", "Detect tests available resolvers and fills the fastest responding IP.")
        Spacer(Modifier.height(12.dp))
        AppInput(dnsAddress, onDnsChange, "DNS address", "8.8.8.8:53", KeyboardType.Ascii)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(probeMessage, color = CipherMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onDetectDns, enabled = !probingDns, shape = RoundedCornerShape(12.dp)) {
                if (probingDns) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.Bolt, null, tint = CipherMint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("DETECT & SELECT")
            }
        }
    }
    Panel {
        SectionHeading(Icons.Filled.Key, "SlowDNS details", "Delegated zone and public DNSTT key.")
        Spacer(Modifier.height(12.dp))
        AppInput(tunnelDomain, onTunnelDomainChange, "Tunnel domain", "tunnel.example.com", KeyboardType.Ascii)
        Spacer(Modifier.height(10.dp))
        AppInput(publicKey, onPublicKeyChange, "DNSTT public key", "64 hexadecimal characters", KeyboardType.Ascii)
    }
    Panel {
        SectionHeading(Icons.Filled.Lock, "SSH account", "The SSH key is pinned on first connection; key changes are rejected.")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppInput(sshHost, onSshHostChange, "SSH host", "server.example.com", KeyboardType.Uri, Modifier.weight(1f))
            AppInput(sshPort, onSshPortChange, "Port", "22", KeyboardType.Number, Modifier.width(86.dp))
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
                    Icon(if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null, tint = CipherMuted)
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
        Text("SAVE SERVER PROFILE", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PayloadScreen(payload: String, onPayloadChange: (String) -> Unit, sshHost: String, dnsAddress: String) {
    ScreenTitle("Payload", "Transport status")
    Panel {
        SectionHeading(Icons.Filled.Terminal, "HTTP payload preview", "Not used by the DNSTT + SSH transport.")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = payload,
            onValueChange = onPayloadChange,
            modifier = Modifier.fillMaxWidth().height(220.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = CipherText, fontSize = 12.sp),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CipherMint,
                unfocusedBorderColor = CipherBorder,
                cursorColor = CipherMint
            )
        )
    }
    Panel {
        SectionHeading(Icons.Filled.Info, "Connection mapping", "Payload placeholders are resolved locally.")
        Spacer(Modifier.height(10.dp))
        InfoRow("SSH target", sshHost.ifBlank { "Not configured" })
        InfoRow("DNS resolver", dnsAddress)
        InfoRow("[host]", "Uses configured tunnel domain")
        Text(
            "This text is saved only as a local preview. It is not injected into DNS, TLS, or SSH traffic.",
            color = CipherMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun ConfigScreen(
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    tunnelState: TunnelUiState,
    onSave: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    validationError: String?
) {
    ScreenTitle("Configs", "Profiles and backups")
    Panel {
        SectionHeading(Icons.Filled.Folder, "Active configuration", "Save this device's current server profile.")
        Spacer(Modifier.height(12.dp))
        AppInput(profileName, onProfileNameChange, "Profile name", "My SlowDNS")
        Spacer(Modifier.height(12.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
            Text("SAVE CURRENT PROFILE", fontWeight = FontWeight.Bold)
        }
    }
    Panel {
        SectionHeading(Icons.Filled.Shield, "Profile backup", "Import or export a .rv JSON profile.")
        Spacer(Modifier.height(8.dp))
        InfoRow("VPN status", tunnelState.phase.name.lowercase().replaceFirstChar { it.uppercase() })
        InfoRow("Validation", validationError ?: "Ready")
        Text(
            "Backups never include the SSH password. Enter it again after importing.",
            color = CipherMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                Text("IMPORT .RV / .TXT")
            }
            OutlinedButton(onClick = onExport, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                Text("EXPORT .RV")
            }
        }
    }
}

@Composable
private fun ConnectionLogsScreen(
    entries: List<ConnectionLogEntry>,
    onClear: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    ScreenTitle("Connection Logs", "Live tunnel diagnostics · newest first")
    Panel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${entries.size} events · kept only while the app is open",
                color = CipherMuted,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = onClear, enabled = entries.isNotEmpty(), shape = RoundedCornerShape(12.dp)) {
                Text("CLEAR")
            }
        }
        Text(
            "Secrets and payload contents are not logged. DNS details depend on what the transport exposes.",
            color = CipherMuted,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }

    if (entries.isEmpty()) {
        Panel {
            Text(
                "No connection events yet. Tap Connect; progress and errors will appear here.",
                color = CipherMuted,
                fontSize = 12.sp
            )
        }
    } else {
        entries.takeLast(120).asReversed().forEach { entry ->
            LogEntryRow(entry, timeFormatter)
        }
    }
}

@Composable
private fun LogEntryRow(entry: ConnectionLogEntry, timeFormatter: SimpleDateFormat) {
    val color = when (entry.level) {
        ConnectionLogLevel.INFO -> CipherMuted
        ConnectionLogLevel.SUCCESS -> CipherSuccess
        ConnectionLogLevel.WARNING -> CipherMint
        ConnectionLogLevel.ERROR -> CipherDanger
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            timeFormatter.format(Date(entry.timestampMillis)),
            color = CipherMuted,
            fontSize = 10.sp,
            modifier = Modifier.padding(end = 9.dp, top = 1.dp)
        )
        Text(
            entry.level.name,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
        )
        Text(entry.message, color = CipherText, fontSize = 11.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingsScreen(
    onReset: () -> Unit
) {
    ScreenTitle("Settings", "Tunnel behavior and privacy")
    Panel {
        SectionHeading(Icons.Filled.Settings, "Tunnel behavior", "What this build currently supports.")
        Spacer(Modifier.height(8.dp))
        InfoRow("DNS while connected", "Routed through SSH")
        InfoRow("Other UDP / IPv6", "Blocked")
        InfoRow("Reconnect after tunnel loss", "Up to 5 retries")
        InfoRow("SSH keepalive", "15 sec; 3 missed replies")
        InfoRow("Xiaomi battery control", "May need system settings")
        Text(
            "The app cannot create mobile data access. A valid Wi-Fi connection or active mobile data plan is required.",
            color = CipherMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
    Panel {
        SectionHeading(Icons.Filled.Info, "About", "Application and tunnel information.")
        Spacer(Modifier.height(8.dp))
        InfoRow("Application", "Cipher Tunnel")
        InfoRow("Version", "1.3.1")
        InfoRow("Transport", "DNSTT + SSH")
        InfoRow("IPv6 / UDP", "Blocked")
        Spacer(Modifier.height(8.dp))
        Text(
            "Developer",
            color = CipherMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            "Omar Faruk",
            color = CipherText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
    Button(
        onClick = onReset,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CipherDanger.copy(alpha = 0.16f), contentColor = CipherDanger)
    ) {
        Text("RESET SAVED CONFIGURATION", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BottomNavigation(selected: AppDestination, onSelected: (AppDestination) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .background(Color(0xFF101827).copy(alpha = 0.98f))
            .border(BorderStroke(1.dp, CipherBorder))
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        AppDestination.entries.forEach { destination ->
            val active = selected == destination
            val color by animateColorAsState(if (active) CipherMint else CipherMuted, label = "navColor")
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) CipherMint.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable { onSelected(destination) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(destination.icon, destination.label, tint = color, modifier = Modifier.size(21.dp))
                Spacer(Modifier.height(4.dp))
                Text(destination.label, color = color, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun ScreenTitle(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)) {
        Text(title, color = CipherText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = CipherMuted, fontSize = 12.sp)
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CipherSurface)
            .border(1.dp, CipherBorder, RoundedBorderShape(22.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun RoundedBorderShape(radius: androidx.compose.ui.unit.Dp) = RoundedCornerShape(radius)

@Composable
private fun SectionHeading(icon: ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(CipherMint.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = CipherMint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = CipherText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = CipherMuted, fontSize = 10.sp)
        }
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
        label = { Text(label, fontSize = 11.sp) },
        placeholder = { Text(placeholder, color = CipherMuted, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(15.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = CipherText, fontSize = 13.sp),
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

@Composable
private fun StatusChip(text: String, color: Color) {
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.11f)).padding(horizontal = 10.dp, vertical = 7.dp),
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp
    )
}

@Composable
private fun ProtocolBadge(text: String) {
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(CipherMint.copy(alpha = 0.10f)).border(1.dp, CipherMint.copy(alpha = 0.30f), RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
        color = CipherMint,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun StatusMessage(state: TunnelUiState) {
    val color = if (state.phase == TunnelPhase.ERROR) CipherDanger else CipherSuccess
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.09f)).border(1.dp, color.copy(alpha = 0.20f), RoundedCornerShape(16.dp)).padding(13.dp)
    ) {
        Icon(if (state.phase == TunnelPhase.ERROR) Icons.Filled.Info else Icons.Filled.CheckCircle, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text(state.message, color = CipherText, fontSize = 11.sp)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = CipherMuted, fontSize = 11.sp)
        Text(value, color = CipherText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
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
