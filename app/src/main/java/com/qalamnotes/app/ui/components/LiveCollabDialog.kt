package com.qalamnotes.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qalamnotes.app.QalamNotesApp
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.SuccessGreen
import kotlinx.coroutines.launch

/**
 * Live Collaboration dialog for sharing a `.qnote` note directly with other QalamNotes users
 * by their Google email account — edits sync live (~5s polling while open + union merge).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveCollabDialog(
    app: QalamNotesApp,
    noteId: String,
    collaborators: List<String>,
    onCollaboratorsUpdated: (List<String>) -> Unit,
    onExportQnoteFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val ar = s.isRtl
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var emailInput by remember { mutableStateOf("") }
    var inviting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.GroupAdd, null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                if (ar) "مشاركة لايف مع أشخاص (.qnote)" else "Live Shared Note (.qnote)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = SuccessGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (ar) "● التعديلات والرسومات بتظهر لايف عند كل الأشخاص المضافين (كل 5 ثواني أثناء فتح النوتة عبر Google Drive)."
                        else "● Edits & ink strokes sync live with everyone tagged on this note (via Google Drive permissions).",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it; message = null },
                        label = { Text(if (ar) "إيميل الشخص (Gmail)" else "Collaborator email") },
                        placeholder = { Text("friend@gmail.com") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val target = emailInput.trim().lowercase()
                        if (target.isBlank() || !target.contains("@")) {
                            message = if (ar) "اكتب إيميل صحيح" else "Enter a valid email"
                            return@Button
                        }
                        inviting = true
                        scope.launch {
                            val res = app.liveCollabEngine.inviteCollaborator(noteId, target)
                            inviting = false
                            res.fold(
                                onSuccess = { okMsg ->
                                    val updated = (collaborators + target).distinct()
                                    onCollaboratorsUpdated(updated)
                                    emailInput = ""
                                    message = okMsg
                                    Toast.makeText(context, okMsg, Toast.LENGTH_SHORT).show()
                                },
                                onFailure = { err ->
                                    message = err.localizedMessage ?: "Share failed"
                                }
                            )
                        }
                    },
                    enabled = !inviting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (inviting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (ar) "إضافة شخص ومشاركة لايف" else "Invite & Share Live")
                }

                if (message != null) {
                    Text(message!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }

                if (collaborators.isNotEmpty()) {
                    Text(
                        if (ar) "الأشخاص المشاركين (${collaborators.size}):" else "Shared with (${collaborators.size}):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        collaborators.forEach { email ->
                            InputChip(
                                selected = true,
                                onClick = {},
                                leadingIcon = { Icon(Icons.Rounded.Person, null, modifier = Modifier.size(15.dp)) },
                                label = { Text(email, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onDismiss(); onExportQnoteFile() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (ar) "إرسال نسخة ملف (.qnote)" else "Send .qnote file")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.done) }
        }
    )
}
