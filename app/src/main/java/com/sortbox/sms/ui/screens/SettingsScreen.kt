package com.sortbox.sms.ui.screens

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sortbox.sms.data.model.ThemeMode
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    otpNotifications: Boolean,
    onBack: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetOtpNotifications: (Boolean) -> Unit,
    onSyncSms: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    onResetDemo: () -> Unit,
    onResetAiMemory: () -> Unit,
    onSimulateSms: (sender: String, body: String) -> Unit
) {
    val context = LocalContext.current
    var showSimulator by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    val smsRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onSyncSms()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val readGranted = results[android.Manifest.permission.READ_SMS] == true ||
            com.sortbox.sms.data.sms.SmsSystemSync.hasReadSmsPermission(context)
        if (readGranted) {
            onSyncSms()
        } else {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Settings & Privacy", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Privacy Guarantee Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = SuccessGreen.copy(alpha = 0.09f),
                    borderColor = SuccessGreen.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SuccessGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = SuccessGreen)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Zero Network Permission", style = MaterialTheme.typography.titleMedium, color = SuccessGreen)
                            Text(
                                "Sortbox does not declare android.permission.INTERNET. No sign-in, no telemetry, no cloud sync—Android itself enforces 100% offline privacy.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Appearance
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onSetTheme(mode) },
                                    label = {
                                        Text(
                                            when (mode) {
                                                ThemeMode.AMOLED -> "AMOLED"
                                                else -> mode.label
                                            },
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyLarge)
                                Text("Match wallpaper palette on Android 12+", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = dynamicColor, onCheckedChange = onSetDynamicColor)
                        }
                    }
                }
            }

            // SMS Integration
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Sms,
                            title = "Set as Default SMS App",
                            subtitle = "Enable live SMS receiving & replies (ROLE_SMS)",
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val rm = context.getSystemService(RoleManager::class.java)
                                    if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS) && !rm.isRoleHeld(RoleManager.ROLE_SMS)) {
                                        smsRoleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
                                    }
                                } else {
                                    val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                                        putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                                    }
                                    smsRoleLauncher.launch(intent)
                                }
                            }
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Sync,
                            title = "Sync Existing Device SMS",
                            subtitle = "Import & classify messages locally with AI",
                            onClick = {
                                if (com.sortbox.sms.data.sms.SmsSystemSync.hasReadSmsPermission(context)) {
                                    onSyncSms()
                                } else {
                                    permissionLauncher.launch(com.sortbox.sms.data.sms.SmsSystemSync.requiredPermissions())
                                }
                            }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Instant OTP Copy Notification", style = MaterialTheme.typography.bodyLarge)
                                Text("Adds one-tap Copy OTP button in notification shade", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = otpNotifications, onCheckedChange = onSetOtpNotifications)
                        }
                    }
                }
            }

            // Local AI Engine Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("On-Device AI Architecture", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "• Tier 1: DLT header + OTP / UPI / PNR / bill extractor\n• Tier 2: Self-learning Naive Bayes model (5 KB)\n• Tier 3: Scam Guard + offline NL query parser\n• Optional slot: Ready for LiteRT / Gemma 3 1B",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Test Local AI Classifier",
                            subtitle = "Paste any sample SMS to preview sorting & entity extraction",
                            onClick = { showSimulator = true }
                        )
                    }
                }
            }

            // Backup & Maintenance
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Download,
                            title = "Export Local JSON Backup",
                            subtitle = "Save directly to device storage (no cloud)",
                            onClick = { exportLauncher.launch("sortbox-backup.json") }
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Upload,
                            title = "Import Local Backup",
                            subtitle = "Restore messages and re-classify offline",
                            onClick = { importLauncher.launch(arrayOf("application/json")) }
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Refresh,
                            title = "Reset Sample Demo Inbox",
                            subtitle = "Restore default test messages for trying features",
                            onClick = onResetDemo
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.RestartAlt,
                            title = "Reset Learned AI Overrides",
                            subtitle = "Clear custom sender rules & token weights",
                            onClick = onResetAiMemory
                        )
                    }
                }
            }
        }
    }

    if (showSimulator) {
        SimulateSmsDialog(
            onDismiss = { showSimulator = false },
            onSubmit = { sender, body ->
                onSimulateSms(sender, body)
                showSimulator = false
            }
        )
    }
}

@Composable
private fun SimulateSmsDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var sender by remember { mutableStateOf("VM-HDFCBK-S") }
    var body by remember { mutableStateOf("Rs. 1,240.00 debited from A/c XX4821 to STARBUCKS via UPI Ref 7812049123.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Test Local AI Classifier", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Paste any SMS to run Tier-1 entity extraction, Scam Guard, and Naive Bayes classification locally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(onClick = {
                        sender = "VK-SBIINB-S"
                        body = "612940 is your OTP for netbanking login. Valid for 5 minutes."
                    }) { Text("OTP") }
                    TextButton(onClick = {
                        sender = "+919112233445"
                        body = "URGENT: Your PAN KYC expired! Account blocked tonight. Update at https://bit.ly/fake-kyc"
                    }) { Text("Scam") }
                    TextButton(onClick = {
                        sender = "AX-DELHIV-S"
                        body = "Out for delivery! Your Amazon package AWB77129041 arrives today. Delivery OTP: 4912."
                    }) { Text("Delivery") }
                    TextButton(onClick = {
                        sender = "VK-INDIGO-S"
                        body = "Flight 6E-204 PNR M4N9QP confirmed, departs on 15 Jan 2027 at 09:40 AM."
                    }) { Text("Flight") }
                }
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it },
                    label = { Text("Sender / DLT Header") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("SMS Body") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(sender, body) },
                enabled = sender.isNotBlank() && body.isNotBlank()
            ) {
                Text("Classify & Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
