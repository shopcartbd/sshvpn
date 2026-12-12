package com.ciphertunnel.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CipherColorScheme = darkColorScheme(
    primary = CipherMint,
    secondary = CipherViolet,
    background = CipherBackground,
    surface = CipherSurface,
    onPrimary = CipherBackground,
    onSecondary = CipherText,
    onBackground = CipherText,
    onSurface = CipherText,
    error = CipherDanger
)

@Composable
fun CipherTunnelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CipherColorScheme,
        content = content
    )
}
