package com.qalamnotes.app.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.qalamnotes.app.QalamNotesApp
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.DangerRed
import com.qalamnotes.app.core.theme.SuccessGreen
import com.qalamnotes.app.core.theme.WarningAmber
import com.qalamnotes.app.data.model.ConflictStrategy
import com.qalamnotes.app.data.model.DriveStorageMode
import com.qalamnotes.app.sync.SyncWorker
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncScreen(
    app: QalamNotesApp,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val connectedEmail by app.prefs.connectedEmail.collectAsState()
    val isSyncing by app.syncEngine.isSyncing.collectAsState()
    val statusText by app.syncEngine.statusText.collectAsState()
    val lastSyncTs by app.prefs.lastSyncTimestamp.collectAsState()
    val autoSync by app.prefs.autoSync.collectAsState()
    val wifiOnly by app.prefs.wifiOnly.collectAsState()
    val batterySaverSync by app.prefs.batterySaverSync.collectAsState()
    val chargingOnlySync by app.prefs.chargingOnlySync.collectAsState()
    val storageMode by app.prefs.driveStorageMode.collectAsState()
    val conflictStrategy by app.prefs.conflictStrategy.collectAsState()
    val syncLogs by app.repository.syncLogs.collectAsState(initial = emptyList())

    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK || result.data != null) {
            runCatching {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                val account = task.getResult(ApiException::class.java)
                app.prefs.setConnectedEmail(account.email)
                scope.launch {
                    val res = app.syncEngine.syncNow()
                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "${s.error}: ${err.localizedMessage ?: "OAuth not configured yet"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val count = app.backupManager.importBackupZip(uri)
                    Toast.makeText(context, s.restoreSuccess(count), Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, "${s.error}: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
                title = { Text(s.syncCenter, fontWeight = FontWeight.Bold) }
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
            // Google Account Status Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            if (connectedEmail != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            null,
                            tint = if (connectedEmail != null) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (connectedEmail != null) s.connectedAs else s.notConnected,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                connectedEmail ?: s.neverSynced,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (lastSyncTs > 0L) {
                                Text(
                                    "${s.lastSynced}: ${sdf.format(Date(lastSyncTs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (statusText.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (connectedEmail == null) {
                            Button(
                                onClick = {
                                    signInLauncher.launch(app.driveClient.getSignInIntent(storageMode))
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudSync, null)
                                Spacer(Modifier.width(8.dp))
                                Text(s.signInGoogle)
                            }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = app.syncEngine.syncNow()
                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                enabled = !isSyncing,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.Sync, null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(if (isSyncing) s.syncing else s.syncNow)
                            }
                            OutlinedButton(
                                onClick = {
                                    app.driveClient.buildSignInClient(storageMode).signOut()
                                    app.prefs.setConnectedEmail(null)
                                    app.prefs.setDriveFolderId(null)
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.signOut)
                            }
                        }
                    }
                }
            }

            // Local Portable ZIP Backup (Works immediately without OAuth!)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderZip, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(s.localBackup, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val zip = app.backupManager.exportBackupZip()
                                        Toast.makeText(context, s.backupSuccess, Toast.LENGTH_SHORT).show()
                                        app.fileManager.shareFile(zip, "application/zip", s.exportBackupZip)
                                    }.onFailure { err ->
                                        Toast.makeText(context, "${s.error}: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Archive, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.exportBackupZip, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { importZipLauncher.launch(arrayOf("application/zip", "*/*")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.importBackupZip, maxLines = 1)
                        }
                    }
                }
            }

            // Sync Preferences
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.autoSync, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = autoSync,
                            onCheckedChange = {
                                app.prefs.setAutoSync(it)
                                SyncWorker.schedule(context, it, wifiOnly, batterySaverSync, chargingOnlySync)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.wifiOnly, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = wifiOnly,
                            onCheckedChange = {
                                app.prefs.setWifiOnly(it)
                                SyncWorker.schedule(context, autoSync, it, batterySaverSync, chargingOnlySync)
                            }
                        )
                    }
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
                                SyncWorker.schedule(context, autoSync, wifiOnly, it, chargingOnlySync)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.chargingOnlySync, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = chargingOnlySync,
                            onCheckedChange = {
                                app.prefs.setChargingOnlySync(it)
                                SyncWorker.schedule(context, autoSync, wifiOnly, batterySaverSync, it)
                            }
                        )
                    }

                    HorizontalDivider()

                    Text(s.driveStorageMode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = storageMode == DriveStorageMode.VISIBLE_FOLDER,
                            onClick = { app.prefs.setDriveStorageMode(DriveStorageMode.VISIBLE_FOLDER) },
                            label = { Text(s.driveVisibleFolder) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = storageMode == DriveStorageMode.APP_DATA_FOLDER,
                            onClick = { app.prefs.setDriveStorageMode(DriveStorageMode.APP_DATA_FOLDER) },
                            label = { Text(s.driveAppData) }
                        )
                    }

                    HorizontalDivider()

                    Text(s.conflictPolicy, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val policies = listOf(
                        ConflictStrategy.NEWEST_WINS to s.conflictNewest,
                        ConflictStrategy.KEEP_BOTH to s.conflictKeepBoth,
                        ConflictStrategy.LOCAL_WINS to s.conflictLocal,
                        ConflictStrategy.REMOTE_WINS to s.conflictRemote
                    )
                    policies.forEach { (policy, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = conflictStrategy == policy,
                                onClick = { app.prefs.setConflictStrategy(policy) }
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // OAuth Setup Guide
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(s.oauthSetupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(s.oauthSetupSteps, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Sync History
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.syncHistory, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (syncLogs.isEmpty()) {
                        Text(
                            s.noSyncHistory,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        syncLogs.take(15).forEach { log ->
                            val tint = when (log.status) {
                                "SUCCESS" -> SuccessGreen
                                "WARNING" -> WarningAmber
                                else -> DangerRed
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    if (log.status == "SUCCESS") Icons.Rounded.CheckCircle
                                    else Icons.Rounded.ErrorOutline,
                                    null,
                                    tint = tint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.message, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${log.direction} • ${sdf.format(Date(log.timestamp))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
