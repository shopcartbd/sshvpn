package com.ciphertunnel.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val CipherColorScheme = lightColorScheme(
    primary = CipherMint,
    onPrimary = CipherSurface,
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
