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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ciphertunnel.app.ui.theme.CipherAmber
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.ui.text.font.FontFamily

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
    var engine by rememberSaveable {
        mutableIntStateOf(
            prefs.getInt("engine", ConnectionConfig.ENGINE_V2RAY)
                .takeIf { it == ConnectionConfig.ENGINE_DNSTT || it == ConnectionConfig.ENGINE_V2RAY }
                ?: ConnectionConfig.ENGINE_V2RAY
        )
    }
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
    var showDns by rememberSaveable { mutableStateOf(false) }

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
    BackHandler(enabled = destination == AppDestination.SETTINGS && showDns) { showDns = false }
    val detectDns: () -> Unit = {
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
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CipherBackground)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (destination != AppDestination.LOGS) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val inDns = destination == AppDestination.SETTINGS && showDns
            AppHeader(
                title = if (inDns) "DNS resolvers" else when (destination) {
                    AppDestination.HOME -> "Cipher VPN"
                    AppDestination.SERVER -> "Configs"
                    AppDestination.LOGS -> "Logs"
                    AppDestination.SETTINGS -> "Settings"
                },
                phase = tunnelState.phase,
                onBack = if (inDns) ({ showDns = false }) else null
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
                    engine = engine,
                    tunnelState = tunnelState,
                    canStart = validationError == null,
                    isConnecting = isConnecting,
                    isConnected = isConnected,
                    isError = isError,
                    validationError = validationError,
                    onOpenConfigs = { currentDestination = AppDestination.SERVER.ordinal },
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
                            v2Status = unsupported ?: "Filled from the link. Check the fields below."
                            v2StatusOk = unsupported == null
                        }
                    },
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
                    }
                )

                AppDestination.LOGS -> LogsRoute(onClear = { ConnectionLogStore.clear() })

                AppDestination.SETTINGS -> if (showDns) {
                    DnsScreen(
                        dnsAddress = dnsAddress,
                        onDnsChange = { dnsAddress = it },
                        probingDns = probingDns,
                        probeMessage = probeMessage,
                        onDetectDns = detectDns
                    )
                } else SettingsScreen(
                    profileName = profileName,
                    onProfileNameChange = { profileName = it },
                    dnsSummary = dnsAddress.ifBlank { "Not set" },
                    onOpenDns = { showDns = true },
                    speedMode = speedMode,
                    onSpeedModeChange = { speedMode = it },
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

/** Rounded card with a faint neon border. Used for every block on every screen. */
private fun NeonCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CipherSurface)
            .border(1.dp, CipherMint.copy(alpha = 0.16f), CardShape)
            .padding(18.dp),
        content = content
    )
}

private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    NeonCard(content = content)
}

private fun SectionTitle(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = CipherMint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = CipherMint) {
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

private fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(ControlShape)
            .background(if (enabled) NeonGradient else Brush.horizontalGradient(listOf(CipherBorder, CipherBorder)))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = CipherBackground, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = CipherBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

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
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            color = CipherText,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f)
        )
        StatusPill(status)
    }
}

private fun StatusPill(status: StatusView) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(status.color.copy(alpha = 0.12f))
            .border(1.dp, status.color.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(status.color)
        )
        Spacer(Modifier.width(8.dp))
        Text(status.label, color = status.color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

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

    NeonCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.Public)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Selected profile", color = CipherMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    profileName.ifBlank { "Not set" },
                    color = CipherText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (engine == ConnectionConfig.ENGINE_DNSTT) "SlowDNS" else "V2Ray",
                    color = CipherMint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        ConnectButton(
            isConnected = isConnected,
            isConnecting = isConnecting,
            enabled = isConnected || isConnecting || canStart,
            onClick = onPrimaryAction
        )
        Spacer(Modifier.height(18.dp))
        Text(
            if (isConnected) formatDuration(elapsedSeconds) else status.label,
            color = CipherText,
            fontSize = if (isConnected) 36.sp else 24.sp,
            fontWeight = FontWeight.Black,
            fontFamily = if (isConnected) FontFamily.Monospace else null
        )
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
        NeonCard {
            SectionTitle("Speed mode", Icons.Filled.Bolt)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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

    NeonCard(modifier = Modifier.clickable(onClick = onViewLogs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.Terminal, tint = CipherViolet)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Connection logs", color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Latest connection events", color = CipherMuted, fontSize = 12.sp)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = CipherMuted)
        }
    }
}

/** The power button: concentric neon rings and a glowing core. The colour follows the tunnel state. */
private fun ConnectButton(
    isConnected: Boolean,
    isConnecting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val accent by animateColorAsState(
        if (isConnected) CipherSuccess else if (isConnecting) CipherViolet else CipherMint,
        label = "powerAccent"
    )
    val label = when {
        isConnecting -> "Cancel"
        isConnected -> "Stop"
        else -> "Connect"
    }
    Box(modifier = Modifier.size(236.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(236.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.05f))
        )
        Box(
            Modifier
                .size(208.dp)
                .clip(CircleShape)
                .border(1.dp, accent.copy(alpha = 0.30f), CircleShape)
        )
        Box(
            Modifier
                .size(186.dp)
                .clip(CircleShape)
                .border(2.dp, accent.copy(alpha = if (enabled) 0.85f else 0.25f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(accent.copy(alpha = if (enabled) 0.50f else 0.12f), CipherSurface)))
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(40.dp),
                        color = accent,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (enabled) CipherText else CipherMuted,
                        modifier = Modifier.size(54.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(label, color = CipherText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun TrafficTile(
    title: String,
    speed: String,
    total: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    NeonCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, modifier = Modifier.size(34.dp), tint = CipherMint)
            Spacer(Modifier.width(8.dp))
            Text(title, color = CipherMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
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
    diagnosing: Boolean,
    diagnosticLines: List<String>,
    onRunDiagnostics: () -> Unit
) {
    NeonCard {
        SectionTitle("Engine", Icons.Filled.Tune)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Segment(
                label = "SlowDNS",
                selected = engine == ConnectionConfig.ENGINE_DNSTT,
                enabled = true,
                onClick = { onEngineChange(ConnectionConfig.ENGINE_DNSTT) },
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
            onPaste = onV2Paste
        )
    }

    // SlowDNS-only settings. Hidden while V2Ray is selected.
    if (engine == ConnectionConfig.ENGINE_DNSTT) {
        NeonCard {
            SectionTitle("DNSTT", Icons.Filled.Key)
            Spacer(Modifier.height(12.dp))
            AppInput(tunnelDomain, onTunnelDomainChange, "Tunnel domain", KeyboardType.Ascii)
            Spacer(Modifier.height(10.dp))
            AppInput(publicKey, onPublicKeyChange, "Public key", KeyboardType.Ascii)
        }

        NeonCard {
            SectionTitle("SSH account", Icons.Filled.Lock)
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

        NeonCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Connection check", Icons.Filled.CheckCircle, modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = onRunDiagnostics,
                    enabled = !diagnosing,
                    shape = ControlShape,
                    border = BorderStroke(1.dp, CipherMint.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherMint)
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
}

private fun LogsScreen(
    entries: List<ConnectionLogEntry>,
    onClear: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Text(
        "${entries.size} events",
        color = CipherMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )

    if (entries.isEmpty()) {
        NeonCard {
            Text("No events yet. Connect to see the steps here.", color = CipherMuted, fontSize = 14.sp)
        }
    } else {
        NeonCard {
            entries.takeLast(150).asReversed().forEachIndexed { index, entry ->
                if (index > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(CipherBorder)
                    )
                }
                LogEntryRow(entry, timeFormatter)
            }
        }
        GradientButton(text = "Clear logs", icon = Icons.Filled.DeleteSweep, onClick = onClear)
    }
}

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
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    timeFormatter.format(Date(entry.timestampMillis)),
                    color = CipherMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.width(8.dp))
                Text(entry.level.name, color = color, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(3.dp))
            Text(entry.message, color = CipherText, fontSize = 13.sp)
        }
    }
}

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
    NeonCard {
        SectionTitle("Profile", Icons.Filled.Tune)
        Spacer(Modifier.height(12.dp))
        AppInput(profileName, onProfileNameChange, "Profile name")
        Spacer(Modifier.height(12.dp))
        GradientButton(text = "Save profile", icon = Icons.Filled.CheckCircle, onClick = onSave)
    }

    NeonCard {
        SectionTitle("Backup", Icons.Filled.Folder)
        Spacer(Modifier.height(6.dp))
        SettingsRow(Icons.Filled.FileDownload, "Import profile", "Open a .rv or .cshield file", onImport)
        SettingsRow(Icons.Filled.FileUpload, "Export profile", "Plain file, no password", onExport)
        SettingsRow(Icons.Filled.Lock, "Export locked", "Protected with your password", onExportLocked)
    }

    NeonCard {
        SectionTitle("About", Icons.Filled.Info)
        Spacer(Modifier.height(6.dp))
        InfoLine("Version", "1.3.0")
        InfoLine("Status", phaseLabel)
        InfoLine("Developer", "Omar Faruk")
    }

    OutlinedButton(
        onClick = onReset,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = ControlShape,
        border = BorderStroke(1.dp, CipherDanger.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherDanger)
    ) {
        Text("Reset all settings", fontWeight = FontWeight.Bold)
    }
}

private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = CipherText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = CipherMuted, fontSize = 12.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = CipherMuted)
    }
}

private fun BottomBar(selected: AppDestination, onSelected: (AppDestination) -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CipherSurface)
                .border(1.dp, CipherMint.copy(alpha = 0.18f), shape)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AppDestination.entries.forEach { destination ->
                val active = selected == destination
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (active) CipherMint.copy(alpha = 0.14f) else Color.Transparent)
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
                        color = if (active) CipherMint else CipherMuted,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

private fun Segment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fill = if (selected) Modifier.background(NeonGradient) else Modifier.background(CipherSurfaceRaised)
    Box(
        modifier = modifier
            .clip(ControlShape)
            .then(fill)
            .border(1.dp, if (selected) Color.Transparent else CipherBorder, ControlShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = when {
                selected -> CipherBackground
                enabled -> CipherText
                else -> CipherMuted
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun InlineNotice(text: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.35f), ControlShape)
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

private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = CipherMuted, fontSize = 13.sp)
        Text(value, color = CipherText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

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
            focusedBorderColor = CipherMint,
            unfocusedBorderColor = CipherBorder,
            focusedLabelColor = CipherMint,
            unfocusedLabelColor = CipherMuted,
            cursorColor = CipherMint,
            focusedContainerColor = CipherSurfaceRaised,
            unfocusedContainerColor = CipherSurfaceRaised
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
    onPaste: () -> Unit
) {
    var secretVisible by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    val protocol = form.protocol
    val isShadowsocks = protocol == V2RayLink.Protocol.SHADOWSOCKS
    val isSocks = protocol == V2RayLink.Protocol.SOCKS
    val isProxy = isSocks || protocol == V2RayLink.Protocol.HTTP
    // SOCKS and Shadowsocks have no TLS or transport choice; HTTP proxies may use TLS (https proxy).
    val tlsCapable = !isShadowsocks && !isSocks
    val tlsLocked = protocol == V2RayLink.Protocol.TROJAN
    val secretLabel = when (protocol) {
        V2RayLink.Protocol.VLESS, V2RayLink.Protocol.VMESS -> "UUID"
        else -> "Password"
    }

    NeonCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Protocol", Icons.Filled.Tune, modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = onPaste,
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherMint.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherMint)
            ) {
                Text("Paste URI", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
        ProtocolTabs(
            selected = protocol,
            onSelect = { picked ->
                onChange(form.copy(protocol = picked, tls = if (picked == V2RayLink.Protocol.TROJAN) true else form.tls))
            }
        )
        if (!isShadowsocks && !isProxy) {
            Spacer(Modifier.height(12.dp))
            DropdownField(
                label = "Transport",
                selectedText = when (form.transport) {
                    "ws" -> "WebSocket"
                    "tcp" -> "TCP"
                    else -> form.transport
                },
                options = listOf("tcp" to "TCP", "ws" to "WebSocket"),
                onSelect = { onChange(form.copy(transport = it)) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    NeonCard {
        SectionTitle("Server", Icons.Filled.Dns)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppInput(
                form.host,
                { onChange(form.copy(host = it)) },
                "Host or host:port",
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
        if (tlsCapable) {
            Spacer(Modifier.height(6.dp))
            FormSwitch(
                label = "TLS",
                checked = form.tls || tlsLocked,
                enabled = !tlsLocked,
                onChange = { onChange(form.copy(tls = it)) }
            )
        }
    }

    NeonCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { advanced = !advanced }
        ) {
            SectionTitle("Advanced settings", Icons.Filled.Lock, modifier = Modifier.weight(1f))
            Icon(
                if (advanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                null,
                tint = CipherMuted
            )
        }
        if (advanced) {
            Spacer(Modifier.height(12.dp))
            if (tlsCapable) {
                AppInput(form.sni, { onChange(form.copy(sni = it)) }, "SNI (optional)", KeyboardType.Ascii)
                Spacer(Modifier.height(10.dp))
            }
            if (!isShadowsocks && !isProxy && form.transport == "ws") {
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
                Spacer(Modifier.height(10.dp))
            }
            if (tlsCapable && (form.tls || tlsLocked)) {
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
    }

    // Changes save on their own; this line shows whether the current values form a valid profile.
    NeonCard {
        val (line, color) = when {
            status.isNotBlank() -> Pair(status, if (statusOk) CipherSuccess else CipherDanger)
            error != null -> Pair("Not ready: $error", CipherDanger)
            else -> Pair("Ready. Changes are saved automatically.", CipherSuccess)
        }
        Text(line, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
            val fill = if (active) Modifier.background(NeonGradient) else Modifier.background(CipherSurfaceRaised)
            Box(
                modifier = Modifier
                    .clip(ControlShape)
                    .then(fill)
                    .border(1.dp, if (active) Color.Transparent else CipherBorder, ControlShape)
                    .clickable { onSelect(protocol) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    protocol.label,
                    color = if (active) CipherBackground else CipherMuted,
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
                .background(CipherSurfaceRaised)
                .border(1.dp, CipherBorder, ControlShape)
                .clickable { expanded = true }
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = CipherMuted, fontSize = 11.sp)
                Text(selectedText, color = CipherText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Filled.ArrowDropDown, null, tint = CipherMint)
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
                checkedThumbColor = CipherBackground,
                checkedTrackColor = CipherMint,
                uncheckedThumbColor = CipherMuted,
                uncheckedTrackColor = CipherSurfaceRaised,
                uncheckedBorderColor = CipherBorder
            )
        )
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

// ---------------------------------------------------------------------------
// Design system: dark neon surfaces, one cyan-to-green accent, compact cards.
// ---------------------------------------------------------------------------

private val NeonGradient = Brush.horizontalGradient(listOf(CipherMint, CipherSuccess))

private data class StatusView(val label: String, val color: Color)

private fun statusFor(phase: TunnelPhase): StatusView = when (phase) {
    TunnelPhase.CONNECTED -> StatusView("Connected", CipherSuccess)
    TunnelPhase.CONNECTING -> StatusView("Connecting", CipherViolet)
    TunnelPhase.ERROR -> StatusView("Error", CipherDanger)
    TunnelPhase.DISCONNECTED -> StatusView("Offline", CipherMuted)
}

@Composable
private fun NeonCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CipherSurface)
            .border(1.dp, CipherBorder, CardShape)
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun SectionTitle(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        if (icon != null) {
            IconBadge(icon)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = CipherText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = CipherMint) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun GradientButton(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(ControlShape)
            .background(NeonGradient)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = CipherBackground, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = CipherBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusPill(status: StatusView) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(status.color.copy(alpha = 0.14f))
            .border(1.dp, status.color.copy(alpha = 0.5f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(status.color))
        Spacer(Modifier.width(6.dp))
        Text(status.label, color = status.color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AppHeader(title: String, phase: TunnelPhase, onBack: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CipherText)
            }
            Spacer(Modifier.width(4.dp))
            Text(title, color = CipherText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        } else {
            Image(
                painter = painterResource(R.mipmap.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(10.dp))
            if (title == "Cipher VPN") {
                Text("Cipher", color = CipherText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(" VPN", color = CipherMint, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            } else {
                Text(title, color = CipherText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.weight(1f))
        if (onBack == null) StatusPill(statusFor(phase))
    }
}

@Composable
private fun Segment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ControlShape)
            .then(
                if (selected) Modifier.background(NeonGradient)
                else Modifier.background(CipherSurfaceRaised).border(1.dp, CipherBorder, ControlShape)
            )
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) CipherBackground else CipherText,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun InlineNotice(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(color.copy(alpha = 0.12f))
            .padding(12.dp)
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = CipherMuted, fontSize = 14.sp)
        Text(value, color = CipherText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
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
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = ControlShape,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = CipherText,
            unfocusedTextColor = CipherText,
            focusedBorderColor = CipherMint,
            unfocusedBorderColor = CipherBorder,
            focusedLabelColor = CipherMint,
            unfocusedLabelColor = CipherMuted,
            cursorColor = CipherMint,
            focusedContainerColor = CipherSurfaceRaised,
            unfocusedContainerColor = CipherSurfaceRaised
        )
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, tint = if (danger) CipherDanger else CipherMint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (danger) CipherDanger else CipherText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(subtitle, color = CipherMuted, fontSize = 12.sp)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = CipherMuted)
    }
}

@Composable
private fun RadioOptionRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(if (selected) CipherSurfaceRaised else Color.Transparent)
            .border(1.dp, if (selected) CipherMint.copy(alpha = 0.6f) else CipherBorder, ControlShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = CipherMint, unselectedColor = CipherMuted)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = CipherText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = CipherMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun TrafficTile(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(CipherSurface)
            .border(1.dp, CipherBorder, CardShape)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = CipherMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(value, color = CipherText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

/** Big round power control. Only this composable animates while connecting. */
@Composable
private fun PowerButton(isConnected: Boolean, isConnecting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val ring = when {
        isConnected -> CipherSuccess
        isConnecting -> CipherViolet
        else -> CipherMint
    }
    Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(listOf(ring.copy(alpha = 0.22f), Color.Transparent)),
                radius = size.minDimension / 2
            )
            drawCircle(
                color = ring.copy(alpha = 0.35f),
                radius = size.minDimension / 2 - 4.dp.toPx(),
                style = Stroke(width = 2.dp.toPx())
            )
        }
        if (isConnecting) {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize(0.92f),
                color = ring,
                strokeWidth = 4.dp
            )
        }
        Box(
            modifier = Modifier
                .size(158.dp)
                .alpha(if (enabled) 1f else 0.45f)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(CipherSurfaceRaised, CipherSurface)))
                .border(3.dp, ring, CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.PowerSettingsNew,
                contentDescription = if (isConnected || isConnecting) "Disconnect" else "Connect",
                tint = ring,
                modifier = Modifier.size(64.dp)
            )
        }
    }
}

/** Draws the recent download rate as a filled line. Fed with real byte counters only. */
@Composable
private fun TrafficChart(samples: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(72.dp)) {
        if (samples.size < 2) return@Canvas
        val peak = (samples.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val stepX = size.width / (samples.size - 1)
        val line = Path()
        samples.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - (value / peak) * size.height * 0.9f - size.height * 0.05f
            if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        drawPath(
            line,
            color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun formatSpeed(bytesPerSecond: Long): String = "${formatBytes(bytesPerSecond)}/s"

@Composable
private fun HomeScreen(
    profileName: String,
    engine: Int,
    tunnelState: TunnelUiState,
    canStart: Boolean,
    isConnecting: Boolean,
    isConnected: Boolean,
    isError: Boolean,
    validationError: String?,
    onOpenConfigs: () -> Unit,
    onViewLogs: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    val elapsed = rememberElapsedSeconds(isConnected)
    // Only SlowDNS reports byte counters; V2Ray shows a dash instead of a misleading 0.
    val measured = engine == ConnectionConfig.ENGINE_DNSTT
    val history = remember { mutableStateListOf<Float>() }
    LaunchedEffect(isConnected, measured, tunnelState.rxBytesPerSecond) {
        if (!isConnected || !measured) {
            history.clear()
        } else {
            history.add(tunnelState.rxBytesPerSecond.toFloat())
            while (history.size > 60) history.removeAt(0)
        }
    }
    val status = statusFor(tunnelState.phase)
    val subtitle = when {
        isConnected -> formatDuration(elapsed)
        isConnecting -> "Setting up the tunnel…"
        isError -> tunnelState.message
        validationError != null -> validationError
        else -> "Tap to connect"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Spacer(Modifier.height(6.dp))
        PowerButton(
            isConnected = isConnected,
            isConnecting = isConnecting,
            enabled = canStart || isConnected || isConnecting,
            onClick = onPrimaryAction
        )
        Text(status.label, color = status.color, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            color = CipherMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            TrafficTile(
                icon = Icons.Filled.ArrowDownward,
                label = "Download",
                value = if (isConnected && measured) formatSpeed(tunnelState.rxBytesPerSecond) else "—",
                color = CipherSuccess,
                modifier = Modifier.weight(1f)
            )
            TrafficTile(
                icon = Icons.Filled.ArrowUpward,
                label = "Upload",
                value = if (isConnected && measured) formatSpeed(tunnelState.txBytesPerSecond) else "—",
                color = CipherMint,
                modifier = Modifier.weight(1f)
            )
        }

        if (isConnected && measured) {
            NeonCard {
                Text("Download speed", color = CipherMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                TrafficChart(samples = history, color = CipherSuccess)
            }
        }

        NeonCard(modifier = Modifier.clickable(onClick = onOpenConfigs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Filled.Public)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        profileName.ifBlank { "Untitled profile" },
                        color = CipherText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(if (measured) "SlowDNS" else "V2Ray", color = CipherMuted, fontSize = 12.sp)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = CipherMuted)
            }
        }

        TextButton(onClick = onViewLogs) {
            Text("View logs", color = CipherMint, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LogsScreen(
    entries: List<ConnectionLogEntry>,
    onClear: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("No events yet.", color = CipherMuted, fontSize = 14.sp)
            }
        } else {
            // Lazy list: only visible rows are composed, so long logs stay smooth.
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(CipherSurface)
                    .border(1.dp, CipherBorder, CardShape),
                contentPadding = PaddingValues(14.dp)
            ) {
                items(entries.asReversed(), key = { it.id }) { entry ->
                    LogEntryRow(entry, timeFormatter)
                }
            }
        }
        OutlinedButton(
            onClick = onClear,
            enabled = entries.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = ControlShape,
            border = BorderStroke(1.dp, CipherDanger.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherDanger)
        ) {
            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Clear logs", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LogEntryRow(entry: ConnectionLogEntry, timeFormatter: SimpleDateFormat) {
    val color = when (entry.level) {
        ConnectionLogLevel.SUCCESS -> CipherSuccess
        ConnectionLogLevel.WARNING -> CipherAmber
        ConnectionLogLevel.ERROR -> CipherDanger
        ConnectionLogLevel.INFO -> CipherViolet
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(timeFormatter.format(Date(entry.timestampMillis)), color = CipherMuted, fontSize = 11.sp)
            Text(entry.message, color = CipherText, fontSize = 13.sp)
        }
    }
}

private val DnsPresets = listOf(
    "Google DNS" to "8.8.8.8:53",
    "Cloudflare DNS" to "1.1.1.1:53",
    "Quad9 DNS" to "9.9.9.9:53"
)

@Composable
private fun DnsScreen(
    dnsAddress: String,
    onDnsChange: (String) -> Unit,
    probingDns: Boolean,
    probeMessage: String,
    onDetectDns: () -> Unit
) {
    val current = dnsAddress.trim()
    val isCustom = DnsPresets.none { it.second == current }
    NeonCard {
        SectionTitle("Resolvers", Icons.Filled.Dns)
        Spacer(Modifier.height(4.dp))
        Text("Used by SlowDNS only.", color = CipherMuted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DnsPresets.forEach { (name, address) ->
                RadioOptionRow(
                    title = name,
                    subtitle = address,
                    selected = current == address,
                    onClick = { onDnsChange(address) }
                )
            }
            RadioOptionRow(
                title = "Custom",
                subtitle = if (isCustom && current.isNotBlank()) current else "Type your own address",
                selected = isCustom,
                onClick = { if (!isCustom) onDnsChange("") }
            )
        }
        if (isCustom) {
            Spacer(Modifier.height(10.dp))
            AppInput(dnsAddress, onDnsChange, "Address, for example 8.8.4.4:53", KeyboardType.Ascii)
        }
        DnsList.parse(dnsAddress).error?.let { error ->
            Spacer(Modifier.height(8.dp))
            Text(error, color = CipherDanger, fontSize = 12.sp)
        }
    }
    NeonCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                probeMessage.ifBlank { "Find the resolver that answers best on this network." },
                color = CipherMuted,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
                onClick = onDetectDns,
                enabled = !probingDns,
                shape = ControlShape,
                border = BorderStroke(1.dp, CipherMint.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CipherMint)
            ) {
                if (probingDns) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = CipherMint, strokeWidth = 2.dp)
                } else {
                    Text("Detect", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    dnsSummary: String,
    onOpenDns: () -> Unit,
    speedMode: Int,
    onSpeedModeChange: (Int) -> Unit,
    onImport: () -> Unit,
    onExportLocked: () -> Unit,
    onExport: () -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: ""
    }

    NeonCard {
        SectionTitle("Profile", Icons.Filled.Shield)
        Spacer(Modifier.height(12.dp))
        AppInput(profileName, onProfileNameChange, "Profile name")
    }

    NeonCard {
        SectionTitle("Connection speed", Icons.Filled.Bolt)
        Spacer(Modifier.height(4.dp))
        Text("How many connections start at the same time.", color = CipherMuted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("Low" to 0, "Balanced" to 1, "High" to 2).forEach { (label, mode) ->
                Segment(
                    label = label,
                    selected = speedMode == mode,
                    enabled = true,
                    onClick = { onSpeedModeChange(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    NeonCard {
        SettingsRow(
            icon = Icons.Filled.Dns,
            title = "DNS resolvers",
            subtitle = dnsSummary,
            onClick = onOpenDns
        )
    }

    NeonCard {
        SectionTitle("Backup", Icons.Filled.Lock)
        Spacer(Modifier.height(4.dp))
        SettingsRow(
            icon = Icons.Filled.FileUpload,
            title = "Import backup",
            subtitle = "Restore a .rv or password-locked .cshield file",
            onClick = onImport
        )
        SettingsRow(
            icon = Icons.Filled.FileDownload,
            title = "Export locked backup",
            subtitle = "Protected with a password you choose",
            onClick = onExportLocked
        )
        SettingsRow(
            icon = Icons.Filled.FileDownload,
            title = "Export backup",
            subtitle = "Not password-locked. Keep this file private.",
            onClick = onExport
        )
    }

    NeonCard {
        SettingsRow(
            icon = Icons.Filled.DeleteSweep,
            title = "Reset everything",
            subtitle = "Removes all saved settings on this device",
            onClick = onReset,
            danger = true
        )
    }

    NeonCard {
        SectionTitle("About", Icons.Filled.Info)
        Spacer(Modifier.height(8.dp))
        InfoLine("App", "Cipher VPN")
        InfoLine("Version", versionName.ifBlank { "—" })
    }
}

@Composable
private fun BottomBar(selected: AppDestination, onSelected: (AppDestination) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(CardShape)
            .background(CipherSurface)
            .border(1.dp, CipherBorder, CardShape)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        AppDestination.entries.forEach { destination ->
            val active = destination == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ControlShape)
                    .clickable { onSelected(destination) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    destination.icon,
                    contentDescription = destination.label,
                    tint = if (active) CipherMint else CipherMuted,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    destination.label,
                    color = if (active) CipherMint else CipherMuted,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
