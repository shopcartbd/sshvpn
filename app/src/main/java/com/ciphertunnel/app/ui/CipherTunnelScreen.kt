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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import com.ciphertunnel.app.data.LockedBackup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.ciphertunnel.app.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
import com.ciphertunnel.app.data.ProfileBackup
import com.ciphertunnel.app.data.V2RayLink
import com.ciphertunnel.app.data.XrayConfig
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
    SERVER("Configs", Icons.Filled.Dns),
    LOGS("Logs", Icons.Filled.Terminal),
    SETTINGS("Settings", Icons.Filled.Settings)
}

private val CardShape = RoundedCornerShape(20.dp)
private val ControlShape = RoundedCornerShape(12.dp)

@Composable
fun CipherTunnelScreen(
    tunnelState: TunnelUiState,
    onConnect: (ConnectionConfig) -> Unit,
    onDisconnect: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences("cipher_tunnel_profiles", Context.MODE_PRIVATE) }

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
            "" to "Saved password couldn't be unlocked. Enter it again and save."
        }
    }
    var password by remember { mutableStateOf(initialPassword.first) }
    var profileMessage by rememberSaveable { mutableStateOf(initialPassword.second.orEmpty()) }
    var passwordVisible by remember { mutableStateOf(false) }
    var probingDns by remember { mutableStateOf(false) }
    var probeMessage by rememberSaveable { mutableStateOf("") }
    var speedMode by rememberSaveable { mutableIntStateOf(prefs.getInt("speed_mode", 1).coerceIn(0, 2)) }
    // SlowDNS is locked in this build; V2Ray is the only selectable engine.
    var engine by rememberSaveable { mutableIntStateOf(ConnectionConfig.ENGINE_V2RAY) }
    var v2Form by remember { mutableStateOf(loadV2Form(prefs)) }
    var v2Status by remember { mutableStateOf("") }
    var v2StatusOk by remember { mutableStateOf(true) }
    // Memoized: the link JSON is only rebuilt when the form changes, not on every recomposition.
    val v2Build = remember(v2Form) { v2Form.toLink() }
    val v2rayLink = remember(v2Build) { v2Build.link?.toUri().orEmpty() }
    var diagnosing by remember { mutableStateOf(false) }
    var diagnosticLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var lockedDialog by remember { mutableStateOf<LockedDialog?>(null) }
    var lockedDialogError by remember { mutableStateOf<String?>(null) }
    var lockedImportText by remember { mutableStateOf<String?>(null) }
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
    val validationError = if (engine == ConnectionConfig.ENGINE_V2RAY) {
        v2Build.error ?: config.validationError()
    } else {
        config.validationError()
    }
    val isConnected = tunnelState.phase == TunnelPhase.CONNECTED
    val isConnecting = tunnelState.phase == TunnelPhase.CONNECTING
    val isError = tunnelState.phase == TunnelPhase.ERROR

    fun saveProfile(commit: Boolean = true): Boolean {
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
                .putV2Form(v2Form)
                .let { editor ->
                    // Explicit saves wait for the disk; auto-save writes in the background.
                    if (commit) editor.commit() else { editor.apply(); true }
                }
            profileMessage = if (saved) {
                "Saved on this device."
            } else {
                "Couldn't save. Check storage and try again."
            }
            saved
        } catch (e: Exception) {
            profileMessage = "Couldn't save: ${e.message ?: "storage error"}"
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
                profileMessage = "Exported."
            } catch (e: Exception) {
                profileMessage = "Couldn't export: ${e.message ?: "file access failed"}"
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
                val text = String(bytes, Charsets.UTF_8)
                if (LockedBackup.isLocked(text)) {
                    lockedImportText = text
                    lockedDialogError = null
                    lockedDialog = LockedDialog.IMPORT
                    return@rememberLauncherForActivityResult
                }
                val backup = ProfileBackup.fromFileContent(text)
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
                profileMessage = "Imported. Enter the password."
            } catch (e: Exception) {
                profileMessage = "Couldn't import: ${e.message ?: "invalid profile file"}"
            }
        }
    }

    LaunchedEffect(profileName, dnsAddress, tunnelDomain, publicKey, sshHost, sshPort, sshFingerprint, username, password, speedMode, engine, v2Form) {
        delay(700)
        saveProfile(commit = false)
    }

    val destination = AppDestination.entries[currentDestination]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CipherBackground)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppHeader(
                title = when (destination) {
                    AppDestination.HOME -> "Cipher VPN"
                    AppDestination.SERVER -> "Configs"
                    AppDestination.LOGS -> "Logs"
                    AppDestination.SETTINGS -> "Settings"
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
                    v2Form = v2Form,
                    onV2FormChange = { v2Form = it },
                    v2Error = v2Build.error,
                    v2Status = v2Status,
                    v2StatusOk = v2StatusOk,
                    onV2Paste = {
                        val errors = mutableListOf<String>()
                        val pasted = clipboard.getText()?.text.orEmpty().trim()
                        val link = V2RayLink.parse(pasted, errors)
                        if (link == null) {
                            v2Status = errors.joinToString(" ").ifBlank { "Clipboard has no valid link." }
                            v2StatusOk = false
                        } else {
                            v2Form = link.toForm()
                            // Show what this app cannot run (for example grpc or reality) instead of hiding it.
                            val unsupported = XrayConfig.build(link).error
                            v2Status = unsupported ?: "Filled from the link. Check the fields, then save."
                            v2StatusOk = unsupported == null
                        }
                    },
                    onV2Save = {
                        val built = v2Form.toLink()
                        if (built.error != null) {
                            v2Status = built.error
                            v2StatusOk = false
                        } else if (saveProfile()) {
                            v2Status = "Saved. Press Connect on Home."
                            v2StatusOk = true
                        } else {
                            v2Status = profileMessage
                            v2StatusOk = false
                        }
                    },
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
                            probeMessage = "Testing resolvers…"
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
                                probeMessage = "DNS check failed: ${e.message ?: "check network and try again"}"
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
                            lines.forEach { ConnectionLogStore.record(ConnectionLogLevel.INFO, "Check: $it") }
                        }
                    },
                    onSave = { saveProfile() }
                )

                AppDestination.LOGS -> LogsRoute(onClear = { ConnectionLogStore.clear() })

                AppDestination.SETTINGS -> SettingsScreen(
                    profileName = profileName,
                    onProfileNameChange = { profileName = it },
                    onSave = { saveProfile() },
                    phaseLabel = tunnelState.phase.name.lowercase().replaceFirstChar { it.uppercase() },
                    onImport = { importProfileLauncher.launch(arrayOf("*/*")) },
                    onExportLocked = {
                        lockedDialogError = null
                        lockedDialog = LockedDialog.EXPORT
                    },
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
                        engine = ConnectionConfig.ENGINE_V2RAY
                        v2Form = V2Form()
                        profileMessage = "Reset done."
                    }
                )
            }
        }

        lockedDialog?.let { mode ->
            LockedPasswordDialog(
                mode = mode,
                error = lockedDialogError,
                onDismiss = {
                    lockedDialog = null
                    lockedImportText = null
                },
                onConfirm = { lockPassword ->
                    if (mode == LockedDialog.EXPORT) {
                        try {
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
                            val plain = buildLockedPayload(backup, password, v2Form)
                            pendingProfileExport = LockedBackup.encrypt(plain, lockPassword)
                            lockedDialog = null
                            val safeName = profileName.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").ifBlank { "profile" }
                            exportProfileLauncher.launch("$safeName.cshield")
                        } catch (e: Exception) {
                            lockedDialogError = e.message ?: "Couldn't lock the profile."
                        }
                    } else {
                        val content = lockedImportText
                        if (content != null) {
                            try {
                                val payload = parseLockedPayload(LockedBackup.decrypt(content, lockPassword))
                                val p = payload.profile
                                profileName = p.profileName
                                dnsAddress = p.dnsAddress
                                tunnelDomain = p.tunnelDomain
                                publicKey = p.publicKey
                                sshHost = p.sshHost
                                sshPort = p.sshPort
                                sshFingerprint = p.sshFingerprint
                                username = p.username
                                speedMode = p.speedMode
                                password = payload.sshPassword
                                payload.v2?.let { v2Form = it }
                                saveProfile()
                                lockedDialog = null
                                lockedImportText = null
                                profileMessage = "Unlocked and imported."
                            } catch (e: Exception) {
                                lockedDialogError = "Wrong password, or the file is damaged."
                            }
                        }
                    }
                }
            )
        }

        BottomBar(
            selected = destination,
            onSelected = { currentDestination = it.ordinal }
        )
    }
}

/** Ticks once a second while connected. Only the composable that shows it recomposes. */
@Composable
private fun rememberElapsedSeconds(active: Boolean): Long {
    var seconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(active) {
        seconds = 0L
        while (active) {
            delay(1_000)
            seconds += 1
        }
    }
    return seconds
}

/** Collects logs here so a new log line does not recompose the whole screen. */
@Composable
private fun LogsRoute(onClear: () -> Unit) {
    val entries by ConnectionLogStore.entries.collectAsState()
    LogsScreen(entries = entries, onClear = onClear)
}

@Composable
private fun AppHeader(title: String, phase: TunnelPhase) {
    val status = statusFor(phase)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = null,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            color = CipherText,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(CipherSurface)
                .border(1.dp, CipherBorder, CircleShape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(status.color)
            )
            Spacer(Modifier.width(8.dp))
            Text(status.label, color = CipherText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private data class StatusView(val label: String, val color: Color)

private fun statusFor(phase: TunnelPhase): StatusView = when (phase) {
    TunnelPhase.CONNECTED -> StatusView("Connected", CipherSuccess)
    TunnelPhase.CONNECTING -> StatusView("Connecting", CipherViolet)
    TunnelPhase.ERROR -> StatusView("Error", CipherDanger)
    TunnelPhase.DISCONNECTED -> StatusView("Offline", CipherMuted)
}

@Composable
private fun HomeScreen(
    profileName: String,
    tunnelState: TunnelUiState,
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
    val elapsedSeconds = rememberElapsedSeconds(isConnected)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 6.dp)
    ) {
        ConnectButton(
            color = status.color,
            isConnected = isConnected,
            isConnecting = isConnecting,
            enabled = isConnected || isConnecting || canStart,
            onClick = onPrimaryAction
        )
        Spacer(Modifier.height(22.dp))
        Text(
            if (isConnected) formatDuration(elapsedSeconds) else status.label,
            color = CipherText,
            fontSize = if (isConnected) 34.sp else 22.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(Modifier.height(4.dp))
        Text(profileName, color = CipherMuted, fontSize = 13.sp)
        if (tunnelState.message.isNotBlank() && !isError) {
            Spacer(Modifier.height(6.dp))
            Text(tunnelState.message, color = CipherMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        if (!canStart && !isConnecting && !isConnected) {
            Spacer(Modifier.height(8.dp))
            Text(
                validationError ?: "Profile is incomplete",
                color = CipherDanger,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    if (isError) {
        InlineNotice(text = tunnelState.message, color = CipherDanger)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        TrafficTile(
            title = "Download",
            speed = "${formatBytes(tunnelState.rxBytesPerSecond)}/s",
            total = formatBytes(tunnelState.rxBytes),
            icon = Icons.Filled.ArrowDownward,
            modifier = Modifier.weight(1f)
        )
        TrafficTile(
            title = "Upload",
            speed = "${formatBytes(tunnelState.txBytesPerSecond)}/s",
            total = formatBytes(tunnelState.txBytes),
            icon = Icons.Filled.ArrowUpward,
            modifier = Modifier.weight(1f)
        )
    }

    if (engine == ConnectionConfig.ENGINE_DNSTT) {
        SectionCard {
            Text("Speed", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Slow", "Medium", "Turbo").forEachIndexed { index, label ->
                    Segment(
                        label = label,
                        selected = speedMode == index,
                        enabled = !isConnected && !isConnecting,
                        onClick = { onSpeedModeChange(index) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    TextButton(
        onClick = onViewLogs,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Filled.Terminal, null, tint = CipherMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Logs", color = CipherMuted, fontWeight = FontWeight.SemiBold)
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
    val animated by animateColorAsState(
        if (isConnected) CipherSuccess else if (isConnecting) CipherViolet else CipherMint,
        label = "connectColor"
    )
    val label = when {
        isConnecting -> "Cancel"
        isConnected -> "Stop"
        else -> "Connect"
    }
    Box(
        modifier = Modifier
            .size(208.dp)
            .clip(CircleShape)
            .background(animated.copy(alpha = 0.12f))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(188.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(animated, animated.copy(alpha = 0.55f))))
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        color = CipherSurface,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        tint = CipherSurface,
                        modifier = Modifier.size(52.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    label,
                    color = CipherSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TrafficTile(
    title: String,
    speed: String,
    total: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(CipherSurface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = CipherMint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, color = CipherMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(speed, color = CipherText, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(2.dp))
        Text(total, color = CipherMuted, fontSize = 11.sp)
    }
}

@Composable
private fun ServerScreen(
    engine: Int,
    onEngineChange: (Int) -> Unit,
    v2Form: V2Form,
    onV2FormChange: (V2Form) -> Unit,
    v2Error: String?,
    v2Status: String,
    v2StatusOk: Boolean,
    onV2Paste: () -> Unit,
    onV2Save: () -> Unit,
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
    SectionCard {
        Text("Engine", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Segment(
                label = "SlowDNS  ·  soon",
                selected = false,
                enabled = false,
                onClick = {},
                modifier = Modifier.weight(1f)
            )
            Segment(
                label = "V2Ray",
                selected = engine == ConnectionConfig.ENGINE_V2RAY,
                enabled = true,
                onClick = { onEngineChange(ConnectionConfig.ENGINE_V2RAY) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (engine == ConnectionConfig.ENGINE_V2RAY) {
        V2RayForm(
            form = v2Form,
            onChange = onV2FormChange,
            error = v2Error,
            status = v2Status,
            statusOk = v2StatusOk,
            onPaste = onV2Paste,
            onSave = onV2Save
        )
    }

    // SlowDNS-only settings. Hidden while V2Ray is selected.
    if (engine == ConnectionConfig.ENGINE_DNSTT) {
    SectionCard {
        Text("DNS resolvers", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        AppInput(dnsAddress, onDnsChange, "Resolvers", KeyboardType.Ascii)
        DnsList.parse(dnsAddress).error?.let { error ->
            Spacer(Modifier.height(8.dp))
            Text(error, color = CipherDanger, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                probeMessage,
                color = CipherMuted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onDetectDns,
                enabled = !probingDns,
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                if (probingDns) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = CipherMint, strokeWidth = 2.dp)
                } else {
                    Text("Detect", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    SectionCard {
        Text("DNSTT", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        AppInput(tunnelDomain, onTunnelDomainChange, "Tunnel domain", KeyboardType.Ascii)
        Spacer(Modifier.height(10.dp))
        AppInput(publicKey, onPublicKeyChange, "Public key", KeyboardType.Ascii)
    }

    SectionCard {
        Text("SSH account", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppInput(sshHost, onSshHostChange, "Host", KeyboardType.Uri, Modifier.weight(1f))
            AppInput(sshPort, onSshPortChange, "Port", KeyboardType.Number, Modifier.width(96.dp))
        }
        Spacer(Modifier.height(10.dp))
        AppInput(username, onUsernameChange, "Username")
        Spacer(Modifier.height(10.dp))
        AppInput(
            password,
            onPasswordChange,
            "Password",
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

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Connection check",
                color = CipherText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onRunDiagnostics,
                enabled = !diagnosing,
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                if (diagnosing) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = CipherMint, strokeWidth = 2.dp)
                } else {
                    Text("Run", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (diagnosticLines.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            diagnosticLines.forEach { line ->
                Text(
                    line,
                    color = when {
                        line.startsWith("✓") -> CipherSuccess
                        line.contains("✗") -> CipherDanger
                        else -> CipherMuted
                    },
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }

    }

    if (engine == ConnectionConfig.ENGINE_DNSTT) Button(
        onClick = onSave,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = ControlShape,
        colors = ButtonDefaults.buttonColors(containerColor = CipherMint, contentColor = CipherBackground)
    ) {
        Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Save", fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
private fun LogsScreen(
    entries: List<ConnectionLogEntry>,
    onClear: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            "${entries.size} events",
            color = CipherMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClear, enabled = entries.isNotEmpty()) {
            Text("Clear", fontWeight = FontWeight.SemiBold)
        }
    }

    if (entries.isEmpty()) {
        SectionCard {
            Text("No events yet.", color = CipherMuted, fontSize = 14.sp)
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
            .clip(ControlShape)
            .background(CipherSurface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column {
            Text(timeFormatter.format(Date(entry.timestampMillis)), color = CipherMuted, fontSize = 10.sp)
            Spacer(Modifier.height(2.dp))
            Text(entry.level.name, color = color, fontSize = 9.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(12.dp))
        Text(entry.message, color = CipherText, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingsScreen(
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    onSave: () -> Unit,
    phaseLabel: String,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onExportLocked: () -> Unit,
    onReset: () -> Unit
) {
    SectionCard {
        Text("Profile name", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        AppInput(profileName, onProfileNameChange, "Name")
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = ControlShape,
            border = BorderStroke(1.dp, CipherBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
        ) {
            Text("Save", fontWeight = FontWeight.SemiBold)
        }
    }

    SectionCard {
        Text("Backup", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onImport,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                Icon(Icons.Filled.Folder, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                Icon(Icons.Filled.Key, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export")
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onExportLocked,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = ControlShape,
            border = BorderStroke(1.dp, CipherBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
        ) {
            Icon(Icons.Filled.Key, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Export locked (password)")
        }
    }

    SectionCard {
        Text("About", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        InfoLine("Version", "1.3.0")
        InfoLine("Status", phaseLabel)
        InfoLine("Developer", "Omar Faruk")
    }

    OutlinedButton(
        onClick = onReset,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = ControlShape,
        border = BorderStroke(1.dp, CipherDanger.copy(alpha = 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherDanger)
    ) {
        Text("Reset", fontWeight = FontWeight.Bold)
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
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        AppDestination.entries.forEach { destination ->
            val active = selected == destination
            val color by animateColorAsState(if (active) CipherText else CipherMuted, label = "navColor")
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ControlShape)
                    .background(if (active) CipherBackground else Color.Transparent)
                    .clickable { onSelected(destination) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    destination.icon,
                    destination.label,
                    tint = if (active) CipherMint else CipherMuted,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    destination.label,
                    color = color,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun LockedPasswordDialog(
    mode: LockedDialog,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val isExport = mode == LockedDialog.EXPORT
    val shownError = localError ?: error

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CipherSurface,
        title = {
            Text(
                if (isExport) "Set a password" else "Enter password",
                color = CipherText,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                AppInput(
                    password,
                    { password = it },
                    "Password",
                    KeyboardType.Password,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = CipherMuted
                            )
                        }
                    }
                )
                if (isExport) {
                    Spacer(Modifier.height(10.dp))
                    AppInput(
                        confirm,
                        { confirm = it },
                        "Confirm password",
                        KeyboardType.Password,
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()
                    )
                }
                shownError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = CipherDanger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    password.length < LockedBackup.MIN_PASSWORD_LENGTH ->
                        localError = "Use at least ${LockedBackup.MIN_PASSWORD_LENGTH} characters."
                    isExport && confirm != password ->
                        localError = "The two passwords don't match."
                    else -> {
                        localError = null
                        onConfirm(password)
                    }
                }
            }) {
                Text(if (isExport) "Lock and export" else "Unlock", color = CipherText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CipherMuted)
            }
        }
    )
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CipherSurface)
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun Segment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        selected -> CipherText
        else -> CipherSurfaceRaised
    }
    val fg = when {
        selected -> CipherSurface
        enabled -> CipherText
        else -> CipherMuted
    }
    Box(
        modifier = modifier
            .clip(ControlShape)
            .background(bg)
            .border(1.dp, if (selected) CipherText else CipherBorder, ControlShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InlineNotice(text: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(color.copy(alpha = 0.10f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = CipherText, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = CipherMuted, fontSize = 13.sp)
        Text(value, color = CipherText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AppInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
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
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = ControlShape,
        textStyle = TextStyle(color = CipherText, fontSize = 14.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = CipherText,
            unfocusedTextColor = CipherText,
            focusedBorderColor = CipherText,
            unfocusedBorderColor = CipherBorder,
            focusedLabelColor = CipherText,
            unfocusedLabelColor = CipherMuted,
            cursorColor = CipherMint,
            focusedContainerColor = CipherSurface,
            unfocusedContainerColor = CipherSurface
        )
    )
}

@Composable
private fun V2RayForm(
    form: V2Form,
    onChange: (V2Form) -> Unit,
    error: String?,
    status: String,
    statusOk: Boolean,
    onPaste: () -> Unit,
    onSave: () -> Unit
) {
    var secretVisible by remember { mutableStateOf(false) }
    val protocol = form.protocol
    val isShadowsocks = protocol == V2RayLink.Protocol.SHADOWSOCKS
    val isProxy = protocol == V2RayLink.Protocol.SOCKS || protocol == V2RayLink.Protocol.HTTP
    val tlsLocked = protocol == V2RayLink.Protocol.TROJAN
    val secretLabel = when (protocol) {
        V2RayLink.Protocol.VLESS, V2RayLink.Protocol.VMESS -> "UUID"
        else -> "Password"
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "V2Ray & Proxy",
                color = CipherText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onPaste,
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherText)
            ) {
                Text("Paste URI", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(14.dp))
        ProtocolTabs(
            selected = protocol,
            onSelect = { picked ->
                onChange(form.copy(protocol = picked, tls = if (picked == V2RayLink.Protocol.TROJAN) true else form.tls))
            }
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isShadowsocks) {
                DropdownField(
                    label = "Transport",
                    selectedText = when (form.transport) {
                        "ws" -> "WebSocket"
                        "tcp" -> "TCP"
                        else -> form.transport
                    },
                    options = listOf("tcp" to "TCP", "ws" to "WebSocket"),
                    onSelect = { onChange(form.copy(transport = it)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppInput(
                form.host,
                { onChange(form.copy(host = it)) },
                "Server host (or host:port)",
                KeyboardType.Uri,
                Modifier.weight(1f)
            )
            AppInput(
                form.port,
                { onChange(form.copy(port = it)) },
                "Port",
                KeyboardType.Number,
                Modifier.width(104.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        AppInput(
            form.secret,
            { onChange(form.copy(secret = it)) },
            secretLabel,
            KeyboardType.Password,
            visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { secretVisible = !secretVisible }) {
                    Icon(
                        if (secretVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = CipherMuted
                    )
                }
            }
        )
        if (isProxy) {
            Spacer(Modifier.height(10.dp))
            AppInput(form.username, { onChange(form.copy(username = it)) }, "Username (optional)")
        }
        if (isShadowsocks) {
            Spacer(Modifier.height(10.dp))
            AppInput(form.method, { onChange(form.copy(method = it)) }, "Method", KeyboardType.Ascii)
        }
        if (!isShadowsocks) {
            Spacer(Modifier.height(10.dp))
            AppInput(form.sni, { onChange(form.copy(sni = it)) }, "SNI (optional)", KeyboardType.Ascii)
        }
        if (!isShadowsocks && form.transport == "ws") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppInput(form.path, { onChange(form.copy(path = it)) }, "WS path", KeyboardType.Ascii, Modifier.weight(1f))
                AppInput(
                    form.hostHeader,
                    { onChange(form.copy(hostHeader = it)) },
                    "WS host header",
                    KeyboardType.Ascii,
                    Modifier.weight(1f)
                )
            }
        }
        if (!isShadowsocks) {
            Spacer(Modifier.height(6.dp))
            FormSwitch(
                label = "TLS",
                checked = form.tls || tlsLocked,
                enabled = !tlsLocked,
                onChange = { onChange(form.copy(tls = it)) }
            )
            if (form.tls || tlsLocked) {
                FormSwitch(
                    label = "Allow insecure TLS (skip certificate check)",
                    checked = form.insecure,
                    enabled = true,
                    onChange = { onChange(form.copy(insecure = it)) }
                )
                FormSwitch(
                    label = "Fragment TLS (DPI bypass)",
                    checked = form.fragment,
                    enabled = true,
                    onChange = { onChange(form.copy(fragment = it)) }
                )
            }
        }

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = CipherDanger, fontSize = 12.sp)
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = ControlShape,
            colors = ButtonDefaults.buttonColors(containerColor = CipherMint, contentColor = CipherBackground)
        ) {
            Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save V2Ray profile", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                status,
                color = if (statusOk) CipherSuccess else CipherDanger,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ProtocolTabs(selected: V2RayLink.Protocol, onSelect: (V2RayLink.Protocol) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        V2RayLink.Protocol.entries.forEach { protocol ->
            val active = protocol == selected
            Box(
                modifier = Modifier
                    .clip(ControlShape)
                    .background(if (active) CipherMint.copy(alpha = 0.15f) else CipherSurfaceRaised)
                    .border(1.dp, if (active) CipherMint else CipherBorder, ControlShape)
                    .clickable { onSelect(protocol) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    protocol.label,
                    color = if (active) CipherMint else CipherMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun <T> DropdownField(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ControlShape)
                .background(CipherSurface)
                .border(1.dp, CipherBorder, ControlShape)
                .clickable { expanded = true }
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = CipherMuted, fontSize = 11.sp)
                Text(selectedText, color = CipherText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Filled.ArrowDropDown, null, tint = CipherMuted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun FormSwitch(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = if (enabled) CipherText else CipherMuted,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CipherSurface,
                checkedTrackColor = CipherText,
                uncheckedThumbColor = CipherSurface,
                uncheckedTrackColor = CipherBorder,
                uncheckedBorderColor = CipherBorder
            )
        )
    }
}

/**
 * Runs the checks that Kotlin can do on its own: key format, each resolver, and the tunnel zone.
 * Blocking network calls; call from a background dispatcher.
 */
private fun runTunnelDiagnostics(dnsInput: String, zoneInput: String, keyInput: String): List<String> {
    val lines = mutableListOf<String>()
    val key = keyInput.trim()
    lines += if (Regex("^[0-9a-fA-F]{64}$").matches(key)) {
        "✓ Public key format OK"
    } else {
        "✗ Public key must be 64 hex characters"
    }

    val zone = zoneInput.trim().trimEnd('.')
    if (zone.isBlank() || !zone.contains('.')) {
        lines += "✗ Tunnel domain is invalid"
        return lines
    }
    lines += "• Zone: $zone"

    val resolvers = DnsList.parse(dnsInput)
    resolvers.error?.let {
        lines += "✗ $it"
        return lines
    }

    for (endpoint in resolvers.endpoints) {
        val plain = DnsDiagnostics.check(endpoint, "example.com")
        lines += if (plain.answered) {
            "✓ $endpoint answers (${plain.latencyMillis} ms)"
        } else {
            "✗ $endpoint no answer. ${plain.message}"
        }
        if (plain.answered) {
            val zoneCheck = DnsDiagnostics.check(endpoint, DnsDiagnostics.probeName(zone))
            lines += if (zoneCheck.answered && zoneCheck.rcode == 0) {
                "✓ Zone reachable via $endpoint"
            } else {
                "✗ Zone via $endpoint: ${zoneCheck.message}"
            }
        }
    }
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
