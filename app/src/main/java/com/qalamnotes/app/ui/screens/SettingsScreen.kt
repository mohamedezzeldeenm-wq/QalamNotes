package com.qalamnotes.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qalamnotes.app.QalamNotesApp
import com.qalamnotes.app.core.i18n.AppLanguage
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.ThemeMode
import com.qalamnotes.app.ui.components.PinLockDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    app: QalamNotesApp,
    onOpenSync: () -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current

    val language by app.prefs.language.collectAsState()
    val themeMode by app.prefs.themeMode.collectAsState()
    val stylusOnly by app.prefs.stylusOnly.collectAsState()
    val biometricEnabled by app.prefs.biometricEnabled.collectAsState()
    val autoLockBg by app.prefs.autoLockOnBackground.collectAsState()
    val screenSecurity by app.prefs.screenSecurityEnabled.collectAsState()
    val batterySaverSync by app.prefs.batterySaverSync.collectAsState()
    val autoSync by app.prefs.autoSync.collectAsState()
    val wifiOnly by app.prefs.wifiOnly.collectAsState()
    val chargingOnlySync by app.prefs.chargingOnlySync.collectAsState()
    val autoEmptyTrash by app.prefs.autoEmptyTrash.collectAsState()
    val hasPin by app.prefs.hasPin.collectAsState()
    val geminiApiKey by app.prefs.geminiApiKey.collectAsState()
    val geminiModel by app.prefs.geminiModel.collectAsState()
    val meetingLang by app.prefs.meetingLanguageHint.collectAsState()

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var showPinDialog by remember { mutableStateOf(false) }
    var apiKeyInput by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var keyVisible by remember { mutableStateOf(false) }
    var testingKey by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
                title = { Text(s.settings, fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Language (instant RTL / LTR toggle!)
            SettingsSection(title = s.language, icon = Icons.Rounded.Language) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { app.prefs.setLanguage(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
            }

            // Google Gemini AI (Meeting Transcription & Summaries)
            SettingsSection(title = s.geminiSectionTitle, icon = Icons.Rounded.CloudSync) {
                Text(
                    s.geminiKeyHelper,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.material3.OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        app.prefs.setGeminiApiKey(it)
                    },
                    label = { Text(s.geminiApiKeyLabel) },
                    placeholder = { Text(s.geminiApiKeyHint) },
                    singleLine = true,
                    visualTransformation = if (keyVisible) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        androidx.compose.ui.text.input.PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        TextButton(onClick = { keyVisible = !keyVisible }) {
                            Text(if (keyVisible) "Hide" else "Show", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.Button(
                        onClick = {
                            testingKey = true
                            scope.launch {
                                val res = app.geminiClient.testApiKey(apiKeyInput, geminiModel)
                                testingKey = false
                                val msg = res.fold(
                                    onSuccess = { s.geminiKeyValid },
                                    onFailure = { "${s.error}: ${it.localizedMessage}" }
                                )
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = apiKeyInput.isNotBlank() && !testingKey
                    ) {
                        Text(if (testingKey) "..." else s.geminiTestKey)
                    }
                    if (apiKeyInput.isNotBlank()) {
                        TextButton(onClick = {
                            apiKeyInput = ""
                            app.prefs.setGeminiApiKey("")
                        }) { Text(s.geminiClearKey, color = MaterialTheme.colorScheme.error) }
                    }
                }
                Text(s.geminiModelLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("gemini-2.5-flash", "gemini-2.5-pro").forEach { m ->
                        FilterChip(
                            selected = geminiModel == m,
                            onClick = { app.prefs.setGeminiModel(m) },
                            label = { Text(m) }
                        )
                    }
                }
                Text(s.meetingLanguage, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = meetingLang == "AUTO",
                        onClick = { app.prefs.setMeetingLanguageHint("AUTO") },
                        label = { Text(s.langAuto, style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = meetingLang == "ARABIC",
                        onClick = { app.prefs.setMeetingLanguageHint("ARABIC") },
                        label = { Text(s.langArabic, style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = meetingLang == "ENGLISH",
                        onClick = { app.prefs.setMeetingLanguageHint("ENGLISH") },
                        label = { Text(s.langEnglish, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Theme
            SettingsSection(title = s.theme, icon = Icons.Rounded.DarkMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { app.prefs.setThemeMode(ThemeMode.SYSTEM) },
                        label = { Text(s.themeSystem) }
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { app.prefs.setThemeMode(ThemeMode.LIGHT) },
                        label = { Text(s.themeLight) }
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { app.prefs.setThemeMode(ThemeMode.DARK) },
                        label = { Text(s.themeDark) }
                    )
                }
            }

            // Stylus & Input
            SettingsSection(title = s.stylusAndInput, icon = Icons.Rounded.Draw) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.palmRejection, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            s.stylusOnlyDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = stylusOnly,
                        onCheckedChange = { app.prefs.setStylusOnly(it) }
                    )
                }
            }

            // Battery & Performance
            SettingsSection(title = s.batteryAndPerf, icon = Icons.Rounded.CloudSync) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.batterySaverSync, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            s.batterySaverSyncDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = batterySaverSync,
                        onCheckedChange = {
                            app.prefs.setBatterySaverSync(it)
                            com.qalamnotes.app.sync.SyncWorker.schedule(
                                context, autoSync, wifiOnly, it, chargingOnlySync
                            )
                        }
                    )
                }
            }

            // Security & Lock
            SettingsSection(title = s.security, icon = Icons.Rounded.Security) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.biometricLock, style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = { app.prefs.setBiometricEnabled(it) }
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.autoLockBackground, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            s.autoLockBackgroundDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoLockBg,
                        onCheckedChange = { app.prefs.setAutoLockOnBackground(it) }
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.screenSecurity, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            s.screenSecurityDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = screenSecurity,
                        onCheckedChange = { app.prefs.setScreenSecurityEnabled(it) }
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { showPinDialog = true }) {
                        Icon(Icons.Rounded.Lock, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasPin) s.changePin else s.createPin)
                    }
                    if (hasPin) {
                        TextButton(onClick = {
                            app.lockManager.removePin()
                            Toast.makeText(context, s.done, Toast.LENGTH_SHORT).show()
                        }) {
                            Text(s.removePin, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Storage & Sync shortcut
            SettingsSection(title = s.storageAndBackup, icon = Icons.Rounded.CloudSync) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        s.autoEmptyTrash,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = autoEmptyTrash,
                        onCheckedChange = { app.prefs.setAutoEmptyTrash(it) }
                    )
                }
                OutlinedButton(
                    onClick = onOpenSync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.CloudSync, null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.syncCenter)
                }
            }

            // About
            SettingsSection(title = s.about, icon = Icons.Rounded.Info) {
                Text(
                    s.aboutDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showPinDialog) {
        PinLockDialog(
            title = s.createPin,
            isSettingNewPin = true,
            onPinEntered = { pin ->
                app.lockManager.setPin(pin)
                showPinDialog = false
                Toast.makeText(context, s.pinSet, Toast.LENGTH_SHORT).show()
                true
            },
            onDismiss = { showPinDialog = false }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}
