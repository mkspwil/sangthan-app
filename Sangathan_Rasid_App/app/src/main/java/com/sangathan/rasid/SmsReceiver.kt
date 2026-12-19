package com.sangathan.rasid

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val ms = Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return
        val body = ms.joinToString("") { it.messageBody ?: "" }
        val low = body.lowercase()
        if (!(low.contains("credited") || low.contains("received") || low.contains("deposited")) || low.contains("debited")) return
        val ic = RegexOption.IGNORE_CASE
        val am = Regex("(?:rs\\.?|inr|₹)\\s*([\\d,]+(?:\\.\\d+)?)", ic).find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return
        val t = Regex("(?:upi|ref(?:erence)?(?: no\\.?)?|utr|imps|txn(?: id| no)?)[\\s:\\-/A-Za-z]*?(\\d{9,})", ic).find(body)?.groupValues?.get(1)
            ?: Regex("\\b(\\d{12})\\b").find(body)?.groupValues?.get(1) ?: ""
        val mo = Regex("\\b([6-9]\\d{9})\\b").find(body)?.groupValues?.get(1) ?: ""
        val r = St.add(c, am, t, "", mo) ?: return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("r", "रसीद", NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val no = r.getString("no")
        nm.notify(no.hashCode(), Notification.Builder(c, "r").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("नई रसीद $no — ₹${St.fmt(am)}").setContentText("नाम भरें और WhatsApp पर भेजें")
            .setContentIntent(pi).setAutoCancel(true).build())
    }
}
