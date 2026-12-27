package com.qalamnotes.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.qalamnotes.app.QalamNotesApp
import com.qalamnotes.app.core.i18n.LocalStrings
import kotlinx.coroutines.launch

/**
 * Multi-format Share / Export sheet:
 * 1. `.qnote` — Native QalamNotes format (exact fidelity across Android/Windows/MacBook)
 * 2. `.pdf`   — Printable PDF with ink annotations, images & transcripts
 * 3. `.docx`  — Real Microsoft Word document (Arabic RTL supported)
 * 4. Plain text — For Samsung Notes, Apple Notes, Google Keep, WhatsApp, etc.
 */
@Composable
fun ShareExportDialog(
    onExportQnote: () -> Unit,
    onExportPdf: () -> Unit,
    onExportDocx: () -> Unit,
    onShareText: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val ar = s.isRtl

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ar) "مشاركة / تصدير الملاحظة" else "Share / Export Note", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShareOptionRow(
                    icon = Icons.Rounded.Description,
                    tint = Color(0xFF2563EB),
                    title = if (ar) "صيغة قلم نوتس (.qnote)" else "QalamNotes Format (.qnote)",
                    subtitle = if (ar) "نفس الشكل والتنسيق والرسومات لأي جهاز فيه نفس البرنامج" else "Full fidelity: ink, layout, tags & checklists",
                    onClick = { onDismiss(); onExportQnote() }
                )
                ShareOptionRow(
                    icon = Icons.Rounded.PictureAsPdf,
                    tint = Color(0xFFDC2626),
                    title = if (ar) "ملف PDF (.pdf)" else "PDF Document (.pdf)",
                    subtitle = if (ar) "جاهز للطباعة أو المشاركة مع أي برنامج" else "Includes templates, ink & PDF slides",
                    onClick = { onDismiss(); onExportPdf() }
                )
                ShareOptionRow(
                    icon = Icons.Rounded.Description,
                    tint = Color(0xFF1D4ED8),
                    title = if (ar) "مستند Word (.docx)" else "Word Document (.docx)",
                    subtitle = if (ar) "يفتح في Microsoft Word و Google Docs و Pages" else "Compatible with Word, Docs & Pages",
                    onClick = { onDismiss(); onExportDocx() }
                )
                ShareOptionRow(
                    icon = Icons.Rounded.TextFields,
                    tint = Color(0xFF059669),
                    title = if (ar) "نص عادي لبرامج النوتس التانية" else "Plain text (other notes apps)",
                    subtitle = if (ar) "Samsung Notes / Google Keep / Apple Notes / WhatsApp" else "Samsung Notes, Keep, Apple Notes, WhatsApp",
                    onClick = { onDismiss(); onShareText() }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
private fun ShareOptionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Quick inline Google Gemini AI setup dialog accessible right from the Gemini ✦ icon
 * inside the editor top bar and the Meetings tab.
 */
@Composable
fun GeminiQuickSetupDialog(
    app: QalamNotesApp,
    currentKey: String,
    currentModel: String,
    onSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val ar = s.isRtl
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var keyInput by remember(currentKey) { mutableStateOf(currentKey) }
    var modelInput by remember(currentModel) { mutableStateOf(currentModel) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Rounded.AutoAwesome,
                null,
                tint = Color(0xFF4285F4),
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                if (ar) "إعداد Google Gemini للاجتماعات" else "Google Gemini Meeting Setup",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (ar) "احصل على مفتاح مجاني من Google AI Studio:\naistudio.google.com/apikey\nثم الصقه هنا ليبدأ تفريغ الاجتماعات بالعربي والإنجليزي."
                    else "Get a free key from aistudio.google.com/apikey and paste it here to enable Arabic & English meeting transcription.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it; statusMsg = null },
                    label = { Text(s.geminiApiKeyLabel) },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) "Hide" else "Show", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("gemini-2.5-flash", "gemini-2.0-flash", "gemini-2.5-pro").forEach { m ->
                        FilterChip(
                            selected = modelInput == m,
                            onClick = { modelInput = m },
                            label = { Text(m.removePrefix("gemini-"), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (statusMsg != null) {
                    Text(statusMsg!!, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (testing) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(if (ar) "جارٍ اختبار الاتصال بـ Gemini..." else "Testing Gemini connection...")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = keyInput.trim()
                    app.prefs.setGeminiApiKey(clean)
                    app.prefs.setGeminiModel(modelInput)
                    if (clean.isEmpty()) {
                        onSaved(); onDismiss()
                        return@Button
                    }
                    testing = true
                    scope.launch {
                        val res = app.geminiClient.testApiKey(clean, modelInput)
                        testing = false
                        res.fold(
                            onSuccess = { ok ->
                                Toast.makeText(context, "${s.geminiKeyValid} ($ok)", Toast.LENGTH_LONG).show()
                                onSaved()
                                onDismiss()
                            },
                            onFailure = { err ->
                                statusMsg = "${s.error}: ${err.localizedMessage}"
                            }
                        )
                    }
                },
                enabled = !testing
            ) {
                Text(if (ar) "حفظ واختبار" else "Save & Test")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
