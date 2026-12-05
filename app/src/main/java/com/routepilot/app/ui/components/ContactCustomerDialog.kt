package com.routepilot.app.ui.components

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Message
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.routepilot.app.data.local.entity.MessageTemplateEntity
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.MessagingChannel
import com.routepilot.app.ui.theme.ActionGreen
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.util.MessagingHandoff

@Composable
fun ContactCustomerDialog(
    context: Context,
    stop: StopEntity,
    templates: List<MessageTemplateEntity>,
    onDismiss: () -> Unit
) {
    var selectedChannel by remember { mutableStateOf(MessagingChannel.WHATSAPP) }
    var selectedTemplate by remember { mutableStateOf(templates.firstOrNull { it.isDefault } ?: templates.firstOrNull()) }
    var customMessage by remember(selectedTemplate, stop) {
        val body = selectedTemplate?.body ?: "Hello {name}, I am on my way to deliver your parcel at {address}."
        mutableStateOf(MessagingHandoff.substituteTokens(body, stop))
    }
    var showTemplateMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Contact Customer: ${stop.name}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Direct phone dial button
                if (stop.phone.isNotBlank()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                MessagingHandoff.makePhoneCall(context, stop.phone)
                                onDismiss()
                            },
                        colors = CardDefaults.cardColors(containerColor = PilotBlue.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = PilotBlue)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Direct Phone Call", fontWeight = FontWeight.Bold, color = PilotBlue)
                                Text(stop.phone, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Messaging Channel Selector
                Text("Select Messaging App", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MessagingChannel.entries.forEach { ch ->
                        val isSelected = selectedChannel == ch
                        Surface(
                            modifier = Modifier.clickable { selectedChannel = ch },
                            color = if (isSelected) PilotBlue.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = when (ch) {
                                    MessagingChannel.SMS -> "SMS"
                                    MessagingChannel.WHATSAPP -> "WhatsApp"
                                    MessagingChannel.WHATSAPP_BUSINESS -> "WA Biz"
                                    MessagingChannel.TELEGRAM -> "Telegram"
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) PilotBlue else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Template Picker
                if (templates.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTemplateMenu = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Template: ${selectedTemplate?.title ?: "Select Template"}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PilotBlue
                        )
                        DropdownMenu(
                            expanded = showTemplateMenu,
                            onDismissRequest = { showTemplateMenu = false }
                        ) {
                            templates.forEach { tmpl ->
                                DropdownMenuItem(
                                    text = { Text(tmpl.title) },
                                    onClick = {
                                        selectedTemplate = tmpl
                                        customMessage = MessagingHandoff.substituteTokens(tmpl.body, stop)
                                        showTemplateMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Editable message body
                OutlinedTextField(
                    value = customMessage,
                    onValueChange = { customMessage = it },
                    label = { Text("Message Body") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    MessagingHandoff.sendMessage(
                        context = context,
                        channel = selectedChannel,
                        phoneNumber = stop.phone,
                        messageText = customMessage
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ActionGreen)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("SEND")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
