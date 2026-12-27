package com.qalamnotes.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.qalamnotes.app.core.i18n.LocalStrings

@Composable
fun PinLockDialog(
    title: String,
    isSettingNewPin: Boolean = false,
    showBiometricButton: Boolean = false,
    errorMessage: String? = null,
    lockoutSecondsProvider: () -> Int = { 0 },
    onBiometricClick: () -> Unit = {},
    onPinEntered: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var entered by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var localError by remember(errorMessage) { mutableStateOf(errorMessage) }
    var lockoutSec by remember { mutableStateOf(lockoutSecondsProvider()) }

    androidx.compose.runtime.LaunchedEffect(lockoutSec) {
        if (lockoutSec > 0) {
            kotlinx.coroutines.delay(1000L)
            lockoutSec = lockoutSecondsProvider()
        }
    }

    val activeTitle = when {
        isSettingNewPin && firstPin != null -> s.confirmPin
        isSettingNewPin -> s.createPin
        else -> title
    }

    fun onDigit(d: String) {
        val currentLockout = lockoutSecondsProvider()
        if (currentLockout > 0) {
            lockoutSec = currentLockout
            localError = s.pinLockedOut(currentLockout)
            return
        }
        if (entered.length >= 4) return
        localError = null
        entered += d
        if (entered.length == 4) {
            if (isSettingNewPin) {
                if (firstPin == null) {
                    firstPin = entered
                    entered = ""
                } else if (firstPin == entered) {
                    onPinEntered(entered)
                } else {
                    localError = s.pinMismatch
                    firstPin = null
                    entered = ""
                }
            } else {
                val ok = onPinEntered(entered)
                if (!ok) {
                    val remain = lockoutSecondsProvider()
                    lockoutSec = remain
                    localError = if (remain > 0) s.pinLockedOut(remain) else s.wrongPin
                    entered = ""
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Lock,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    activeTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))

                // 4 PIN dots
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { i ->
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                        )
                    }
                }

                if (localError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        localError!!,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "BIO" -> {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = showBiometricButton && !isSettingNewPin) {
                                                onBiometricClick()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (showBiometricButton && !isSettingNewPin) {
                                            Icon(
                                                Icons.Rounded.Fingerprint,
                                                s.useBiometric,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }

                                "DEL" -> {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                if (entered.isNotEmpty()) {
                                                    entered = entered.dropLast(1)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Backspace, null)
                                    }
                                }

                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                            .clickable { onDigit(key) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            key,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        }
    }
}
