package com.nexvault.files.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.ui.theme.NexVaultTheme

data class FileVisualSpec(
    val accent: Color,
    val bgLight: Color,
    val bgDark: Color,
    val badge: String
)

fun fileVisualSpec(category: FileCategory): FileVisualSpec = when (category) {
    FileCategory.FOLDER -> FileVisualSpec(Color(0xFF2563EB), Color(0xFFEFF6FF), Color(0xFF10203F), "")
    FileCategory.PDF -> FileVisualSpec(Color(0xFFDC2626), Color(0xFFFEF2F2), Color(0xFF311114), "PDF")
    FileCategory.WORD -> FileVisualSpec(Color(0xFF1D4ED8), Color(0xFFEFF6FF), Color(0xFF10203F), "DOC")
    FileCategory.SPREADSHEET -> FileVisualSpec(Color(0xFF059669), Color(0xFFECFDF5), Color(0xFF0A261D), "XLS")
    FileCategory.PRESENTATION -> FileVisualSpec(Color(0xFFEA580C), Color(0xFFFFF7ED), Color(0xFF2E170A), "PPT")
    FileCategory.APK -> FileVisualSpec(Color(0xFF16A34A), Color(0xFFF0FDF4), Color(0xFF0C2615), "APK")
    FileCategory.ARCHIVE -> FileVisualSpec(Color(0xFFD97706), Color(0xFFFFFBEB), Color(0xFF2C1D07), "ZIP")
    FileCategory.IMAGE -> FileVisualSpec(Color(0xFF2563EB), Color(0xFFEFF6FF), Color(0xFF10203F), "IMG")
    FileCategory.VIDEO -> FileVisualSpec(Color(0xFF7C3AED), Color(0xFFF5F3FF), Color(0xFF1D1136), "VID")
    FileCategory.AUDIO -> FileVisualSpec(Color(0xFF0891B2), Color(0xFFECFEFF), Color(0xFF0B252C), "AUD")
    FileCategory.CODE -> FileVisualSpec(Color(0xFF0F172A), Color(0xFFF1F5F9), Color(0xFF1E293B), "DEV")
    FileCategory.TEXT -> FileVisualSpec(Color(0xFF475569), Color(0xFFF1F5F9), Color(0xFF1A2232), "TXT")
    FileCategory.VAULT -> FileVisualSpec(Color(0xFF0284C7), Color(0xFFF0F9FF), Color(0xFF0A2434), "ENC")
    FileCategory.OTHER -> FileVisualSpec(Color(0xFF64748B), Color(0xFFF1F5F9), Color(0xFF1A2232), "")
}

/**
 * Custom crafted vector-style executive file type badge and architectural folder icon.
 */
@Composable
fun FileTypeIcon(
    category: FileCategory,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    folderTint: Color? = null,
    extensionOverride: String? = null
) {
    val isDark = NexVaultTheme.extras.isDark
    val spec = fileVisualSpec(category)

    if (category == FileCategory.FOLDER) {
        val baseColor = folderTint ?: Color(0xFF2563EB)
        val tabColor = baseColor.copy(alpha = if (isDark) 0.78f else 0.85f)
        val sheetColor = if (isDark) Color(0xFF0F172A).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.85f)

        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                val w = this.size.width
                val h = this.size.height
                // Folder tab back
                val tabPath = Path().apply {
                    moveTo(w * 0.08f, h * 0.24f)
                    lineTo(w * 0.38f, h * 0.24f)
                    lineTo(w * 0.48f, h * 0.34f)
                    lineTo(w * 0.92f, h * 0.34f)
                    lineTo(w * 0.92f, h * 0.82f)
                    lineTo(w * 0.08f, h * 0.82f)
                    close()
                }
                drawPath(path = tabPath, color = tabColor, style = Fill)
                // Inner document sheet peek
                drawRoundRect(
                    color = sheetColor,
                    topLeft = Offset(w * 0.16f, h * 0.36f),
                    size = Size(w * 0.68f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                // Folder front body
                drawRoundRect(
                    color = baseColor,
                    topLeft = Offset(w * 0.06f, h * 0.41f),
                    size = Size(w * 0.88f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                // Precision highlight ridge
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(w * 0.14f, h * 0.46f),
                    size = Size(w * 0.34f, h * 0.045f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
            }
        }
        return
    }

    val containerBg = if (isDark) spec.bgDark else spec.bgLight
    val iconColor = if (isDark && category == FileCategory.CODE) Color(0xFF93C5FD) else spec.accent
    val icon = when (category) {
        FileCategory.PDF -> Icons.Rounded.PictureAsPdf
        FileCategory.WORD, FileCategory.TEXT -> Icons.Rounded.Description
        FileCategory.SPREADSHEET -> Icons.Rounded.TableChart
        FileCategory.PRESENTATION -> Icons.Rounded.Slideshow
        FileCategory.APK -> Icons.Rounded.Android
        FileCategory.ARCHIVE -> Icons.Rounded.FolderZip
        FileCategory.IMAGE -> Icons.Rounded.Image
        FileCategory.VIDEO -> Icons.Rounded.Movie
        FileCategory.AUDIO -> Icons.Rounded.AudioFile
        FileCategory.CODE -> Icons.Rounded.Code
        FileCategory.VAULT -> Icons.Rounded.Lock
        else -> Icons.Rounded.InsertDriveFile
    }
    val label = (extensionOverride?.take(4)?.uppercase()?.takeIf { it.isNotBlank() && it.length <= 4 }) ?: spec.badge

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerBg),
        contentAlignment = Alignment.Center
    ) {
        if (size >= 38.dp && label.isNotEmpty() && category in setOf(
                FileCategory.PDF, FileCategory.WORD, FileCategory.SPREADSHEET,
                FileCategory.PRESENTATION, FileCategory.ARCHIVE, FileCategory.CODE
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size(size * 0.46f)
                        .align(Alignment.TopCenter)
                        .padding(top = 5.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(iconColor.copy(alpha = if (isDark) 0.25f else 0.14f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = label.take(3),
                        color = iconColor,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        lineHeight = 9.sp
                    )
                }
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}
