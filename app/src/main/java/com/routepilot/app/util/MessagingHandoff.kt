package com.routepilot.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.MessagingChannel

object MessagingHandoff {

    fun substituteTokens(template: String, stop: StopEntity, driverName: String = "Your Driver"): String {
        return template
            .replace("{name}", stop.name)
            .replace("{address}", stop.address.ifBlank { "${stop.street} ${stop.buildingNumber}".trim() })
            .replace("{phone}", stop.phone)
            .replace("{eta}", stop.etaTime ?: "shortly")
            .replace("{notes}", stop.notes)
            .replace("{amount}", if (stop.plannedCollectionAmount > 0) "${stop.plannedCollectionAmount}" else "0")
            .replace("{driver}", driverName)
    }

    fun sendMessage(
        context: Context,
        channel: MessagingChannel,
        phoneNumber: String,
        messageText: String
    ) {
        val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
        when (channel) {
            MessagingChannel.SMS -> sendSms(context, cleanPhone, messageText)
            MessagingChannel.WHATSAPP -> sendWhatsApp(context, cleanPhone, messageText, "com.whatsapp")
            MessagingChannel.WHATSAPP_BUSINESS -> sendWhatsApp(context, cleanPhone, messageText, "com.whatsapp.w4b")
            MessagingChannel.TELEGRAM -> sendTelegram(context, cleanPhone, messageText)
        }
    }

    fun makePhoneCall(context: Context, phoneNumber: String) {
        val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleanPhone.isBlank()) {
            Toast.makeText(context, "No phone number available", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Cannot launch dialer", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sendSms(context: Context, phone: String, message: String) {
        runCatching {
            val uri = if (phone.isNotBlank()) Uri.parse("smsto:$phone") else Uri.parse("smsto:")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Cannot open SMS app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sendWhatsApp(context: Context, phone: String, message: String, targetPackage: String) {
        runCatching {
            val encodedMessage = Uri.encode(message)
            val cleanNumber = phone.replace("+", "").trim()
            val uri = if (cleanNumber.isNotBlank()) {
                Uri.parse("https://api.whatsapp.com/send?phone=$cleanNumber&text=$encodedMessage")
            } else {
                Uri.parse("https://api.whatsapp.com/send?text=$encodedMessage")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(targetPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                // Fallback to generic browser / default whatsapp
                val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            }
        }.onFailure {
            Toast.makeText(context, "WhatsApp is not installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sendTelegram(context: Context, phone: String, message: String) {
        runCatching {
            val encoded = Uri.encode(message)
            val uri = Uri.parse("tg://msg?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("org.telegram.messenger")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val webUri = Uri.parse("https://t.me/share/url?url=&text=$encoded")
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            }
        }.onFailure {
            Toast.makeText(context, "Telegram is not installed", Toast.LENGTH_SHORT).show()
        }
    }
}
