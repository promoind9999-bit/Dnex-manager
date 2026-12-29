package com.dnex.manager.ui.screens.intelligence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.db.FileTagEntity
import com.dnex.manager.di.AppContainer
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.TextInputDialog
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun TagsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val extras = DnexTheme.extras
    val s = strings
    val dao = container.database.dnexDao()
    val tags by dao.observeAllTags().collectAsState(initial = emptyList())
    val assignments by dao.observeAllAssignments().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showCreateDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.tvFocusable(shape = RoundedCornerShape(12.dp))) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.smartTags, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = extras.textPrimary)
                    Text("Room DB persistent tags & workspaces", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                }
            }
            HairlineDivider()

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(tags, key = { it.id }) { tag ->
                    val count = assignments.count { it.tagId == tag.id }
                    ExecutiveCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onMessage("${tag.name}: $count tagged file(s)") }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(tag.colorHex).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Label,
                                    contentDescription = null,
                                    tint = Color(tag.colorHex),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tag.name, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                                Text(
                                    text = "$count file(s) · ${if (tag.isBuiltIn) "Built-in" else "Custom"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.textSecondary
                                )
                            }
                            if (!tag.isBuiltIn) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            dao.deleteCustomTag(tag.id)
                                            onMessage("Removed tag \"${tag.name}\"")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete tag", tint = extras.danger)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .tvFocusable(shape = RoundedCornerShape(16.dp))
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "New Tag")
        }
    }

    if (showCreateDialog) {
        val palette = listOf(0xFF2563EB, 0xFFD4AF37, 0xFF059669, 0xFF7C3AED, 0xFFDC2626, 0xFF0891B2)
        TextInputDialog(
            title = "Create Smart Tag",
            label = "Tag name (e.g. Contracts)",
            confirmLabel = "Add",
            onConfirm = { name ->
                showCreateDialog = false
                scope.launch {
                    dao.insertTag(
                        FileTagEntity(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            colorHex = palette[tags.size % palette.size],
                            isBuiltIn = false
                        )
                    )
                    onMessage("Added tag \"$name\"")
                }
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}
