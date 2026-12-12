package com.ciphertunnel.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ciphertunnel.app.R
import com.ciphertunnel.app.data.ConnectionConfig
import com.ciphertunnel.app.data.DnsProbe
import com.ciphertunnel.app.service.TunnelPhase
import com.ciphertunnel.app.service.TunnelUiState
import com.ciphertunnel.app.ui.theme.CipherBackground
import com.ciphertunnel.app.ui.theme.CipherBorder
import com.ciphertunnel.app.ui.theme.CipherDanger
import com.ciphertunnel.app.ui.theme.CipherMint
import com.ciphertunnel.app.ui.theme.CipherMuted
import com.ciphertunnel.app.ui.theme.CipherSuccess
import com.ciphertunnel.app.ui.theme.CipherSurface
import com.ciphertunnel.app.ui.theme.CipherText
import com.ciphertunnel.app.ui.theme.CipherViolet
import kotlinx.coroutines.launch

@Composable
fun CipherTunnelScreen(
    tunnelState: TunnelUiState,
    onConnect: (ConnectionConfig) -> Unit,
    onDisconnect: () -> Unit
) {
    var dnsAddress by rememberSaveable { mutableStateOf("8.8.8.8:53") }
    var tunnelDomain by rememberSaveable { mutableStateOf("") }
    var publicKey by rememberSaveable { mutableStateOf("") }
    var sshHost by rememberSaveable { mutableStateOf("") }
    var sshPort by rememberSaveable { mutableStateOf("22") }
    var sshHostKeyFingerprint by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") } // Never save the password in Android saved state.
    var passwordVisible by remember { mutableStateOf(false) }
    var probingDns by remember { mutableStateOf(false) }
    var probeMessage by rememberSaveable {
        mutableStateOf("Measure real DNS response time across five public resolvers.")
    }
    val coroutineScope = rememberCoroutineScope()

    val config = ConnectionConfig(
        dnsAddress = dnsAddress,
        tunnelDomain = tunnelDomain,
        publicKey = publicKey,
        sshHost = sshHost,
        sshPort = sshPort.toIntOrNull() ?: -1,
        username = username,
        password = password,
        sshHostKeyFingerprint = sshHostKeyFingerprint
    )
    val validationError = config.validationError()
    val isConnected = tunnelState.phase == TunnelPhase.CONNECTED
    val isConnecting = tunnelState.phase == TunnelPhase.CONNECTING
    val canStart = validationError == null && !isConnecting

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CipherBackground)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(450.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF111A2B), CipherBackground),
                        endY = 950f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BrandHeader()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(tunnelState.phase)
                Text(
                    text = "SLOWDNS  /  DNSTT",
                    color = CipherMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp
                )
            }

            HeroPanel(
                phase = tunnelState.phase,
                isConnected = isConnected,
                isConnecting = isConnecting,
                canStart = canStart,
                onPrimaryAction = {
                    if (isConnected) onDisconnect() else onConnect(config)
                }
            )

            if (tunnelState.phase == TunnelPhase.ERROR || isConnected) {
                StatusMessage(tunnelState)
            }

            Panel {
                SectionHeading(
                    icon = Icons.Filled.Dns,
                    title = "DNS resolver",
                    subtitle = "Default resolver is Google DNS on port 53."
                )
                Spacer(Modifier.height(14.dp))
                AppInput(
                    value = dnsAddress,
                    onValueChange = { dnsAddress = it },
                    label = "DNS address",
                    placeholder = "8.8.8.8:53",
                    keyboardType = KeyboardType.Ascii
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = probeMessage,
                        modifier = Modifier.weight(1f),
                        color = CipherMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                probingDns = true
                                probeMessage = "Checking DNS response times…"
                                val result = DnsProbe.detectBest()
                                if (result == null) {
                                    probeMessage = "No DNS resolver replied. Check your internet connection."
                                } else {
                                    dnsAddress = result.endpoint
                                    probeMessage = "Fastest reply: ${result.latencyMillis} ms"
                                }
                                probingDns = false
                            }
                        },
                        enabled = !probingDns,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, CipherBorder)
                    ) {
                        if (probingDns) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = CipherMint
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = CipherMint
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("DETECT", fontSize = 10.sp, letterSpacing = 1.sp)
                    }
                }
            }

            Panel {
                SectionHeading(
                    icon = Icons.Filled.Key,
                    title = "SlowDNS details",
                    subtitle = "Use the delegated tunnel zone and key from your DNSTT server administrator."
                )
                Spacer(Modifier.height(14.dp))
                AppInput(
                    value = tunnelDomain,
                    onValueChange = { tunnelDomain = it.trim().trimEnd('.').take(253) },
                    label = "Tunnel domain / delegated NS zone",
                    placeholder = "tunnel.your-domain.example",
                    keyboardType = KeyboardType.Ascii
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "The NS record is configured in DNS; enter the delegated tunnel zone queried by DNSTT.",
                    color = CipherMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(12.dp))
                AppInput(
                    value = publicKey,
                    onValueChange = { publicKey = it.filterNot(Char::isWhitespace).take(64) },
                    label = "DNSTT public key · 64 hex",
                    placeholder = "0123456789abcdef… (64 characters)",
                    keyboardType = KeyboardType.Ascii
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "Public key only — never enter a private key here.",
                    color = CipherMuted,
                    fontSize = 11.sp
                )
            }

            Panel {
                SectionHeading(
                    icon = Icons.Filled.Lock,
                    title = "SSH account",
                    subtitle = "Credentials stay in memory; the server key is checked against your pin."
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppInput(
                        value = sshHost,
                        onValueChange = { sshHost = it },
                        label = "SSH host",
                        placeholder = "server.example.com",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Uri
                    )
                    AppInput(
                        value = sshPort,
                        onValueChange = { sshPort = it.filter(Char::isDigit).take(5) },
                        label = "Port",
                        placeholder = "22",
                        modifier = Modifier.width(92.dp),
                        keyboardType = KeyboardType.Number
                    )
                }
                Spacer(Modifier.height(12.dp))
                AppInput(
                    value = sshHostKeyFingerprint,
                    onValueChange = { sshHostKeyFingerprint = it.filterNot(Char::isWhitespace).take(60) },
                    label = "SSH host-key fingerprint · SHA256",
                    placeholder = "SHA256:base64-fingerprint-from-admin",
                    keyboardType = KeyboardType.Ascii
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "Pin the fingerprint supplied by your server administrator. Cipher Tunnel rejects a different SSH key before sending credentials.",
                    color = CipherMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(12.dp))
                AppInput(
                    value = username,
                    onValueChange = { username = it },
                    label = "Username",
                    placeholder = "SSH username",
                    keyboardType = KeyboardType.Text
                )
                Spacer(Modifier.height(12.dp))
                AppInput(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password",
                    placeholder = "SSH password",
                    keyboardType = KeyboardType.Password,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = CipherMuted
                            )
                        }
                    }
                )
            }

            Panel {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = CipherMint,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "This build routes IPv4 TCP and DNS queries through SSH. Other UDP traffic (including QUIC) and IPv6 are blocked rather than sent outside the VPN.",
                        color = CipherMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Text(
                text = "CIPHER TUNNEL  ·  DNSTT + SSH  ·  v1.0.0",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 8.dp),
                color = Color(0xFF65748A),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.3.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.cipher_tunnel_logo),
            contentDescription = "Cipher Tunnel logo",
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "CIPHER",
                color = CipherText,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.2.sp
            )
            Text(
                text = "T U N N E L",
                color = CipherMint,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "BETA",
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(CipherViolet.copy(alpha = 0.13f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            color = Color(0xFFB5A8FF),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        )
    }
}

@Composable
private fun HeroPanel(
    phase: TunnelPhase,
    isConnected: Boolean,
    isConnecting: Boolean,
    canStart: Boolean,
    onPrimaryAction: () -> Unit
) {
    val shape = RoundedCornerShape(27.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF17243A), Color(0xFF101A2A), Color(0xFF17152B))
                )
            )
            .border(1.dp, Color(0xFF2A3A52), shape)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) CipherSuccess else CipherMint)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isConnected) "ENCRYPTED ROUTE ACTIVE" else "PRIVATE DNS TRANSPORT",
                color = CipherMint,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
        }
        Spacer(Modifier.height(15.dp))
        Text(
            text = if (isConnected) "You’re on\na private route." else "A quieter route.\nA stronger layer.",
            color = CipherText,
            fontSize = 27.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "SlowDNS over DNSTT with your SSH account.",
            color = CipherMuted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onPrimaryAction,
            enabled = if (isConnected) true else canStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isConnected) CipherDanger else CipherMint,
                contentColor = if (isConnected) Color.White else CipherBackground,
                disabledContainerColor = Color(0xFF263247),
                disabledContentColor = CipherMuted
            )
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = CipherMint
                )
                Spacer(Modifier.width(10.dp))
                Text("CONNECTING…", fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            } else if (isConnected) {
                Text("DISCONNECT", fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            } else {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(9.dp))
                Text("START SECURE TUNNEL", fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            }
        }
        if (!canStart && !isConnecting && !isConnected) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Complete the tunnel domain, DNSTT key, SSH account and host-key pin to enable connection.",
                color = CipherMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun StatusBadge(phase: TunnelPhase) {
    val color = when (phase) {
        TunnelPhase.CONNECTED -> CipherSuccess
        TunnelPhase.CONNECTING -> CipherMint
        TunnelPhase.ERROR -> CipherDanger
        TunnelPhase.DISCONNECTED -> CipherMuted
    }
    val label = when (phase) {
        TunnelPhase.CONNECTED -> "CONNECTED"
        TunnelPhase.CONNECTING -> "CONNECTING"
        TunnelPhase.ERROR -> "NEEDS ATTENTION"
        TunnelPhase.DISCONNECTED -> "DISCONNECTED"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(color.copy(alpha = 0.11f))
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(7.dp))
        Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
    }
}

@Composable
private fun StatusMessage(state: TunnelUiState) {
    val isError = state.phase == TunnelPhase.ERROR
    val color = if (isError) CipherDanger else CipherSuccess
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(color.copy(alpha = 0.09f))
            .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(17.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (isError) Icons.Filled.Info else Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = color
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = state.message,
            color = CipherText,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(23.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CipherSurface)
            .border(1.dp, CipherBorder, shape)
            .padding(17.dp),
        content = content
    )
}

@Composable
private fun SectionHeading(icon: ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CipherMint.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = CipherMint)
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(title, color = CipherText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = CipherMuted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun AppInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { if (placeholder.isNotEmpty()) Text(placeholder, color = CipherMuted, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(15.dp),
        textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
            color = CipherText,
            fontSize = 13.sp
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = CipherText,
            unfocusedTextColor = CipherText,
            focusedBorderColor = CipherMint,
            unfocusedBorderColor = CipherBorder,
            focusedLabelColor = CipherMint,
            unfocusedLabelColor = CipherMuted,
            cursorColor = CipherMint,
            focusedContainerColor = Color(0xFF0B111B),
            unfocusedContainerColor = Color(0xFF0B111B)
        )
    )
}
