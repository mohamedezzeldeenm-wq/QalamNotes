package com.qalamnotes.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.data.model.ImageAttachment
import com.qalamnotes.app.data.model.TextFormatState
import java.io.File

@Composable
fun RichTextEditorView(
    bodyText: String,
    formatState: TextFormatState,
    paperColorHex: String,
    images: List<ImageAttachment>,
    onBodyChange: (String) -> Unit,
    onFormatChange: (TextFormatState) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: (ImageAttachment) -> Unit,
    onOcrImage: (ImageAttachment) -> Unit,
    onQuickVoice: () -> Unit,
    onQuickChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val paperBg = runCatching {
        Color(android.graphics.Color.parseColor(paperColorHex))
    }.getOrDefault(MaterialTheme.colorScheme.surface)
    val isDarkPaper = paperBg.luminance() < 0.35f
    val inkColor = if (isDarkPaper) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val hintColor = if (isDarkPaper) Color(0xFF94A3B8) else Color(0xFF94A3B8)

    val decorations = buildList {
        if (formatState.isUnderline) add(TextDecoration.Underline)
        if (formatState.isStrikethrough) add(TextDecoration.LineThrough)
    }

    val effectiveSize = when (formatState.headingLevel) {
        1 -> 24.sp
        2 -> 20.sp
        else -> formatState.fontSizeSp.sp
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Editor body card styled with paper color
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(paperBg)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    RoundedCornerShape(18.dp)
                )
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            BasicTextField(
                value = bodyText,
                onValueChange = onBodyChange,
                textStyle = TextStyle(
                    color = inkColor,
                    fontSize = effectiveSize,
                    lineHeight = (effectiveSize.value * 1.48f).sp,
                    fontWeight = if (formatState.isBold || formatState.headingLevel > 0) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (formatState.isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (decorations.isEmpty()) TextDecoration.None
                    else TextDecoration.combine(decorations),
                    textAlign = if (formatState.alignCenter) TextAlign.Center else TextAlign.Start
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxOf(260, (bodyText.lines().size * 28) + 120).dp),
                decorationBox = { inner ->
                    if (bodyText.isEmpty()) {
                        Text(
                            text = s.bodyHint,
                            style = MaterialTheme.typography.bodyLarge,
                            color = hintColor
                        )
                    }
                    inner()
                }
            )

            // Attached image gallery strip with OCR extract button
            if (images.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    images.forEach { img ->
                        Box(
                            modifier = Modifier
                                .size(150.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            AsyncImage(
                                model = File(img.filePath),
                                contentDescription = img.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Remove button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .clickable { onRemoveImage(img) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    s.delete,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            // OCR image button
                            Surface(
                                onClick = { onOcrImage(img) },
                                color = Color.Black.copy(alpha = 0.68f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.DocumentScanner,
                                        null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "OCR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Rich Text Formatting Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 3.dp,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FormatBtn(
                    icon = Icons.Rounded.Title,
                    selected = formatState.headingLevel > 0,
                    onClick = {
                        val next = (formatState.headingLevel + 1) % 3
                        onFormatChange(formatState.copy(headingLevel = next))
                    }
                )
                FormatBtn(
                    icon = Icons.Rounded.FormatBold,
                    selected = formatState.isBold,
                    onClick = { onFormatChange(formatState.copy(isBold = !formatState.isBold)) }
                )
                FormatBtn(
                    icon = Icons.Rounded.FormatItalic,
                    selected = formatState.isItalic,
                    onClick = { onFormatChange(formatState.copy(isItalic = !formatState.isItalic)) }
                )
                FormatBtn(
                    icon = Icons.Rounded.FormatUnderlined,
                    selected = formatState.isUnderline,
                    onClick = { onFormatChange(formatState.copy(isUnderline = !formatState.isUnderline)) }
                )
                FormatBtn(
                    icon = Icons.Rounded.FormatStrikethrough,
                    selected = formatState.isStrikethrough,
                    onClick = { onFormatChange(formatState.copy(isStrikethrough = !formatState.isStrikethrough)) }
                )
                FormatBtn(
                    icon = Icons.Rounded.FormatAlignCenter,
                    selected = formatState.alignCenter,
                    onClick = { onFormatChange(formatState.copy(alignCenter = !formatState.alignCenter)) }
                )
                FormatBtn(
                    icon = Icons.Rounded.FormatListBulleted,
                    selected = false,
                    onClick = {
                        val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "• " else "\n• "
                        onBodyChange(bodyText + prefix)
                    }
                )
                FormatBtn(
                    icon = Icons.Rounded.CheckBox,
                    selected = false,
                    onClick = onQuickChecklist
                )
                FormatBtn(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    selected = false,
                    onClick = onPickImage
                )
                FormatBtn(
                    icon = Icons.Rounded.Mic,
                    selected = false,
                    onClick = onQuickVoice
                )
            }
        }
    }
}

@Composable
private fun FormatBtn(
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
    }
}
