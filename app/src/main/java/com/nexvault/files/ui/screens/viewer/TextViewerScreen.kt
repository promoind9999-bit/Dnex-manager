package com.nexvault.files.ui.screens.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvault.files.data.local.FileUtils
import com.nexvault.files.ui.components.HairlineDivider
import com.nexvault.files.ui.theme.NexVaultTheme
import java.io.File

@Composable
fun TextViewerScreen(
    filePath: String,
    viewModel: ViewerViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val state by viewModel.textState.collectAsState()
    val extras = NexVaultTheme.extras
    val clipboard = LocalClipboardManager.current
    var wrapLines by remember { mutableStateOf(true) }

    LaunchedEffect(filePath) {
        viewModel.loadText(filePath)
    }

    val file = File(filePath)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extras.surfaceElevated)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FileUtils.formatBytes(file.length())} · UTF-8 Reader",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.textSecondary
                )
            }
            IconButton(onClick = { wrapLines = !wrapLines }) {
                Icon(
                    imageVector = Icons.Rounded.WrapText,
                    contentDescription = "Toggle Wrap",
                    tint = if (wrapLines) MaterialTheme.colorScheme.primary else extras.textSecondary
                )
            }
            IconButton(
                onClick = {
                    val content = (state as? TextLoadState.Success)?.content
                    if (content != null) {
                        clipboard.setText(AnnotatedString(content))
                        onMessage("Copied text to clipboard")
                    }
                }
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = extras.textPrimary)
            }
        }
        HairlineDivider()

        when (val current = state) {
            TextLoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is TextLoadState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(current.message, color = MaterialTheme.colorScheme.error)
            }
            is TextLoadState.Success -> {
                val lines = remember(current.content) { current.content.lines() }
                Column(modifier = Modifier.fillMaxSize()) {
                    if (current.truncated) {
                        Text(
                            text = "Preview truncated to first 2 MB for smooth performance.",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.warning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(extras.warningTint)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    val horizontalScroll = rememberScrollState()
                    SelectionContainer {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScroll))
                                .padding(vertical = 8.dp)
                        ) {
                            itemsIndexed(lines) { index, line ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}".padStart(4, ' '),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = extras.textTertiary,
                                        softWrap = false
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = line,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp,
                                        color = extras.textPrimary,
                                        softWrap = wrapLines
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
