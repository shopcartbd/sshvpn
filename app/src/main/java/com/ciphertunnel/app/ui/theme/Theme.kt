package com.ciphertunnel.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CipherColorScheme = darkColorScheme(
    primary = CipherMint,
    onPrimary = CipherBackground,
    secondary = CipherViolet,
    onSecondary = CipherText,
    background = CipherBackground,
    onBackground = CipherText,
    surface = CipherSurface,
    onSurface = CipherText,
    surfaceVariant = CipherSurfaceRaised,
    outline = CipherBorder,
    error = CipherDanger
)

@Composable
fun CipherTunnelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CipherColorScheme,
        content = content
    )
}
