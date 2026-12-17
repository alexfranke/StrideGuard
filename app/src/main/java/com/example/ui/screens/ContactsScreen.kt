package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.EmergencyContact
import com.example.data.UserSettings

@Composable
fun ContactsScreen(
    contacts: List<EmergencyContact>,
    settings: UserSettings,
    hasSmsPermission: Boolean,
    previewMapUri: Uri?,
    onSaveContact: (EmergencyContact) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onSetPrimaryContact: (Long) -> Unit,
    onToggleContactEnabled: (EmergencyContact, Boolean) -> Unit,
    onToggleAlarmSound: (Boolean) -> Unit,
    onToggleAutoSendDirectSms: (Boolean) -> Unit,
    onToggleAutoLaunchAlert: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit,
    onTestAlarmBuzz: () -> Unit,
    onPreviewMap: () -> Unit,
    onDismissPreviewMap: () -> Unit,
    onTestSmsMapAlert: (EmergencyContact?, Boolean) -> Unit,
    onTestDirectSms: (EmergencyContact?) -> Unit,
    onTestWebhook: (EmergencyContact) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var confirmDirectSmsTarget by remember { mutableStateOf<EmergencyContact?>(null) }
    var showConfirmDirectSmsDialog by remember { mutableStateOf(false) }

    val primaryContact = contacts.firstOrNull { it.isPrimary && it.isEnabled }
        ?: contacts.firstOrNull { it.isEnabled }
        ?: contacts.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        // Header + Add Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.contacts_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Configure who receives alerts and what runs when stationary.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        editingContact = null
                        showEditorDialog = true
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_contact_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }

        // Empty State or Contacts List
        if (contacts.isEmpty()) {
            item {
                EmptyContactsCard(
                    onAddClick = {
                        editingContact = null
                        showEditorDialog = true
                    }
                )
            }
        } else {
            items(contacts, key = { it.id }) { contact ->
                ContactCard(
                    contact = contact,
                    onEdit = {
                        editingContact = contact
                        showEditorDialog = true
                    },
                    onDelete = { onDeleteContact(contact.id) },
                    onSetPrimary = { onSetPrimaryContact(contact.id) },
                    onToggleEnabled = { enabled -> onToggleContactEnabled(contact, enabled) },
                    onTestSms = { onTestSmsMapAlert(contact, contact.includeMapSnapshot) },
                    onTestWebhook = { onTestWebhook(contact) }
                )
            }
        }

        // Preconfigured Emergency Actions Card
        item {
            PreconfiguredActionsCard(
                settings = settings,
                hasSmsPermission = hasSmsPermission,
                primaryContact = primaryContact,
                onToggleAlarmSound = onToggleAlarmSound,
                onToggleAutoSendDirectSms = onToggleAutoSendDirectSms,
                onToggleAutoLaunchAlert = onToggleAutoLaunchAlert,
                onRequestSmsPermission = onRequestSmsPermission,
                onTestAlarmBuzz = onTestAlarmBuzz,
                onPreviewMap = onPreviewMap,
                onTestDirectSms = {
                    confirmDirectSmsTarget = primaryContact
                    showConfirmDirectSmsDialog = true
                },
                onTestSmsMapAlert = {
                    onTestSmsMapAlert(primaryContact, primaryContact?.includeMapSnapshot != false)
                }
            )
        }

        item { Spacer(modifier = Modifier.height(18.dp)) }
    }

    if (showEditorDialog) {
        ContactEditorDialog(
            initial = editingContact,
            onDismiss = { showEditorDialog = false },
            onSave = { saved ->
                onSaveContact(saved)
                showEditorDialog = false
            }
        )
    }

    if (previewMapUri != null) {
        MapSnapshotPreviewDialog(
            uri = previewMapUri,
            onDismiss = onDismissPreviewMap,
            onShareNow = {
                onDismissPreviewMap()
                onTestSmsMapAlert(primaryContact, true)
            }
        )
    }

    if (showConfirmDirectSmsDialog) {
        val target = confirmDirectSmsTarget
        AlertDialog(
            onDismissRequest = { showConfirmDirectSmsDialog = false },
            title = { Text("Send Test Auto-SMS?") },
            text = {
                Text(
                    target?.let {
                        "This will immediately send a real background SMS to ${it.name} (${it.phoneNumber}) with your current GPS coordinates so you can verify carrier delivery."
                    } ?: "Add an enabled emergency contact first."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDirectSmsDialog = false
                        if (target != null) onTestDirectSms(target)
                    },
                    enabled = target != null
                ) {
                    Text("Send Test SMS")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDirectSmsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmptyContactsCard(onAddClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_safety_shield_1797445596449),
                contentDescription = "Runner safety illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = stringResource(R.string.contacts_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.contacts_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAddClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_add_contact_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.contacts_add))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactCard(
    contact: EmergencyContact,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetPrimary: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTestSms: () -> Unit,
    onTestWebhook: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSetPrimary,
                    modifier = Modifier.testTag("primary_contact_toggle_${contact.id}")
                ) {
                    Icon(
                        imageVector = if (contact.isPrimary) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (contact.isPrimary) "Primary emergency contact" else "Set as primary contact",
                        tint = if (contact.isPrimary) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = contact.relationship,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = contact.phoneNumber,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = contact.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("contact_enabled_switch_${contact.id}")
                )
            }

            Text(
                text = contact.customMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (contact.includeGpsLink) {
                    ActionBadge("GPS Coordinates")
                }
                if (contact.includeMapSnapshot) {
                    ActionBadge("Map Picture")
                }
                if (contact.webhookUrl.isNotBlank()) {
                    ActionBadge("Auto Webhook")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onTestSms,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("test_sms_contact_${contact.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compose")
                    }
                    if (contact.webhookUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = onTestWebhook,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("test_webhook_contact_${contact.id}")
                        ) {
                            Icon(Icons.Default.Http, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ping")
                        }
                    }
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_contact_${contact.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit contact")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_contact_${contact.id}")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete contact",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PreconfiguredActionsCard(
    settings: UserSettings,
    hasSmsPermission: Boolean,
    primaryContact: EmergencyContact?,
    onToggleAlarmSound: (Boolean) -> Unit,
    onToggleAutoSendDirectSms: (Boolean) -> Unit,
    onToggleAutoLaunchAlert: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit,
    onTestAlarmBuzz: () -> Unit,
    onPreviewMap: () -> Unit,
    onTestDirectSms: () -> Unit,
    onTestSmsMapAlert: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.actions_preconfigured_title),
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Silent-Override Alarm Buzz",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Sounds on Android Alarm stream every ${settings.alarmIntervalSeconds}s even if phone is on silent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.alarmSoundEnabled,
                    onCheckedChange = onToggleAlarmSound,
                    modifier = Modifier.testTag("toggle_alarm_sound_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Send Background SMS",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (hasSmsPermission) {
                            "Automatically sends GPS coordinates & clickable Google Maps link via SMS when idle timer expires."
                        } else {
                            "Requires SMS & Phone State permissions so your carrier can send unattended alerts."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (!hasSmsPermission && settings.autoSendDirectSms) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Switch(
                    checked = settings.autoSendDirectSms,
                    onCheckedChange = { enabled ->
                        onToggleAutoSendDirectSms(enabled)
                        if (enabled && !hasSmsPermission) {
                            onRequestSmsPermission()
                        }
                    },
                    modifier = Modifier.testTag("toggle_auto_send_sms_switch")
                )
            }

            if (settings.autoSendDirectSms && !hasSmsPermission) {
                OutlinedButton(
                    onClick = onRequestSmsPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_sms_permission_button")
                ) {
                    Text("Grant SMS & Phone Permissions")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Also Open Map Picture Composer",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Opens share sheet with the generated route map snapshot image when alert triggers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoLaunchAlertAction,
                    onCheckedChange = onToggleAutoLaunchAlert,
                    modifier = Modifier.testTag("toggle_auto_launch_sms_switch")
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPreviewMap,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("preview_map_button")
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Map Preview", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onTestAlarmBuzz,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_alarm_buzz_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Buzz", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Button(
                onClick = onTestDirectSms,
                enabled = primaryContact != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_direct_sms_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = primaryContact?.let { "Send Test Auto-SMS to ${it.name}" }
                        ?: "Add Contact to Test Auto-SMS"
                )
            }

            FilledTonalButton(
                onClick = onTestSmsMapAlert,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_sms_map_alert_button")
            ) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Share Map Picture")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactEditorDialog(
    initial: EmergencyContact?,
    onDismiss: () -> Unit,
    onSave: (EmergencyContact) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phoneNumber.orEmpty()) }
    var relationship by remember { mutableStateOf(initial?.relationship ?: "Spouse") }
    var customMessage by remember {
        mutableStateOf(initial?.customMessage ?: EmergencyContact.DEFAULT_ALERT_MESSAGE)
    }
    var includeGps by remember { mutableStateOf(initial?.includeGpsLink ?: true) }
    var includeMap by remember { mutableStateOf(initial?.includeMapSnapshot ?: true) }
    var webhookUrl by remember { mutableStateOf(initial?.webhookUrl.orEmpty()) }
    var isPrimary by remember { mutableStateOf(initial?.isPrimary ?: (initial == null)) }

    val canSave = name.isNotBlank() && phone.isNotBlank()
    val relationships = listOf("Spouse", "Partner", "Family", "Friend")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Add Emergency Contact" else "Edit Emergency Contact")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Contact Name") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Phone Number") },
                    placeholder = { Text("+19195551212 or 9195551212") },
                    supportingText = { Text("11-digit numbers like 19195551212 are auto-formatted to +19195551212 for SMS.") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_phone_input")
                )

                Text(
                    text = "Relationship",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    relationships.forEach { rel ->
                        FilterChip(
                            selected = relationship == rel,
                            onClick = { relationship = rel },
                            label = { Text(rel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customMessage,
                    onValueChange = { customMessage = it },
                    label = { Text("Emergency Text Message") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_message_input")
                )

                OutlinedTextField(
                    value = webhookUrl,
                    onValueChange = { webhookUrl = it },
                    label = { Text("Optional Auto-Webhook URL (e.g. ntfy.sh)") },
                    placeholder = { Text("https://ntfy.sh/my-run-alerts") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_webhook_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include GPS coordinates & map link", modifier = Modifier.weight(1f))
                    Switch(checked = includeGps, onCheckedChange = { includeGps = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Attach route map snapshot image", modifier = Modifier.weight(1f))
                    Switch(checked = includeMap, onCheckedChange = { includeMap = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Set as Primary contact", modifier = Modifier.weight(1f))
                    Switch(checked = isPrimary, onCheckedChange = { isPrimary = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        EmergencyContact(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            phoneNumber = phone.trim(),
                            relationship = relationship,
                            customMessage = customMessage.trim().ifEmpty { EmergencyContact.DEFAULT_ALERT_MESSAGE },
                            isPrimary = isPrimary,
                            isEnabled = initial?.isEnabled ?: true,
                            includeMapSnapshot = includeMap,
                            includeGpsLink = includeGps,
                            webhookUrl = webhookUrl.trim()
                        )
                    )
                },
                enabled = canSave,
                modifier = Modifier.testTag("save_contact_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MapSnapshotPreviewDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onShareNow: () -> Unit
) {
    val context = LocalContext.current
    val bitmap = remember(uri) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Throwable) {
            null
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Generated Map Picture",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview")
                    }
                }

                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Emergency location map snapshot",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Unable to load preview")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Close")
                    }
                    Button(
                        onClick = onShareNow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send Map")
                    }
                }
            }
        }
    }
}
