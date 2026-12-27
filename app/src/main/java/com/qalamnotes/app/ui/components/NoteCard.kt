package com.qalamnotes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qalamnotes.app.core.theme.DangerRed
import com.qalamnotes.app.core.theme.SuccessGreen
import com.qalamnotes.app.core.theme.WarningAmber
import com.qalamnotes.app.data.local.NoteEntity
import com.qalamnotes.app.data.model.SyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteEntity,
    checklistDone: Int,
    checklistTotal: Int,
    audioCount: Int,
    folderName: String?,
    folderColorHex: String?,
    isGrid: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paperBg = runCatching {
        Color(android.graphics.Color.parseColor(note.paperColorHex))
    }.getOrDefault(MaterialTheme.colorScheme.surface)
    val isDarkPaper = paperBg.luminance() < 0.35f
    val cardTextColor = if (isDarkPaper) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val cardMutedColor = if (isDarkPaper) Color(0xFF94A3B8) else Color(0xFF64748B)

    val syncStatus = runCatching { SyncStatus.valueOf(note.syncStatus) }
        .getOrDefault(SyncStatus.LOCAL_ONLY)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = paperBg,
        tonalElevation = 1.dp,
        shadowElevation = if (isSelected) 4.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp)
            )
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Top badges row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (folderName != null) {
                        val dotColor = runCatching {
                            Color(android.graphics.Color.parseColor(folderColorHex ?: "#2563EB"))
                        }.getOrDefault(MaterialTheme.colorScheme.primary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(dotColor.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = folderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = dotColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (note.isPinned) {
                        Icon(
                            Icons.Rounded.PushPin,
                            null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (note.isFavorite) {
                        Icon(
                            Icons.Rounded.Favorite,
                            null,
                            modifier = Modifier.size(14.dp),
                            tint = DangerRed
                        )
                    }
                    if (note.isLocked) {
                        Icon(
                            Icons.Rounded.Lock,
                            null,
                            modifier = Modifier.size(14.dp),
                            tint = WarningAmber
                        )
                    }
                    if (isSelected) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Title
            Text(
                text = note.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cardTextColor,
                maxLines = if (isGrid) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(6.dp))

            // Preview body (hidden when locked!)
            if (note.isLocked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardMutedColor.copy(alpha = 0.1f))
                        .padding(vertical = 12.dp, horizontal = 10.dp)
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        null,
                        tint = cardMutedColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "•••••••",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cardMutedColor
                    )
                }
            } else {
                if (note.bodyText.isNotBlank()) {
                    Text(
                        text = note.bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cardMutedColor,
                        maxLines = if (isGrid) 4 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Mini visual ink indicator when note contains strokes
                if (note.strokeCount > 0 && isGrid) {
                    Spacer(Modifier.height(8.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cardMutedColor.copy(alpha = 0.08f))
                    ) {
                        val lineY = size.height / 2f
                        var prevX = 12f
                        var prevY = lineY
                        val step = (size.width - 24f) / 14f
                        for (i in 1..14) {
                            val nx = 12f + i * step
                            val ny = lineY + kotlin.math.sin(i * 0.9).toFloat() * (size.height * 0.28f)
                            drawLine(
                                color = Color(0xFF2563EB),
                                start = Offset(prevX, prevY),
                                end = Offset(nx, ny),
                                strokeWidth = 3f
                            )
                            prevX = nx
                            prevY = ny
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Footer metadata + sync status icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatShortDate(note.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = cardMutedColor
                    )
                    if (checklistTotal > 0) {
                        Text(
                            text = "☑ $checklistDone/$checklistTotal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (audioCount > 0) {
                        Icon(
                            Icons.Rounded.Mic,
                            null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!note.pdfPath.isNullOrBlank()) {
                        Icon(
                            Icons.Rounded.PictureAsPdf,
                            null,
                            modifier = Modifier.size(13.dp),
                            tint = DangerRed
                        )
                    }
                }

                val (syncIcon, syncTint) = when (syncStatus) {
                    SyncStatus.SYNCED -> Icons.Rounded.CloudDone to SuccessGreen
                    SyncStatus.PENDING -> Icons.Rounded.CloudUpload to WarningAmber
                    SyncStatus.ERROR, SyncStatus.CONFLICT -> Icons.Rounded.CloudOff to DangerRed
                    SyncStatus.LOCAL_ONLY -> Icons.Rounded.CloudOff to cardMutedColor.copy(alpha = 0.5f)
                }
                Icon(
                    imageVector = syncIcon,
                    contentDescription = syncStatus.name,
                    modifier = Modifier.size(15.dp),
                    tint = syncTint
                )
            }
        }
    }
}

private fun formatShortDate(ts: Long): String {
    val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
    return sdf.format(Date(ts))
}
