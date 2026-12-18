package com.example.lovecare.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LoveCareColorScheme = lightColorScheme()

@Composable
fun LoveCareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LoveCareColorScheme,
        content = content
    )
}
