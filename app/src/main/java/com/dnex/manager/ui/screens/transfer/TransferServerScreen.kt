package com.dnex.manager.ui.screens.transfer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.transfer.WifiTransferServer
import com.dnex.manager.data.transfer.WifiTransferService
import com.dnex.manager.ui.components.ExecutiveCard
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.IconBadge
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.i18n.strings
import com.dnex.manager.ui.theme.DnexTheme

@Composable
fun TransferServerScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extras = DnexTheme.extras
    val s = strings
    val state by WifiTransferServer.state.collectAsState()

    var usePin by remember { mutableStateOf(false) }
    var pinValue by remember { mutableStateOf("") }

    val qrBitmap: Bitmap? = remember(state.url, state.isRunning) {
        if (state.isRunning && state.url.isNotBlank()) {
            WifiTransferServer.generateQrBitmap(state.url, 512)
        } else null
    }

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
            IconButton(onClick = onBack, modifier = Modifier.tvFocusable(shape = RoundedCornerShape(12.dp))) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.wifiTransfer,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = extras.textPrimary
                )
                Text(
                    text = s.wifiTransferSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textSecondary
                )
            }
            StatusPill(
                label = if (state.isRunning) "LIVE" else "OFFLINE",
                tint = if (state.isRunning) extras.success else extras.textTertiary,
                background = if (state.isRunning) extras.successTint else extras.surfaceSubtle
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        HairlineDivider()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExecutiveCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.isRunning && qrBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            shadowElevation = 4.dp,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR code for Wi-Fi Transfer",
                                modifier = Modifier
                                    .size(210.dp)
                                    .padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Scan from your phone or open on PC / TV",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(extras.surfaceSubtle)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = state.url,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.url))
                                    onMessage("URL copied: ${state.url}")
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy URL",
                                    tint = extras.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Transfers completed: ${state.transferCount}" +
                                if (state.pin.isNotEmpty()) " · PIN protected" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = extras.textSecondary
                        )
                    } else {
                        IconBadge(
                            icon = Icons.Rounded.Wifi,
                            tint = MaterialTheme.colorScheme.primary,
                            background = extras.accentTint
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Instant Wireless Transfers",
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Transfer files between Phone, Android TV, and Laptop over local Wi-Fi with zero cables or internet usage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (!state.error.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = state.error ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.danger
                        )
                    }
                }
            }

            if (!state.isRunning) {
                ExecutiveCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Protect with 4-digit PIN", style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                                    Text("Require a PIN before browsers can view files", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                                }
                            }
                            Switch(checked = usePin, onCheckedChange = { usePin = it })
                        }
                        if (usePin) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = pinValue,
                                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinValue = it },
                                label = { Text("4-digit PIN") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (state.isRunning) {
                        WifiTransferService.stop(context)
                        onMessage("Wi-Fi Transfer Server stopped")
                    } else {
                        val pin = if (usePin && pinValue.length == 4) pinValue else ""
                        if (usePin && pin.length != 4) {
                            onMessage("Enter a 4-digit PIN or turn off PIN lock.")
                            return@Button
                        }
                        WifiTransferService.start(context, port = 8080, pin = pin)
                        onMessage("Starting Wi-Fi Transfer Server…")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .tvFocusable(shape = RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isRunning) extras.danger else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = if (state.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.isRunning) "Stop Transfer Server" else "Start Transfer Server",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
